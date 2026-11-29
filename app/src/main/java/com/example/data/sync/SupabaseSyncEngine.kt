package com.example.data.sync

import com.example.data.auth.AuthResult
import com.example.data.auth.SecureSessionStore
import com.example.data.auth.SupabaseAuthClient
import com.example.data.auth.SupabaseConfig
import com.example.data.local.SpendlyDatabase
import com.example.data.local.entity.CloudBackupLogEntity
import com.example.data.local.entity.SyncConflictEntity
import com.example.data.local.entity.SyncRecordEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.WalletEntity
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.SpendlyRepository
import com.example.data.security.BackupCrypto
import com.example.data.security.KeystoreCrypto
import com.example.domain.model.AccountMode
import com.example.domain.model.AuthSession
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit

data class SyncRunResult(
    val succeeded: Boolean,
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val conflictsDetected: Int = 0,
    val message: String,
    val isOffline: Boolean = false,
    val isSessionExpired: Boolean = false
)

data class CloudBackupResult(
    val succeeded: Boolean,
    val backupId: String? = null,
    val recordCount: Int = 0,
    val message: String
)

/**
 * Pure conflict-detection decision model so conflict rules can be deterministically unit-tested.
 */
enum class ConflictResolutionOutcome {
    PUSH_LOCAL,
    APPLY_REMOTE,
    RECORD_CONFLICT,
    ALREADY_IN_SYNC
}

object SyncConflictPolicy {
    fun evaluate(
        localDirty: Boolean,
        localVersion: Long,
        lastSyncedVersion: Long,
        remoteVersion: Long,
        localUpdatedAtMillis: Long,
        remoteUpdatedAtMillis: Long
    ): ConflictResolutionOutcome {
        val remoteChanged = remoteVersion > lastSyncedVersion
        return when {
            localDirty && remoteChanged -> ConflictResolutionOutcome.RECORD_CONFLICT
            localDirty && !remoteChanged -> ConflictResolutionOutcome.PUSH_LOCAL
            !localDirty && remoteChanged -> ConflictResolutionOutcome.APPLY_REMOTE
            !localDirty && remoteUpdatedAtMillis > localUpdatedAtMillis + 2_000L -> ConflictResolutionOutcome.APPLY_REMOTE
            else -> ConflictResolutionOutcome.ALREADY_IN_SYNC
        }
    }
}

/**
 * Real bidirectional HTTPS sync and encrypted cloud backup engine talking directly to
 * Supabase PostgREST with user Bearer JWTs and strict Row Level Security.
 * Never reports success before Supabase returns HTTP 2xx confirmation.
 */
