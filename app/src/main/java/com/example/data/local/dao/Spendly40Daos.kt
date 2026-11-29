package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.AccountVaultEntity
import com.example.data.local.entity.CloudBackupLogEntity
import com.example.data.local.entity.SyncConflictEntity
import com.example.data.local.entity.SyncRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncRecordDao {
    @Query("SELECT * FROM sync_metadata WHERE ownerUserId = :ownerUserId")
    fun observeAllForOwner(ownerUserId: String): Flow<List<SyncRecordEntity>>

    @Query("SELECT COUNT(*) FROM sync_metadata WHERE ownerUserId = :ownerUserId AND pendingSync = 1")
    fun observePendingCount(ownerUserId: String): Flow<Int>

    @Query("SELECT * FROM sync_metadata WHERE ownerUserId = :ownerUserId")
    suspend fun getAllForOwner(ownerUserId: String): List<SyncRecordEntity>

    @Query("SELECT * FROM sync_metadata WHERE ownerUserId = :ownerUserId AND pendingSync = 1")
    suspend fun getPendingForOwner(ownerUserId: String): List<SyncRecordEntity>

    @Query("SELECT * FROM sync_metadata WHERE ownerUserId = :ownerUserId AND entityType = :entityType AND localId = :localId LIMIT 1")
    suspend fun findByLocal(ownerUserId: String, entityType: String, localId: Long): SyncRecordEntity?

    @Query("SELECT * FROM sync_metadata WHERE ownerUserId = :ownerUserId AND syncUuid = :syncUuid LIMIT 1")
    suspend fun findByUuid(ownerUserId: String, syncUuid: String): SyncRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: SyncRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<SyncRecordEntity>)

    @Query("UPDATE sync_metadata SET ownerUserId = :newOwnerId WHERE ownerUserId = :oldOwnerId")
    suspend fun reassignOwner(oldOwnerId: String, newOwnerId: String)

    @Query("DELETE FROM sync_metadata WHERE ownerUserId = :ownerUserId")
    suspend fun deleteAllForOwner(ownerUserId: String)

    @Query("DELETE FROM sync_metadata")
    suspend fun deleteAll()
}

@Dao
interface SyncConflictDao {
    @Query("SELECT * FROM sync_conflicts WHERE ownerUserId = :ownerUserId ORDER BY detectedAtMillis DESC")
    fun observeForOwner(ownerUserId: String): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE ownerUserId = :ownerUserId ORDER BY detectedAtMillis DESC")
    suspend fun getForOwner(ownerUserId: String): List<SyncConflictEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(conflict: SyncConflictEntity): Long

    @Query("DELETE FROM sync_conflicts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM sync_conflicts WHERE ownerUserId = :ownerUserId")
    suspend fun deleteAllForOwner(ownerUserId: String)

    @Query("DELETE FROM sync_conflicts")
    suspend fun deleteAll()
}

@Dao
interface CloudBackupLogDao {
    @Query("SELECT * FROM cloud_backup_logs WHERE ownerUserId = :ownerUserId ORDER BY createdAtMillis DESC LIMIT 20")
    fun observeForOwner(ownerUserId: String): Flow<List<CloudBackupLogEntity>>

    @Query("SELECT * FROM cloud_backup_logs WHERE ownerUserId = :ownerUserId ORDER BY createdAtMillis DESC LIMIT 20")
    suspend fun getForOwner(ownerUserId: String): List<CloudBackupLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: CloudBackupLogEntity)

    @Query("DELETE FROM cloud_backup_logs WHERE ownerUserId = :ownerUserId")
    suspend fun deleteAllForOwner(ownerUserId: String)

    @Query("DELETE FROM cloud_backup_logs")
    suspend fun deleteAll()
}

@Dao
interface AccountVaultDao {
    @Query("SELECT * FROM account_vaults WHERE ownerUserId = :ownerUserId LIMIT 1")
    suspend fun getVault(ownerUserId: String): AccountVaultEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVault(vault: AccountVaultEntity)

    @Query("DELETE FROM account_vaults WHERE ownerUserId = :ownerUserId")
    suspend fun deleteVault(ownerUserId: String)
}
