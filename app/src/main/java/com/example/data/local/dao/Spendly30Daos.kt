package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.DebtRecordEntity
import com.example.data.local.entity.EmiLoanEntity
import com.example.data.local.entity.EmiPaymentEntity
import com.example.data.local.entity.PendingAutoTransactionEntity
import com.example.data.local.entity.RecurringBillEntity
import com.example.data.local.entity.SubscriptionEntity
import com.example.data.local.entity.WalletEntity
import com.example.data.local.entity.WalletTransferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE isArchived = 0 ORDER BY isDefault DESC, id ASC")
    fun observeActive(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY isDefault DESC, id ASC")
    fun observeAll(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY isDefault DESC, id ASC")
    suspend fun getAll(): List<WalletEntity>

    @Query("SELECT COUNT(*) FROM wallets")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallet: WalletEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(wallets: List<WalletEntity>)

    @Update
    suspend fun update(wallet: WalletEntity)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM wallets")
    suspend fun deleteAll()
}

@Dao
interface WalletTransferDao {
    @Query("SELECT * FROM wallet_transfers ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeAll(): Flow<List<WalletTransferEntity>>

    @Query("SELECT * FROM wallet_transfers ORDER BY dateEpochDay DESC, createdAt DESC")
    suspend fun getAll(): List<WalletTransferEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transfer: WalletTransferEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transfers: List<WalletTransferEntity>)

    @Query("DELETE FROM wallet_transfers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM wallet_transfers")
    suspend fun deleteAll()
}

@Dao
interface EmiLoanDao {
    @Query("SELECT * FROM emi_loans ORDER BY isCompleted ASC, dueDayOfMonth ASC, id DESC")
    fun observeAll(): Flow<List<EmiLoanEntity>>

    @Query("SELECT * FROM emi_loans ORDER BY isCompleted ASC, id DESC")
    suspend fun getAll(): List<EmiLoanEntity>

    @Query("SELECT * FROM emi_loans WHERE id = :id")
    suspend fun getById(id: Long): EmiLoanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(loan: EmiLoanEntity): Long

    @Update
    suspend fun update(loan: EmiLoanEntity)

    @Query("DELETE FROM emi_loans WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM emi_loans")
    suspend fun deleteAll()
}

@Dao
interface EmiPaymentDao {
    @Query("SELECT * FROM emi_payments ORDER BY paidDateEpochDay DESC, id DESC")
    fun observeAll(): Flow<List<EmiPaymentEntity>>

    @Query("SELECT * FROM emi_payments ORDER BY paidDateEpochDay DESC, id DESC")
    suspend fun getAll(): List<EmiPaymentEntity>

    @Query("SELECT * FROM emi_payments WHERE loanId = :loanId ORDER BY paidDateEpochDay DESC, id DESC")
    suspend fun getByLoan(loanId: Long): List<EmiPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: EmiPaymentEntity): Long

    @Query("DELETE FROM emi_payments WHERE loanId = :loanId")
    suspend fun deleteByLoan(loanId: Long)

    @Query("DELETE FROM emi_payments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM emi_payments")
    suspend fun deleteAll()
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY isActive DESC, nextRenewalEpochDay ASC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions ORDER BY isActive DESC, nextRenewalEpochDay ASC")
    suspend fun getAll(): List<SubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subscription: SubscriptionEntity): Long

    @Update
    suspend fun update(subscription: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM subscriptions")
    suspend fun deleteAll()
}

@Dao
interface RecurringBillDao {
    @Query("SELECT * FROM recurring_bills ORDER BY isActive DESC, nextDueEpochDay ASC")
    fun observeAll(): Flow<List<RecurringBillEntity>>

    @Query("SELECT * FROM recurring_bills ORDER BY isActive DESC, nextDueEpochDay ASC")
    suspend fun getAll(): List<RecurringBillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bill: RecurringBillEntity): Long

    @Update
    suspend fun update(bill: RecurringBillEntity)

    @Query("DELETE FROM recurring_bills WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_bills")
    suspend fun deleteAll()
}

@Dao
interface DebtRecordDao {
    @Query("SELECT * FROM debt_records ORDER BY isSettled ASC, updatedAt DESC")
    fun observeAll(): Flow<List<DebtRecordEntity>>

    @Query("SELECT * FROM debt_records ORDER BY isSettled ASC, updatedAt DESC")
    suspend fun getAll(): List<DebtRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: DebtRecordEntity): Long

    @Update
    suspend fun update(record: DebtRecordEntity)

    @Query("DELETE FROM debt_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM debt_records")
    suspend fun deleteAll()
}

@Dao
interface PendingAutoTransactionDao {
    @Query("SELECT * FROM pending_auto_transactions WHERE status = 'PENDING' ORDER BY createdAt DESC")
    fun observePending(): Flow<List<PendingAutoTransactionEntity>>

    @Query("SELECT * FROM pending_auto_transactions ORDER BY createdAt DESC LIMIT 100")
    fun observeRecentAll(): Flow<List<PendingAutoTransactionEntity>>

    @Query("SELECT dedupHash FROM pending_auto_transactions")
    suspend fun getAllHashes(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: PendingAutoTransactionEntity): Long

    @Query("UPDATE pending_auto_transactions SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM pending_auto_transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM pending_auto_transactions")
    suspend fun deleteAll()
}
