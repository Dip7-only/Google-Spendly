package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // BANK | CASH | UPI | CARD | WALLET
    val openingBalanceMinor: Long = 0L,
    val lowBalanceAlertMinor: Long = 0L,
    val colorHex: Long = 0xFF00D68FL,
    val iconKey: String = "account_balance_wallet",
    val isDefault: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "wallet_transfers",
    indices = [
        Index(value = ["fromWalletId"]),
        Index(value = ["toWalletId"]),
        Index(value = ["dateEpochDay"])
    ]
)
data class WalletTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromWalletId: Long,
    val toWalletId: Long,
    val amountMinor: Long,
    val feeMinor: Long = 0L,
    val note: String = "",
    val dateEpochDay: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "emi_loans")
data class EmiLoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val lenderName: String = "",
    val principalMinor: Long,
    val annualInterestRatePercent: Double,
    val emiAmountMinor: Long,
    val tenureMonths: Int,
    val paidInstallments: Int = 0,
    val startDateEpochDay: Long,
    val dueDayOfMonth: Int = 5,
    val walletId: Long? = null,
    val totalPrepaidMinor: Long = 0L,
    val isCompleted: Boolean = false,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "emi_payments",
    indices = [Index(value = ["loanId"])]
)
data class EmiPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val loanId: Long,
    val installmentNumber: Int,
    val amountMinor: Long,
    val principalComponentMinor: Long,
    val interestComponentMinor: Long,
    val isEarlyPrepayment: Boolean = false,
    val paidDateEpochDay: Long,
    val linkedTransactionId: Long? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subscriptions",
    indices = [Index(value = ["nextRenewalEpochDay"])]
)
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val billingCycle: String, // WEEKLY | MONTHLY | QUARTERLY | YEARLY
    val nextRenewalEpochDay: Long,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val isActive: Boolean = true,
    val reminderDaysBefore: Int = 3,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recurring_bills",
    indices = [Index(value = ["nextDueEpochDay"])]
)
data class RecurringBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val billType: String, // ELECTRICITY | INTERNET | MOBILE | RENT | EDUCATION | WATER | GAS | INSURANCE | OTHER
    val amountMinor: Long,
    val frequency: String, // WEEKLY | MONTHLY | QUARTERLY | YEARLY
    val nextDueEpochDay: Long,
    val lastPaidEpochDay: Long? = null,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val reminderDaysBefore: Int = 3,
    val isActive: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "debt_records")
data class DebtRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val direction: String, // LENT | BORROWED
    val totalAmountMinor: Long,
    val settledAmountMinor: Long = 0L,
    val dueDateEpochDay: Long? = null,
    val note: String = "",
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pending_auto_transactions",
    indices = [
        Index(value = ["dedupHash"], unique = true),
        Index(value = ["status"])
    ]
)
data class PendingAutoTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: String, // NOTIFICATION | SMS_PARSER | RECEIPT_SCAN
    val rawSender: String,
    val rawTextRedacted: String,
    val detectedType: String, // EXPENSE | INCOME
    val amountMinor: Long,
    val merchantName: String,
    val suggestedCategoryId: Long? = null,
    val suggestedPaymentMethod: String,
    val suggestedWalletId: Long? = null,
    val dateEpochDay: Long,
    val confidenceScore: Float,
    val dedupHash: String,
    val status: String = "PENDING", // PENDING | APPROVED | DISMISSED
    val createdAt: Long = System.currentTimeMillis()
)
