package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.SpendlyDatabase
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtRecordEntity
import com.example.data.local.entity.EmiLoanEntity
import com.example.data.local.entity.EmiPaymentEntity
import com.example.data.local.entity.FamilyMemberEntity
import com.example.data.local.entity.MonthlyRecapEntity
import com.example.data.local.entity.PendingAutoTransactionEntity
import com.example.data.local.entity.RecurringBillEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.AccountVaultEntity
import com.example.data.local.entity.SubscriptionEntity
import com.example.data.local.entity.SyncRecordEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.WalletEntity
import com.example.data.local.entity.WalletTransferEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsDataStore
import com.example.data.security.BackupCrypto
import com.example.data.security.KeystoreCrypto
import com.example.domain.model.AiLanguage
import com.example.domain.model.AiMonthlyRecapAnalysis
import com.example.domain.model.AppLanguage
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.AutoTrackSource
import com.example.domain.model.CloudBackupRecord
import com.example.domain.model.SyncConflictRecord
import com.example.domain.model.BillType
import com.example.domain.model.BillingCycle
import com.example.domain.model.Budget
import com.example.domain.model.BudgetAlertStatus
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtRecord
import com.example.domain.model.EmiLoan
import com.example.domain.model.EmiPayment
import com.example.domain.model.FamilyMember
import com.example.domain.model.NotificationPreferences
import com.example.domain.model.ParsedCsvRow
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PendingAutoTransaction
import com.example.domain.model.PendingTxStatus
import com.example.domain.model.RecurringBill
import com.example.domain.model.SavingsGoal
import com.example.domain.model.SubscriptionRecord
import com.example.domain.model.ThemePreference
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.model.Wallet
import com.example.domain.model.WalletTransfer
import com.example.domain.model.WalletType
import com.example.domain.util.AnalyticsEngine
import com.example.domain.util.CsvProcessor
import com.example.domain.util.DateUtils
import com.example.domain.util.FinanceCalculators
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.TransactionMessageParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

@Serializable
data class SpendlyBackupPayload(
    val version: Int = 4,
    val ownerUserId: String? = null,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val members: List<FamilyMember> = emptyList(),
    val categories: List<Category> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val walletTransfers: List<WalletTransfer> = emptyList(),
    val transactions: List<TransactionRecord> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val emiLoans: List<EmiLoan> = emptyList(),
    val emiPayments: List<EmiPayment> = emptyList(),
    val subscriptions: List<SubscriptionRecord> = emptyList(),
    val recurringBills: List<RecurringBill> = emptyList(),
    val debtRecords: List<DebtRecord> = emptyList(),
    val monthlyRecaps: List<AiMonthlyRecapAnalysis> = emptyList()
)

data class RestoreSummary(
    val membersRestored: Int,
    val categoriesRestored: Int,
    val transactionsRestored: Int,
    val duplicatesSkipped: Int,
    val budgetsRestored: Int,
    val walletsRestored: Int = 0,
    val extrasRestored: Int = 0
)

data class BudgetAlertEvaluation(
    val label: String,
    val spentMinor: Long,
    val limitMinor: Long,
    val status: BudgetAlertStatus
)

enum class SmartAlertChannel {
    BUDGET,
    BILLS_EMI,
    INSIGHTS
}

data class SpendlySmartNotification(
    val dedupKey: String,
    val notificationId: Int,
    val channel: SmartAlertChannel,
    val title: String,
    val body: String
)

enum class AutoIngestOutcome {
    IGNORED_SENSITIVE_OR_IRRELEVANT,
    DUPLICATE_SKIPPED,
    AUTO_APPROVED_SAVED,
    QUEUED_FOR_CONFIRMATION
}