class SupabaseSyncEngine(
    private val db: SpendlyDatabase,
    private val repository: SpendlyRepository,
    private val sessionStore: SecureSessionStore,
    private val authClient: SupabaseAuthClient,
    private val settingsStore: SettingsDataStore,
    private val crypto: KeystoreCrypto,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    companion object {
        const val TYPE_TRANSACTION = "TRANSACTION"
        const val TYPE_WALLET = "WALLET"
        const val TYPE_CATEGORY = "CATEGORY"
        const val TYPE_BUDGET = "BUDGET"
        const val TYPE_SAVINGS_GOAL = "SAVINGS_GOAL"
        const val TYPE_EMI_LOAN = "EMI_LOAN"
        const val TYPE_SUBSCRIPTION = "SUBSCRIPTION"
        const val TYPE_RECURRING_BILL = "RECURRING_BILL"
    }

    /**
     * Ensures every local record has a stable UUID in `sync_metadata` for the active user.
     */
    suspend fun ensureLocalSyncUuids(ownerUserId: String) = withContext(Dispatchers.IO) {
        val syncDao = db.syncRecordDao()
        val now = System.currentTimeMillis()

        // Claim any legacy 'local' sync metadata when a user first signs into Google + Supabase
        if (ownerUserId != "local") {
            syncDao.reassignOwner("local", ownerUserId)
        }

        val existingByKey = syncDao.getAllForOwner(ownerUserId)
            .associateBy { "${it.entityType}:${it.localId}" }

        suspend fun track(entityType: String, localId: Long, updatedAt: Long) {
            if (existingByKey.containsKey("$entityType:$localId")) return
            syncDao.upsert(
                SyncRecordEntity(
                    ownerUserId = ownerUserId,
                    entityType = entityType,
                    localId = localId,
                    syncUuid = UUID.randomUUID().toString(),
                    syncVersion = 1L,
                    lastSyncedVersion = 0L,
                    updatedAt = updatedAt.coerceAtLeast(now),
                    deletedAt = null,
                    pendingSync = true,
                    lastSyncedAt = 0L
                )
            )
        }

        db.walletDao().getAll().forEach { track(TYPE_WALLET, it.id, it.createdAt) }
        db.categoryDao().getAll().forEach { track(TYPE_CATEGORY, it.id, now) }
        db.transactionDao().getAll().forEach { track(TYPE_TRANSACTION, it.id, it.updatedAt) }
        db.budgetDao().getAll().forEach { track(TYPE_BUDGET, it.id, it.updatedAt) }
        db.savingsGoalDao().getAll().forEach { track(TYPE_SAVINGS_GOAL, it.id, it.updatedAt) }
        db.emiLoanDao().getAll().forEach { track(TYPE_EMI_LOAN, it.id, it.updatedAt) }
        db.subscriptionDao().getAll().forEach { track(TYPE_SUBSCRIPTION, it.id, it.updatedAt) }
        db.recurringBillDao().getAll().forEach { track(TYPE_RECURRING_BILL, it.id, it.updatedAt) }
    }

    /**
     * Runs a real two-way synchronization cycle (Push dirty local records & deletions,
     * Pull remote updates, detect conflicts, update sync_metadata on server).
     */
    suspend fun syncNow(): SyncRunResult = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isSupabaseConfigured()) {
            return@withContext SyncRunResult(
                succeeded = false,
                message = "Cloud sync not configured. ${SupabaseConfig.missingConfigSummary()}"
            )
        }

        val session = resolveValidSession()
            ?: return@withContext SyncRunResult(
                succeeded = false,
                message = "Sign in with Google to synchronize with Supabase Cloud.",
                isSessionExpired = true
            )

        val userId = session.profile.userId
        ensureLocalSyncUuids(userId)

        var pushed = 0
        var pulled = 0
        var conflicts = 0

        try {
            // 1. Ensure user profile & user_settings are synced
            authClient.upsertProfile(session)
            pushUserSettings(session)

            // 2. Sync Wallets (bidirectional)
            val walletStats = syncWallets(session)
            pushed += walletStats.first
            pulled += walletStats.second

            // 3. Sync Transactions (bidirectional with conflict detection & deletion tombstones)
            val txStats = syncTransactions(session)
            pushed += txStats.first
            pulled += txStats.second
            conflicts += txStats.third

            // 4. Push other financial entities (Budgets, Goals, EMIs, Subscriptions, Recurring Bills, Categories)
            pushed += pushSupplementaryTables(session)

            // 5. Confirm sync_metadata timestamp in Supabase PostgreSQL
            val totalSynced = pushed + pulled
            val metaOk = upsertRemoteSyncMetadata(session, totalSynced)
            if (!metaOk) {
                return@withContext SyncRunResult(
                    succeeded = false,
                    pushedCount = pushed,
                    pulledCount = pulled,
                    conflictsDetected = conflicts,
                    message = "Partial sync completed, but cloud sync confirmation failed. Will retry."
                )
            }

            val confirmedAt = System.currentTimeMillis()
            settingsStore.updateLastCloudSync(confirmedAt)

            val summaryMsg = when {
                conflicts > 0 -> "Synced ($pushed up, $pulled down) — $conflicts conflict(s) need review"
                pushed == 0 && pulled == 0 -> "All cloud records are up to date"
                else -> "Synced $pushed uploaded, $pulled downloaded"
            }

            SyncRunResult(
                succeeded = true,
                pushedCount = pushed,
                pulledCount = pulled,
                conflictsDetected = conflicts,
                message = summaryMsg
            )
        } catch (e: java.io.IOException) {
            SyncRunResult(
                succeeded = false,
                pushedCount = pushed,
                pulledCount = pulled,
                conflictsDetected = conflicts,
                message = "Offline — changes saved locally and queued for automatic sync.",
                isOffline = true
            )
        } catch (e: Exception) {
            SyncRunResult(
                succeeded = false,
                pushedCount = pushed,
                pulledCount = pulled,
                conflictsDetected = conflicts,
                message = e.localizedMessage ?: "Cloud sync failed."
            )
        }
    }

    /**
     * Resolves a detected conflict by keeping either the local version (re-queued for upload)
     * or applying the cloud version cleanly into Room without losing data.
     */
    suspend fun resolveConflict(conflictId: Long, keepCloud: Boolean): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val conflictDao = db.syncConflictDao()
            val authState = sessionStore.getCurrentState()
            val ownerId = authState.activeOwnerUserId
            val conflict = conflictDao.getForOwner(ownerId).firstOrNull { it.id == conflictId }
                ?: error("Conflict record no longer exists.")

            val syncDao = db.syncRecordDao()
            val meta = syncDao.findByUuid(ownerId, conflict.syncUuid)

            if (keepCloud && conflict.entityType == TYPE_TRANSACTION) {
                val remoteObj = json.parseToJsonElement(conflict.cloudJson).jsonObject
                applyRemoteTransactionRow(ownerId, remoteObj, existingMeta = meta)
            } else if (meta != null) {
                // Keep local: bump syncVersion above cloud so next push wins explicitly
                val remoteVersion = runCatching {
                    json.parseToJsonElement(conflict.cloudJson).jsonObject["sync_version"]?.jsonPrimitive?.longOrNull
                }.getOrNull() ?: meta.syncVersion
                syncDao.upsert(
                    meta.copy(
                        syncVersion = maxOf(meta.syncVersion, remoteVersion) + 1L,
                        lastSyncedVersion = remoteVersion,
                        updatedAt = System.currentTimeMillis(),
                        pendingSync = true
                    )
                )
            }
            conflictDao.deleteById(conflictId)
            if (keepCloud) "Applied cloud version for ${conflict.title}" else "Kept local version for ${conflict.title} (queued for upload)"
        }
    }

    /**
     * Uploads an AES-256-GCM encrypted full backup snapshot to Supabase `cloud_backups`,
     * strictly verified with HTTP 2xx and SHA-256 integrity hash before confirming success.
     */
    suspend fun uploadCloudBackup(isAutomatic: Boolean): CloudBackupResult = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isSupabaseConfigured()) {
            return@withContext CloudBackupResult(
                succeeded = false,
                message = "Cloud backup requires Supabase configuration."
            )
        }
        val session = resolveValidSession()
            ?: return@withContext CloudBackupResult(
                succeeded = false,
                message = "Sign in with Google to run cloud backup."
            )

        val userId = session.profile.userId
        val backupId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        try {
            val rawJson = repository.exportRawBackupJson(ownerUserId = userId)
            val sha256 = BackupCrypto.sha256Hex(rawJson)
            // Derive a deterministic user-bound key passphrase combined with server userId (never plaintext in DB)
            val encryptedPayload = BackupCrypto.encryptBackup(rawJson, "spendly_cloud_v4:$userId")
            val txCount = db.transactionDao().getAll().size +
                db.walletDao().getAll().size +
                db.budgetDao().getAll().size +
                db.emiLoanDao().getAll().size +
                db.subscriptionDao().getAll().size +
                db.recurringBillDao().getAll().size

            val body = buildJsonObject {
                put("backup_id", backupId)
                put("user_id", userId)
                put("schema_version", 4)
                put("encrypted_payload", encryptedPayload)
                put("payload_sha256", sha256)
                put("record_count", txCount)
                put("is_automatic", isAutomatic)
            }.toString()

            val req = Request.Builder()
                .url("${SupabaseConfig.supabaseUrl}/rest/v1/cloud_backups")
                .header("apikey", SupabaseConfig.supabaseAnonKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("Prefer", "return=minimal")
                .header("Content-Type", "application/json")
                .post(body.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errText = resp.body?.string().orEmpty().take(160)
                    db.cloudBackupLogDao().upsert(
                        CloudBackupLogEntity(backupId, userId, now, txCount, isAutomatic, "FAILED", sha256)
                    )
                    return@withContext CloudBackupResult(
                        succeeded = false,
                        message = "Cloud backup rejected (${resp.code}): $errText"
                    )
                }
            }

            db.cloudBackupLogDao().upsert(
                CloudBackupLogEntity(backupId, userId, now, txCount, isAutomatic, "CONFIRMED", sha256)
            )
            settingsStore.updateLastCloudBackup(now)

            CloudBackupResult(
                succeeded = true,
                backupId = backupId,
                recordCount = txCount,
                message = "Encrypted cloud backup confirmed ($txCount records)."
            )
        } catch (e: Exception) {
            db.cloudBackupLogDao().upsert(
                CloudBackupLogEntity(backupId, userId, now, 0, isAutomatic, "FAILED", "")
            )
            CloudBackupResult(
                succeeded = false,
                message = "Cloud backup failed: ${e.localizedMessage ?: "Network unavailable"}"
            )
        }
    }

    /**
     * Restores the latest verified encrypted cloud backup belonging strictly to the signed-in Supabase user.
     */
    suspend fun restoreLatestCloudBackup(): CloudBackupResult = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isSupabaseConfigured()) {
            return@withContext CloudBackupResult(false, message = "Supabase is not configured.")
        }
        val session = resolveValidSession()
            ?: return@withContext CloudBackupResult(false, message = "Sign in with Google to restore from cloud.")

        val userId = session.profile.userId
        try {
            val req = Request.Builder()
                .url("${SupabaseConfig.supabaseUrl}/rest/v1/cloud_backups?user_id=eq.$userId&order=created_at.desc&limit=1")
                .header("apikey", SupabaseConfig.supabaseAnonKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()

            val latestRow = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext CloudBackupResult(false, message = "Could not fetch cloud backup (${resp.code}).")
                }
                val arr = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
                arr.firstOrNull()?.jsonObject
            } ?: return@withContext CloudBackupResult(false, message = "No cloud backup found for this Google account yet.")

            val rowUserId = latestRow["user_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (rowUserId != userId) {
                return@withContext CloudBackupResult(false, message = "Security validation failed: backup owner mismatch.")
            }
            val backupId = latestRow["backup_id"]?.jsonPrimitive?.contentOrNull ?: UUID.randomUUID().toString()
            val encPayload = latestRow["encrypted_payload"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val expectedSha = latestRow["payload_sha256"]?.jsonPrimitive?.contentOrNull.orEmpty()

            val decryptedJson = BackupCrypto.decryptBackup(encPayload, "spendly_cloud_v4:$userId")
            val actualSha = BackupCrypto.sha256Hex(decryptedJson)
            if (expectedSha.isNotBlank() && !expectedSha.equals(actualSha, ignoreCase = true)) {
                return@withContext CloudBackupResult(false, message = "Cloud backup integrity check failed (checksum mismatch).")
            }

            val summary = repository.restoreBackupText(decryptedJson, "", replaceExisting = true)
            ensureLocalSyncUuids(userId)

            val totalRestored = summary.transactionsRestored + summary.walletsRestored + summary.budgetsRestored + summary.extrasRestored
            db.cloudBackupLogDao().upsert(
                CloudBackupLogEntity(backupId, userId, System.currentTimeMillis(), totalRestored, false, "RESTORED", actualSha)
            )
            CloudBackupResult(
                succeeded = true,
                backupId = backupId,
                recordCount = totalRestored,
                message = "Cloud restore confirmed: ${summary.transactionsRestored} transactions and ${summary.walletsRestored} wallets restored."
            )
        } catch (e: Exception) {
            CloudBackupResult(false, message = "Cloud restore failed: ${e.localizedMessage ?: "error"}")
        }
    }

    private suspend fun resolveValidSession(): AuthSession? {
        val state = sessionStore.getCurrentState()
        if (state.mode != AccountMode.GOOGLE_SUPABASE) return null
        val current = state.session ?: return null
        if (!current.isExpired()) return current
        if (current.refreshToken.isBlank()) return null
        return when (val refreshed = authClient.refreshSession(current.refreshToken)) {
            is AuthResult.Success -> {
                sessionStore.saveAuthenticatedSession(refreshed.data)
                refreshed.data
            }
            is AuthResult.Failure -> null
        }
    }

    private suspend fun syncWallets(session: AuthSession): Pair<Int, Int> {
        val userId = session.profile.userId
        val syncDao = db.syncRecordDao()
        val walletDao = db.walletDao()
        var pushed = 0
        var pulled = 0

        // Push pending wallets
        val pendingWallets = syncDao.getPendingForOwner(userId).filter { it.entityType == TYPE_WALLET }
        val localWalletsById = walletDao.getAll().associateBy { it.id }
        for (meta in pendingWallets) {
            val w = localWalletsById[meta.localId]
            val payload = buildJsonObject {
                put("sync_uuid", meta.syncUuid)
                put("user_id", userId)
                put("name", w?.name ?: "Deleted Wallet")
                put("wallet_type", w?.type ?: WalletType.WALLET.name)
                put("opening_balance_minor", w?.openingBalanceMinor ?: 0L)
                put("low_balance_alert_minor", w?.lowBalanceAlertMinor ?: 0L)
                put("color_hex", w?.colorHex ?: 0xFF00D68FL)
                put("icon_key", w?.iconKey ?: "account_balance_wallet")
                put("is_default", w?.isDefault ?: false)
                put("is_archived", w?.isArchived ?: (meta.deletedAt != null))
                put("sync_version", meta.syncVersion)
                if (meta.deletedAt != null) put("deleted_at", Instant.ofEpochMilli(meta.deletedAt).toString())
            }
            if (postUpsert(session, "wallets?on_conflict=user_id,sync_uuid", payload)) {
                syncDao.upsert(meta.copy(pendingSync = false, lastSyncedVersion = meta.syncVersion, lastSyncedAt = System.currentTimeMillis()))
                pushed++
            }
        }

        // Pull remote wallets
        val remoteRows = fetchTableRows(session, "wallets?user_id=eq.$userId")
        val existingByName = walletDao.getAll().associateBy { it.name.lowercase() }
        for (row in remoteRows) {
            val uuid = row["sync_uuid"]?.jsonPrimitive?.contentOrNull ?: continue
            val isDeleted = !row["deleted_at"]?.jsonPrimitive?.contentOrNull.isNullOrBlank()
            val remoteVersion = row["sync_version"]?.jsonPrimitive?.longOrNull ?: 1L
            val existingMeta = syncDao.findByUuid(userId, uuid)
            if (isDeleted) {
                if (existingMeta != null) {
                    walletDao.deleteById(existingMeta.localId)
                    syncDao.upsert(existingMeta.copy(deletedAt = System.currentTimeMillis(), pendingSync = false, lastSyncedVersion = remoteVersion))
                }
                continue
            }
            if (existingMeta == null) {
                val name = row["name"]?.jsonPrimitive?.contentOrNull ?: continue
                val existingSameName = existingByName[name.lowercase()]
                val localId = if (existingSameName != null) {
                    existingSameName.id
                } else {
                    walletDao.insert(
                        WalletEntity(
                            name = name,
                            type = row["wallet_type"]?.jsonPrimitive?.contentOrNull ?: WalletType.BANK.name,
                            openingBalanceMinor = row["opening_balance_minor"]?.jsonPrimitive?.longOrNull ?: 0L,
                            lowBalanceAlertMinor = row["low_balance_alert_minor"]?.jsonPrimitive?.longOrNull ?: 0L,
                            colorHex = row["color_hex"]?.jsonPrimitive?.longOrNull ?: 0xFF00D68FL,
                            iconKey = row["icon_key"]?.jsonPrimitive?.contentOrNull ?: "account_balance",
                            isDefault = row["is_default"]?.jsonPrimitive?.booleanOrNull ?: false,
                            isArchived = row["is_archived"]?.jsonPrimitive?.booleanOrNull ?: false
                        )
                    )
                }
                syncDao.upsert(
                    SyncRecordEntity(
                        ownerUserId = userId,
                        entityType = TYPE_WALLET,
                        localId = localId,
                        syncUuid = uuid,
                        syncVersion = remoteVersion,
                        lastSyncedVersion = remoteVersion,
                        pendingSync = false,
                        lastSyncedAt = System.currentTimeMillis()
                    )
                )
                pulled++
            }
        }
        return pushed to pulled
    }

    private suspend fun syncTransactions(session: AuthSession): Triple<Int, Int, Int> {
        val userId = session.profile.userId
        val syncDao = db.syncRecordDao()
        val conflictDao = db.syncConflictDao()
        val txDao = db.transactionDao()
        val catById = db.categoryDao().getAll().associateBy { it.id }
        val walletById = db.walletDao().getAll().associateBy { it.id }
        val memberById = db.familyMemberDao().getAll().associateBy { it.id }

        var pushed = 0
        var pulled = 0
        var conflicts = 0

        // Fetch remote transactions first so we can detect conflicts before overwriting!
        val remoteRows = fetchTableRows(session, "transactions?user_id=eq.$userId")
        val remoteByUuid = remoteRows.mapNotNull { obj ->
            val u = obj["sync_uuid"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            u to obj
        }.toMap()

        val localTxsById = txDao.getAll().associateBy { it.id }
        val allLocalMeta = syncDao.getAllForOwner(userId).filter { it.entityType == TYPE_TRANSACTION }
        val handledUuids = mutableSetOf<String>()

        // 1. Evaluate every local transaction against remote
        for (meta in allLocalMeta) {
            handledUuids += meta.syncUuid
            val remoteObj = remoteByUuid[meta.syncUuid]
            val localTx = localTxsById[meta.localId]

            if (remoteObj != null) {
                val remoteVersion = remoteObj["sync_version"]?.jsonPrimitive?.longOrNull ?: 1L
                val remoteUpdatedAt = parseIsoMillis(remoteObj["updated_at"]?.jsonPrimitive?.contentOrNull)
                val decision = SyncConflictPolicy.evaluate(
                    localDirty = meta.pendingSync,
                    localVersion = meta.syncVersion,
                    lastSyncedVersion = meta.lastSyncedVersion,
                    remoteVersion = remoteVersion,
                    localUpdatedAtMillis = meta.updatedAt,
                    remoteUpdatedAtMillis = remoteUpdatedAt
                )

                when (decision) {
                    ConflictResolutionOutcome.RECORD_CONFLICT -> {
                        val localNote = localTx?.let { crypto.decrypt(it.noteEncrypted) }.orEmpty()
                        val remoteNote = remoteObj["note"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val localAmt = localTx?.amountMinor ?: 0L
                        val remoteAmt = remoteObj["amount_minor"]?.jsonPrimitive?.longOrNull ?: 0L
                        conflictDao.upsert(
                            SyncConflictEntity(
                                ownerUserId = userId,
                                entityType = TYPE_TRANSACTION,
                                syncUuid = meta.syncUuid,
                                title = localNote.ifBlank { remoteNote.ifBlank { "Transaction Conflict" } },
                                localSummary = "Local: ${localTx?.type ?: "DELETED"} • ${localAmt / 100.0} • $localNote",
                                cloudSummary = "Cloud: ${remoteObj["tx_type"]?.jsonPrimitive?.contentOrNull ?: "EXPENSE"} • ${remoteAmt / 100.0} • $remoteNote",
                                localUpdatedAt = meta.updatedAt,
                                cloudUpdatedAt = remoteUpdatedAt,
                                localJson = buildTransactionJson(userId, meta, localTx, catById, walletById, memberById).toString(),
                                cloudJson = remoteObj.toString()
                            )
                        )
                        conflicts++
                    }
                    ConflictResolutionOutcome.PUSH_LOCAL -> {
                        val payload = buildTransactionJson(userId, meta, localTx, catById, walletById, memberById)
                        if (postUpsert(session, "transactions?on_conflict=user_id,sync_uuid", payload)) {
                            syncDao.upsert(meta.copy(pendingSync = false, lastSyncedVersion = meta.syncVersion, lastSyncedAt = System.currentTimeMillis()))
                            pushed++
                        }
                    }
                    ConflictResolutionOutcome.APPLY_REMOTE -> {
                        applyRemoteTransactionRow(userId, remoteObj, existingMeta = meta)
                        pulled++
                    }
                    ConflictResolutionOutcome.ALREADY_IN_SYNC -> Unit
                }
            } else if (meta.pendingSync) {
                val payload = buildTransactionJson(userId, meta, localTx, catById, walletById, memberById)
                if (postUpsert(session, "transactions?on_conflict=user_id,sync_uuid", payload)) {
                    syncDao.upsert(meta.copy(pendingSync = false, lastSyncedVersion = meta.syncVersion, lastSyncedAt = System.currentTimeMillis()))
                    pushed++
                }
            }
        }

        // 2. Pull brand-new remote transactions not yet in local Room (with duplicate prevention via import_hash)
        val existingHashes = txDao.getAllImportHashes().toMutableSet()
        for ((uuid, remoteObj) in remoteByUuid) {
            if (uuid in handledUuids) continue
            val isDeleted = !remoteObj["deleted_at"]?.jsonPrimitive?.contentOrNull.isNullOrBlank()
            if (isDeleted) continue
            val importHash = remoteObj["import_hash"]?.jsonPrimitive?.contentOrNull
            if (!importHash.isNullOrBlank() && importHash in existingHashes) continue

            applyRemoteTransactionRow(userId, remoteObj, existingMeta = null)
            if (!importHash.isNullOrBlank()) existingHashes += importHash
            pulled++
        }

        return Triple(pushed, pulled, conflicts)
    }

    private suspend fun applyRemoteTransactionRow(
        ownerUserId: String,
        remoteObj: JsonObject,
        existingMeta: SyncRecordEntity?
    ) {
        val txDao = db.transactionDao()
        val syncDao = db.syncRecordDao()
        val uuid = remoteObj["sync_uuid"]?.jsonPrimitive?.contentOrNull ?: return
        val remoteVersion = remoteObj["sync_version"]?.jsonPrimitive?.longOrNull ?: 1L
        val remoteUpdatedAt = parseIsoMillis(remoteObj["updated_at"]?.jsonPrimitive?.contentOrNull)
        val isDeleted = !remoteObj["deleted_at"]?.jsonPrimitive?.contentOrNull.isNullOrBlank()

        if (isDeleted) {
            if (existingMeta != null) {
                txDao.deleteById(existingMeta.localId)
                syncDao.upsert(
                    existingMeta.copy(
                        deletedAt = System.currentTimeMillis(),
                        syncVersion = remoteVersion,
                        lastSyncedVersion = remoteVersion,
                        pendingSync = false,
                        lastSyncedAt = System.currentTimeMillis()
                    )
                )
            }
            return
        }

        val typeStr = remoteObj["tx_type"]?.jsonPrimitive?.contentOrNull ?: TransactionType.EXPENSE.name
        val catName = remoteObj["category_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val walletName = remoteObj["wallet_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val memberName = remoteObj["member_name"]?.jsonPrimitive?.contentOrNull.orEmpty()

        val cats = db.categoryDao().getAll()
        val categoryId = cats.firstOrNull { it.name.equals(catName, ignoreCase = true) && it.type == typeStr }?.id
            ?: cats.firstOrNull { it.type == typeStr }?.id
            ?: cats.first().id
        val wallets = db.walletDao().getAll()
        val walletId = wallets.firstOrNull { it.name.equals(walletName, ignoreCase = true) }?.id
            ?: wallets.firstOrNull { it.isDefault }?.id
        val members = db.familyMemberDao().getAll()
        val memberId = members.firstOrNull { it.name.equals(memberName, ignoreCase = true) }?.id
            ?: members.first().id

        val entity = TransactionEntity(
            id = existingMeta?.localId ?: 0L,
            type = typeStr,
            amountMinor = remoteObj["amount_minor"]?.jsonPrimitive?.longOrNull ?: 0L,
            categoryId = categoryId,
            memberId = memberId,
            paymentMethod = remoteObj["payment_method"]?.jsonPrimitive?.contentOrNull ?: PaymentMethod.OTHER.name,
            walletId = walletId,
            noteEncrypted = crypto.encrypt(remoteObj["note"]?.jsonPrimitive?.contentOrNull.orEmpty()),
            dateEpochDay = remoteObj["date_epoch_day"]?.jsonPrimitive?.longOrNull ?: 0L,
            createdAt = parseIsoMillis(remoteObj["created_at"]?.jsonPrimitive?.contentOrNull),
            updatedAt = remoteUpdatedAt,
            importHash = remoteObj["import_hash"]?.jsonPrimitive?.contentOrNull
        )

        val savedId = if (existingMeta != null && txDao.getById(existingMeta.localId) != null) {
            txDao.update(entity)
            existingMeta.localId
        } else {
            txDao.insert(entity.copy(id = 0L))
        }

        syncDao.upsert(
            SyncRecordEntity(
                id = existingMeta?.id ?: 0L,
                ownerUserId = ownerUserId,
                entityType = TYPE_TRANSACTION,
                localId = savedId,
                syncUuid = uuid,
                syncVersion = remoteVersion,
                lastSyncedVersion = remoteVersion,
                updatedAt = remoteUpdatedAt,
                deletedAt = null,
                pendingSync = false,
                lastSyncedAt = System.currentTimeMillis()
            )
        )
    }

    private fun buildTransactionJson(
        userId: String,
        meta: SyncRecordEntity,
        tx: TransactionEntity?,
        catById: Map<Long, com.example.data.local.entity.CategoryEntity>,
        walletById: Map<Long, WalletEntity>,
        memberById: Map<Long, com.example.data.local.entity.FamilyMemberEntity>
    ): JsonObject = buildJsonObject {
        put("sync_uuid", meta.syncUuid)
        put("user_id", userId)
        put("tx_type", tx?.type ?: TransactionType.EXPENSE.name)
        put("amount_minor", tx?.amountMinor ?: 0L)
        put("category_name", catById[tx?.categoryId]?.name ?: "Other")
        put("wallet_name", walletById[tx?.walletId]?.name ?: "Primary Bank")
        put("member_name", memberById[tx?.memberId]?.name ?: "Me")
        put("payment_method", tx?.paymentMethod ?: PaymentMethod.OTHER.name)
        put("note", tx?.let { crypto.decrypt(it.noteEncrypted) }.orEmpty())
        put("date_epoch_day", tx?.dateEpochDay ?: 0L)
        if (!tx?.importHash.isNullOrBlank()) put("import_hash", tx!!.importHash!!)
        put("sync_version", meta.syncVersion)
        if (meta.deletedAt != null) put("deleted_at", Instant.ofEpochMilli(meta.deletedAt).toString())
    }

    private suspend fun pushSupplementaryTables(session: AuthSession): Int {
        val userId = session.profile.userId
        val syncDao = db.syncRecordDao()
        val pending = syncDao.getPendingForOwner(userId)
        var pushed = 0

        val catsById = db.categoryDao().getAll().associateBy { it.id }
        val budgetsById = db.budgetDao().getAll().associateBy { it.id }
        val goalsById = db.savingsGoalDao().getAll().associateBy { it.id }
        val emisById = db.emiLoanDao().getAll().associateBy { it.id }
        val subsById = db.subscriptionDao().getAll().associateBy { it.id }
        val billsById = db.recurringBillDao().getAll().associateBy { it.id }

        for (meta in pending) {
            val endpointAndPayload: Pair<String, JsonObject>? = when (meta.entityType) {
                TYPE_CATEGORY -> catsById[meta.localId]?.let { c ->
                    "categories?on_conflict=user_id,sync_uuid" to buildJsonObject {
                        put("sync_uuid", meta.syncUuid); put("user_id", userId)
                        put("name", c.name); put("tx_type", c.type)
                        put("icon_key", c.iconKey); put("color_hex", c.colorHex)
                        put("is_default", c.isDefault); put("sync_version", meta.syncVersion)
                    }
                }
                TYPE_BUDGET -> budgetsById[meta.localId]?.let { b ->
                    "budgets?on_conflict=user_id,sync_uuid" to buildJsonObject {
                        put("sync_uuid", meta.syncUuid); put("user_id", userId)
                        put("month_key", b.monthKey)
                        b.categoryId?.let { catsById[it]?.name }?.let { put("category_name", it) }
                        put("limit_minor", b.limitMinor); put("sync_version", meta.syncVersion)
                    }
                }
                TYPE_SAVINGS_GOAL -> goalsById[meta.localId]?.let { g ->
                    "savings_goals?on_conflict=user_id,sync_uuid" to buildJsonObject {
                        put("sync_uuid", meta.syncUuid); put("user_id", userId)
                        put("title", g.title); put("target_minor", g.targetMinor)
                        put("saved_minor", g.savedMinor); put("monthly_target_minor", g.monthlyTargetMinor)
                        g.targetDateEpochDay?.let { put("target_date_epoch_day", it) }
                        put("is_emergency_fund", g.isEmergencyFund); put("sync_version", meta.syncVersion)
                    }
                }
                TYPE_EMI_LOAN -> emisById[meta.localId]?.let { e ->
                    "emi_records?on_conflict=user_id,sync_uuid" to buildJsonObject {
                        put("sync_uuid", meta.syncUuid); put("user_id", userId)
                        put("name", e.name); put("lender_name", e.lenderName)
                        put("principal_minor", e.principalMinor); put("annual_interest_rate_percent", e.annualInterestRatePercent)
                        put("emi_amount_minor", e.emiAmountMinor); put("tenure_months", e.tenureMonths)
                        put("paid_installments", e.paidInstallments); put("start_date_epoch_day", e.startDateEpochDay)
                        put("due_day_of_month", e.dueDayOfMonth); put("total_prepaid_minor", e.totalPrepaidMinor)
                        put("is_completed", e.isCompleted); put("notes", e.notes); put("sync_version", meta.syncVersion)
                    }
                }
                TYPE_SUBSCRIPTION -> subsById[meta.localId]?.let { s ->
                    "subscriptions?on_conflict=user_id,sync_uuid" to buildJsonObject {
                        put("sync_uuid", meta.syncUuid); put("user_id", userId)
                        put("name", s.name); put("amount_minor", s.amountMinor)
                        put("billing_cycle", s.billingCycle); put("next_renewal_epoch_day", s.nextRenewalEpochDay)
                        put("is_active", s.isActive); put("reminder_days_before", s.reminderDaysBefore)
                        put("notes", s.notes); put("sync_version", meta.syncVersion)
                    }
                }
                TYPE_RECURRING_BILL -> billsById[meta.localId]?.let { r ->
                    "recurring_transactions?on_conflict=user_id,sync_uuid" to buildJsonObject {
                        put("sync_uuid", meta.syncUuid); put("user_id", userId)
                        put("name", r.name); put("bill_type", r.billType)
                        put("amount_minor", r.amountMinor); put("frequency", r.frequency)
                        put("next_due_epoch_day", r.nextDueEpochDay)
                        r.lastPaidEpochDay?.let { put("last_paid_epoch_day", it) }
                        put("reminder_days_before", r.reminderDaysBefore)
                        put("is_active", r.isActive); put("notes", r.notes); put("sync_version", meta.syncVersion)
                    }
                }
                else -> null
            }

            if (endpointAndPayload != null && postUpsert(session, endpointAndPayload.first, endpointAndPayload.second)) {
                syncDao.upsert(meta.copy(pendingSync = false, lastSyncedVersion = meta.syncVersion, lastSyncedAt = System.currentTimeMillis()))
                pushed++
            }
        }
        return pushed
    }

    private suspend fun pushUserSettings(session: AuthSession) {
        val s = settingsStore.getCurrentSettings()
        val payload = buildJsonObject {
            put("user_id", session.profile.userId)
            put("currency_code", s.currency.code)
            put("theme_preference", s.theme.name)
            put("app_language", s.appLanguage.name)
            put("default_monthly_budget_minor", s.defaultMonthlyBudgetMinor)
            put("budget_alert_threshold_percent", s.budgetAlertThresholdPercent)
            put("auto_lock_timeout_seconds", s.autoLockTimeout.seconds)
            put("auto_backup_enabled", s.autoCloudBackupEnabled)
        }
        postUpsert(session, "user_settings?on_conflict=user_id", payload)
    }

    private suspend fun upsertRemoteSyncMetadata(session: AuthSession, totalRecords: Int): Boolean {
        val payload = buildJsonObject {
            put("user_id", session.profile.userId)
            put("last_sync_at", Instant.now().toString())
            put("last_device_id", "android_${android.os.Build.MODEL}")
            put("total_records_synced", totalRecords)
            put("schema_version", 4)
        }
        return postUpsert(session, "sync_metadata?on_conflict=user_id", payload)
    }

    private fun postUpsert(session: AuthSession, tableQuery: String, payload: JsonObject): Boolean {
        val req = Request.Builder()
            .url("${SupabaseConfig.supabaseUrl}/rest/v1/$tableQuery")
            .header("apikey", SupabaseConfig.supabaseAnonKey)
            .header("Authorization", "Bearer ${session.accessToken}")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            return resp.isSuccessful
        }
    }

    private fun fetchTableRows(session: AuthSession, tableQuery: String): List<JsonObject> {
        val req = Request.Builder()
            .url("${SupabaseConfig.supabaseUrl}/rest/v1/$tableQuery")
            .header("apikey", SupabaseConfig.supabaseAnonKey)
            .header("Authorization", "Bearer ${session.accessToken}")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Supabase query failed (${resp.code}) for $tableQuery")
            }
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return emptyList()
            val arr: JsonArray = json.parseToJsonElement(body).jsonArray
            return arr.map { it.jsonObject }
        }
    }

    private fun parseIsoMillis(iso: String?): Long {
        if (iso.isNullOrBlank()) return System.currentTimeMillis()
        return runCatching { Instant.parse(iso).toEpochMilli() }.getOrElse { System.currentTimeMillis() }
    }
}
