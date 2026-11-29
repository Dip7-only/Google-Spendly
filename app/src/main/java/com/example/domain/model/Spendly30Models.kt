package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class AppLanguage(val label: String, val shortCode: String) {
    ENGLISH("English", "EN"),
    BENGALI("বাংলা (Bengali)", "বাং");

    companion object {
        fun fromString(value: String): AppLanguage =
            entries.firstOrNull { it.name == value } ?: ENGLISH
    }
}

@Serializable
enum class WalletType(val label: String, val defaultIconKey: String) {
    BANK("Bank Account", "account_balance"),
    CASH("Cash Wallet", "payments"),
    UPI("UPI Account", "qr_code"),
    CARD("Card Account", "credit_card"),
    WALLET("Digital Wallet", "account_balance_wallet");

    companion object {
        fun fromString(value: String): WalletType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: WALLET
    }
}

@Serializable
data class Wallet(
    val id: Long = 0,
    val name: String,
    val type: WalletType = WalletType.BANK,
    val openingBalanceMinor: Long = 0L,
    val lowBalanceAlertMinor: Long = 0L,
    val colorHex: Long = 0xFF00D68FL,
    val iconKey: String = type.defaultIconKey,
    val isDefault: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class WalletBalanceSummary(
    val wallet: Wallet,
    val currentBalanceMinor: Long,
    val totalIncomeMinor: Long,
    val totalExpenseMinor: Long,
    val totalTransferInMinor: Long,
    val totalTransferOutMinor: Long,
    val isLowBalance: Boolean
)

@Serializable
data class WalletTransfer(
    val id: Long = 0,
    val fromWalletId: Long,
    val toWalletId: Long,
    val amountMinor: Long,
    val feeMinor: Long = 0L,
    val note: String = "",
    val dateEpochDay: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class EmiLoan(
    val id: Long = 0,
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

@Serializable
data class EmiPayment(
    val id: Long = 0,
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

data class EmiLoanOverview(
    val loan: EmiLoan,
    val remainingInstallments: Int,
    val outstandingPrincipalMinor: Long,
    val totalInterestPaidMinor: Long,
    val estimatedRemainingInterestMinor: Long,
    val totalPaidMinor: Long,
    val nextDueEpochDay: Long?,
    val completionProgress: Float,
    val payments: List<EmiPayment>
)

@Serializable
enum class BillingCycle(val label: String, val monthlyMultiplier: Double) {
    WEEKLY("Weekly", 4.3333),
    MONTHLY("Monthly", 1.0),
    QUARTERLY("Quarterly", 1.0 / 3.0),
    YEARLY("Yearly", 1.0 / 12.0);

    companion object {
        fun fromString(value: String): BillingCycle =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: MONTHLY
    }
}

@Serializable
data class SubscriptionRecord(
    val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val billingCycle: BillingCycle = BillingCycle.MONTHLY,
    val nextRenewalEpochDay: Long,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val isActive: Boolean = true,
    val reminderDaysBefore: Int = 3,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class BillType(val label: String) {
    ELECTRICITY("Electricity"),
    INTERNET("Internet / Wi-Fi"),
    MOBILE("Mobile Recharge"),
    RENT("House Rent"),
    EDUCATION("Education Fees"),
    WATER("Water"),
    GAS("Gas / Utility"),
    INSURANCE("Insurance"),
    OTHER("Other Bill");

    companion object {
        fun fromString(value: String): BillType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: OTHER
    }
}

@Serializable
data class RecurringBill(
    val id: Long = 0,
    val name: String,
    val billType: BillType = BillType.OTHER,
    val amountMinor: Long,
    val frequency: BillingCycle = BillingCycle.MONTHLY,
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

@Serializable
enum class DebtDirection(val label: String) {
    LENT("Money Lent (Receivable)"),
    BORROWED("Money Borrowed (Payable)");

    companion object {
        fun fromString(value: String): DebtDirection =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: LENT
    }
}

@Serializable
data class DebtRecord(
    val id: Long = 0,
    val personName: String,
    val direction: DebtDirection,
    val totalAmountMinor: Long,
    val settledAmountMinor: Long = 0L,
    val dueDateEpochDay: Long? = null,
    val note: String = "",
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val remainingMinor: Long get() = (totalAmountMinor - settledAmountMinor).coerceAtLeast(0L)
}

@Serializable
enum class AutoTrackSource(val label: String) {
    NOTIFICATION("Payment Notification"),
    SMS_PARSER("SMS Parser"),
    RECEIPT_SCAN("AI Receipt Scan");

    companion object {
        fun fromString(value: String): AutoTrackSource =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NOTIFICATION
    }
}

@Serializable
enum class PendingTxStatus {
    PENDING,
    APPROVED,
    DISMISSED;

    companion object {
        fun fromString(value: String): PendingTxStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PENDING
    }
}

@Serializable
data class PendingAutoTransaction(
    val id: Long = 0,
    val source: AutoTrackSource,
    val rawSender: String,
    val rawTextRedacted: String,
    val detectedType: TransactionType,
    val amountMinor: Long,
    val merchantName: String,
    val suggestedCategoryId: Long?,
    val suggestedPaymentMethod: PaymentMethod,
    val suggestedWalletId: Long?,
    val dateEpochDay: Long,
    val confidenceScore: Float,
    val dedupHash: String,
    val status: PendingTxStatus = PendingTxStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis()
)

data class ReceiptScanResult(
    val merchant: String,
    val totalAmountMinor: Long,
    val dateEpochDay: Long,
    val suggestedCategoryId: Long,
    val suggestedCategoryName: String,
    val suggestedPaymentMethod: PaymentMethod,
    val itemsSummary: String,
    val confidenceNote: String
)

data class NotificationPreferences(
    val budgetMilestonesEnabled: Boolean = true, // 50%, 80%, 100%
    val emiDueEnabled: Boolean = true,
    val subscriptionRenewalEnabled: Boolean = true,
    val upcomingBillsEnabled: Boolean = true,
    val lowBalanceEnabled: Boolean = true,
    val dailySummaryEnabled: Boolean = true,
    val unusualTransactionEnabled: Boolean = true,
    val savingsMilestoneEnabled: Boolean = true
)

enum class CalendarEventType(val label: String) {
    EMI_DUE("EMI Due"),
    SUBSCRIPTION_RENEWAL("Subscription"),
    BILL_DUE("Bill Due"),
    DEBT_DUE("Debt Due")
}

data class CalendarScheduledEvent(
    val id: String,
    val title: String,
    val amountMinor: Long,
    val epochDay: Long,
    val type: CalendarEventType,
    val subtitle: String = ""
)

data class CalendarDayOverview(
    val epochDay: Long,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val transactions: List<TransactionWithDetails>,
    val scheduledEvents: List<CalendarScheduledEvent>
)

data class BudgetHistoryEntry(
    val monthKey: String,
    val monthLabel: String,
    val limitMinor: Long,
    val spentMinor: Long,
    val usagePercent: Float
)

data class NoSpendTrackerSummary(
    val noSpendDaysThisMonth: Int,
    val elapsedDaysThisMonth: Int,
    val currentStreakDays: Int,
    val longestStreakThisMonth: Int
)

data class NetWorthOverview(
    val totalWalletsMinor: Long,
    val totalSavingsGoalsMinor: Long,
    val emergencyFundMinor: Long,
    val emergencyFundTargetMinor: Long,
    val totalLentReceivableMinor: Long,
    val totalAssetsMinor: Long,
    val totalEmiOutstandingMinor: Long,
    val totalBorrowedPayableMinor: Long,
    val totalLiabilitiesMinor: Long,
    val netWorthMinor: Long
)

data class FinancialHealthOverview(
    val score: Int, // 0..100
    val gradeLabel: String,
    val savingsRatePercent: Float,
    val debtToAssetRatioPercent: Float,
    val emergencyFundMonthsCovered: Float,
    val recurringCommitmentsPercent: Float,
    val summaryText: String
)

data class SplitParticipantDraft(
    val id: String,
    val name: String,
    val isSelf: Boolean = false,
    val customAmountMinor: Long = 0L
)