class SpendlyRepository(
    private val db: SpendlyDatabase,
    private val settingsStore: SettingsDataStore,
    private val crypto: KeystoreCrypto
) {
    private val memberDao = db.familyMemberDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val savingsGoalDao = db.savingsGoalDao()
    private val monthlyRecapDao = db.monthlyRecapDao()
    private val walletDao = db.walletDao()
    private val walletTransferDao = db.walletTransferDao()
    private val emiLoanDao = db.emiLoanDao()
    private val emiPaymentDao = db.emiPaymentDao()
    private val subscriptionDao = db.subscriptionDao()
    private val recurringBillDao = db.recurringBillDao()
    private val debtRecordDao = db.debtRecordDao()
    private val pendingAutoTxDao = db.pendingAutoTransactionDao()

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow

    val membersFlow: Flow<List<FamilyMember>> = memberDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val categoriesFlow: Flow<List<Category>> = categoryDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val walletsFlow: Flow<List<Wallet>> = walletDao.observeActive().map { list ->
        list.map { it.toDomain() }
    }

    val allWalletsFlow: Flow<List<Wallet>> = walletDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val walletTransfersFlow: Flow<List<WalletTransfer>> = walletTransferDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val budgetsFlow: Flow<List<Budget>> = budgetDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val savingsGoalsFlow: Flow<List<SavingsGoal>> = savingsGoalDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val emiLoansFlow: Flow<List<EmiLoan>> = emiLoanDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val emiPaymentsFlow: Flow<List<EmiPayment>> = emiPaymentDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val subscriptionsFlow: Flow<List<SubscriptionRecord>> = subscriptionDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val recurringBillsFlow: Flow<List<RecurringBill>> = recurringBillDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val debtRecordsFlow: Flow<List<DebtRecord>> = debtRecordDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val pendingAutoTransactionsFlow: Flow<List<PendingAutoTransaction>> =
        pendingAutoTxDao.observePending().map { list ->
            list.map { it.toDomain() }
        }

    val monthlyRecapsFlow: Flow<Map<String, AiMonthlyRecapAnalysis>> =
        monthlyRecapDao.observeAll().map { list ->
            list.mapNotNull { entity ->
                runCatching {
                    entity.monthKey to json.decodeFromString<AiMonthlyRecapAnalysis>(entity.aiAnalysisJson)
                }.getOrNull()
            }.toMap()
        }

    // Offload Keystore decryption off the main thread for smooth scrolling
    val transactionsFlow: Flow<List<TransactionRecord>> = transactionDao.observeAll()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    val transactionsWithDetailsFlow: Flow<List<TransactionWithDetails>> = combine(
        transactionsFlow,
        categoriesFlow,
        membersFlow,
        allWalletsFlow
    ) { txs, cats, members, wallets ->
        val catMap = cats.associateBy { it.id }
        val memMap = members.associateBy { it.id }
        val walletMap = wallets.associateBy { it.id }
        val defaultWallet = wallets.firstOrNull { it.isDefault } ?: wallets.firstOrNull()
        txs.map { tx ->
            TransactionWithDetails(
                transaction = tx,
                category = catMap[tx.categoryId],
                member = memMap[tx.memberId],
                wallet = tx.walletId?.let { walletMap[it] } ?: defaultWallet
            )
        }
    }.flowOn(Dispatchers.Default)

    suspend fun ensureSeeded() {
        db.seedDefaultsIfEmpty()
    }

    // --- Transactions ---
    suspend fun saveTransaction(record: TransactionRecord): Long {
        val now = System.currentTimeMillis()
        val resolvedWalletId = record.walletId ?: walletDao.getAll().firstOrNull { it.isDefault && !it.isArchived }?.id
            ?: walletDao.getAll().firstOrNull { !it.isArchived }?.id
        val hash = record.importHash ?: CsvProcessor.computeFingerprint(
            epochDay = record.dateEpochDay,
            type = record.type,
            amountMinor = record.amountMinor,
            paymentMethod = record.paymentMethod,
            note = record.note
        )
        val entity = TransactionEntity(
            id = record.id,
            type = record.type.name,
            amountMinor = record.amountMinor,
            categoryId = record.categoryId,
            memberId = record.memberId,
            walletId = resolvedWalletId,
            paymentMethod = record.paymentMethod.name,
            noteEncrypted = crypto.encrypt(record.note.trim()),
            dateEpochDay = record.dateEpochDay,
            createdAt = if (record.id == 0L) now else record.createdAt,
            updatedAt = now,
            importHash = hash
        )
        return if (record.id == 0L) {
            transactionDao.insert(entity)
        } else {
            transactionDao.update(entity)
            record.id
        }
    }

    suspend fun deleteTransaction(id: Long) {
        transactionDao.deleteById(id)
    }

    suspend fun deleteTransactionsByIds(ids: Set<Long>) {
        if (ids.isEmpty()) return
        transactionDao.deleteByIds(ids.toList())
    }

    // --- Wallets & Account Transfers ---
    suspend fun saveWallet(wallet: Wallet): Long {
        val entity = WalletEntity(
            id = wallet.id,
            name = wallet.name.trim(),
            type = wallet.type.name,
            openingBalanceMinor = wallet.openingBalanceMinor,
            lowBalanceAlertMinor = wallet.lowBalanceAlertMinor.coerceAtLeast(0L),
            colorHex = wallet.colorHex,
            iconKey = wallet.iconKey.ifBlank { wallet.type.defaultIconKey },
            isDefault = wallet.isDefault,
            isArchived = wallet.isArchived,
            createdAt = if (wallet.id == 0L) System.currentTimeMillis() else wallet.createdAt
        )
        return if (wallet.id == 0L) {
            walletDao.insert(entity)
        } else {
            walletDao.update(entity)
            wallet.id
        }
    }

    suspend fun deleteWallet(wallet: Wallet) {
        if (wallet.isDefault) return
        db.withTransaction {
            val fallback = walletDao.getAll().firstOrNull { it.isDefault && it.id != wallet.id }
                ?: walletDao.getAll().firstOrNull { !it.isArchived && it.id != wallet.id }
            if (fallback != null) {
                transactionDao.reassignWallet(wallet.id, fallback.id)
            }
            walletDao.deleteById(wallet.id)
        }
    }

    suspend fun addWalletTransfer(transfer: WalletTransfer): Long {
        require(transfer.fromWalletId != transfer.toWalletId) { "Source and destination wallets must differ" }
        require(transfer.amountMinor > 0L) { "Transfer amount must be positive" }
        return walletTransferDao.insert(
            WalletTransferEntity(
                id = 0L,
                fromWalletId = transfer.fromWalletId,
                toWalletId = transfer.toWalletId,
                amountMinor = transfer.amountMinor,
                feeMinor = transfer.feeMinor.coerceAtLeast(0L),
                note = transfer.note.trim(),
                dateEpochDay = transfer.dateEpochDay,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteWalletTransfer(id: Long) {
        walletTransferDao.deleteById(id)
    }

    // --- EMI & Loan Manager ---
    suspend fun saveEmiLoan(loan: EmiLoan): Long {
        val now = System.currentTimeMillis()
        val computedEmi = if (loan.emiAmountMinor > 0L) {
            loan.emiAmountMinor
        } else {
            FinanceCalculators.calculateStandardEmiMinor(
                loan.principalMinor,
                loan.annualInterestRatePercent,
                loan.tenureMonths
            )
        }
        val entity = EmiLoanEntity(
            id = loan.id,
            name = loan.name.trim(),
            lenderName = loan.lenderName.trim(),
            principalMinor = loan.principalMinor.coerceAtLeast(100L),
            annualInterestRatePercent = loan.annualInterestRatePercent.coerceIn(0.0, 100.0),
            emiAmountMinor = computedEmi.coerceAtLeast(1L),
            tenureMonths = loan.tenureMonths.coerceAtLeast(1),
            paidInstallments = loan.paidInstallments.coerceAtLeast(0),
            startDateEpochDay = loan.startDateEpochDay,
            dueDayOfMonth = loan.dueDayOfMonth.coerceIn(1, 28),
            walletId = loan.walletId,
            totalPrepaidMinor = loan.totalPrepaidMinor.coerceAtLeast(0L),
            isCompleted = loan.isCompleted,
            notes = loan.notes.trim(),
            createdAt = if (loan.id == 0L) now else loan.createdAt,
            updatedAt = now
        )
        return if (loan.id == 0L) {
            emiLoanDao.insert(entity)
        } else {
            emiLoanDao.update(entity)
            loan.id
        }
    }

    suspend fun recordEmiPayment(
        loanId: Long,
        amountMinor: Long,
        paidDateEpochDay: Long,
        isEarlyPrepayment: Boolean,
        walletId: Long?,
        logAsExpenseTransaction: Boolean,
        note: String = ""
    ) {
        db.withTransaction {
            val entity = emiLoanDao.getById(loanId) ?: return@withTransaction
            val loan = entity.toDomain()
            val existingPayments = emiPaymentDao.getByLoan(loanId).map { it.toDomain() }
            val overview = FinanceCalculators.buildEmiOverview(loan, existingPayments)

            val (principalComp, interestComp) = if (isEarlyPrepayment) {
                amountMinor.coerceAtMost(overview.outstandingPrincipalMinor) to 0L
            } else {
                FinanceCalculators.computeNextEmiSplit(
                    loan = loan,
                    outstandingPrincipalMinor = overview.outstandingPrincipalMinor,
                    paymentAmountMinor = amountMinor
                )
            }

            val linkedTxId = if (logAsExpenseTransaction && amountMinor > 0L) {
                val cats = categoryDao.getAll()
                val billsCat = cats.firstOrNull {
                    it.type == TransactionType.EXPENSE.name &&
                        (it.name.equals("Bills", true) || it.name.contains("EMI", true))
                } ?: cats.firstOrNull { it.type == TransactionType.EXPENSE.name }
                val defaultMember = memberDao.getAll().firstOrNull { it.isDefault } ?: memberDao.getAll().firstOrNull()
                if (billsCat != null && defaultMember != null) {
                    val txNote = buildString {
                        append(if (isEarlyPrepayment) "EMI Prepayment: ${loan.name}" else "EMI Payment: ${loan.name}")
                        if (note.isNotBlank()) append(" — $note")
                    }
                    saveTransaction(
                        TransactionRecord(
                            type = TransactionType.EXPENSE,
                            amountMinor = amountMinor,
                            categoryId = billsCat.id,
                            memberId = defaultMember.id,
                            walletId = walletId ?: loan.walletId,
                            paymentMethod = PaymentMethod.BANK_TRANSFER,
                            note = txNote,
                            dateEpochDay = paidDateEpochDay
                        )
                    )
                } else null
            } else null

            val nextInstallmentNum = if (isEarlyPrepayment) loan.paidInstallments else loan.paidInstallments + 1
            emiPaymentDao.insert(
                EmiPaymentEntity(
                    id = 0L,
                    loanId = loanId,
                    installmentNumber = nextInstallmentNum,
                    amountMinor = amountMinor,
                    principalComponentMinor = principalComp,
                    interestComponentMinor = interestComp,
                    isEarlyPrepayment = isEarlyPrepayment,
                    paidDateEpochDay = paidDateEpochDay,
                    linkedTransactionId = linkedTxId,
                    note = note.trim(),
                    createdAt = System.currentTimeMillis()
                )
            )

            val newRemaining = (overview.outstandingPrincipalMinor - principalComp).coerceAtLeast(0L)
            val newPaidCount = if (isEarlyPrepayment) loan.paidInstallments else (loan.paidInstallments + 1)
            val completed = newRemaining <= 0L || (!isEarlyPrepayment && newPaidCount >= loan.tenureMonths)

            emiLoanDao.update(
                entity.copy(
                    paidInstallments = newPaidCount,
                    isCompleted = completed,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun toggleEmiCompleted(loan: EmiLoan, completed: Boolean) {
        saveEmiLoan(loan.copy(isCompleted = completed))
    }

    suspend fun deleteEmiLoan(loanId: Long) {
        db.withTransaction {
            emiPaymentDao.deleteByLoan(loanId)
            emiLoanDao.deleteById(loanId)
        }
    }

    // --- Subscriptions ---
    suspend fun saveSubscription(sub: SubscriptionRecord): Long {
        val now = System.currentTimeMillis()
        val entity = SubscriptionEntity(
            id = sub.id,
            name = sub.name.trim(),
            amountMinor = sub.amountMinor.coerceAtLeast(1L),
            billingCycle = sub.billingCycle.name,
            nextRenewalEpochDay = sub.nextRenewalEpochDay,
            categoryId = sub.categoryId,
            walletId = sub.walletId,
            isActive = sub.isActive,
            reminderDaysBefore = sub.reminderDaysBefore.coerceIn(0, 14),
            notes = sub.notes.trim(),
            createdAt = if (sub.id == 0L) now else sub.createdAt,
            updatedAt = now
        )
        return if (sub.id == 0L) {
            subscriptionDao.insert(entity)
        } else {
            subscriptionDao.update(entity)
            sub.id
        }
    }

    suspend fun payAndAdvanceSubscription(sub: SubscriptionRecord, logAsExpense: Boolean = true) {
        db.withTransaction {
            if (logAsExpense) {
                val cats = categoryDao.getAll()
                val catId = sub.categoryId
                    ?: cats.firstOrNull { it.type == TransactionType.EXPENSE.name && it.name.equals("Entertainment", true) }?.id
                    ?: cats.firstOrNull { it.type == TransactionType.EXPENSE.name && it.name.equals("Bills", true) }?.id
                    ?: cats.first { it.type == TransactionType.EXPENSE.name }.id
                val memberId = (memberDao.getAll().firstOrNull { it.isDefault } ?: memberDao.getAll().first()).id
                saveTransaction(
                    TransactionRecord(
                        type = TransactionType.EXPENSE,
                        amountMinor = sub.amountMinor,
                        categoryId = catId,
                        memberId = memberId,
                        walletId = sub.walletId,
                        paymentMethod = PaymentMethod.CARD_FALLBACK,
                        note = "Subscription: ${sub.name}",
                        dateEpochDay = DateUtils.todayEpochDay()
                    )
                )
            }
            val nextDate = FinanceCalculators.advanceDateByCycle(sub.nextRenewalEpochDay, sub.billingCycle)
            saveSubscription(sub.copy(nextRenewalEpochDay = nextDate))
        }
    }

    suspend fun deleteSubscription(id: Long) {
        subscriptionDao.deleteById(id)
    }

    // --- Recurring Bills ---
    suspend fun saveRecurringBill(bill: RecurringBill): Long {
        val now = System.currentTimeMillis()
        val entity = RecurringBillEntity(
            id = bill.id,
            name = bill.name.trim(),
            billType = bill.billType.name,
            amountMinor = bill.amountMinor.coerceAtLeast(1L),
            frequency = bill.frequency.name,
            nextDueEpochDay = bill.nextDueEpochDay,
            lastPaidEpochDay = bill.lastPaidEpochDay,
            categoryId = bill.categoryId,
            walletId = bill.walletId,
            reminderDaysBefore = bill.reminderDaysBefore.coerceIn(0, 14),
            isActive = bill.isActive,
            notes = bill.notes.trim(),
            createdAt = if (bill.id == 0L) now else bill.createdAt,
            updatedAt = now
        )
        return if (bill.id == 0L) {
            recurringBillDao.insert(entity)
        } else {
            recurringBillDao.update(entity)
            bill.id
        }
    }

    suspend fun payRecurringBill(bill: RecurringBill, logAsExpense: Boolean = true) {
        db.withTransaction {
            val today = DateUtils.todayEpochDay()
            if (logAsExpense) {
                val cats = categoryDao.getAll()
                val catId = bill.categoryId
                    ?: cats.firstOrNull { it.type == TransactionType.EXPENSE.name && it.name.equals("Bills", true) }?.id
                    ?: cats.first { it.type == TransactionType.EXPENSE.name }.id
                val memberId = (memberDao.getAll().firstOrNull { it.isDefault } ?: memberDao.getAll().first()).id
                saveTransaction(
                    TransactionRecord(
                        type = TransactionType.EXPENSE,
                        amountMinor = bill.amountMinor,
                        categoryId = catId,
                        memberId = memberId,
                        walletId = bill.walletId,
                        paymentMethod = PaymentMethod.BANK_TRANSFER,
                        note = "Bill Paid: ${bill.name} (${bill.billType.label})",
                        dateEpochDay = today
                    )
                )
            }
            val nextDue = FinanceCalculators.advanceDateByCycle(bill.nextDueEpochDay, bill.frequency)
            saveRecurringBill(
                bill.copy(
                    lastPaidEpochDay = today,
                    nextDueEpochDay = nextDue
                )
            )
        }
    }

    suspend fun deleteRecurringBill(id: Long) {
        recurringBillDao.deleteById(id)
    }

    // --- Debt / Lending & Borrowing ---
    suspend fun saveDebtRecord(debt: DebtRecord): Long {
        val now = System.currentTimeMillis()
        val settled = debt.settledAmountMinor.coerceIn(0L, debt.totalAmountMinor)
        val isFullySettled = debt.isSettled || settled >= debt.totalAmountMinor
        val entity = DebtRecordEntity(
            id = debt.id,
            personName = debt.personName.trim(),
            direction = debt.direction.name,
            totalAmountMinor = debt.totalAmountMinor.coerceAtLeast(1L),
            settledAmountMinor = if (isFullySettled) debt.totalAmountMinor else settled,
            dueDateEpochDay = debt.dueDateEpochDay,
            note = debt.note.trim(),
            isSettled = isFullySettled,
            createdAt = if (debt.id == 0L) now else debt.createdAt,
            updatedAt = now
        )
        return if (debt.id == 0L) {
            debtRecordDao.insert(entity)
        } else {
            debtRecordDao.update(entity)
            debt.id
        }
    }

    suspend fun recordDebtSettlement(debt: DebtRecord, amountMinor: Long, logAsTransaction: Boolean = false) {
        val payment = amountMinor.coerceIn(1L, debt.remainingMinor.coerceAtLeast(1L))
        val newSettled = (debt.settledAmountMinor + payment).coerceAtMost(debt.totalAmountMinor)
        val nowSettled = newSettled >= debt.totalAmountMinor
        db.withTransaction {
            saveDebtRecord(debt.copy(settledAmountMinor = newSettled, isSettled = nowSettled))
            if (logAsTransaction) {
                val txType = if (debt.direction == DebtDirection.LENT) TransactionType.INCOME else TransactionType.EXPENSE
                val cats = categoryDao.getAll().filter { it.type == txType.name }
                val catId = cats.firstOrNull { it.name.contains("Other", true) }?.id ?: cats.first().id
                val memberId = (memberDao.getAll().firstOrNull { it.isDefault } ?: memberDao.getAll().first()).id
                saveTransaction(
                    TransactionRecord(
                        type = txType,
                        amountMinor = payment,
                        categoryId = catId,
                        memberId = memberId,
                        paymentMethod = PaymentMethod.BANK_TRANSFER,
                        note = if (debt.direction == DebtDirection.LENT) {
                            "Debt Received from ${debt.personName}"
                        } else {
                            "Debt Repaid to ${debt.personName}"
                        },
                        dateEpochDay = DateUtils.todayEpochDay()
                    )
                )
            }
        }
    }

    suspend fun deleteDebtRecord(id: Long) {
        debtRecordDao.deleteById(id)
    }

    // --- Automated Expense Tracking (Notification Listener + SMS Paste Parser) ---
    suspend fun ingestAutomatedMessage(
        sender: String,
        rawText: String,
        source: AutoTrackSource,
        autoApproveIfHighConfidence: Boolean
    ): AutoIngestOutcome {
        val categories = categoryDao.getAll().map { it.toDomain() }
        val parsed = TransactionMessageParser.parseMessage(
            sender = sender,
            rawText = rawText,
            categories = categories
        ) ?: return AutoIngestOutcome.IGNORED_SENSITIVE_OR_IRRELEVANT

        val existingTxHashes = transactionDao.getAllImportHashes().toSet()
        val existingPendingHashes = pendingAutoTxDao.getAllHashes().toSet()
        if (parsed.dedupHash in existingTxHashes || parsed.dedupHash in existingPendingHashes) {
            return AutoIngestOutcome.DUPLICATE_SKIPPED
        }

        val wallets = walletDao.getAll().filter { !it.isArchived }
        val suggestedWalletId = resolveSuggestedWalletId(parsed.paymentMethod, wallets)

        if (autoApproveIfHighConfidence && parsed.confidenceScore >= 0.85f && parsed.suggestedCategoryId != null) {
            val defaultMemberId = (memberDao.getAll().firstOrNull { it.isDefault } ?: memberDao.getAll().firstOrNull())?.id
            if (defaultMemberId != null) {
                saveTransaction(
                    TransactionRecord(
                        type = parsed.type,
                        amountMinor = parsed.amountMinor,
                        categoryId = parsed.suggestedCategoryId,
                        memberId = defaultMemberId,
                        walletId = suggestedWalletId,
                        paymentMethod = parsed.paymentMethod,
                        note = parsed.merchantName,
                        dateEpochDay = DateUtils.todayEpochDay(),
                        importHash = parsed.dedupHash
                    )
                )
                pendingAutoTxDao.insertIgnore(
                    TransactionMessageParser.toPendingTransaction(
                        parsed = parsed,
                        source = source,
                        sender = sender,
                        defaultWalletId = suggestedWalletId
                    ).copy(status = PendingTxStatus.APPROVED).toEntity()
                )
                return AutoIngestOutcome.AUTO_APPROVED_SAVED
            }
        }

        val pending = TransactionMessageParser.toPendingTransaction(
            parsed = parsed,
            source = source,
            sender = sender,
            defaultWalletId = suggestedWalletId
        )
        val insertedId = pendingAutoTxDao.insertIgnore(pending.toEntity())
        return if (insertedId <= 0L) {
            AutoIngestOutcome.DUPLICATE_SKIPPED
        } else {
            AutoIngestOutcome.QUEUED_FOR_CONFIRMATION
        }
    }

    suspend fun approvePendingTransaction(
        pending: PendingAutoTransaction,
        categoryId: Long,
        walletId: Long?,
        memberId: Long,
        editedNote: String = pending.merchantName
    ): Long {
        return db.withTransaction {
            val txId = saveTransaction(
                TransactionRecord(
                    type = pending.detectedType,
                    amountMinor = pending.amountMinor,
                    categoryId = categoryId,
                    memberId = memberId,
                    walletId = walletId ?: pending.suggestedWalletId,
                    paymentMethod = pending.suggestedPaymentMethod,
                    note = editedNote.trim().ifBlank { pending.merchantName },
                    dateEpochDay = pending.dateEpochDay,
                    importHash = pending.dedupHash
                )
            )
            pendingAutoTxDao.updateStatus(pending.id, PendingTxStatus.APPROVED.name)
            txId
        }
    }

    suspend fun dismissPendingTransaction(id: Long) {
        pendingAutoTxDao.updateStatus(id, PendingTxStatus.DISMISSED.name)
    }

    private fun resolveSuggestedWalletId(method: PaymentMethod, wallets: List<WalletEntity>): Long? {
        val preferredType = when (method) {
            PaymentMethod.CASH -> WalletType.CASH
            PaymentMethod.GOOGLE_PAY, PaymentMethod.PHONEPE, PaymentMethod.PAYTM -> WalletType.UPI
            PaymentMethod.CREDIT_CARD, PaymentMethod.DEBIT_CARD -> WalletType.CARD
            PaymentMethod.BANK_TRANSFER -> WalletType.BANK
            PaymentMethod.OTHER -> WalletType.WALLET
        }
        return wallets.firstOrNull { it.type == preferredType.name }?.id
            ?: wallets.firstOrNull { it.isDefault }?.id
            ?: wallets.firstOrNull()?.id
    }

    // --- Categories ---
    suspend fun addCategory(category: Category): Long {
        return categoryDao.insert(
            CategoryEntity(
                id = 0,
                name = category.name.trim(),
                type = category.type.name,
                iconKey = category.iconKey,
                colorHex = category.colorHex,
                isDefault = false
            )
        )
    }

    suspend fun deleteCategory(category: Category) {
        if (category.isDefault) return
        db.withTransaction {
            val all = categoryDao.getAll()
            val fallback = all.firstOrNull {
                it.type == category.type.name && it.id != category.id &&
                    (it.name.equals("Other", true) || it.name.equals("Other Income", true))
            } ?: all.firstOrNull { it.type == category.type.name && it.id != category.id }
            if (fallback != null) {
                transactionDao.reassignCategory(category.id, fallback.id)
            }
            budgetDao.deleteByCategoryId(category.id)
            categoryDao.deleteById(category.id)
        }
    }

    // --- Family Members ---
    suspend fun addFamilyMember(member: FamilyMember): Long {
        return memberDao.insert(
            FamilyMemberEntity(
                id = 0,
                name = member.name.trim(),
                relationship = member.relationship.trim().ifBlank { "Family" },
                avatarColorHex = member.avatarColorHex,
                isDefault = false,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateFamilyMember(member: FamilyMember) {
        memberDao.update(
            FamilyMemberEntity(
                id = member.id,
                name = member.name.trim(),
                relationship = member.relationship.trim().ifBlank { "Family" },
                avatarColorHex = member.avatarColorHex,
                isDefault = member.isDefault,
                createdAt = member.createdAt
            )
        )
    }

    suspend fun deleteFamilyMember(member: FamilyMember) {
        if (member.isDefault) return
        db.withTransaction {
            val defaultMember = memberDao.getAll().firstOrNull { it.isDefault }
                ?: memberDao.getAll().firstOrNull { it.id != member.id }
            if (defaultMember != null) {
                transactionDao.reassignMember(member.id, defaultMember.id)
            }
            memberDao.deleteById(member.id)
        }
    }

    // --- Budgets ---
    suspend fun upsertBudget(monthKey: String, categoryId: Long?, limitMinor: Long) {
        val now = System.currentTimeMillis()
        val existing = if (categoryId == null) {
            budgetDao.getOverallForMonth(monthKey)
        } else {
            budgetDao.getCategoryForMonth(monthKey, categoryId)
        }
        val entity = BudgetEntity(
            id = existing?.id ?: 0L,
            monthKey = monthKey,
            categoryId = categoryId,
            limitMinor = limitMinor,
            updatedAt = now
        )
        budgetDao.insert(entity)
    }

    suspend fun deleteBudget(budgetId: Long) {
        budgetDao.deleteById(budgetId)
    }

    // --- Savings Goals ---
    suspend fun saveSavingsGoal(goal: SavingsGoal): Long {
        val now = System.currentTimeMillis()
        val entity = SavingsGoalEntity(
            id = goal.id,
            title = goal.title.trim(),
            targetMinor = goal.targetMinor.coerceAtLeast(100L),
            savedMinor = goal.savedMinor.coerceAtLeast(0L),
            monthlyTargetMinor = goal.monthlyTargetMinor.coerceAtLeast(0L),
            targetDateEpochDay = goal.targetDateEpochDay,
            isEmergencyFund = goal.isEmergencyFund,
            createdAt = if (goal.id == 0L) now else goal.createdAt,
            updatedAt = now
        )
        return if (goal.id == 0L) {
            savingsGoalDao.insert(entity)
        } else {
            savingsGoalDao.update(entity)
            goal.id
        }
    }

    suspend fun deleteSavingsGoal(goalId: Long) {
        savingsGoalDao.deleteById(goalId)
    }

    // --- AI Monthly Recaps ---
    suspend fun saveMonthlyRecapAnalysis(analysis: AiMonthlyRecapAnalysis) {
        monthlyRecapDao.upsert(
            MonthlyRecapEntity(
                monthKey = analysis.monthKey,
                aiAnalysisJson = json.encodeToString(analysis),
                isManualGeneration = analysis.isManualGeneration,
                generatedAtMillis = analysis.generatedAtMillis
            )
        )
    }

    suspend fun deleteMonthlyRecapAnalysis(monthKey: String) {
        monthlyRecapDao.deleteByMonthKey(monthKey)
    }

    // --- Budget & Smart Notifications Evaluation (All 8 Alert Categories) ---
    suspend fun evaluateCurrentMonthBudgets(): List<BudgetAlertEvaluation> {
        val settings = settingsFlow.first()
        val currentYm = YearMonth.now()
        val monthKey = DateUtils.monthKey(currentYm)
        val (startDay, endDay) = DateUtils.monthRange(currentYm)

        val txs = transactionDao.getAll().filter {
            it.type == TransactionType.EXPENSE.name && it.dateEpochDay in startDay..endDay
        }
        val monthBudgets = budgetDao.getByMonth(monthKey).map { it.toDomain() }
        val cats = categoryDao.getAll().associate { it.id to it.toDomain() }

        val alerts = mutableListOf<BudgetAlertEvaluation>()
        val totalSpent = txs.sumOf { it.amountMinor }

        val overall = monthBudgets.firstOrNull { it.categoryId == null }
            ?: if (settings.defaultMonthlyBudgetMinor > 0L) {
                Budget(0, monthKey, null, settings.defaultMonthlyBudgetMinor)
            } else null

        if (overall != null && overall.limitMinor > 0L) {
            val status = AnalyticsEngine.computeBudgetStatus(
                budget = overall,
                category = null,
                spentMinor = totalSpent,
                thresholdPercent = settings.budgetAlertThresholdPercent
            )
            if (status.status != BudgetAlertStatus.SAFE) {
                alerts += BudgetAlertEvaluation("Monthly Overall Budget", totalSpent, overall.limitMinor, status.status)
            }
        }

        monthBudgets.filter { it.categoryId != null }.forEach { b ->
            val cat = cats[b.categoryId] ?: return@forEach
            val spent = txs.filter { it.categoryId == cat.id }.sumOf { it.amountMinor }
            val status = AnalyticsEngine.computeBudgetStatus(b, cat, spent, settings.budgetAlertThresholdPercent)
            if (status.status != BudgetAlertStatus.SAFE) {
                alerts += BudgetAlertEvaluation("${cat.name} Budget", spent, b.limitMinor, status.status)
            }
        }
        return alerts
    }

    suspend fun evaluateAllNotifications(): List<SpendlySmartNotification> {
        val settings = settingsFlow.first()
        if (!settings.notificationsEnabled) return emptyList()
        val np = settings.notificationPreferences
        val currency = settings.currency
        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        val ym = YearMonth.from(today)
        val monthKey = DateUtils.monthKey(ym)
        val (monthStart, monthEnd) = DateUtils.monthRange(ym)

        val allTxs = transactionsWithDetailsFlow.first()
        val monthExpenseTxs = allTxs.filter {
            it.transaction.type == TransactionType.EXPENSE && it.transaction.dateEpochDay in monthStart..monthEnd
        }

        val candidates = mutableListOf<SpendlySmartNotification>()

        // 1. Budget milestones (50% / 80% / 100%)
        if (np.budgetMilestonesEnabled) {
            val monthBudgets = budgetDao.getByMonth(monthKey).map { it.toDomain() }
            val cats = categoryDao.getAll().associate { it.id to it.toDomain() }
            val overallLimit = monthBudgets.firstOrNull { it.categoryId == null }?.limitMinor
                ?: settings.defaultMonthlyBudgetMinor
            if (overallLimit > 0L) {
                val spent = monthExpenseTxs.sumOf { it.transaction.amountMinor }
                val pct = ((spent.toDouble() / overallLimit.toDouble()) * 100.0).toInt()
                val milestone = when {
                    pct >= 100 -> 100
                    pct >= 80 -> 80
                    pct >= 50 -> 50
                    else -> 0
                }
                if (milestone > 0) {
                    candidates += SpendlySmartNotification(
                        dedupKey = "budget_overall_${monthKey}_$milestone",
                        notificationId = 2001,
                        channel = SmartAlertChannel.BUDGET,
                        title = if (milestone >= 100) "Monthly Budget Exceeded ($pct%)" else "Monthly Budget Reached $milestone%",
                        body = "Spent ${MoneyFormatter.format(spent, currency)} of ${MoneyFormatter.format(overallLimit, currency)}."
                    )
                }
            }
            monthBudgets.filter { it.categoryId != null }.forEach { b ->
                val cat = cats[b.categoryId] ?: return@forEach
                if (b.limitMinor <= 0L) return@forEach
                val spent = monthExpenseTxs.filter { it.transaction.categoryId == cat.id }.sumOf { it.transaction.amountMinor }
                val pct = ((spent.toDouble() / b.limitMinor.toDouble()) * 100.0).toInt()
                val milestone = when {
                    pct >= 100 -> 100
                    pct >= 80 -> 80
                    pct >= 50 -> 50
                    else -> 0
                }
                if (milestone > 0) {
                    candidates += SpendlySmartNotification(
                        dedupKey = "budget_cat_${cat.id}_${monthKey}_$milestone",
                        notificationId = 2100 + (cat.id.toInt() % 500),
                        channel = SmartAlertChannel.BUDGET,
                        title = "${cat.name} Budget at $pct%",
                        body = "Spent ${MoneyFormatter.format(spent, currency)} of ${MoneyFormatter.format(b.limitMinor, currency)}."
                    )
                }
            }
        }

        // 2. EMI due alerts (within 3 days)
        if (np.emiDueEnabled) {
            val loans = emiLoanDao.getAll().map { it.toDomain() }
            val payments = emiPaymentDao.getAll().map { it.toDomain() }
            loans.filter { !it.isCompleted }.forEach { loan ->
                val ov = FinanceCalculators.buildEmiOverview(loan, payments, today)
                val nextDue = ov.nextDueEpochDay ?: return@forEach
                val daysLeft = nextDue - todayEpoch
                if (daysLeft in 0..3) {
                    val whenLabel = if (daysLeft == 0L) "today" else "in $daysLeft day(s)"
                    candidates += SpendlySmartNotification(
                        dedupKey = "emi_due_${loan.id}_$nextDue",
                        notificationId = 3000 + (loan.id.toInt() % 500),
                        channel = SmartAlertChannel.BILLS_EMI,
                        title = "EMI Due: ${loan.name}",
                        body = "${MoneyFormatter.format(loan.emiAmountMinor, currency)} is due $whenLabel."
                    )
                }
            }
        }

        // 3. Subscription renewal alerts
        if (np.subscriptionRenewalEnabled) {
            subscriptionDao.getAll().map { it.toDomain() }.filter { it.isActive }.forEach { sub ->
                val daysLeft = sub.nextRenewalEpochDay - todayEpoch
                if (daysLeft in 0..sub.reminderDaysBefore.toLong()) {
                    val whenLabel = if (daysLeft == 0L) "today" else "in $daysLeft day(s)"
                    candidates += SpendlySmartNotification(
                        dedupKey = "sub_renew_${sub.id}_${sub.nextRenewalEpochDay}",
                        notificationId = 3500 + (sub.id.toInt() % 400),
                        channel = SmartAlertChannel.BILLS_EMI,
                        title = "Subscription Renewal: ${sub.name}",
                        body = "${MoneyFormatter.format(sub.amountMinor, currency)} (${sub.billingCycle.label}) renews $whenLabel."
                    )
                }
            }
        }

        // 4. Upcoming bills alerts
        if (np.upcomingBillsEnabled) {
            recurringBillDao.getAll().map { it.toDomain() }.filter { it.isActive }.forEach { bill ->
                val daysLeft = bill.nextDueEpochDay - todayEpoch
                if (daysLeft in 0..bill.reminderDaysBefore.toLong()) {
                    val whenLabel = if (daysLeft == 0L) "today" else "in $daysLeft day(s)"
                    candidates += SpendlySmartNotification(
                        dedupKey = "bill_due_${bill.id}_${bill.nextDueEpochDay}",
                        notificationId = 4000 + (bill.id.toInt() % 400),
                        channel = SmartAlertChannel.BILLS_EMI,
                        title = "Upcoming Bill: ${bill.name}",
                        body = "${MoneyFormatter.format(bill.amountMinor, currency)} (${bill.billType.label}) due $whenLabel."
                    )
                }
            }
        }

        // 5. Low wallet balance alert
        if (np.lowBalanceEnabled) {
            val wallets = walletDao.getAll().filter { !it.isArchived }.map { it.toDomain() }
            val transfers = walletTransferDao.getAll().map { it.toDomain() }
            val balances = FinanceCalculators.computeWalletBalances(wallets, allTxs, transfers)
            balances.filter { it.isLowBalance }.forEach { wb ->
                candidates += SpendlySmartNotification(
                    dedupKey = "low_wallet_${wb.wallet.id}_$todayEpoch",
                    notificationId = 4500 + (wb.wallet.id.toInt() % 300),
                    channel = SmartAlertChannel.BUDGET,
                    title = "Low Balance: ${wb.wallet.name}",
                    body = "Current balance ${MoneyFormatter.format(wb.currentBalanceMinor, currency)} is below your alert threshold."
                )
            }
        }

        // 6. Daily spending summary
        if (np.dailySummaryEnabled) {
            val todaySpent = monthExpenseTxs
                .filter { it.transaction.dateEpochDay == todayEpoch }
                .sumOf { it.transaction.amountMinor }
            if (todaySpent > 0L) {
                candidates += SpendlySmartNotification(
                    dedupKey = "daily_summary_$todayEpoch",
                    notificationId = 5001,
                    channel = SmartAlertChannel.INSIGHTS,
                    title = "Daily Spending Summary",
                    body = "You spent ${MoneyFormatter.format(todaySpent, currency)} today across ${monthExpenseTxs.count { it.transaction.dateEpochDay == todayEpoch }} transaction(s)."
                )
            }
        }

        // 7. Unusual transaction alert (> 2.5x average expense over last 30 days)
        if (np.unusualTransactionEnabled && monthExpenseTxs.size >= 4) {
            val avg = monthExpenseTxs.map { it.transaction.amountMinor }.average()
            val latest = monthExpenseTxs.maxByOrNull { it.transaction.createdAt }
            if (latest != null && latest.transaction.dateEpochDay >= todayEpoch - 1L && latest.transaction.amountMinor > avg * 2.5) {
                candidates += SpendlySmartNotification(
                    dedupKey = "unusual_tx_${latest.transaction.id}",
                    notificationId = 5200 + (latest.transaction.id.toInt() % 300),
                    channel = SmartAlertChannel.INSIGHTS,
                    title = "Unusual Expense Detected",
                    body = "${MoneyFormatter.format(latest.transaction.amountMinor, currency)} for ${latest.category?.name ?: "Expense"} is higher than your typical spend."
                )
            }
        }

        // 8. Savings milestones (50% / 100%)
        if (np.savingsMilestoneEnabled) {
            savingsGoalDao.getAll().map { it.toDomain() }.forEach { goal ->
                if (goal.targetMinor <= 0L) return@forEach
                val pct = ((goal.savedMinor.toDouble() / goal.targetMinor.toDouble()) * 100.0).toInt()
                val milestone = when {
                    pct >= 100 -> 100
                    pct >= 50 -> 50
                    else -> 0
                }
                if (milestone > 0) {
                    candidates += SpendlySmartNotification(
                        dedupKey = "savings_${goal.id}_$milestone",
                        notificationId = 5600 + (goal.id.toInt() % 300),
                        channel = SmartAlertChannel.INSIGHTS,
                        title = if (milestone >= 100) "Goal Reached: ${goal.title}!" else "Halfway to ${goal.title}!",
                        body = "Saved ${MoneyFormatter.format(goal.savedMinor, currency)} of ${MoneyFormatter.format(goal.targetMinor, currency)}."
                    )
                }
            }
        }

        // Deduplicate against already-sent keys
        val fresh = mutableListOf<SpendlySmartNotification>()
        for (item in candidates) {
            if (!settingsStore.hasSentAlertKey(item.dedupKey)) {
                settingsStore.markAlertKeySent(item.dedupKey)
                fresh += item
            }
        }
        return fresh
    }

    // --- CSV Import/Export ---
    suspend fun previewCsvImport(rawCsv: String): List<ParsedCsvRow> {
        val categories = categoryDao.getAll().map { it.toDomain() }
        val existingHashes = transactionDao.getAllImportHashes().toSet()
        return CsvProcessor.parseCsvStatement(rawCsv, categories, existingHashes)
    }

    suspend fun commitCsvImport(rows: List<ParsedCsvRow>, targetMemberId: Long): Int {
        val selected = rows.filter { it.selected && !it.isDuplicate }
        if (selected.isEmpty()) return 0
        val existingHashes = transactionDao.getAllImportHashes().toMutableSet()
        val defaultWalletId = walletDao.getAll().firstOrNull { it.isDefault }?.id
        val now = System.currentTimeMillis()
        val entities = mutableListOf<TransactionEntity>()
        for (row in selected) {
            if (!existingHashes.add(row.importHash)) continue
            entities += TransactionEntity(
                id = 0,
                type = row.type.name,
                amountMinor = row.amountMinor,
                categoryId = row.suggestedCategoryId,
                memberId = targetMemberId,
                walletId = defaultWalletId,
                paymentMethod = row.paymentMethod.name,
                noteEncrypted = crypto.encrypt(row.description),
                dateEpochDay = row.dateEpochDay,
                createdAt = now,
                updatedAt = now,
                importHash = row.importHash
            )
        }
        if (entities.isNotEmpty()) {
            transactionDao.insertAll(entities)
        }
        return entities.size
    }

    // --- Backup & Restore (v4 with owner tagging + full v2/v3 backwards compatibility) ---
    suspend fun exportRawBackupJson(ownerUserId: String? = null): String {
        val recaps = monthlyRecapDao.getAll().mapNotNull {
            runCatching { json.decodeFromString<AiMonthlyRecapAnalysis>(it.aiAnalysisJson) }.getOrNull()
        }
        val payload = SpendlyBackupPayload(
            version = 4,
            ownerUserId = ownerUserId,
            members = memberDao.getAll().map { it.toDomain() },
            categories = categoryDao.getAll().map { it.toDomain() },
            wallets = walletDao.getAll().map { it.toDomain() },
            walletTransfers = walletTransferDao.getAll().map { it.toDomain() },
            transactions = transactionDao.getAll().map { it.toDomain() },
            budgets = budgetDao.getAll().map { it.toDomain() },
            savingsGoals = savingsGoalDao.getAll().map { it.toDomain() },
            emiLoans = emiLoanDao.getAll().map { it.toDomain() },
            emiPayments = emiPaymentDao.getAll().map { it.toDomain() },
            subscriptions = subscriptionDao.getAll().map { it.toDomain() },
            recurringBills = recurringBillDao.getAll().map { it.toDomain() },
            debtRecords = debtRecordDao.getAll().map { it.toDomain() },
            monthlyRecaps = recaps
        )
        return json.encodeToString(payload)
    }

    suspend fun exportBackupText(passphrase: String, ownerUserId: String? = null): String {
        val rawJson = exportRawBackupJson(ownerUserId)
        settingsStore.updateLastBackup()
        return if (passphrase.isBlank()) rawJson else BackupCrypto.encryptBackup(rawJson, passphrase)
    }

    suspend fun runAutoLocalBackup(context: Context): File? = withContext(Dispatchers.IO) {
        runCatching {
            val content = exportBackupText("")
            val dir = File(context.filesDir, "auto_backups").apply { mkdirs() }
            val file = File(dir, "spendly_auto_${LocalDate.now()}.spendly")
            file.writeText(content)
            // Retain only the 5 most recent auto-backups to save space
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
            settingsStore.recordBackupOutcome(true, "Local snapshot saved (${file.name})")
            file
        }.onFailure { err ->
            settingsStore.recordBackupOutcome(false, "Local snapshot failed: ${err.localizedMessage ?: "I/O error"}")
        }.getOrNull()
    }

    suspend fun listLocalAutoBackups(context: Context): List<File> = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "auto_backups")
        if (!dir.exists()) return@withContext emptyList()
        dir.listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
    }

    suspend fun measureTemporaryCacheBytes(context: Context): Long = withContext(Dispatchers.IO) {
        fun dirSize(file: File?): Long {
            if (file == null || !file.exists()) return 0L
            if (file.isFile) return file.length()
            return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
        }
        dirSize(context.cacheDir) + dirSize(context.externalCacheDir)
    }

    suspend fun clearTemporaryCache(context: Context): Long = withContext(Dispatchers.IO) {
        val before = measureTemporaryCacheBytes(context)
        fun deleteChildren(dir: File?) {
            dir?.listFiles()?.forEach { child ->
                if (child.isDirectory) {
                    deleteChildren(child)
                }
                runCatching { child.delete() }
            }
        }
        deleteChildren(context.cacheDir)
        deleteChildren(context.externalCacheDir)
        before
    }

    suspend fun restoreBackupText(
        rawContent: String,
        passphrase: String,
        replaceExisting: Boolean
    ): RestoreSummary {
        val decryptedJson = BackupCrypto.decryptBackup(rawContent, passphrase)
        val payload = json.decodeFromString<SpendlyBackupPayload>(decryptedJson)

        var restoredMembers = 0
        var restoredCategories = 0
        var restoredWallets = 0
        var restoredTxs = 0
        var duplicatesSkipped = 0
        var restoredBudgets = 0
        var extrasRestored = 0

        db.withTransaction {
            if (replaceExisting) {
                transactionDao.deleteAll()
                walletTransferDao.deleteAll()
                emiPaymentDao.deleteAll()
                emiLoanDao.deleteAll()
                subscriptionDao.deleteAll()
                recurringBillDao.deleteAll()
                debtRecordDao.deleteAll()
                pendingAutoTxDao.deleteAll()
                budgetDao.deleteAll()
                savingsGoalDao.deleteAll()
                monthlyRecapDao.deleteAll()
                walletDao.deleteAll()
                categoryDao.deleteAll()
                memberDao.deleteAll()
            }

            db.seedDefaultsIfEmpty()

            val currentMembers = memberDao.getAll().toMutableList()
            val memberIdMap = mutableMapOf<Long, Long>()
            for (m in payload.members) {
                val existing = currentMembers.firstOrNull { it.name.equals(m.name, ignoreCase = true) }
                if (existing != null) {
                    memberIdMap[m.id] = existing.id
                } else {
                    val newId = memberDao.insert(
                        FamilyMemberEntity(
                            name = m.name,
                            relationship = m.relationship,
                            avatarColorHex = m.avatarColorHex,
                            isDefault = m.isDefault && currentMembers.none { it.isDefault },
                            createdAt = m.createdAt
                        )
                    )
                    memberIdMap[m.id] = newId
                    restoredMembers++
                }
            }
            val fallbackMemberId = memberDao.getAll().first().id

            val currentCats = categoryDao.getAll().toMutableList()
            val categoryIdMap = mutableMapOf<Long, Long>()
            for (c in payload.categories) {
                val existing = currentCats.firstOrNull {
                    it.name.equals(c.name, ignoreCase = true) && it.type == c.type.name
                }
                if (existing != null) {
                    categoryIdMap[c.id] = existing.id
                } else {
                    val newId = categoryDao.insert(
                        CategoryEntity(
                            name = c.name,
                            type = c.type.name,
                            iconKey = c.iconKey,
                            colorHex = c.colorHex,
                            isDefault = false
                        )
                    )
                    categoryIdMap[c.id] = newId
                    restoredCategories++
                }
            }
            val allCatsNow = categoryDao.getAll()
            val fallbackExpenseCatId = allCatsNow.first { it.type == TransactionType.EXPENSE.name }.id
            val fallbackIncomeCatId = allCatsNow.first { it.type == TransactionType.INCOME.name }.id

            val currentWallets = walletDao.getAll().toMutableList()
            val walletIdMap = mutableMapOf<Long, Long>()
            for (w in payload.wallets) {
                val existing = currentWallets.firstOrNull { it.name.equals(w.name, ignoreCase = true) }
                if (existing != null) {
                    walletIdMap[w.id] = existing.id
                    if (replaceExisting) {
                        walletDao.update(
                            existing.copy(
                                openingBalanceMinor = w.openingBalanceMinor,
                                lowBalanceAlertMinor = w.lowBalanceAlertMinor
                            )
                        )
                    }
                } else {
                    val newId = walletDao.insert(
                        WalletEntity(
                            name = w.name,
                            type = w.type.name,
                            openingBalanceMinor = w.openingBalanceMinor,
                            lowBalanceAlertMinor = w.lowBalanceAlertMinor,
                            colorHex = w.colorHex,
                            iconKey = w.iconKey,
                            isDefault = false,
                            isArchived = w.isArchived,
                            createdAt = w.createdAt
                        )
                    )
                    walletIdMap[w.id] = newId
                    restoredWallets++
                }
            }
            val fallbackWalletId = walletDao.getAll().firstOrNull { it.isDefault }?.id ?: walletDao.getAll().firstOrNull()?.id

            val existingHashes = transactionDao.getAllImportHashes().toMutableSet()
            val newTxEntities = mutableListOf<TransactionEntity>()
            for (tx in payload.transactions) {
                val hash = tx.importHash ?: CsvProcessor.computeFingerprint(
                    tx.dateEpochDay, tx.type, tx.amountMinor, tx.paymentMethod, tx.note
                )
                if (!replaceExisting && !existingHashes.add(hash)) {
                    duplicatesSkipped++
                    continue
                }
                val mappedCatId = categoryIdMap[tx.categoryId] ?: if (tx.type == TransactionType.INCOME) fallbackIncomeCatId else fallbackExpenseCatId
                val mappedMemberId = memberIdMap[tx.memberId] ?: fallbackMemberId
                val mappedWalletId = tx.walletId?.let { walletIdMap[it] } ?: fallbackWalletId
                newTxEntities += TransactionEntity(
                    id = 0,
                    type = tx.type.name,
                    amountMinor = tx.amountMinor,
                    categoryId = mappedCatId,
                    memberId = mappedMemberId,
                    walletId = mappedWalletId,
                    paymentMethod = tx.paymentMethod.name,
                    noteEncrypted = crypto.encrypt(tx.note),
                    dateEpochDay = tx.dateEpochDay,
                    createdAt = tx.createdAt,
                    updatedAt = tx.updatedAt,
                    importHash = hash
                )
                restoredTxs++
            }
            if (newTxEntities.isNotEmpty()) {
                transactionDao.insertAll(newTxEntities)
            }

            // Wallet transfers (deduplicated during merge)
            val existingTransferKeys = walletTransferDao.getAll().map {
                "${it.fromWalletId}|${it.toWalletId}|${it.amountMinor}|${it.dateEpochDay}|${it.note.trim().lowercase()}"
            }.toMutableSet()
            for (t in payload.walletTransfers) {
                val fromId = walletIdMap[t.fromWalletId] ?: continue
                val toId = walletIdMap[t.toWalletId] ?: continue
                val key = "$fromId|$toId|${t.amountMinor}|${t.dateEpochDay}|${t.note.trim().lowercase()}"
                if (fromId != toId && (replaceExisting || existingTransferKeys.add(key))) {
                    walletTransferDao.insert(
                        WalletTransferEntity(
                            fromWalletId = fromId,
                            toWalletId = toId,
                            amountMinor = t.amountMinor,
                            feeMinor = t.feeMinor,
                            note = t.note,
                            dateEpochDay = t.dateEpochDay,
                            createdAt = t.createdAt
                        )
                    )
                    extrasRestored++
                }
            }

            for (b in payload.budgets) {
                val mappedCatId = b.categoryId?.let { categoryIdMap[it] }
                if (b.categoryId != null && mappedCatId == null) continue
                val existing = if (mappedCatId == null) {
                    budgetDao.getOverallForMonth(b.monthKey)
                } else {
                    budgetDao.getCategoryForMonth(b.monthKey, mappedCatId)
                }
                if (existing == null || replaceExisting) {
                    budgetDao.insert(
                        BudgetEntity(
                            id = existing?.id ?: 0L,
                            monthKey = b.monthKey,
                            categoryId = mappedCatId,
                            limitMinor = b.limitMinor,
                            updatedAt = b.updatedAt
                        )
                    )
                    restoredBudgets++
                }
            }

            val existingGoalTitles = savingsGoalDao.getAll().map { it.title.lowercase() }.toMutableSet()
            for (g in payload.savingsGoals) {
                if (replaceExisting || existingGoalTitles.add(g.title.lowercase())) {
                    savingsGoalDao.insert(
                        SavingsGoalEntity(
                            id = 0,
                            title = g.title,
                            targetMinor = g.targetMinor,
                            savedMinor = g.savedMinor,
                            monthlyTargetMinor = g.monthlyTargetMinor,
                            targetDateEpochDay = g.targetDateEpochDay,
                            isEmergencyFund = g.isEmergencyFund,
                            createdAt = g.createdAt,
                            updatedAt = g.updatedAt
                        )
                    )
                    extrasRestored++
                }
            }

            // EMI loans & payments (deduplicated during merge)
            val existingLoanKeys = emiLoanDao.getAll().map {
                "${it.name.trim().lowercase()}|${it.lenderName.trim().lowercase()}|${it.principalMinor}|${it.startDateEpochDay}"
            }.toMutableSet()
            val loanIdMap = mutableMapOf<Long, Long>()
            for (loan in payload.emiLoans) {
                val key = "${loan.name.trim().lowercase()}|${loan.lenderName.trim().lowercase()}|${loan.principalMinor}|${loan.startDateEpochDay}"
                if (!replaceExisting && !existingLoanKeys.add(key)) continue
                val newLoanId = emiLoanDao.insert(
                    EmiLoanEntity(
                        id = 0,
                        name = loan.name,
                        lenderName = loan.lenderName,
                        principalMinor = loan.principalMinor,
                        annualInterestRatePercent = loan.annualInterestRatePercent,
                        emiAmountMinor = loan.emiAmountMinor,
                        tenureMonths = loan.tenureMonths,
                        paidInstallments = loan.paidInstallments,
                        startDateEpochDay = loan.startDateEpochDay,
                        dueDayOfMonth = loan.dueDayOfMonth,
                        walletId = loan.walletId?.let { walletIdMap[it] } ?: fallbackWalletId,
                        totalPrepaidMinor = loan.totalPrepaidMinor,
                        isCompleted = loan.isCompleted,
                        notes = loan.notes,
                        createdAt = loan.createdAt,
                        updatedAt = loan.updatedAt
                    )
                )
                loanIdMap[loan.id] = newLoanId
                extrasRestored++
            }
            for (p in payload.emiPayments) {
                val mappedLoanId = loanIdMap[p.loanId] ?: continue
                emiPaymentDao.insert(
                    EmiPaymentEntity(
                        id = 0,
                        loanId = mappedLoanId,
                        installmentNumber = p.installmentNumber,
                        amountMinor = p.amountMinor,
                        principalComponentMinor = p.principalComponentMinor,
                        interestComponentMinor = p.interestComponentMinor,
                        isEarlyPrepayment = p.isEarlyPrepayment,
                        paidDateEpochDay = p.paidDateEpochDay,
                        linkedTransactionId = null,
                        note = p.note,
                        createdAt = p.createdAt
                    )
                )
            }

            // Subscriptions (deduplicated during merge)
            val existingSubKeys = subscriptionDao.getAll().map {
                "${it.name.trim().lowercase()}|${it.amountMinor}|${it.billingCycle}"
            }.toMutableSet()
            for (sub in payload.subscriptions) {
                val key = "${sub.name.trim().lowercase()}|${sub.amountMinor}|${sub.billingCycle.name}"
                if (!replaceExisting && !existingSubKeys.add(key)) continue
                subscriptionDao.insert(
                    SubscriptionEntity(
                        id = 0,
                        name = sub.name,
                        amountMinor = sub.amountMinor,
                        billingCycle = sub.billingCycle.name,
                        nextRenewalEpochDay = sub.nextRenewalEpochDay,
                        categoryId = sub.categoryId?.let { categoryIdMap[it] },
                        walletId = sub.walletId?.let { walletIdMap[it] } ?: fallbackWalletId,
                        isActive = sub.isActive,
                        reminderDaysBefore = sub.reminderDaysBefore,
                        notes = sub.notes,
                        createdAt = sub.createdAt,
                        updatedAt = sub.updatedAt
                    )
                )
                extrasRestored++
            }

            // Recurring bills (deduplicated during merge)
            val existingBillKeys = recurringBillDao.getAll().map {
                "${it.name.trim().lowercase()}|${it.amountMinor}|${it.frequency}"
            }.toMutableSet()
            for (bill in payload.recurringBills) {
                val key = "${bill.name.trim().lowercase()}|${bill.amountMinor}|${bill.frequency.name}"
                if (!replaceExisting && !existingBillKeys.add(key)) continue
                recurringBillDao.insert(
                    RecurringBillEntity(
                        id = 0,
                        name = bill.name,
                        billType = bill.billType.name,
                        amountMinor = bill.amountMinor,
                        frequency = bill.frequency.name,
                        nextDueEpochDay = bill.nextDueEpochDay,
                        lastPaidEpochDay = bill.lastPaidEpochDay,
                        categoryId = bill.categoryId?.let { categoryIdMap[it] },
                        walletId = bill.walletId?.let { walletIdMap[it] } ?: fallbackWalletId,
                        reminderDaysBefore = bill.reminderDaysBefore,
                        isActive = bill.isActive,
                        notes = bill.notes,
                        createdAt = bill.createdAt,
                        updatedAt = bill.updatedAt
                    )
                )
                extrasRestored++
            }

            // Debt records (deduplicated during merge)
            val existingDebtKeys = debtRecordDao.getAll().map {
                "${it.personName.trim().lowercase()}|${it.direction}|${it.totalAmountMinor}|${it.note.trim().lowercase()}"
            }.toMutableSet()
            for (debt in payload.debtRecords) {
                val key = "${debt.personName.trim().lowercase()}|${debt.direction.name}|${debt.totalAmountMinor}|${debt.note.trim().lowercase()}"
                if (!replaceExisting && !existingDebtKeys.add(key)) continue
                debtRecordDao.insert(
                    DebtRecordEntity(
                        id = 0,
                        personName = debt.personName,
                        direction = debt.direction.name,
                        totalAmountMinor = debt.totalAmountMinor,
                        settledAmountMinor = debt.settledAmountMinor,
                        dueDateEpochDay = debt.dueDateEpochDay,
                        note = debt.note,
                        isSettled = debt.isSettled,
                        createdAt = debt.createdAt,
                        updatedAt = debt.updatedAt
                    )
                )
                extrasRestored++
            }

            // Monthly recaps
            for (recap in payload.monthlyRecaps) {
                saveMonthlyRecapAnalysis(recap)
            }
        }

        return RestoreSummary(
            membersRestored = restoredMembers,
            categoriesRestored = restoredCategories,
            transactionsRestored = restoredTxs,
            duplicatesSkipped = duplicatesSkipped,
            budgetsRestored = restoredBudgets,
            walletsRestored = restoredWallets,
            extrasRestored = extrasRestored
        )
    }

    suspend fun clearAllData() {
        db.withTransaction {
            transactionDao.deleteAll()
            walletTransferDao.deleteAll()
            emiPaymentDao.deleteAll()
            emiLoanDao.deleteAll()
            subscriptionDao.deleteAll()
            recurringBillDao.deleteAll()
            debtRecordDao.deleteAll()
            pendingAutoTxDao.deleteAll()
            budgetDao.deleteAll()
            savingsGoalDao.deleteAll()
            monthlyRecapDao.deleteAll()
            walletDao.deleteAll()
            categoryDao.deleteAll()
            memberDao.deleteAll()
            db.seedDefaultsIfEmpty()
        }
    }

    // --- SPENDLY 4.0 Account Isolation, Sync Metadata & Cloud Backup Observers ---
    fun observePendingSyncCount(ownerUserId: String): Flow<Int> =
        db.syncRecordDao().observePendingCount(ownerUserId)

    fun observeSyncConflicts(ownerUserId: String): Flow<List<SyncConflictRecord>> =
        db.syncConflictDao().observeForOwner(ownerUserId).map { list ->
            list.map { e ->
                SyncConflictRecord(
                    id = e.id,
                    ownerUserId = e.ownerUserId,
                    entityType = e.entityType,
                    syncUuid = e.syncUuid,
                    title = e.title,
                    localSummary = e.localSummary,
                    cloudSummary = e.cloudSummary,
                    localUpdatedAt = e.localUpdatedAt,
                    cloudUpdatedAt = e.cloudUpdatedAt,
                    localJson = e.localJson,
                    cloudJson = e.cloudJson,
                    detectedAtMillis = e.detectedAtMillis
                )
            }
        }

    fun observeCloudBackupLogs(ownerUserId: String): Flow<List<CloudBackupRecord>> =
        db.cloudBackupLogDao().observeForOwner(ownerUserId).map { list ->
            list.map { e ->
                CloudBackupRecord(
                    backupId = e.backupId,
                    ownerUserId = e.ownerUserId,
                    createdAtMillis = e.createdAtMillis,
                    recordCount = e.recordCount,
                    isAutomatic = e.isAutomatic,
                    status = e.status,
                    payloadSha256 = e.payloadSha256
                )
            }
        }

    suspend fun markLocalRecordDirty(ownerUserId: String, entityType: String, localId: Long) {
        val syncDao = db.syncRecordDao()
        val existing = syncDao.findByLocal(ownerUserId, entityType, localId)
        val now = System.currentTimeMillis()
        if (existing != null) {
            syncDao.upsert(
                existing.copy(
                    syncVersion = existing.syncVersion + 1L,
                    updatedAt = now,
                    deletedAt = null,
                    pendingSync = true
                )
            )
        } else {
            syncDao.upsert(
                SyncRecordEntity(
                    ownerUserId = ownerUserId,
                    entityType = entityType,
                    localId = localId,
                    syncUuid = java.util.UUID.randomUUID().toString(),
                    syncVersion = 1L,
                    lastSyncedVersion = 0L,
                    updatedAt = now,
                    deletedAt = null,
                    pendingSync = true,
                    lastSyncedAt = 0L
                )
            )
        }
    }

    suspend fun markLocalRecordDeleted(ownerUserId: String, entityType: String, localId: Long) {
        val syncDao = db.syncRecordDao()
        val existing = syncDao.findByLocal(ownerUserId, entityType, localId) ?: return
        val now = System.currentTimeMillis()
        syncDao.upsert(
            existing.copy(
                syncVersion = existing.syncVersion + 1L,
                updatedAt = now,
                deletedAt = now,
                pendingSync = true
            )
        )
    }

    /**
     * Persists an encrypted snapshot of the current user's local Room ledger so switching
     * Google accounts keeps every user's financial data 100% isolated without data loss.
     */
    suspend fun saveAccountVaultSnapshot(ownerUserId: String) {
        val rawJson = exportRawBackupJson(ownerUserId)
        val encrypted = crypto.encryptSecret(rawJson)
        db.accountVaultDao().saveVault(
            AccountVaultEntity(
                ownerUserId = ownerUserId,
                encryptedSnapshot = encrypted,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    /**
     * Switches active local Room tables cleanly from one account to another.
     * - If switching from "local" to a brand-new cloud user (who has no vault yet),
     *   optionally carries existing local data into the newly signed-in account.
     * - If switching between two distinct Google accounts (A -> B), saves A's vault,
     *   loads B's vault (or fresh seeded tables if B is new on this device), and never leaks A into B.
     */
    suspend fun switchLocalAccountContext(fromOwnerId: String, toOwnerId: String) {
        if (fromOwnerId == toOwnerId) return
        val vaultDao = db.accountVaultDao()
        val targetVault = vaultDao.getVault(toOwnerId)

        if (fromOwnerId == "local" && targetVault == null) {
            // First-time upgrade from offline local ledger into authenticated Google account:
            // Preserve all existing SPENDLY 3.0 local financial records!
            db.syncRecordDao().reassignOwner("local", toOwnerId)
            saveAccountVaultSnapshot(toOwnerId)
            return
        }

        // Save outgoing user's encrypted vault before clearing active tables
        saveAccountVaultSnapshot(fromOwnerId)

        if (targetVault != null) {
            val decrypted = crypto.decryptSecret(targetVault.encryptedSnapshot)
            if (decrypted.isNotBlank()) {
                restoreBackupText(decrypted, "", replaceExisting = true)
            } else {
                clearAllData()
            }
        } else {
            clearAllData()
        }
    }

    suspend fun wipeAccountDataCompletely(ownerUserId: String) {
        db.accountVaultDao().deleteVault(ownerUserId)
        db.syncRecordDao().deleteAllForOwner(ownerUserId)
        db.syncConflictDao().deleteAllForOwner(ownerUserId)
        db.cloudBackupLogDao().deleteAllForOwner(ownerUserId)
        clearAllData()
    }

    // --- Settings delegates ---
    suspend fun setCurrency(currency: CurrencyOption) = settingsStore.setCurrency(currency)
    suspend fun setTheme(theme: ThemePreference) = settingsStore.setTheme(theme)
    suspend fun setAppLanguage(language: AppLanguage) = settingsStore.setAppLanguage(language)
    suspend fun setDefaultMonthlyBudget(amountMinor: Long) = settingsStore.setDefaultMonthlyBudget(amountMinor)
    suspend fun setBudgetAlertThreshold(percent: Int) = settingsStore.setBudgetAlertThreshold(percent)
    suspend fun setNotificationsEnabled(enabled: Boolean) = settingsStore.setNotificationsEnabled(enabled)
    suspend fun setNotificationPreferences(prefs: NotificationPreferences) = settingsStore.setNotificationPreferences(prefs)
    suspend fun setPin(pin: String) = settingsStore.setPin(pin)
    suspend fun verifyPin(pin: String) = settingsStore.verifyPin(pin)
    suspend fun recordPinAttemptState(failedAttempts: Int, lockoutUntilMillis: Long) =
        settingsStore.recordPinAttemptState(failedAttempts, lockoutUntilMillis)
    suspend fun disablePin() = settingsStore.disablePin()
    suspend fun setBiometricEnabled(enabled: Boolean) = settingsStore.setBiometricEnabled(enabled)
    suspend fun setAutoLockOnBackground(enabled: Boolean) = settingsStore.setAutoLockOnBackground(enabled)
    suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) = settingsStore.setAutoLockTimeout(timeout)
    suspend fun setSecureScreenEnabled(enabled: Boolean) = settingsStore.setSecureScreenEnabled(enabled)
    suspend fun setAutoBackupEnabled(enabled: Boolean) = settingsStore.setAutoBackupEnabled(enabled)
    suspend fun setAutoCloudBackupEnabled(enabled: Boolean) = settingsStore.setAutoCloudBackupEnabled(enabled)
    suspend fun setOnboardingCompleted(completed: Boolean) = settingsStore.setOnboardingCompleted(completed)
    suspend fun markNotificationPermissionAsked() = settingsStore.markNotificationPermissionAsked()
    suspend fun setAiEnabled(enabled: Boolean) = settingsStore.setAiEnabled(enabled)
    suspend fun setAiConsentGranted(granted: Boolean) = settingsStore.setAiConsentGranted(granted)
    suspend fun setAiLanguage(language: AiLanguage) = settingsStore.setAiLanguage(language)
    suspend fun setAutoTrackingEnabled(enabled: Boolean) = settingsStore.setAutoTrackingEnabled(enabled)
    suspend fun setAutoApproveHighConfidence(enabled: Boolean) = settingsStore.setAutoApproveHighConfidence(enabled)
    suspend fun setPrivacyPolicyAccepted(version: String) = settingsStore.setPrivacyPolicyAccepted(version)
    suspend fun clearPrivacyPolicyAcceptance() = settingsStore.clearPrivacyPolicyAcceptance()
    suspend fun recordBackupOutcome(success: Boolean, message: String) =
        settingsStore.recordBackupOutcome(success, message)

    // --- Entity Mappers ---
    private fun FamilyMemberEntity.toDomain() = FamilyMember(
        id = id,
        name = name,
        relationship = relationship,
        avatarColorHex = avatarColorHex,
        isDefault = isDefault,
        createdAt = createdAt
    )

    private fun CategoryEntity.toDomain() = Category(
        id = id,
        name = name,
        type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
        iconKey = iconKey,
        colorHex = colorHex,
        isDefault = isDefault
    )

    private fun WalletEntity.toDomain() = Wallet(
        id = id,
        name = name,
        type = WalletType.fromString(type),
        openingBalanceMinor = openingBalanceMinor,
        lowBalanceAlertMinor = lowBalanceAlertMinor,
        colorHex = colorHex,
        iconKey = iconKey,
        isDefault = isDefault,
        isArchived = isArchived,
        createdAt = createdAt
    )

    private fun WalletTransferEntity.toDomain() = WalletTransfer(
        id = id,
        fromWalletId = fromWalletId,
        toWalletId = toWalletId,
        amountMinor = amountMinor,
        feeMinor = feeMinor,
        note = note,
        dateEpochDay = dateEpochDay,
        createdAt = createdAt
    )

    private fun TransactionEntity.toDomain() = TransactionRecord(
        id = id,
        type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
        amountMinor = amountMinor,
        categoryId = categoryId,
        memberId = memberId,
        walletId = walletId,
        paymentMethod = PaymentMethod.fromString(paymentMethod),
        note = crypto.decrypt(noteEncrypted),
        dateEpochDay = dateEpochDay,
        createdAt = createdAt,
        updatedAt = updatedAt,
        importHash = importHash
    )

    private fun BudgetEntity.toDomain() = Budget(
        id = id,
        monthKey = monthKey,
        categoryId = categoryId,
        limitMinor = limitMinor,
        updatedAt = updatedAt
    )

    private fun SavingsGoalEntity.toDomain() = SavingsGoal(
        id = id,
        title = title,
        targetMinor = targetMinor,
        savedMinor = savedMinor,
        monthlyTargetMinor = monthlyTargetMinor,
        targetDateEpochDay = targetDateEpochDay,
        isEmergencyFund = isEmergencyFund,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun EmiLoanEntity.toDomain() = EmiLoan(
        id = id,
        name = name,
        lenderName = lenderName,
        principalMinor = principalMinor,
        annualInterestRatePercent = annualInterestRatePercent,
        emiAmountMinor = emiAmountMinor,
        tenureMonths = tenureMonths,
        paidInstallments = paidInstallments,
        startDateEpochDay = startDateEpochDay,
        dueDayOfMonth = dueDayOfMonth,
        walletId = walletId,
        totalPrepaidMinor = totalPrepaidMinor,
        isCompleted = isCompleted,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun EmiPaymentEntity.toDomain() = EmiPayment(
        id = id,
        loanId = loanId,
        installmentNumber = installmentNumber,
        amountMinor = amountMinor,
        principalComponentMinor = principalComponentMinor,
        interestComponentMinor = interestComponentMinor,
        isEarlyPrepayment = isEarlyPrepayment,
        paidDateEpochDay = paidDateEpochDay,
        linkedTransactionId = linkedTransactionId,
        note = note,
        createdAt = createdAt
    )

    private fun SubscriptionEntity.toDomain() = SubscriptionRecord(
        id = id,
        name = name,
        amountMinor = amountMinor,
        billingCycle = BillingCycle.fromString(billingCycle),
        nextRenewalEpochDay = nextRenewalEpochDay,
        categoryId = categoryId,
        walletId = walletId,
        isActive = isActive,
        reminderDaysBefore = reminderDaysBefore,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun RecurringBillEntity.toDomain() = RecurringBill(
        id = id,
        name = name,
        billType = BillType.fromString(billType),
        amountMinor = amountMinor,
        frequency = BillingCycle.fromString(frequency),
        nextDueEpochDay = nextDueEpochDay,
        lastPaidEpochDay = lastPaidEpochDay,
        categoryId = categoryId,
        walletId = walletId,
        reminderDaysBefore = reminderDaysBefore,
        isActive = isActive,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun DebtRecordEntity.toDomain() = DebtRecord(
        id = id,
        personName = personName,
        direction = DebtDirection.fromString(direction),
        totalAmountMinor = totalAmountMinor,
        settledAmountMinor = settledAmountMinor,
        dueDateEpochDay = dueDateEpochDay,
        note = note,
        isSettled = isSettled,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun PendingAutoTransactionEntity.toDomain() = PendingAutoTransaction(
        id = id,
        source = AutoTrackSource.fromString(source),
        rawSender = rawSender,
        rawTextRedacted = rawTextRedacted,
        detectedType = runCatching { TransactionType.valueOf(detectedType) }.getOrDefault(TransactionType.EXPENSE),
        amountMinor = amountMinor,
        merchantName = merchantName,
        suggestedCategoryId = suggestedCategoryId,
        suggestedPaymentMethod = PaymentMethod.fromString(suggestedPaymentMethod),
        suggestedWalletId = suggestedWalletId,
        dateEpochDay = dateEpochDay,
        confidenceScore = confidenceScore,
        dedupHash = dedupHash,
        status = PendingTxStatus.fromString(status),
        createdAt = createdAt
    )

    private fun PendingAutoTransaction.toEntity() = PendingAutoTransactionEntity(
        id = id,
        source = source.name,
        rawSender = rawSender,
        rawTextRedacted = rawTextRedacted,
        detectedType = detectedType.name,
        amountMinor = amountMinor,
        merchantName = merchantName,
        suggestedCategoryId = suggestedCategoryId,
        suggestedPaymentMethod = suggestedPaymentMethod.name,
        suggestedWalletId = suggestedWalletId,
        dateEpochDay = dateEpochDay,
        confidenceScore = confidenceScore,
        dedupHash = dedupHash,
        status = status.name,
        createdAt = createdAt
    )
}

private val PaymentMethod.Companion.CARD_FALLBACK: PaymentMethod
    get() = PaymentMethod.CREDIT_CARD
