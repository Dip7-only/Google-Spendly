package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tracks stable UUIDs, sync versions, deletion tombstones, and pending upload state
 * for every user-owned financial record across local Room and Supabase PostgreSQL.
 */
@Entity(
    tableName = "sync_metadata",
    indices = [
        Index(value = ["ownerUserId", "entityType", "localId"], unique = true),
        Index(value = ["ownerUserId", "syncUuid"], unique = true),
        Index(value = ["ownerUserId", "pendingSync"])
    ]
)
data class SyncRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: String,
    val entityType: String, // TRANSACTION | WALLET | CATEGORY | BUDGET | SAVINGS_GOAL | EMI_LOAN | SUBSCRIPTION | RECURRING_BILL
    val localId: Long,
    val syncUuid: String,
    val syncVersion: Long = 1L,
    val lastSyncedVersion: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
    val pendingSync: Boolean = true,
    val lastSyncedAt: Long = 0L
)

/**
 * Preserves simultaneous local vs cloud modifications so newer financial data
 * is NEVER silently overwritten during two-way sync.
 */
@Entity(
    tableName = "sync_conflicts",
    indices = [
        Index(value = ["ownerUserId", "syncUuid"], unique = true)
    ]
)
data class SyncConflictEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: String,
    val entityType: String,
    val syncUuid: String,
    val title: String,
    val localSummary: String,
    val cloudSummary: String,
    val localUpdatedAt: Long,
    val cloudUpdatedAt: Long,
    val localJson: String,
    val cloudJson: String,
    val detectedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Stores history and verification metadata of cloud & local backup operations per user.
 */
@Entity(
    tableName = "cloud_backup_logs",
    indices = [Index(value = ["ownerUserId", "createdAtMillis"])]
)
data class CloudBackupLogEntity(
    @PrimaryKey val backupId: String,
    val ownerUserId: String,
    val createdAtMillis: Long,
    val recordCount: Int,
    val isAutomatic: Boolean,
    val status: String, // CONFIRMED | RESTORED | FAILED
    val payloadSha256: String
)

/**
 * Per-account encrypted local snapshot vault enabling strict multi-account isolation
 * when switching Google accounts on the same Android device without losing offline work.
 */
@Entity(tableName = "account_vaults")
data class AccountVaultEntity(
    @PrimaryKey val ownerUserId: String,
    val encryptedSnapshot: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
