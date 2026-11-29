package com.example.domain.util

import com.example.domain.model.AnalyticsReport
import com.example.domain.model.Budget
import com.example.domain.model.BudgetAlertStatus
import com.example.domain.model.BudgetStatus
import com.example.domain.model.Category
import com.example.domain.model.CategoryBreakdown
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DailySpendPoint
import com.example.domain.model.DashboardSummary
import com.example.domain.model.FamilyMember
import com.example.domain.model.MemberSummary
import com.example.domain.model.MonthlyCashFlow
import com.example.domain.model.ReportPeriod
import com.example.domain.model.SpendingInsight
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

object AnalyticsEngine {

    fun buildDashboardSummary(
        allTransactions: List<TransactionWithDetails>,
        budgetsForMonth: List<Budget>,
        categories: List<Category>,
        selectedMonth: YearMonth,
        selectedMemberId: Long?,
        alertThresholdPercent: Int,
        defaultMonthlyBudgetMinor: Long
    ): DashboardSummary {
        val memberFiltered = if (selectedMemberId == null) {
            allTransactions
        } else {
            allTransactions.filter { it.transaction.memberId == selectedMemberId }
        }

        val allTimeIncome = memberFiltered
            .filter { it.transaction.type == TransactionType.INCOME }
            .sumOf { it.transaction.amountMinor }
        val allTimeExpense = memberFiltered
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .sumOf { it.transaction.amountMinor }
        val allTimeBalance = allTimeIncome - allTimeExpense

        val (startDay, endDay) = DateUtils.monthRange(selectedMonth)
        val monthTransactions = memberFiltered.filter {
            it.transaction.dateEpochDay in startDay..endDay
        }

        val monthIncome = monthTransactions
            .filter { it.transaction.type == TransactionType.INCOME }
            .sumOf { it.transaction.amountMinor }
        val monthExpense = monthTransactions
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .sumOf { it.transaction.amountMinor }
        val monthSavings = monthIncome - monthExpense
        val savingsRate = if (monthIncome > 0L) {
            ((monthSavings.toDouble() / monthIncome.toDouble()) * 100.0).toFloat()
        } else 0f

        // Overall month budget (use explicit budget row, or fallback to default setting if > 0)
        val explicitOverall = budgetsForMonth.firstOrNull { it.categoryId == null }
        val effectiveOverallBudget = explicitOverall ?: if (defaultMonthlyBudgetMinor > 0L) {
            Budget(
                id = 0,
                monthKey = DateUtils.monthKey(selectedMonth),
                categoryId = null,
                limitMinor = defaultMonthlyBudgetMinor
            )
        } else null

        // Note: budgets track total month expenses across selected scope
        val overallBudgetStatus = effectiveOverallBudget?.let { budget ->
            computeBudgetStatus(
                budget = budget,
                category = null,
                spentMinor = monthExpense,
                thresholdPercent = alertThresholdPercent
            )
        }

        val categoryMap = categories.associateBy { it.id }
        val categoryBudgets = budgetsForMonth
            .filter { it.categoryId != null }
            .mapNotNull { budget ->
                val cat = categoryMap[budget.categoryId] ?: return@mapNotNull null
                val spent = monthTransactions
                    .filter { it.transaction.type == TransactionType.EXPENSE && it.transaction.categoryId == cat.id }
                    .sumOf { it.transaction.amountMinor }
                computeBudgetStatus(
                    budget = budget,
                    category = cat,
                    spentMinor = spent,
                    thresholdPercent = alertThresholdPercent
                )
            }
            .sortedByDescending { it.progressRatio }

        val daysInMonth = selectedMonth.lengthOfMonth()
        val dailySeries = (1..daysInMonth).map { day ->
            val date = selectedMonth.atDay(day)
            val epoch = date.toEpochDay()
            val dayTxs = monthTransactions.filter { it.transaction.dateEpochDay == epoch }
            DailySpendPoint(
                dayOfMonth = day,
                epochDay = epoch,
                expenseMinor = dayTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor },
                incomeMinor = dayTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
            )
        }

        val breakdown = computeCategoryBreakdown(monthTransactions, TransactionType.EXPENSE)

