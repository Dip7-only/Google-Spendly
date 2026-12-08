package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.SpendlyApplication
import com.example.data.ai.FinancialContextBuilder
import com.example.data.export.ExcelExportGenerator
import com.example.data.export.ExportFilterConfig
import com.example.data.export.ExportFormat
import com.example.data.export.ExportReportType
import com.example.data.export.PdfReportGenerator
import com.example.data.export.PreparedExportReport
import com.example.data.export.RecapShareExporter
import com.example.data.export.ReportExportEngine
import com.example.data.preferences.AppSettings
import com.example.data.repository.AutoIngestOutcome
import com.example.data.repository.RestoreSummary
import com.example.data.repository.SpendlyRepository
import com.example.domain.model.AiLanguage
import com.example.domain.model.AiMonthlyRecapAnalysis
import com.example.domain.model.AiReportNarrative
import com.example.domain.model.AppLanguage
import com.example.domain.model.AutoTrackSource
import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtRecord
import com.example.domain.model.EmiLoan
import com.example.domain.model.EmiPayment
import com.example.domain.model.FamilyMember
import com.example.domain.model.NotificationPreferences
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PendingAutoTransaction
import com.example.domain.model.RecurringBill
import com.example.domain.model.ReportPeriod
import com.example.domain.model.SavingsGoal
import com.example.domain.model.SplitParticipantDraft
import com.example.domain.model.SubscriptionRecord
import com.example.domain.model.ThemePreference
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.model.Wallet
import com.example.domain.model.WalletTransfer
import com.example.domain.util.AnalyticsEngine
import com.example.domain.util.CsvProcessor
import com.example.domain.util.DateUtils
import com.example.domain.util.FinanceCalculators
import com.example.domain.util.MonthlyRecapEngine
import com.example.widget.SpendlySummaryWidgetProvider
import com.example.worker.BudgetAlertNotifier
import com.example.worker.BudgetCheckWorker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.time.YearMonth

