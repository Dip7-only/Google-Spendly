package com.example.ui.viewmodel

import com.example.data.ai.FinancialSnapshotSummary
import com.example.data.preferences.AppSettings
import com.example.domain.model.AiBudgetPlanResult
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiHubTab
import com.example.domain.model.AiMonthlyRecapAnalysis
import com.example.domain.model.AiReportNarrative
import com.example.domain.model.AiSavingsCoachingResult
import com.example.domain.model.AiSmartInsightsResult
import com.example.domain.model.AiTransactionDraft
import com.example.domain.model.AnalyticsReport
import com.example.domain.model.Budget
import com.example.domain.model.BudgetHistoryEntry
import com.example.domain.model.CalendarDayOverview
import com.example.domain.model.Category
import com.example.domain.model.DashboardSummary
import com.example.domain.model.DebtRecord
import com.example.domain.model.EmiLoanOverview
import com.example.domain.model.FamilyMember
import com.example.domain.model.FinancialHealthOverview
import com.example.domain.model.MonthlyRecapReport
import com.example.domain.model.NetWorthOverview
import com.example.domain.model.NoSpendTrackerSummary
import com.example.domain.model.ParsedCsvRow
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PendingAutoTransaction
import com.example.domain.model.ReceiptScanResult
import com.example.domain.model.RecurringBill
import com.example.domain.model.ReportPeriod
import com.example.domain.model.SavingsGoal
import com.example.domain.model.SubscriptionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.model.Wallet
import com.example.domain.model.WalletBalanceSummary
import com.example.domain.model.WalletTransfer
import java.time.LocalDate
import java.time.YearMonth

enum class DateRangeFilter(val label: String) {
    ALL("All Time"),
    TODAY("Today"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    CUSTOM("Custom Range")
}

data class TransactionsFilterState(
    val searchQuery: String = "",
    val typeFilter: TransactionType? = null,
    val categoryIdFilter: Long? = null,
    val walletIdFilter: Long? = null,
    val paymentMethodFilter: PaymentMethod? = null,
    val memberIdFilter: Long? = null,
    val dateRangeFilter: DateRangeFilter = DateRangeFilter.ALL,
    val customStartEpochDay: Long? = null,
    val customEndEpochDay: Long? = null
)

data class CsvImportState(
    val isVisible: Boolean = false,
    val rows: List<ParsedCsvRow> = emptyList(),
    val error: String? = null
)

sealed interface AiLoadState<out T> {
    data object Idle : AiLoadState<Nothing>
    data object Loading : AiLoadState<Nothing>
    data class Success<T>(val data: T) : AiLoadState<T>
    data class Error(val message: String, val isOffline: Boolean = false) : AiLoadState<Nothing>
}

data class SpendlyAiUiState(
    val activeTab: AiHubTab = AiHubTab.CHAT,
    val chatMessages: List<AiChatMessage> = emptyList(),
    val isChatStreaming: Boolean = false,
    val insightsState: AiLoadState<AiSmartInsightsResult> = AiLoadState.Idle,
    val budgetPlanState: AiLoadState<AiBudgetPlanResult> = AiLoadState.Idle,
    val savingsCoachState: AiLoadState<AiSavingsCoachingResult> = AiLoadState.Idle,
    val txDraftState: AiLoadState<AiTransactionDraft> = AiLoadState.Idle,
    val receiptScanState: AiLoadState<ReceiptScanResult> = AiLoadState.Idle,
    val reportNarrativeState: AiLoadState<AiReportNarrative> = AiLoadState.Idle,
    val monthlyRecapAiState: AiLoadState<AiMonthlyRecapAnalysis> = AiLoadState.Idle,
    val lastChatError: String? = null
)

data class SpendlyUiState(
    val isLoading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val isLocked: Boolean = false,
    val pinError: String? = null,
    val pinLockoutUntilMillis: Long = 0L,
    val members: List<FamilyMember> = emptyList(),
    val categories: List<Category> = emptyList(),
    val allBudgets: List<Budget> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val walletBalances: List<WalletBalanceSummary> = emptyList(),
    val walletTransfers: List<WalletTransfer> = emptyList(),
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val emiOverviews: List<EmiLoanOverview> = emptyList(),
    val subscriptions: List<SubscriptionRecord> = emptyList(),
    val recurringBills: List<RecurringBill> = emptyList(),
    val debtRecords: List<DebtRecord> = emptyList(),
    val pendingAutoTransactions: List<PendingAutoTransaction> = emptyList(),
    val selectedMonth: YearMonth = YearMonth.now(),
    val selectedDashboardMemberId: Long? = null,
    val dashboardSummary: DashboardSummary? = null,
    val financialSnapshot: FinancialSnapshotSummary? = null,
    val noSpendSummary: NoSpendTrackerSummary = NoSpendTrackerSummary(0, 0, 0, 0),
    val budgetHistory: List<BudgetHistoryEntry> = emptyList(),
    val netWorthOverview: NetWorthOverview? = null,
    val financialHealthOverview: FinancialHealthOverview? = null,
    val selectedCalendarMonth: YearMonth = YearMonth.now(),
    val calendarDayMap: Map<Long, CalendarDayOverview> = emptyMap(),
    val filterState: TransactionsFilterState = TransactionsFilterState(),
    val filteredTransactions: List<TransactionWithDetails> = emptyList(),
    val allTransactions: List<TransactionWithDetails> = emptyList(),
    val reportPeriod: ReportPeriod = ReportPeriod.MONTHLY,
    val reportAnchorDate: LocalDate = LocalDate.now(),
    val selectedReportMemberId: Long? = null,
    val analyticsReport: AnalyticsReport? = null,
    val selectedRecapMonth: YearMonth = YearMonth.now().minusMonths(1),
    val availableRecapMonths: List<YearMonth> = emptyList(),
    val monthlyRecapReport: MonthlyRecapReport? = null,
    val savedMonthlyRecaps: Map<String, AiMonthlyRecapAnalysis> = emptyMap(),
    val csvImportState: CsvImportState = CsvImportState()
)