        return DashboardSummary(
            allTimeBalanceMinor = allTimeBalance,
            monthIncomeMinor = monthIncome,
            monthExpenseMinor = monthExpense,
            monthSavingsMinor = monthSavings,
            savingsRatePercent = savingsRate,
            overallBudgetStatus = overallBudgetStatus,
            categoryBudgets = categoryBudgets,
            dailySeries = dailySeries,
            categoryBreakdown = breakdown,
            recentTransactions = memberFiltered.sortedWith(
                compareByDescending<TransactionWithDetails> { it.transaction.dateEpochDay }
                    .thenByDescending { it.transaction.createdAt }
            ).take(6)
        )
    }

    fun computeBudgetStatus(
        budget: Budget,
        category: Category?,
        spentMinor: Long,
        thresholdPercent: Int
    ): BudgetStatus {
        val ratio = if (budget.limitMinor > 0L) {
            spentMinor.toFloat() / budget.limitMinor.toFloat()
        } else 0f
        val thresholdRatio = thresholdPercent / 100f
        val alertStatus = when {
            ratio >= 1.0f -> BudgetAlertStatus.EXCEEDED
            ratio >= thresholdRatio -> BudgetAlertStatus.APPROACHING
            else -> BudgetAlertStatus.SAFE
        }
        return BudgetStatus(
            budget = budget,
            category = category,
            spentMinor = spentMinor,
            remainingMinor = budget.limitMinor - spentMinor,
            progressRatio = ratio,
            status = alertStatus
        )
    }

    fun computeCategoryBreakdown(
        transactions: List<TransactionWithDetails>,
        type: TransactionType
    ): List<CategoryBreakdown> {
        val filtered = transactions.filter { it.transaction.type == type }
        val total = filtered.sumOf { it.transaction.amountMinor }
        if (total <= 0L) return emptyList()

        return filtered
            .groupBy { it.category }
            .mapNotNull { (cat, list) ->
                val category = cat ?: return@mapNotNull null
                val catTotal = list.sumOf { it.transaction.amountMinor }
                CategoryBreakdown(
                    category = category,
                    totalMinor = catTotal,
                    percentage = (catTotal.toFloat() / total.toFloat()) * 100f,
                    transactionCount = list.size
                )
            }
            .sortedByDescending { it.totalMinor }
    }

    fun buildReport(
        allTransactions: List<TransactionWithDetails>,
        members: List<FamilyMember>,
        period: ReportPeriod,
        anchorDate: LocalDate,
        selectedMemberId: Long?,
        currency: CurrencyOption
    ): AnalyticsReport {
        val memberFiltered = if (selectedMemberId == null) {
            allTransactions
        } else {
            allTransactions.filter { it.transaction.memberId == selectedMemberId }
        }

        val (startDay, endDay, periodLabel) = when (period) {
            ReportPeriod.DAILY -> {
                val day = anchorDate.toEpochDay()
                Triple(day, day, DateUtils.formatFullDate(day))
            }
            ReportPeriod.WEEKLY -> {
                val (s, e) = DateUtils.weekRange(anchorDate)
                Triple(s, e, "${DateUtils.formatCompactDate(s)} – ${DateUtils.formatCompactDate(e)}")
            }
            ReportPeriod.MONTHLY -> {
                val ym = YearMonth.from(anchorDate)
                val (s, e) = DateUtils.monthRange(ym)
                Triple(s, e, DateUtils.formatMonthYear(ym))
            }
            ReportPeriod.YEARLY -> {
                val (s, e) = DateUtils.yearRange(anchorDate.year)
                Triple(s, e, anchorDate.year.toString())
            }
        }

        val periodTxs = memberFiltered
            .filter { it.transaction.dateEpochDay in startDay..endDay }
            .sortedWith(
                compareByDescending<TransactionWithDetails> { it.transaction.dateEpochDay }
                    .thenByDescending { it.transaction.createdAt }
            )

        val income = periodTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
        val expense = periodTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
        val netSavings = income - expense
        val savingsRate = if (income > 0L) ((netSavings.toDouble() / income.toDouble()) * 100.0).toFloat() else 0f

        val breakdowns = computeCategoryBreakdown(periodTxs, TransactionType.EXPENSE)

        // 6-month trend anchored at anchorDate's month
        val anchorYm = YearMonth.from(anchorDate)
        val sixMonthCashFlow = (5 downTo 0).map { offset ->
            val ym = anchorYm.minusMonths(offset.toLong())
            val (s, e) = DateUtils.monthRange(ym)
            val mTxs = memberFiltered.filter { it.transaction.dateEpochDay in s..e }
            val mInc = mTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
            val mExp = mTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
            MonthlyCashFlow(
                monthKey = DateUtils.monthKey(ym),
                shortLabel = DateUtils.formatShortMonth(ym),
                incomeMinor = mInc,
                expenseMinor = mExp,
                netMinor = mInc - mExp
            )
        }

        // Member breakdown (always uses allTransactions in the period so family comparison is complete)
        val allPeriodTxs = allTransactions.filter { it.transaction.dateEpochDay in startDay..endDay }
        val totalFamilyExpense = allPeriodTxs
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .sumOf { it.transaction.amountMinor }

        val memberSummaries = members.map { member ->
            val txs = allPeriodTxs.filter { it.transaction.memberId == member.id }
            val mInc = txs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
            val mExp = txs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
            val share = if (totalFamilyExpense > 0L) (mExp.toFloat() / totalFamilyExpense.toFloat()) * 100f else 0f
            MemberSummary(
                member = member,
                incomeMinor = mInc,
                expenseMinor = mExp,
                netMinor = mInc - mExp,
                transactionCount = txs.size,
                expenseShare = share
            )
        }.sortedByDescending { it.expenseMinor }

        val insights = generateRuleBasedInsights(
            periodTxs = periodTxs,
            allTransactions = memberFiltered,
            anchorDate = anchorDate,
            period = period,
            income = income,
            expense = expense,
            breakdowns = breakdowns,
            currency = currency
        )

        return AnalyticsReport(
            periodLabel = periodLabel,
            incomeMinor = income,
            expenseMinor = expense,
            netSavingsMinor = netSavings,
            savingsRatePercent = savingsRate,
            transactionCount = periodTxs.size,
            categoryBreakdowns = breakdowns,
            sixMonthCashFlow = sixMonthCashFlow,
            memberSummaries = memberSummaries,
            insights = insights,
            transactions = periodTxs
        )
    }

    private fun generateRuleBasedInsights(
        periodTxs: List<TransactionWithDetails>,
        allTransactions: List<TransactionWithDetails>,
        anchorDate: LocalDate,
        period: ReportPeriod,
        income: Long,
        expense: Long,
        breakdowns: List<CategoryBreakdown>,
        currency: CurrencyOption
    ): List<SpendingInsight> {
        val insights = mutableListOf<SpendingInsight>()
        if (periodTxs.isEmpty()) {
            insights += SpendingInsight(
                title = "No activity recorded yet",
                detail = "Add income or expense entries for this period to generate local deterministic insights."
            )
            return insights
        }

        // 1. Top category
        breakdowns.firstOrNull()?.let { top ->
            insights += SpendingInsight(
                title = "Top Spending Category",
                detail = "${top.category.name} accounts for ${top.percentage.roundToInt()}% (${MoneyFormatter.format(top.totalMinor, currency)}) of expenses in this period."
            )
        }

        // 2. Savings rate check
        if (income > 0L) {
            val rate = ((income - expense).toDouble() / income.toDouble()) * 100.0
            when {
                rate >= 30.0 -> insights += SpendingInsight(
                    title = "Strong Savings Rate",
                    detail = "You saved ${rate.roundToInt()}% of income in this period (${MoneyFormatter.format(income - expense, currency)})."
                )
                rate < 0.0 -> insights += SpendingInsight(
                    title = "Expenses Exceed Income",
                    detail = "Spending is ${MoneyFormatter.format(expense - income, currency)} higher than recorded income.",
                    isWarning = true
                )
                else -> insights += SpendingInsight(
                    title = "Moderate Savings",
                    detail = "Savings stand at ${rate.roundToInt()}% of income. Aiming for 20%+ builds a stronger buffer."
                )
            }
        }

        // 3. Heaviest weekday
        val expenseTxs = periodTxs.filter { it.transaction.type == TransactionType.EXPENSE }
        if (expenseTxs.size >= 3) {
            val heaviestDay = expenseTxs
                .groupBy { LocalDate.ofEpochDay(it.transaction.dateEpochDay).dayOfWeek }
                .maxByOrNull { (_, list) -> list.sumOf { it.transaction.amountMinor } }
            heaviestDay?.let { (dow, list) ->
                val dayName = dow.getDisplayName(TextStyle.FULL, Locale.getDefault())
                insights += SpendingInsight(
                    title = "Peak Spending Day",
                    detail = "Most expenses occurred on ${dayName}s (${MoneyFormatter.format(list.sumOf { it.transaction.amountMinor }, currency)} across ${list.size} entries)."
                )
            }
        }

        // 4. Month-over-month comparison when viewing monthly
        if (period == ReportPeriod.MONTHLY) {
            val prevYm = YearMonth.from(anchorDate).minusMonths(1)
            val (ps, pe) = DateUtils.monthRange(prevYm)
            val prevExpense = allTransactions
                .filter { it.transaction.type == TransactionType.EXPENSE && it.transaction.dateEpochDay in ps..pe }
                .sumOf { it.transaction.amountMinor }
            if (prevExpense > 0L && expense > 0L) {
                val deltaPct = (((expense - prevExpense).toDouble() / prevExpense.toDouble()) * 100.0).roundToInt()
                if (deltaPct > 15) {
                    insights += SpendingInsight(
                        title = "Spending Up vs Last Month",
                        detail = "Expenses are $deltaPct% higher than ${DateUtils.formatMonthYear(prevYm)}.",
                        isWarning = true
                    )
                } else if (deltaPct < -10) {
                    insights += SpendingInsight(
                        title = "Spending Down vs Last Month",
                        detail = "Great discipline — expenses dropped ${-deltaPct}% compared to ${DateUtils.formatMonthYear(prevYm)}."
                    )
                }
            }
        }

        return insights
    }
}