class SpendlyMainViewModel(
    application: Application,
    private val repository: SpendlyRepository,
    private val pdfReportGenerator: PdfReportGenerator
) : AndroidViewModel(application) {

    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val selectedCalendarMonth = MutableStateFlow(YearMonth.now())
    private val selectedDashboardMemberId = MutableStateFlow<Long?>(null)
    private val filterState = MutableStateFlow(TransactionsFilterState())
    private val reportPeriod = MutableStateFlow(ReportPeriod.MONTHLY)
    private val reportAnchorDate = MutableStateFlow(LocalDate.now())
    private val selectedReportMemberId = MutableStateFlow<Long?>(null)
    private val selectedRecapMonth = MutableStateFlow(YearMonth.now().minusMonths(1))
    private val csvImportState = MutableStateFlow(CsvImportState())

    private val hasUnlockedSession = MutableStateFlow(false)
    private val pinError = MutableStateFlow<String?>(null)
    private val pinLockoutUntilMillis = MutableStateFlow(0L)
    private var failedPinAttempts = 0

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val messages = _messages.asSharedFlow()

    private data class NavigationControlState(
        val month: YearMonth,
        val calendarMonth: YearMonth,
        val dashboardMemberId: Long?,
        val filter: TransactionsFilterState,
        val period: ReportPeriod,
        val anchorDate: LocalDate,
        val reportMemberId: Long?,
        val recapMonth: YearMonth,
        val csvImport: CsvImportState
    )

    private val controlFlow = combine(
        selectedMonth,
        selectedCalendarMonth,
        selectedDashboardMemberId,
        filterState,
        reportPeriod,
        reportAnchorDate,
        selectedReportMemberId,
        selectedRecapMonth,
        csvImportState
    ) { values ->
        NavigationControlState(
            month = values[0] as YearMonth,
            calendarMonth = values[1] as YearMonth,
            dashboardMemberId = values[2] as Long?,
            filter = values[3] as TransactionsFilterState,
            period = values[4] as ReportPeriod,
            anchorDate = values[5] as LocalDate,
            reportMemberId = values[6] as Long?,
            recapMonth = values[7] as YearMonth,
            csvImport = values[8] as CsvImportState
        )
    }

    private data class CoreDataBundle(
        val settings: AppSettings,
        val members: List<FamilyMember>,
        val categories: List<Category>,
        val budgets: List<Budget>,
        val transactions: List<TransactionWithDetails>,
        val savingsGoals: List<SavingsGoal>,
        val monthlyRecaps: Map<String, AiMonthlyRecapAnalysis>
    )

    private val coreDataFlow = combine(
        repository.settingsFlow,
        repository.membersFlow,
        repository.categoriesFlow,
        repository.budgetsFlow,
        repository.transactionsWithDetailsFlow,
        repository.savingsGoalsFlow,
        repository.monthlyRecapsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        CoreDataBundle(
            settings = values[0] as AppSettings,
            members = values[1] as List<FamilyMember>,
            categories = values[2] as List<Category>,
            budgets = values[3] as List<Budget>,
            transactions = values[4] as List<TransactionWithDetails>,
            savingsGoals = values[5] as List<SavingsGoal>,
            monthlyRecaps = values[6] as Map<String, AiMonthlyRecapAnalysis>
        )
    }

    private data class EcosystemDataBundle(
        val wallets: List<Wallet>,
        val walletTransfers: List<WalletTransfer>,
        val emiLoans: List<EmiLoan>,
        val emiPayments: List<EmiPayment>,
        val subscriptions: List<SubscriptionRecord>,
        val recurringBills: List<RecurringBill>,
        val debtRecords: List<DebtRecord>,
        val pendingAutoTxs: List<PendingAutoTransaction>
    )

    private val ecosystemDataFlow = combine(
        repository.walletsFlow,
        repository.walletTransfersFlow,
        repository.emiLoansFlow,
        repository.emiPaymentsFlow,
        repository.subscriptionsFlow,
        repository.recurringBillsFlow,
        repository.debtRecordsFlow,
        repository.pendingAutoTransactionsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        EcosystemDataBundle(
            wallets = values[0] as List<Wallet>,
            walletTransfers = values[1] as List<WalletTransfer>,
            emiLoans = values[2] as List<EmiLoan>,
            emiPayments = values[3] as List<EmiPayment>,
            subscriptions = values[4] as List<SubscriptionRecord>,
            recurringBills = values[5] as List<RecurringBill>,
            debtRecords = values[6] as List<DebtRecord>,
            pendingAutoTxs = values[7] as List<PendingAutoTransaction>
        )
    }

    private data class SecuritySessionState(
        val unlocked: Boolean,
        val pinError: String?,
        val lockoutUntilMillis: Long
    )

    private val securityFlow = combine(
        hasUnlockedSession,
        pinError,
        pinLockoutUntilMillis
    ) { unlocked, err, lockout ->
        SecuritySessionState(unlocked, err, lockout)
    }

    val uiState: StateFlow<SpendlyUiState> = combine(
        coreDataFlow,
        ecosystemDataFlow,
        controlFlow,
        securityFlow
    ) { core, eco, ctrl, sec ->
        val monthKey = DateUtils.monthKey(ctrl.month)
        val monthBudgets = core.budgets.filter { it.monthKey == monthKey }

        val dashboard = AnalyticsEngine.buildDashboardSummary(
            allTransactions = core.transactions,
            budgetsForMonth = monthBudgets,
            categories = core.categories,
            selectedMonth = ctrl.month,
            selectedMemberId = ctrl.dashboardMemberId,
            alertThresholdPercent = core.settings.budgetAlertThresholdPercent,
            defaultMonthlyBudgetMinor = core.settings.defaultMonthlyBudgetMinor
        )

        val walletBalances = FinanceCalculators.computeWalletBalances(
            wallets = eco.wallets,
            transactions = core.transactions,
            transfers = eco.walletTransfers
        )

        val emiOverviews = eco.emiLoans.map { loan ->
            FinanceCalculators.buildEmiOverview(loan, eco.emiPayments)
        }

        val noSpend = FinanceCalculators.computeNoSpendTracker(
            transactions = core.transactions,
            month = ctrl.month
        )

        val budgetHistory = FinanceCalculators.computeBudgetHistory(
            transactions = core.transactions,
            budgets = core.budgets,
            defaultMonthlyBudgetMinor = core.settings.defaultMonthlyBudgetMinor,
            anchorMonth = ctrl.month
        )

        val netWorth = FinanceCalculators.computeNetWorth(
            walletBalances = walletBalances,
            savingsGoals = core.savingsGoals,
            emiOverviews = emiOverviews,
            debts = eco.debtRecords
        )

        val monthlyEmi = emiOverviews.filter { !it.loan.isCompleted }.sumOf { it.loan.emiAmountMinor }
        val monthlyRecurring = FinanceCalculators.computeMonthlyRecurringSubscriptionsMinor(eco.subscriptions) +
            FinanceCalculators.computeMonthlyRecurringBillsMinor(eco.recurringBills)

        val healthOverview = FinanceCalculators.computeFinancialHealth(
            netWorth = netWorth,
            monthlyIncomeMinor = dashboard.monthIncomeMinor,
            monthlyExpenseMinor = dashboard.monthExpenseMinor,
            monthlyEmiMinor = monthlyEmi,
            monthlyRecurringMinor = monthlyRecurring
        )

        val calendarMap = FinanceCalculators.buildCalendarMonthMap(
            month = ctrl.calendarMonth,
            transactions = core.transactions,
            emiOverviews = emiOverviews,
            subscriptions = eco.subscriptions,
            bills = eco.recurringBills,
            debts = eco.debtRecords
        )

        val snapshot = FinancialContextBuilder.buildSnapshot(
            allTransactions = core.transactions,
            budgets = core.budgets,
            categories = core.categories,
            members = core.members,
            savingsGoals = core.savingsGoals,
            settings = core.settings,
            selectedMonth = ctrl.month
        )

        val filteredTxs = applyTransactionFilters(core.transactions, ctrl.filter)

        val report = AnalyticsEngine.buildReport(
            allTransactions = core.transactions,
            members = core.members,
            period = ctrl.period,
            anchorDate = ctrl.anchorDate,
            selectedMemberId = ctrl.reportMemberId,
            currency = core.settings.currency
        )

        val availableRecapMonths = MonthlyRecapEngine.availableCompletedMonths(core.transactions)
        val recapReport = MonthlyRecapEngine.buildMonthlyRecap(
            targetMonth = ctrl.recapMonth,
            allTransactions = core.transactions,
            budgets = core.budgets,
            savingsGoals = core.savingsGoals,
            settings = core.settings
        )

        val isLocked = core.settings.pinLockEnabled && !sec.unlocked

        SpendlyUiState(
            isLoading = false,
            settings = core.settings,
            isLocked = isLocked,
            pinError = sec.pinError,
            pinLockoutUntilMillis = sec.lockoutUntilMillis,
            members = core.members,
            categories = core.categories,
            allBudgets = core.budgets,
            wallets = eco.wallets,
            walletBalances = walletBalances,
            walletTransfers = eco.walletTransfers,
            savingsGoals = core.savingsGoals,
            emiOverviews = emiOverviews,
            subscriptions = eco.subscriptions,
            recurringBills = eco.recurringBills,
            debtRecords = eco.debtRecords,
            pendingAutoTransactions = eco.pendingAutoTxs,
            selectedMonth = ctrl.month,
            selectedDashboardMemberId = ctrl.dashboardMemberId,
            dashboardSummary = dashboard,
            financialSnapshot = snapshot,
            noSpendSummary = noSpend,
            budgetHistory = budgetHistory,
            netWorthOverview = netWorth,
            financialHealthOverview = healthOverview,
            selectedCalendarMonth = ctrl.calendarMonth,
            calendarDayMap = calendarMap,
            filterState = ctrl.filter,
            filteredTransactions = filteredTxs,
            allTransactions = core.transactions,
            reportPeriod = ctrl.period,
            reportAnchorDate = ctrl.anchorDate,
            selectedReportMemberId = ctrl.reportMemberId,
            analyticsReport = report,
            selectedRecapMonth = ctrl.recapMonth,
            availableRecapMonths = availableRecapMonths,
            monthlyRecapReport = recapReport,
            savedMonthlyRecaps = core.monthlyRecaps,
            csvImportState = ctrl.csvImport
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SpendlyUiState(isLoading = true)
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    private fun refreshWidget() {
        runCatching { SpendlySummaryWidgetProvider.requestRefresh(getApplication()) }
    }

    // --- Lock / Auth ---
    fun submitPin(pin: String) {
        val now = System.currentTimeMillis()
        if (pinLockoutUntilMillis.value > now) {
            val secs = ((pinLockoutUntilMillis.value - now) / 1000L).coerceAtLeast(1L)
            pinError.value = "Too many attempts. Try again in ${secs}s."
            return
        }
        viewModelScope.launch {
            if (repository.verifyPin(pin)) {
                failedPinAttempts = 0
                pinLockoutUntilMillis.value = 0L
                pinError.value = null
                hasUnlockedSession.value = true
            } else {
                failedPinAttempts++
                if (failedPinAttempts >= 5) {
                    pinLockoutUntilMillis.value = System.currentTimeMillis() + 30_000L
                    failedPinAttempts = 0
                    pinError.value = "Too many failed attempts. Locked for 30 seconds."
                } else {
                    val left = 5 - failedPinAttempts
                    pinError.value = "Incorrect PIN. $left attempt(s) remaining."
                }
            }
        }
    }

    fun unlockWithBiometric() {
        failedPinAttempts = 0
        pinLockoutUntilMillis.value = 0L
        pinError.value = null
        hasUnlockedSession.value = true
    }

    fun lockAppNow() {
        if (uiState.value.settings.pinLockEnabled) {
            hasUnlockedSession.value = false
        }
    }

    fun onAppBackgrounded() {
        val settings = uiState.value.settings
        if (settings.pinLockEnabled && settings.autoLockOnBackground) {
            hasUnlockedSession.value = false
        }
    }

    // --- Dashboard & Calendar Controls ---
    fun shiftSelectedMonth(delta: Long) {
        selectedMonth.update { it.plusMonths(delta) }
    }

    fun shiftCalendarMonth(delta: Long) {
        selectedCalendarMonth.update { it.plusMonths(delta) }
    }

    fun selectDashboardMember(memberId: Long?) {
        selectedDashboardMemberId.value = memberId
    }

    // --- Transaction Filters ---
    fun updateFilter(transform: (TransactionsFilterState) -> TransactionsFilterState) {
        filterState.update(transform)
    }

    fun clearFilters() {
        filterState.value = TransactionsFilterState()
    }

    // --- Report Controls ---
    fun selectReportPeriod(period: ReportPeriod) {
        reportPeriod.value = period
    }

    fun shiftReportPeriod(delta: Long) {
        reportAnchorDate.update { date ->
            when (reportPeriod.value) {
                ReportPeriod.DAILY -> date.plusDays(delta)
                ReportPeriod.WEEKLY -> date.plusWeeks(delta)
                ReportPeriod.MONTHLY -> date.plusMonths(delta)
                ReportPeriod.YEARLY -> date.plusYears(delta)
            }
        }
    }

    fun selectReportMember(memberId: Long?) {
        selectedReportMemberId.value = memberId
    }

    // --- Monthly Recap Controls ---
    fun selectRecapMonth(month: YearMonth) {
        val currentMonth = YearMonth.now()
        if (!month.isAfter(currentMonth)) {
            selectedRecapMonth.value = month
        }
    }

    fun shiftRecapMonth(delta: Long) {
        val next = selectedRecapMonth.value.plusMonths(delta)
        val currentMonth = YearMonth.now()
        if (!next.isAfter(currentMonth)) {
            selectedRecapMonth.value = next
        }
    }

    // --- CRUD: Transactions ---
    fun saveTransaction(record: TransactionRecord, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repository.saveTransaction(record)
                refreshWidget()
                val settings = repository.settingsFlow.first()
                if (settings.notificationsEnabled) {
                    val smartAlerts = repository.evaluateAllNotifications()
                    if (smartAlerts.isNotEmpty()) {
                        BudgetAlertNotifier.notifySmartAlerts(getApplication(), smartAlerts)
                    }
                }
                BudgetCheckWorker.runImmediateCheck(getApplication())
            }.onSuccess {
                _messages.tryEmit(if (record.id == 0L) "Transaction saved" else "Transaction updated")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit("Failed to save transaction: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            runCatching {
                repository.deleteTransaction(id)
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("Transaction deleted")
            }.onFailure { err ->
                _messages.tryEmit("Delete failed: ${err.localizedMessage}")
            }
        }
    }

    fun deleteSelectedTransactions(ids: Set<Long>, onDone: () -> Unit = {}) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                repository.deleteTransactionsByIds(ids)
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("Deleted ${ids.size} selected transaction(s)")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit("Delete failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    // --- CRUD: Wallets & Transfers ---
    fun saveWallet(wallet: Wallet) {
        viewModelScope.launch {
            runCatching {
                repository.saveWallet(wallet)
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit(if (wallet.id == 0L) "Wallet \"${wallet.name}\" added" else "Wallet updated")
            }.onFailure { err ->
                _messages.tryEmit("Failed to save wallet: ${err.localizedMessage}")
            }
        }
    }

    fun deleteWallet(wallet: Wallet) {
        viewModelScope.launch {
            runCatching {
                repository.deleteWallet(wallet)
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("Wallet removed")
            }.onFailure { err ->
                _messages.tryEmit("Could not delete wallet: ${err.localizedMessage}")
            }
        }
    }

    fun addWalletTransfer(transfer: WalletTransfer) {
        viewModelScope.launch {
            runCatching {
                repository.addWalletTransfer(transfer)
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("Account transfer recorded")
            }.onFailure { err ->
                _messages.tryEmit("Transfer failed: ${err.localizedMessage}")
            }
        }
    }

    fun deleteWalletTransfer(id: Long) {
        viewModelScope.launch {
            runCatching {
                repository.deleteWalletTransfer(id)
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("Transfer deleted")
            }.onFailure { err ->
                _messages.tryEmit("Delete failed: ${err.localizedMessage}")
            }
        }
    }

    // --- CRUD: EMI & Loans ---
    fun saveEmiLoan(loan: EmiLoan) {
        viewModelScope.launch {
            runCatching {
                repository.saveEmiLoan(loan)
            }.onSuccess {
                _messages.tryEmit(if (loan.id == 0L) "EMI loan added" else "EMI loan updated")
            }.onFailure { err ->
                _messages.tryEmit("Failed to save loan: ${err.localizedMessage}")
            }
        }
    }

    fun recordEmiPayment(
        loanId: Long,
        amountMinor: Long,
        paidDateEpochDay: Long,
        isEarlyPrepayment: Boolean,
        walletId: Long?,
        logAsExpenseTransaction: Boolean,
        note: String = ""
    ) {
        viewModelScope.launch {
            runCatching {
                repository.recordEmiPayment(
                    loanId = loanId,
                    amountMinor = amountMinor,
                    paidDateEpochDay = paidDateEpochDay,
                    isEarlyPrepayment = isEarlyPrepayment,
                    walletId = walletId,
                    logAsExpenseTransaction = logAsExpenseTransaction,
                    note = note
                )
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit(if (isEarlyPrepayment) "Early prepayment recorded" else "EMI installment logged")
            }.onFailure { err ->
                _messages.tryEmit("Failed to record payment: ${err.localizedMessage}")
            }
        }
    }

    fun toggleEmiCompleted(loan: EmiLoan, completed: Boolean) {
        viewModelScope.launch {
            runCatching {
                repository.toggleEmiCompleted(loan, completed)
            }
                .onSuccess { _messages.tryEmit(if (completed) "Loan marked completed" else "Loan reopened") }
        }
    }

    fun deleteEmiLoan(loanId: Long) {
        viewModelScope.launch {
            runCatching {
                repository.deleteEmiLoan(loanId)
            }
                .onSuccess { _messages.tryEmit("Loan removed") }
        }
    }

    // --- CRUD: Subscriptions ---
    fun saveSubscription(sub: SubscriptionRecord) {
        viewModelScope.launch {
            runCatching {
                repository.saveSubscription(sub)
            }
                .onSuccess { _messages.tryEmit(if (sub.id == 0L) "Subscription added" else "Subscription updated") }
                .onFailure { err -> _messages.tryEmit("Failed to save subscription: ${err.localizedMessage}") }
        }
    }

    fun paySubscription(sub: SubscriptionRecord, logAsExpense: Boolean = true) {
        viewModelScope.launch {
            runCatching {
                repository.payAndAdvanceSubscription(sub, logAsExpense)
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("${sub.name} renewed & logged")
            }.onFailure { err ->
                _messages.tryEmit("Failed: ${err.localizedMessage}")
            }
        }
    }

    fun deleteSubscription(id: Long) {
        viewModelScope.launch {
            runCatching {
                repository.deleteSubscription(id)
            }
                .onSuccess { _messages.tryEmit("Subscription deleted") }
        }
    }

    // --- CRUD: Recurring Bills ---
    fun saveRecurringBill(bill: RecurringBill) {
        viewModelScope.launch {
            runCatching {
                repository.saveRecurringBill(bill)
            }
                .onSuccess { _messages.tryEmit(if (bill.id == 0L) "Bill added" else "Bill updated") }
                .onFailure { err -> _messages.tryEmit("Failed to save bill: ${err.localizedMessage}") }
        }
    }

    fun payRecurringBill(bill: RecurringBill, logAsExpense: Boolean = true) {
        viewModelScope.launch {
            runCatching {
                repository.payRecurringBill(bill, logAsExpense)
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("${bill.name} marked paid")
            }.onFailure { err ->
                _messages.tryEmit("Failed: ${err.localizedMessage}")
            }
        }
    }

    fun deleteRecurringBill(id: Long) {
        viewModelScope.launch {
            runCatching { repository.deleteRecurringBill(id) }
                .onSuccess { _messages.tryEmit("Bill deleted") }
        }
    }

    // --- CRUD: Debt / Lending & Borrowing ---
    fun saveDebtRecord(debt: DebtRecord) {
        viewModelScope.launch {
            runCatching { repository.saveDebtRecord(debt) }
                .onSuccess { _messages.tryEmit(if (debt.id == 0L) "Record added" else "Record updated") }
                .onFailure { err -> _messages.tryEmit("Failed: ${err.localizedMessage}") }
        }
    }

    fun settleDebtAmount(debt: DebtRecord, amountMinor: Long, logAsTransaction: Boolean = true) {
        viewModelScope.launch {
            runCatching {
                repository.recordDebtSettlement(debt, amountMinor, logAsTransaction)
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("Settlement recorded for ${debt.personName}")
            }.onFailure { err ->
                _messages.tryEmit("Settlement failed: ${err.localizedMessage}")
            }
        }
    }

    fun deleteDebtRecord(id: Long) {
        viewModelScope.launch {
            runCatching { repository.deleteDebtRecord(id) }
                .onSuccess { _messages.tryEmit("Record removed") }
        }
    }

    // --- Split Expense Calculator -> Save Expense + Lent Debts ---
    fun commitSplitExpense(
        title: String,
        totalMinor: Long,
        participants: List<SplitParticipantDraft>,
        equalSplit: Boolean,
        categoryId: Long,
        walletId: Long?,
        memberId: Long
    ) {
        val shares = FinanceCalculators.computeSplitShares(totalMinor, participants, equalSplit)
        if (shares.isEmpty()) return
        val today = DateUtils.todayEpochDay()
        viewModelScope.launch {
            runCatching {
                val selfShare = shares.firstOrNull { it.first.isSelf }?.second ?: 0L
                if (selfShare > 0L) {
                    repository.saveTransaction(
                        TransactionRecord(
                            type = TransactionType.EXPENSE,
                            amountMinor = selfShare,
                            categoryId = categoryId,
                            memberId = memberId,
                            walletId = walletId,
                            paymentMethod = PaymentMethod.OTHER,
                            note = "Split: $title (Your share)",
                            dateEpochDay = today
                        )
                    )
                }
                shares.filter { !it.first.isSelf && it.second > 0L }.forEach { (participant, shareMinor) ->
                    repository.saveDebtRecord(
                        DebtRecord(
                            personName = participant.name.ifBlank { "Friend" },
                            direction = DebtDirection.LENT,
                            totalAmountMinor = shareMinor,
                            note = "Split bill: $title"
                        )
                    )
                }
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("Split saved: your expense & receivable shares logged")
            }.onFailure { err ->
                _messages.tryEmit("Split failed: ${err.localizedMessage}")
            }
        }
    }

    // --- Automated Expense Tracking ---
    fun parseAndIngestManualMessage(sender: String, rawText: String) {
        viewModelScope.launch {
            runCatching {
                repository.ingestAutomatedMessage(
                    sender = sender.ifBlank { "Bank SMS" },
                    rawText = rawText,
                    source = AutoTrackSource.SMS_PARSER,
                    autoApproveIfHighConfidence = false
                )
            }.onSuccess { outcome ->
                val msg = when (outcome) {
                    AutoIngestOutcome.IGNORED_SENSITIVE_OR_IRRELEVANT ->
                        "Message ignored (OTP/PIN security block or no valid debit/credit amount found)."
                    AutoIngestOutcome.DUPLICATE_SKIPPED ->
                        "Duplicate transaction skipped."
                    AutoIngestOutcome.AUTO_APPROVED_SAVED ->
                        "High-confidence transaction saved automatically."
                    AutoIngestOutcome.QUEUED_FOR_CONFIRMATION ->
                        "Transaction detected! Review & approve below."
                }
                _messages.tryEmit(msg)
            }.onFailure { err ->
                _messages.tryEmit("Parse failed: ${err.localizedMessage}")
            }
        }
    }

    fun approvePendingAutoTransaction(
        pending: PendingAutoTransaction,
        categoryId: Long,
        walletId: Long?,
        memberId: Long,
        editedNote: String
    ) {
        viewModelScope.launch {
            runCatching {
                repository.approvePendingTransaction(pending, categoryId, walletId, memberId, editedNote)
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("Transaction confirmed & added to ledger")
            }.onFailure { err ->
                _messages.tryEmit("Approve failed: ${err.localizedMessage}")
            }
        }
    }

    fun dismissPendingAutoTransaction(id: Long) {
        viewModelScope.launch {
            runCatching { repository.dismissPendingTransaction(id) }
                .onSuccess { _messages.tryEmit("Detected item dismissed") }
        }
    }

    // --- CRUD: Categories ---
    fun addCategory(name: String, type: TransactionType, iconKey: String, colorHex: Long) {
        viewModelScope.launch {
            runCatching {
                repository.addCategory(
                    Category(
                        name = name,
                        type = type,
                        iconKey = iconKey,
                        colorHex = colorHex
                    )
                )
            }.onSuccess {
                _messages.tryEmit("Category \"$name\" added")
            }.onFailure { err ->
                _messages.tryEmit("Failed to add category: ${err.localizedMessage}")
            }
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            runCatching {
                repository.deleteCategory(category)
            }.onSuccess {
                _messages.tryEmit("Category removed")
            }.onFailure { err ->
                _messages.tryEmit("Could not delete category: ${err.localizedMessage}")
            }
        }
    }

    // --- CRUD: Family Members ---
    fun addFamilyMember(name: String, relationship: String, colorHex: Long) {
        viewModelScope.launch {
            runCatching {
                repository.addFamilyMember(
                    FamilyMember(
                        name = name,
                        relationship = relationship,
                        avatarColorHex = colorHex
                    )
                )
            }.onSuccess {
                _messages.tryEmit("$name added to family")
            }.onFailure { err ->
                _messages.tryEmit("Failed to add member: ${err.localizedMessage}")
            }
        }
    }

    fun updateFamilyMember(member: FamilyMember) {
        viewModelScope.launch {
            runCatching {
                repository.updateFamilyMember(member)
            }.onSuccess {
                _messages.tryEmit("Member updated")
            }.onFailure { err ->
                _messages.tryEmit("Failed to update member: ${err.localizedMessage}")
            }
        }
    }

    fun deleteFamilyMember(member: FamilyMember) {
        viewModelScope.launch {
            runCatching {
                repository.deleteFamilyMember(member)
            }.onSuccess {
                if (selectedDashboardMemberId.value == member.id) selectedDashboardMemberId.value = null
                if (selectedReportMemberId.value == member.id) selectedReportMemberId.value = null
                _messages.tryEmit("${member.name} removed")
            }.onFailure { err ->
                _messages.tryEmit("Could not remove member: ${err.localizedMessage}")
            }
        }
    }

    // --- CRUD: Budgets ---
    fun saveBudget(monthKey: String, categoryId: Long?, limitMinor: Long) {
        viewModelScope.launch {
            runCatching {
                repository.upsertBudget(monthKey, categoryId, limitMinor)
            }.onSuccess {
                _messages.tryEmit("Budget saved")
            }.onFailure { err ->
                _messages.tryEmit("Failed to save budget: ${err.localizedMessage}")
            }
        }
    }

    fun deleteBudget(budgetId: Long) {
        viewModelScope.launch {
            runCatching {
                repository.deleteBudget(budgetId)
            }.onSuccess {
                _messages.tryEmit("Budget deleted")
            }.onFailure { err ->
                _messages.tryEmit("Delete failed: ${err.localizedMessage}")
            }
        }
    }

    // --- CRUD: Savings Goals ---
    fun saveSavingsGoal(goal: SavingsGoal) {
        viewModelScope.launch {
            runCatching {
                repository.saveSavingsGoal(goal)
            }.onSuccess {
                _messages.tryEmit(if (goal.id == 0L) "Savings goal created" else "Savings goal updated")
            }.onFailure { err ->
                _messages.tryEmit("Failed to save goal: ${err.localizedMessage}")
            }
        }
    }

    fun deleteSavingsGoal(goalId: Long) {
        viewModelScope.launch {
            runCatching {
                repository.deleteSavingsGoal(goalId)
            }.onSuccess {
                _messages.tryEmit("Savings goal removed")
            }.onFailure { err ->
                _messages.tryEmit("Failed to remove goal: ${err.localizedMessage}")
            }
        }
    }

    // --- CSV & Excel Import/Export ---
    fun startCsvPreview(rawCsv: String) {
        viewModelScope.launch {
            runCatching {
                repository.previewCsvImport(rawCsv)
            }.onSuccess { rows ->
                if (rows.isEmpty()) {
                    _messages.tryEmit("No valid transactions found in this CSV.")
                } else {
                    csvImportState.value = CsvImportState(isVisible = true, rows = rows)
                }
            }.onFailure { err ->
                _messages.tryEmit("CSV read failed: ${err.localizedMessage}")
            }
        }
    }

    fun toggleCsvRowSelection(rowIndex: Int) {
        csvImportState.update { state ->
            state.copy(
                rows = state.rows.map {
                    if (it.rowIndex == rowIndex && !it.isDuplicate) it.copy(selected = !it.selected) else it
                }
            )
        }
    }

    fun toggleCsvRowType(rowIndex: Int) {
        csvImportState.update { state ->
            val cats = uiState.value.categories
            state.copy(
                rows = state.rows.map { row ->
                    if (row.rowIndex == rowIndex) {
                        val nextType = if (row.type == TransactionType.EXPENSE) TransactionType.INCOME else TransactionType.EXPENSE
                        val fallbackCat = cats.firstOrNull { it.type == nextType }?.id ?: row.suggestedCategoryId
                        row.copy(type = nextType, suggestedCategoryId = fallbackCat)
                    } else row
                }
            )
        }
    }

    fun dismissCsvImport() {
        csvImportState.value = CsvImportState()
    }

    fun confirmCsvImport(targetMemberId: Long) {
        val rows = csvImportState.value.rows
        viewModelScope.launch {
            runCatching {
                repository.commitCsvImport(rows, targetMemberId)
            }.onSuccess { importedCount ->
                val dupCount = rows.count { it.isDuplicate }
                csvImportState.value = CsvImportState()
                refreshWidget()
                _messages.tryEmit("Imported $importedCount transactions ($dupCount duplicates skipped)")
            }.onFailure { err ->
                _messages.tryEmit("Import failed: ${err.localizedMessage}")
            }
        }
    }

    fun buildCsvExportContent(): String {
        val report = uiState.value.analyticsReport
        val txs = report?.transactions ?: uiState.value.allTransactions
        return CsvProcessor.exportTransactionsToCsv(txs)
    }

    fun buildAllTransactionsCsv(): String {
        return CsvProcessor.exportTransactionsToCsv(uiState.value.allTransactions)
    }

    fun buildIncomeCsv(): String {
        return CsvProcessor.exportIncomeTransactionsToCsv(uiState.value.allTransactions)
    }

    fun buildExpenseCsv(): String {
        return CsvProcessor.exportExpenseTransactionsToCsv(uiState.value.allTransactions)
    }

    fun buildCategoriesCsv(): String {
        val state = uiState.value
        return CsvProcessor.exportCategoriesToCsv(state.categories, state.allTransactions)
    }

    fun buildBudgetsCsv(): String {
        val state = uiState.value
        return CsvProcessor.exportBudgetsToCsv(state.allBudgets, state.categories, state.allTransactions)
    }

    fun buildExcelExportContent(): String? {
        val state = uiState.value
        val report = state.analyticsReport ?: return null
        return ExcelExportGenerator.buildWorkbookXml(
            report = report,
            wallets = state.walletBalances,
            emiOverviews = state.emiOverviews,
            subscriptions = state.subscriptions,
            bills = state.recurringBills,
            currency = state.settings.currency
        )
    }

    fun generateReportPdfCacheFile(aiNarrative: AiReportNarrative? = null): File? {
        val report = uiState.value.analyticsReport ?: return null
        val scopeLabel = uiState.value.selectedReportMemberId?.let { id ->
            uiState.value.members.firstOrNull { it.id == id }?.name
        } ?: "All Family"
        return runCatching {
            pdfReportGenerator.generateToCacheFile(
                report = report,
                currency = uiState.value.settings.currency,
                scopeLabel = scopeLabel,
                aiNarrative = aiNarrative
            )
        }.getOrNull()
    }

    fun writeReportPdfToStream(outputStream: OutputStream, aiNarrative: AiReportNarrative? = null): Boolean {
        val report = uiState.value.analyticsReport ?: return false
        val scopeLabel = uiState.value.selectedReportMemberId?.let { id ->
            uiState.value.members.firstOrNull { it.id == id }?.name
        } ?: "All Family"
        return runCatching {
            pdfReportGenerator.writePdf(
                report = report,
                currency = uiState.value.settings.currency,
                scopeLabel = scopeLabel,
                outputStream = outputStream,
                aiNarrative = aiNarrative
            )
            true
        }.getOrElse { false }
    }

    fun defaultExportConfigForCurrentReport(): ExportFilterConfig {
        val state = uiState.value
        val (startDay, endDay) = when (state.reportPeriod) {
            ReportPeriod.DAILY -> state.reportAnchorDate.toEpochDay() to state.reportAnchorDate.toEpochDay()
            ReportPeriod.WEEKLY -> DateUtils.weekRange(state.reportAnchorDate)
            ReportPeriod.MONTHLY -> DateUtils.monthRange(YearMonth.from(state.reportAnchorDate))
            ReportPeriod.YEARLY -> DateUtils.yearRange(state.reportAnchorDate.year)
        }
        val reportType = when (state.reportPeriod) {
            ReportPeriod.DAILY -> ExportReportType.ALL_TRANSACTIONS
            ReportPeriod.WEEKLY -> ExportReportType.ALL_TRANSACTIONS
            ReportPeriod.MONTHLY -> ExportReportType.MONTHLY_REPORT
            ReportPeriod.YEARLY -> ExportReportType.YEARLY_REPORT
        }
        return ExportFilterConfig(
            reportType = reportType,
            startEpochDay = startDay,
            endEpochDay = endDay,
            memberId = state.selectedReportMemberId
        )
    }

    fun prepareExportReport(config: ExportFilterConfig): PreparedExportReport {
        val state = uiState.value
        return ReportExportEngine.buildPreparedReport(
            allTransactions = state.allTransactions,
            categories = state.categories,
            members = state.members,
            currency = state.settings.currency,
            config = config
        )
    }

    suspend fun writePreparedExportToStream(
        config: ExportFilterConfig,
        format: ExportFormat,
        outputStream: OutputStream,
        aiNarrative: AiReportNarrative? = null
    ): Result<PreparedExportReport> = withContext(Dispatchers.IO) {
        runCatching {
            val state = uiState.value
            val prepared = prepareExportReport(config)
            when (format) {
                ExportFormat.PDF -> {
                    pdfReportGenerator.writePreparedReportPdf(prepared, outputStream, aiNarrative)
                }
                ExportFormat.XLSX -> {
                    ReportExportEngine.writeXlsx(
                        prepared = prepared,
                        outputStream = outputStream,
                        wallets = state.walletBalances,
                        emiOverviews = state.emiOverviews,
                        subscriptions = state.subscriptions,
                        bills = state.recurringBills
                    )
                }
                ExportFormat.CSV -> {
                    outputStream.write(ReportExportEngine.buildCsv(prepared).toByteArray(Charsets.UTF_8))
                    outputStream.flush()
                }
            }
            prepared
        }
    }

    suspend fun generatePreparedExportCacheFile(
        config: ExportFilterConfig,
        format: ExportFormat,
        aiNarrative: AiReportNarrative? = null
    ): Result<Pair<File, PreparedExportReport>> = withContext(Dispatchers.IO) {
        runCatching {
            val state = uiState.value
            val prepared = prepareExportReport(config)
            val file = pdfReportGenerator.generatePreparedReportFile(
                prepared = prepared,
                format = format,
                wallets = state.walletBalances,
                emiOverviews = state.emiOverviews,
                subscriptions = state.subscriptions,
                bills = state.recurringBills,
                aiNarrative = aiNarrative
            )
            file to prepared
        }
    }

    fun generateMonthlyRecapPdfCacheFile(aiAnalysis: AiMonthlyRecapAnalysis?): File? {
        val recap = uiState.value.monthlyRecapReport ?: return null
        return runCatching {
            pdfReportGenerator.generateMonthlyRecapPdfCacheFile(
                recap = recap,
                currency = uiState.value.settings.currency,
                aiAnalysis = aiAnalysis
            )
        }.getOrNull()
    }

    fun writeMonthlyRecapPdfToStream(outputStream: OutputStream, aiAnalysis: AiMonthlyRecapAnalysis?): Boolean {
        val recap = uiState.value.monthlyRecapReport ?: return false
        return runCatching {
            pdfReportGenerator.writeMonthlyRecapPdf(
                recap = recap,
                currency = uiState.value.settings.currency,
                aiAnalysis = aiAnalysis,
                outputStream = outputStream
            )
            true
        }.getOrElse { false }
    }

    fun generateMonthlyRecapImageCacheFile(aiAnalysis: AiMonthlyRecapAnalysis?): File? {
        val recap = uiState.value.monthlyRecapReport ?: return null
        return runCatching {
            RecapShareExporter.generateShareImageToCache(
                context = getApplication(),
                recap = recap,
                currency = uiState.value.settings.currency,
                aiAnalysis = aiAnalysis
            )
        }.getOrNull()
    }

    fun writeMonthlyRecapImageToStream(outputStream: OutputStream, aiAnalysis: AiMonthlyRecapAnalysis?): Boolean {
        val recap = uiState.value.monthlyRecapReport ?: return false
        return runCatching {
            RecapShareExporter.writeShareImageToStream(
                context = getApplication(),
                recap = recap,
                currency = uiState.value.settings.currency,
                aiAnalysis = aiAnalysis,
                outputStream = outputStream
            )
        }.getOrElse { false }
    }

    // --- Backup & Restore ---
    suspend fun createBackupContent(passphrase: String): Result<String> = runCatching {
        repository.exportBackupText(passphrase)
    }

    fun recordBackupOutcome(success: Boolean, message: String) {
        viewModelScope.launch {
            repository.recordBackupOutcome(success, message)
        }
    }

    suspend fun listLocalAutoBackups(): List<File> = repository.listLocalAutoBackups(getApplication())

    suspend fun measureTemporaryCacheBytes(): Long = repository.measureTemporaryCacheBytes(getApplication())

    fun clearTemporaryCache(onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repository.clearTemporaryCache(getApplication())
            }.onSuccess { freedBytes ->
                val kb = (freedBytes / 1024L).coerceAtLeast(0L)
                _messages.tryEmit(
                    if (freedBytes > 0L) "Temporary cache cleared (${kb} KB freed)"
                    else "Temporary cache cleared"
                )
                onDone(freedBytes)
            }.onFailure { err ->
                _messages.tryEmit("Cache clear failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun triggerAutoBackupNow() {
        viewModelScope.launch {
            val file = repository.runAutoLocalBackup(getApplication())
            if (file != null) {
                _messages.tryEmit("Local snapshot saved (${file.name})")
            } else {
                _messages.tryEmit("Local snapshot failed")
            }
        }
    }

    fun restoreBackup(
        rawContent: String,
        passphrase: String,
        replaceExisting: Boolean,
        onComplete: (Result<RestoreSummary>) -> Unit
    ) {
        viewModelScope.launch {
            val result = runCatching {
                repository.restoreBackupText(rawContent, passphrase, replaceExisting)
            }
            result.onSuccess { summary ->
                refreshWidget()
                val dupNote = if (summary.duplicatesSkipped > 0) " (${summary.duplicatesSkipped} duplicate(s) skipped)" else ""
                _messages.tryEmit(
                    "Restored ${summary.transactionsRestored} transaction(s), ${summary.budgetsRestored} budget(s) & ${summary.extrasRestored} other record(s)$dupNote"
                )
            }.onFailure { err ->
                _messages.tryEmit("Restore failed: ${err.localizedMessage ?: "Invalid file or passphrase"}")
            }
            onComplete(result)
        }
    }

    // --- Settings ---
    fun setCurrency(currency: CurrencyOption) {
        viewModelScope.launch {
            repository.setCurrency(currency)
            refreshWidget()
        }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { repository.setTheme(theme) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setAppLanguage(language)
            _messages.tryEmit("Language set to ${language.label}")
        }
    }

    fun setDefaultMonthlyBudget(amountMinor: Long) {
        viewModelScope.launch {
            repository.setDefaultMonthlyBudget(amountMinor)
            _messages.tryEmit("Default monthly budget updated")
        }
    }

    fun setBudgetAlertThreshold(percent: Int) {
        viewModelScope.launch { repository.setBudgetAlertThreshold(percent) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
    }

    fun setNotificationPreferences(prefs: NotificationPreferences) {
        viewModelScope.launch {
            repository.setNotificationPreferences(prefs)
            _messages.tryEmit("Notification preferences updated")
        }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            repository.setPin(pin)
            hasUnlockedSession.value = true
            _messages.tryEmit("App PIN saved")
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            repository.disablePin()
            hasUnlockedSession.value = true
            _messages.tryEmit("App PIN removed")
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setBiometricEnabled(enabled) }
    }

    fun setAutoLockOnBackground(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoLockOnBackground(enabled) }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoBackupEnabled(enabled)
            if (enabled) {
                BudgetCheckWorker.schedulePeriodic(getApplication())
            }
            _messages.tryEmit(if (enabled) "Automatic daily local backup enabled" else "Automatic backup paused")
        }
    }

    fun setAutoTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoTrackingEnabled(enabled)
            _messages.tryEmit(if (enabled) "Automatic expense detection enabled" else "Automatic expense detection paused")
        }
    }

    fun setAutoApproveHighConfidence(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoApproveHighConfidence(enabled) }
    }

    fun setAiEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAiEnabled(enabled)
            _messages.tryEmit(if (enabled) "Spendly AI enabled" else "Spendly AI paused — offline tracking remains active")
        }
    }

    fun setAiConsentGranted(granted: Boolean) {
        viewModelScope.launch {
            repository.setAiConsentGranted(granted)
            _messages.tryEmit(
                if (granted) "Spendly AI consent granted"
                else "Spendly AI data sharing disabled"
            )
        }
    }

    fun setAiLanguage(language: AiLanguage) {
        viewModelScope.launch { repository.setAiLanguage(language) }
    }

    fun acceptPrivacyPolicy(version: String) {
        viewModelScope.launch {
            repository.setPrivacyPolicyAccepted(version)
            _messages.tryEmit("Privacy Policy v$version acknowledged")
        }
    }

    fun withdrawOptionalConsents(onClearAiCache: () -> Unit = {}) {
        viewModelScope.launch {
            repository.setAiConsentGranted(false)
            repository.setAutoTrackingEnabled(false)
            repository.setAutoApproveHighConfidence(false)
            onClearAiCache()
            _messages.tryEmit("All optional data processing consents withdrawn")
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            runCatching {
                repository.clearAllData()
                selectedDashboardMemberId.value = null
                selectedReportMemberId.value = null
                filterState.value = TransactionsFilterState()
                refreshWidget()
            }.onSuccess {
                _messages.tryEmit("All financial records cleared")
            }.onFailure { err ->
                _messages.tryEmit("Failed to clear data: ${err.localizedMessage}")
            }
        }
    }

    fun notifyMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    private fun applyTransactionFilters(
        list: List<TransactionWithDetails>,
        filter: TransactionsFilterState
    ): List<TransactionWithDetails> {
        val today = LocalDate.now()
        val (rangeStart, rangeEnd) = when (filter.dateRangeFilter) {
            DateRangeFilter.ALL -> null to null
            DateRangeFilter.TODAY -> today.toEpochDay() to today.toEpochDay()
            DateRangeFilter.THIS_WEEK -> DateUtils.weekRange(today)
            DateRangeFilter.THIS_MONTH -> DateUtils.monthRange(YearMonth.from(today))
            DateRangeFilter.CUSTOM -> filter.customStartEpochDay to filter.customEndEpochDay
        }

        val query = filter.searchQuery.trim().lowercase()

        return list.filter { item ->
            val tx = item.transaction
            if (filter.typeFilter != null && tx.type != filter.typeFilter) return@filter false
            if (filter.categoryIdFilter != null && tx.categoryId != filter.categoryIdFilter) return@filter false
            if (filter.walletIdFilter != null && item.wallet?.id != filter.walletIdFilter) return@filter false
            if (filter.paymentMethodFilter != null && tx.paymentMethod != filter.paymentMethodFilter) return@filter false
            if (filter.memberIdFilter != null && tx.memberId != filter.memberIdFilter) return@filter false
            if (rangeStart != null && tx.dateEpochDay < rangeStart) return@filter false
            if (rangeEnd != null && tx.dateEpochDay > rangeEnd) return@filter false

            if (query.isNotEmpty()) {
                val catName = item.category?.name?.lowercase().orEmpty()
                val memberName = item.member?.name?.lowercase().orEmpty()
                val walletName = item.wallet?.name?.lowercase().orEmpty()
                val method = tx.paymentMethod.displayName.lowercase()
                val note = tx.note.lowercase()
                val amtStr = (tx.amountMinor / 100).toString()
                val matches = note.contains(query) ||
                    catName.contains(query) ||
                    memberName.contains(query) ||
                    walletName.contains(query) ||
                    method.contains(query) ||
                    amtStr.contains(query)
                if (!matches) return@filter false
            }
            true
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SpendlyApplication
                SpendlyMainViewModel(
                    application = app,
                    repository = app.container.repository,
                    pdfReportGenerator = app.container.pdfReportGenerator
                )
            }
        }
    }
}
