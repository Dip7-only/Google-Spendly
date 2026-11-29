package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AccountVaultDao
import com.example.data.local.dao.BudgetDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.CloudBackupLogDao
import com.example.data.local.dao.DebtRecordDao
import com.example.data.local.dao.EmiLoanDao
import com.example.data.local.dao.EmiPaymentDao
import com.example.data.local.dao.FamilyMemberDao
import com.example.data.local.dao.MonthlyRecapDao
import com.example.data.local.dao.PendingAutoTransactionDao
import com.example.data.local.dao.RecurringBillDao
import com.example.data.local.dao.SavingsGoalDao
import com.example.data.local.dao.SubscriptionDao
import com.example.data.local.dao.SyncConflictDao
import com.example.data.local.dao.SyncRecordDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.dao.WalletDao
import com.example.data.local.dao.WalletTransferDao
import com.example.data.local.entity.AccountVaultEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CloudBackupLogEntity
import com.example.data.local.entity.DebtRecordEntity
import com.example.data.local.entity.EmiLoanEntity
import com.example.data.local.entity.EmiPaymentEntity
import com.example.data.local.entity.FamilyMemberEntity
import com.example.data.local.entity.MonthlyRecapEntity
import com.example.data.local.entity.PendingAutoTransactionEntity
import com.example.data.local.entity.RecurringBillEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.SubscriptionEntity
import com.example.data.local.entity.SyncConflictEntity
import com.example.data.local.entity.SyncRecordEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.WalletEntity
import com.example.data.local.entity.WalletTransferEntity
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletType

