package com.example.domain.model

import kotlinx.serialization.Serializable
import java.time.YearMonth

@Serializable
enum class TransactionType {
    EXPENSE,
    INCOME
}

@Serializable
enum class PaymentMethod(val displayName: String) {
    GOOGLE_PAY("Google Pay"),
    PHONEPE("PhonePe"),
    PAYTM("Paytm"),
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    DEBIT_CARD("Debit Card"),
    CREDIT_CARD("Credit Card"),
    OTHER("Other");

    companion object {
        fun fromString(value: String): PaymentMethod {
            return entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) ||
                    it.displayName.equals(value, ignoreCase = true)
            } ?: OTHER
        }
    }
}

enum class ThemePreference(val label: String) {
    SYSTEM("System Default"),
    DARK("Dark (Obsidian)"),
    LIGHT("Light (Ivory)");

    companion object {
        fun fromString(value: String): ThemePreference =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

enum class CurrencyOption(
    val code: String,
    val symbol: String,
    val label: String
) {
    INR("INR", "₹", "Indian Rupee (₹)"),
    BDT("BDT", "৳", "Bangladeshi Taka (৳)"),
    USD("USD", "$", "US Dollar ($)"),
    EUR("EUR", "€", "Euro (€)"),
    GBP("GBP", "£", "British Pound (£)"),
    AED("AED", "د.إ", "UAE Dirham (د.إ)"),
    SGD("SGD", "S$", "Singapore Dollar (S$)"),
    JPY("JPY", "¥", "Japanese Yen (¥)");

    companion object {
        fun fromCode(code: String): CurrencyOption =
            entries.firstOrNull { it.code == code } ?: INR
    }
}

enum class ReportPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

enum class BudgetAlertStatus {
    SAFE,
    APPROACHING,
    EXCEEDED
}

@Serializable
data class FamilyMember(
    val id: Long = 0,
    val name: String,
    val relationship: String,
    val avatarColorHex: Long,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class Category(
    val id: Long = 0,
    val name: String,
    val type: TransactionType,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean = false
)

@Serializable
data class TransactionRecord(
    val id: Long = 0,
    val type: TransactionType,
    val amountMinor: Long,
    val categoryId: Long,
    val memberId: Long,
    val paymentMethod: PaymentMethod,
    val note: String = "",
    val dateEpochDay: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val importHash: String? = null,
    val walletId: Long? = null
)

data class TransactionWithDetails(
    val transaction: TransactionRecord,
    val category: Category?,
    val member: FamilyMember?,
    val wallet: Wallet? = null
)

@Serializable
data class Budget(
    val id: Long = 0,
    val monthKey: String,
    val categoryId: Long?,
    val limitMinor: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

data class BudgetStatus(
    val budget: Budget,
    val category: Category?,
    val spentMinor: Long,
    val remainingMinor: Long,
    val progressRatio: Float,
    val status: BudgetAlertStatus
)

data class CategoryBreakdown(
    val category: Category,
    val totalMinor: Long,
    val percentage: Float,
    val transactionCount: Int
)

data class DailySpendPoint(
    val dayOfMonth: Int,
    val epochDay: Long,
    val expenseMinor: Long,
    val incomeMinor: Long
)

data class MonthlyCashFlow(
    val monthKey: String,
    val shortLabel: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netMinor: Long
)

data class MemberSummary(
    val member: FamilyMember,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netMinor: Long,
    val transactionCount: Int,
    val expenseShare: Float
)

data class SpendingInsight(
    val title: String,
    val detail: String,
    val isWarning: Boolean = false
)

data class DashboardSummary(
    val allTimeBalanceMinor: Long,
    val monthIncomeMinor: Long,
    val monthExpenseMinor: Long,
    val monthSavingsMinor: Long,
    val savingsRatePercent: Float,
    val overallBudgetStatus: BudgetStatus?,
    val categoryBudgets: List<BudgetStatus>,
    val dailySeries: List<DailySpendPoint>,
    val categoryBreakdown: List<CategoryBreakdown>,
    val recentTransactions: List<TransactionWithDetails>
)

data class AnalyticsReport(
    val periodLabel: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netSavingsMinor: Long,
    val savingsRatePercent: Float,
    val transactionCount: Int,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val sixMonthCashFlow: List<MonthlyCashFlow>,
    val memberSummaries: List<MemberSummary>,
    val insights: List<SpendingInsight>,
    val transactions: List<TransactionWithDetails>
)

data class ParsedCsvRow(
    val rowIndex: Int,
    val dateEpochDay: Long,
    val description: String,
    val amountMinor: Long,
    val type: TransactionType,
    val suggestedCategoryId: Long,
    val paymentMethod: PaymentMethod,
    val importHash: String,
    val isDuplicate: Boolean,
    val selected: Boolean
)

enum class AiLanguage(val label: String, val instructionHint: String) {
    AUTO("Auto (English / বাংলা)", "Reply in the exact language the user writes in (English or Bengali / বাংলা). If summarizing without user input, use English unless Bengali text is present."),
    ENGLISH("English", "Reply clearly in English."),
    BENGALI("বাংলা (Bengali)", "Reply clearly and naturally in Bengali (বাংলা), using standard ₹/৳ currency formatting as appropriate.");

    companion object {
        fun fromString(value: String): AiLanguage =
            entries.firstOrNull { it.name == value } ?: AUTO
    }
}

@Serializable
data class SavingsGoal(
    val id: Long = 0,
    val title: String,
    val targetMinor: Long,
    val savedMinor: Long,
    val monthlyTargetMinor: Long = 0L,
    val targetDateEpochDay: Long? = null,
    val isEmergencyFund: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class AiChatRole {
    USER,
    ASSISTANT
}

data class AiChatMessage(
    val id: String,
    val role: AiChatRole,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val followUpSuggestions: List<String> = emptyList()
)

data class AiCategoryBudgetProposal(
    val categoryId: Long?,
    val categoryName: String,
    val currentSpentMinor: Long,
    val suggestedLimitMinor: Long,
    val rationale: String,
    val accepted: Boolean? = null // null = pending, true = accepted, false = rejected
)

data class AiBudgetPlanResult(
    val overallSuggestedMinor: Long,
    val overallRationale: String,
    val suggestedMonthlySavingsGoalMinor: Long,
    val readinessNote: String,
    val categoryProposals: List<AiCategoryBudgetProposal>,
    val overallAccepted: Boolean? = null
)

data class AiSmartInsightsResult(
    val healthScoreLabel: String,
    val summary: String,
    val highSpendingHighlights: List<String>,
    val unusualPatterns: List<String>,
    val recurringExpenses: List<String>,
    val unnecessarySpendingFlags: List<String>,
    val savingSuggestions: List<String>,
    val disclaimer: String
)

data class AiSavingsCoachingResult(
    val summary: String,
    val weeklySavingsReport: String,
    val goalProjections: List<String>,
    val realisticAdjustments: List<String>,
    val disclaimer: String
)

data class AiTransactionDraft(
    val rawInput: String,
    val type: TransactionType,
    val amountMinor: Long,
    val suggestedCategoryId: Long,
    val suggestedCategoryName: String,
    val suggestedPaymentMethod: PaymentMethod,
    val suggestedNote: String,
    val suggestedEpochDay: Long,
    val possibleDuplicateWarning: String? = null,
    val recurringHint: String? = null,
    val confidenceNote: String = ""
)

data class AiReportNarrative(
    val periodLabel: String,
    val executiveSummary: String,
    val keyComparisons: List<String>,
    val actionableTakeaways: List<String>,
    val generatedAtMillis: Long = System.currentTimeMillis()
)

enum class AiHubTab(val label: String) {
    CHAT("Spendly AI"),
    INSIGHTS("Insights"),
    PLANNER("Budget Plan"),
    COACH("Savings Coach")
}

@Serializable
data class RecapScorePillar(
    val title: String,
    val points: Int,
    val maxPoints: Int = 25,
    val explanation: String
)

@Serializable
data class MonthlyFinancialScore(
    val totalScore: Int,
    val gradeLabel: String,
    val pillars: List<RecapScorePillar>,
    val summaryExplanation: String
)

@Serializable
data class AiMonthlyRecapAnalysis(
    val monthKey: String,
    val monthlyOverview: String,
    val spendingBehaviorAnalysis: String,
    val positiveHabits: List<String>,
    val areasForImprovement: List<String>,
    val unusualObservations: List<String>,
    val savingSuggestions: List<String>,
    val nextMonthSuggestedBudgetMinor: Long,
    val nextMonthBudgetRationale: String,
    val generatedAtMillis: Long = System.currentTimeMillis(),
    val isManualGeneration: Boolean = false,
    val disclaimer: String = "Calculated metrics are derived strictly from recorded ledger data. AI insights are educational suggestions."
)

data class MonthlyRecapReport(
    val month: YearMonth,
    val monthKey: String,
    val monthLabel: String,
    val isCompletedMonth: Boolean,
    val transactionCount: Int,
    val totalIncomeMinor: Long,
    val totalExpenseMinor: Long,
    val netSavingsMinor: Long,
    val savingsRatePercent: Float,
    val budgetLimitMinor: Long?,
    val budgetUsagePercent: Float?,
    val budgetRemainingMinor: Long?,
    val previousMonthIncomeMinor: Long,
    val previousMonthExpenseMinor: Long,
    val previousMonthSavingsMinor: Long,
    val expenseDeltaMinor: Long,
    val expenseDeltaPercent: Float?,
    val incomeDeltaMinor: Long,
    val incomeDeltaPercent: Float?,
    val highestSpendingCategory: CategoryBreakdown?,
    val largestExpenseTransaction: TransactionWithDetails?,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val dailySeries: List<DailySpendPoint>,
    val sixMonthTrend: List<MonthlyCashFlow>,
    val financialScore: MonthlyFinancialScore,
    val promptContextText: String
)