@Database(
    entities = [
        FamilyMemberEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        MonthlyRecapEntity::class,
        WalletEntity::class,
        WalletTransferEntity::class,
        EmiLoanEntity::class,
        EmiPaymentEntity::class,
        SubscriptionEntity::class,
        RecurringBillEntity::class,
        DebtRecordEntity::class,
        PendingAutoTransactionEntity::class,
        SyncRecordEntity::class,
        SyncConflictEntity::class,
        CloudBackupLogEntity::class,
        AccountVaultEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class SpendlyDatabase : RoomDatabase() {
    abstract fun familyMemberDao(): FamilyMemberDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun monthlyRecapDao(): MonthlyRecapDao
    abstract fun walletDao(): WalletDao
    abstract fun walletTransferDao(): WalletTransferDao
    abstract fun emiLoanDao(): EmiLoanDao
    abstract fun emiPaymentDao(): EmiPaymentDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun recurringBillDao(): RecurringBillDao
    abstract fun debtRecordDao(): DebtRecordDao
    abstract fun pendingAutoTransactionDao(): PendingAutoTransactionDao
    abstract fun syncRecordDao(): SyncRecordDao
    abstract fun syncConflictDao(): SyncConflictDao
    abstract fun cloudBackupLogDao(): CloudBackupLogDao
    abstract fun accountVaultDao(): AccountVaultDao

    suspend fun seedDefaultsIfEmpty() {
        if (familyMemberDao().count() == 0) {
            familyMemberDao().insert(
                FamilyMemberEntity(
                    name = "Me",
                    relationship = "Primary",
                    avatarColorHex = 0xFF00D68FL,
                    isDefault = true
                )
            )
        }
        if (categoryDao().count() == 0) {
            categoryDao().insertAll(defaultCategories())
        }
        if (walletDao().count() == 0) {
            walletDao().insertAll(defaultWallets())
        }
    }

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `savings_goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `targetMinor` INTEGER NOT NULL,
                        `savedMinor` INTEGER NOT NULL,
                        `monthlyTargetMinor` INTEGER NOT NULL,
                        `targetDateEpochDay` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `monthly_recaps` (
                        `monthKey` TEXT NOT NULL PRIMARY KEY,
                        `aiAnalysisJson` TEXT NOT NULL,
                        `isManualGeneration` INTEGER NOT NULL,
                        `generatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructive column additions to existing tables
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `walletId` INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_walletId` ON `transactions` (`walletId`)")
                db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `isEmergencyFund` INTEGER NOT NULL DEFAULT 0")

                // New SPENDLY 3.0 tables
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wallets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `openingBalanceMinor` INTEGER NOT NULL,
                        `lowBalanceAlertMinor` INTEGER NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wallet_transfers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `fromWalletId` INTEGER NOT NULL,
                        `toWalletId` INTEGER NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `feeMinor` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wallet_transfers_fromWalletId` ON `wallet_transfers` (`fromWalletId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wallet_transfers_toWalletId` ON `wallet_transfers` (`toWalletId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wallet_transfers_dateEpochDay` ON `wallet_transfers` (`dateEpochDay`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `emi_loans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `lenderName` TEXT NOT NULL,
                        `principalMinor` INTEGER NOT NULL,
                        `annualInterestRatePercent` REAL NOT NULL,
                        `emiAmountMinor` INTEGER NOT NULL,
                        `tenureMonths` INTEGER NOT NULL,
                        `paidInstallments` INTEGER NOT NULL,
                        `startDateEpochDay` INTEGER NOT NULL,
                        `dueDayOfMonth` INTEGER NOT NULL,
                        `walletId` INTEGER,
                        `totalPrepaidMinor` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `emi_payments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `loanId` INTEGER NOT NULL,
                        `installmentNumber` INTEGER NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `principalComponentMinor` INTEGER NOT NULL,
                        `interestComponentMinor` INTEGER NOT NULL,
                        `isEarlyPrepayment` INTEGER NOT NULL,
                        `paidDateEpochDay` INTEGER NOT NULL,
                        `linkedTransactionId` INTEGER,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_emi_payments_loanId` ON `emi_payments` (`loanId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subscriptions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `billingCycle` TEXT NOT NULL,
                        `nextRenewalEpochDay` INTEGER NOT NULL,
                        `categoryId` INTEGER,
                        `walletId` INTEGER,
                        `isActive` INTEGER NOT NULL,
                        `reminderDaysBefore` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_nextRenewalEpochDay` ON `subscriptions` (`nextRenewalEpochDay`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recurring_bills` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `billType` TEXT NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `frequency` TEXT NOT NULL,
                        `nextDueEpochDay` INTEGER NOT NULL,
                        `lastPaidEpochDay` INTEGER,
                        `categoryId` INTEGER,
                        `walletId` INTEGER,
                        `reminderDaysBefore` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_bills_nextDueEpochDay` ON `recurring_bills` (`nextDueEpochDay`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `debt_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `personName` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `totalAmountMinor` INTEGER NOT NULL,
                        `settledAmountMinor` INTEGER NOT NULL,
                        `dueDateEpochDay` INTEGER,
                        `note` TEXT NOT NULL,
                        `isSettled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_auto_transactions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `source` TEXT NOT NULL,
                        `rawSender` TEXT NOT NULL,
                        `rawTextRedacted` TEXT NOT NULL,
                        `detectedType` TEXT NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `merchantName` TEXT NOT NULL,
                        `suggestedCategoryId` INTEGER,
                        `suggestedPaymentMethod` TEXT NOT NULL,
                        `suggestedWalletId` INTEGER,
                        `dateEpochDay` INTEGER NOT NULL,
                        `confidenceScore` REAL NOT NULL,
                        `dedupHash` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_pending_auto_transactions_dedupHash` ON `pending_auto_transactions` (`dedupHash`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_auto_transactions_status` ON `pending_auto_transactions` (`status`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_metadata` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `localId` INTEGER NOT NULL,
                        `syncUuid` TEXT NOT NULL,
                        `syncVersion` INTEGER NOT NULL,
                        `lastSyncedVersion` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deletedAt` INTEGER,
                        `pendingSync` INTEGER NOT NULL,
                        `lastSyncedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_metadata_ownerUserId_entityType_localId` ON `sync_metadata` (`ownerUserId`, `entityType`, `localId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_metadata_ownerUserId_syncUuid` ON `sync_metadata` (`ownerUserId`, `syncUuid`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_metadata_ownerUserId_pendingSync` ON `sync_metadata` (`ownerUserId`, `pendingSync`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_conflicts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `syncUuid` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `localSummary` TEXT NOT NULL,
                        `cloudSummary` TEXT NOT NULL,
                        `localUpdatedAt` INTEGER NOT NULL,
                        `cloudUpdatedAt` INTEGER NOT NULL,
                        `localJson` TEXT NOT NULL,
                        `cloudJson` TEXT NOT NULL,
                        `detectedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_conflicts_ownerUserId_syncUuid` ON `sync_conflicts` (`ownerUserId`, `syncUuid`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cloud_backup_logs` (
                        `backupId` TEXT NOT NULL PRIMARY KEY,
                        `ownerUserId` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `recordCount` INTEGER NOT NULL,
                        `isAutomatic` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `payloadSha256` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cloud_backup_logs_ownerUserId_createdAtMillis` ON `cloud_backup_logs` (`ownerUserId`, `createdAtMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `account_vaults` (
                        `ownerUserId` TEXT NOT NULL PRIMARY KEY,
                        `encryptedSnapshot` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): SpendlyDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SpendlyDatabase::class.java,
                "spendly.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()

        fun createInMemory(context: Context): SpendlyDatabase =
            Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                SpendlyDatabase::class.java
            ).allowMainThreadQueries().build()

        fun defaultWallets(): List<WalletEntity> = listOf(
            WalletEntity(
                name = "Primary Bank",
                type = WalletType.BANK.name,
                openingBalanceMinor = 0L,
                lowBalanceAlertMinor = 0L,
                colorHex = 0xFF00D68FL,
                iconKey = "account_balance",
                isDefault = true
            ),
            WalletEntity(
                name = "Cash Wallet",
                type = WalletType.CASH.name,
                openingBalanceMinor = 0L,
                lowBalanceAlertMinor = 0L,
                colorHex = 0xFFE5B94BL,
                iconKey = "payments",
                isDefault = false
            ),
            WalletEntity(
                name = "UPI Account",
                type = WalletType.UPI.name,
                openingBalanceMinor = 0L,
                lowBalanceAlertMinor = 0L,
                colorHex = 0xFF3498DBL,
                iconKey = "qr_code",
                isDefault = false
            )
        )

        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity(name = "Food", type = TransactionType.EXPENSE.name, iconKey = "restaurant", colorHex = 0xFFE67E22L, isDefault = true),
            CategoryEntity(name = "Shopping", type = TransactionType.EXPENSE.name, iconKey = "shopping_bag", colorHex = 0xFFE84393L, isDefault = true),
            CategoryEntity(name = "Transport", type = TransactionType.EXPENSE.name, iconKey = "directions_car", colorHex = 0xFF3498DBL, isDefault = true),
            CategoryEntity(name = "Education", type = TransactionType.EXPENSE.name, iconKey = "school", colorHex = 0xFF9B59B6L, isDefault = true),
            CategoryEntity(name = "Health", type = TransactionType.EXPENSE.name, iconKey = "medical_services", colorHex = 0xFF1ABC9CL, isDefault = true),
            CategoryEntity(name = "Entertainment", type = TransactionType.EXPENSE.name, iconKey = "movie", colorHex = 0xFFF39C12L, isDefault = true),
            CategoryEntity(name = "Bills", type = TransactionType.EXPENSE.name, iconKey = "receipt_long", colorHex = 0xFFE74C3CL, isDefault = true),
            CategoryEntity(name = "Travel", type = TransactionType.EXPENSE.name, iconKey = "flight", colorHex = 0xFF00B894L, isDefault = true),
            CategoryEntity(name = "Family", type = TransactionType.EXPENSE.name, iconKey = "family_restroom", colorHex = 0xFFD4AF37L, isDefault = true),
            CategoryEntity(name = "Other", type = TransactionType.EXPENSE.name, iconKey = "category", colorHex = 0xFF95A5A6L, isDefault = true),
            CategoryEntity(name = "Salary", type = TransactionType.INCOME.name, iconKey = "payments", colorHex = 0xFF10B981L, isDefault = true),
            CategoryEntity(name = "Business", type = TransactionType.INCOME.name, iconKey = "storefront", colorHex = 0xFF0EA5E9L, isDefault = true),
            CategoryEntity(name = "Freelance", type = TransactionType.INCOME.name, iconKey = "laptop", colorHex = 0xFF8B5CF6L, isDefault = true),
            CategoryEntity(name = "Investment", type = TransactionType.INCOME.name, iconKey = "trending_up", colorHex = 0xFFD4AF37L, isDefault = true),
            CategoryEntity(name = "Gift", type = TransactionType.INCOME.name, iconKey = "card_giftcard", colorHex = 0xFFEC4899L, isDefault = true),
            CategoryEntity(name = "Other Income", type = TransactionType.INCOME.name, iconKey = "account_balance_wallet", colorHex = 0xFF64748BL, isDefault = true)
        )
    }
}
