package com.example.domain.util

import com.example.data.ai.FinancialContextBuilder
import com.example.data.preferences.AppSettings
import com.example.domain.model.Budget
import com.example.domain.model.CategoryBreakdown
import com.example.domain.model.DailySpendPoint
import com.example.domain.model.MonthlyCashFlow
import com.example.domain.model.MonthlyFinancialScore
import com.example.domain.model.MonthlyRecapReport
import com.example.domain.model.RecapScorePillar
import com.example.domain.model.SavingsGoal
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

object MonthlyRecapEngine {

    /**
     * Returns completed months (< currentMonth) that have ledger history, plus the most recent
     * completed month so the Monthly Recap hub always has a clean completed-month starting point.
     * Never includes the current incomplete month as an auto-completed recap.
     */
    fun availableCompletedMonths(
        allTransactions: List<TransactionWithDetails>,
        currentMonth: YearMonth = YearMonth.now()
    ): List<YearMonth> {
        val txMonths = allTransactions
            .map { YearMonth.from(LocalDate.ofEpochDay(it.transaction.dateEpochDay)) }
            .filter { it.isBefore(currentMonth) }
            .toMutableSet()

        val lastCompleted = currentMonth.minusMonths(1)
        txMonths.add(lastCompleted)

        // Include up to 12 recent completed months if there are older transactions, or consecutive months
        return txMonths.sortedDescending()
    }

    fun buildMonthlyRecap(
        targetMonth: YearMonth,
        allTransactions: List<TransactionWithDetails>,
        budgets: List<Budget>,
        savingsGoals: List<SavingsGoal>,
        settings: AppSettings,
        currentMonth: YearMonth = YearMonth.now()
    ): MonthlyRecapReport {
        val isCompleted = targetMonth.isBefore(currentMonth)
        val monthKey = DateUtils.monthKey(targetMonth)
        val monthLabel = DateUtils.formatMonthYear(targetMonth)
        val currency = settings.currency

        val (curStart, curEnd) = DateUtils.monthRange(targetMonth)
        val curTxs = allTransactions.filter { it.transaction.dateEpochDay in curStart..curEnd }

        val prevMonth = targetMonth.minusMonths(1)
        val (prevStart, prevEnd) = DateUtils.monthRange(prevMonth)
        val prevTxs = allTransactions.filter { it.transaction.dateEpochDay in prevStart..prevEnd }

        val totalIncome = curTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
        val totalExpense = curTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
        val netSavings = totalIncome - totalExpense
        val savingsRate = if (totalIncome > 0L) {
            ((netSavings.toDouble() / totalIncome.toDouble()) * 100.0).toFloat()
        } else 0f

        val prevIncome = prevTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
        val prevExpense = prevTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
        val prevSavings = prevIncome - prevExpense

        val expenseDelta = totalExpense - prevExpense
        val expenseDeltaPct = if (prevExpense > 0L) {
            (((totalExpense - prevExpense).toDouble() / prevExpense.toDouble()) * 100.0).toFloat()
        } else null

        val incomeDelta = totalIncome - prevIncome
        val incomeDeltaPct = if (prevIncome > 0L) {
            (((totalIncome - prevIncome).toDouble() / prevIncome.toDouble()) * 100.0).toFloat()
        } else null

        // Budget calculation for targetMonth
        val monthBudgets = budgets.filter { it.monthKey == monthKey }
        val explicitOverall = monthBudgets.firstOrNull { it.categoryId == null }
        val effectiveBudgetLimit = explicitOverall?.limitMinor
            ?: settings.defaultMonthlyBudgetMinor.takeIf { it > 0L }

        val budgetUsagePct = effectiveBudgetLimit?.takeIf { it > 0L }?.let { limit ->
            ((totalExpense.toDouble() / limit.toDouble()) * 100.0).toFloat()
        }
        val budgetRemaining = effectiveBudgetLimit?.let { it - totalExpense }

        val categoryBreakdowns: List<CategoryBreakdown> =
            AnalyticsEngine.computeCategoryBreakdown(curTxs, TransactionType.EXPENSE)
        val highestCategory = categoryBreakdowns.firstOrNull()

        val largestExpense = curTxs
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .maxByOrNull { it.transaction.amountMinor }

        val daysInMonth = targetMonth.lengthOfMonth()
        val dailySeries = (1..daysInMonth).map { day ->
            val epoch = targetMonth.atDay(day).toEpochDay()
            val dayTxs = curTxs.filter { it.transaction.dateEpochDay == epoch }
            DailySpendPoint(
                dayOfMonth = day,
                epochDay = epoch,
                expenseMinor = dayTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor },
                incomeMinor = dayTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
            )
        }

        // 6-month trend ending at targetMonth
        val sixMonthTrend = (5L downTo 0L).map { offset ->
            val ym = targetMonth.minusMonths(offset)
            val (s, e) = DateUtils.monthRange(ym)
            val mTxs = allTransactions.filter { it.transaction.dateEpochDay in s..e }
            val inc = mTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
            val exp = mTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
            MonthlyCashFlow(
                monthKey = DateUtils.monthKey(ym),
                shortLabel = ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                incomeMinor = inc,
                expenseMinor = exp,
                netMinor = inc - exp
            )
        }

        val score = calculateFinancialScore(
            monthExpenses = curTxs.filter { it.transaction.type == TransactionType.EXPENSE },
            totalIncomeMinor = totalIncome,
            totalExpenseMinor = totalExpense,
            netSavingsMinor = netSavings,
            budgetLimitMinor = effectiveBudgetLimit,
            savingsGoals = savingsGoals
        )

        val prevCategoryTotals = prevTxs
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .groupBy { it.transaction.categoryId }
            .mapValues { (_, items) -> items.sumOf { it.transaction.amountMinor } }

        val promptContext = buildString {
            appendLine("=== VERIFIED SPENDLY MONTHLY RECAP DATA ===")
            appendLine("Recap Month: $monthLabel ($monthKey) | Completed Month: $isCompleted")
            appendLine("Currency: ${currency.code} (${currency.symbol})")
            appendLine("Total Transactions: ${curTxs.size}")
            appendLine("Total Income: ${MoneyFormatter.format(totalIncome, currency)}")
            appendLine("Total Expenses: ${MoneyFormatter.format(totalExpense, currency)}")
            appendLine("Net Savings: ${MoneyFormatter.format(netSavings, currency)} (Savings Rate: ${savingsRate.roundToInt()}%)")
            if (effectiveBudgetLimit != null) {
                appendLine(
                    "Monthly Budget Limit: ${MoneyFormatter.format(effectiveBudgetLimit, currency)} | " +
                        "Usage: ${budgetUsagePct?.roundToInt() ?: 0}% | " +
                        "Remaining: ${MoneyFormatter.format(budgetRemaining ?: 0L, currency)}"
                )
            } else {
                appendLine("Monthly Budget Limit: Not configured for this month")
            }
            appendLine()
            appendLine("PREVIOUS MONTH COMPARISON (${DateUtils.formatMonthYear(prevMonth)}):")
            appendLine("- Prev Income: ${MoneyFormatter.format(prevIncome, currency)}")
            appendLine("- Prev Expenses: ${MoneyFormatter.format(prevExpense, currency)}")
            appendLine("- Prev Net Savings: ${MoneyFormatter.format(prevSavings, currency)}")
            appendLine(
                "- Expense Change: ${MoneyFormatter.format(expenseDelta, currency)}" +
                    (expenseDeltaPct?.let { " (${it.roundToInt()}%)" } ?: " (no prior baseline)")
            )
            appendLine()
            appendLine("HIGHLIGHTS:")
            appendLine(
                "- Highest Spending Category: " +
                    (highestCategory?.let { "${it.category.name} — ${MoneyFormatter.format(it.totalMinor, currency)} (${it.percentage.roundToInt()}%)" }
                        ?: "None")
            )
            appendLine(
                "- Largest Single Expense: " +
                    (largestExpense?.let {
                        val note = FinancialContextBuilder.sanitizeText(it.transaction.note).ifBlank { "No note" }
                        "${MoneyFormatter.format(it.transaction.amountMinor, currency)} in ${it.category?.name ?: "Other"} on ${DateUtils.formatFullDate(it.transaction.dateEpochDay)} ($note)"
                    } ?: "None")
            )
            appendLine()
            appendLine("CATEGORY BREAKDOWN:")
            if (categoryBreakdowns.isEmpty()) {
                appendLine("- No expenses logged in $monthLabel.")
            } else {
                categoryBreakdowns.forEach { cat ->
                    val prevCat = prevCategoryTotals[cat.category.id] ?: 0L
                    appendLine(
                        "- ${cat.category.name}: ${MoneyFormatter.format(cat.totalMinor, currency)} (${cat.percentage.roundToInt()}%, ${cat.transactionCount} entries; prior month: ${MoneyFormatter.format(prevCat, currency)})"
                    )
                }
            }
            appendLine()
            appendLine("TRANSPARENT FINANCIAL SCORE: ${score.totalScore}/100 (${score.gradeLabel})")
            score.pillars.forEach { p ->
                appendLine("- ${p.title}: ${p.points}/${p.maxPoints} — ${p.explanation}")
            }
        }

        return MonthlyRecapReport(
            month = targetMonth,
            monthKey = monthKey,
            monthLabel = monthLabel,
            isCompletedMonth = isCompleted,
            transactionCount = curTxs.size,
            totalIncomeMinor = totalIncome,
            totalExpenseMinor = totalExpense,
            netSavingsMinor = netSavings,
            savingsRatePercent = savingsRate,
            budgetLimitMinor = effectiveBudgetLimit,
            budgetUsagePercent = budgetUsagePct,
            budgetRemainingMinor = budgetRemaining,
            previousMonthIncomeMinor = prevIncome,
            previousMonthExpenseMinor = prevExpense,
            previousMonthSavingsMinor = prevSavings,
            expenseDeltaMinor = expenseDelta,
            expenseDeltaPercent = expenseDeltaPct,
            incomeDeltaMinor = incomeDelta,
            incomeDeltaPercent = incomeDeltaPct,
            highestSpendingCategory = highestCategory,
            largestExpenseTransaction = largestExpense,
            categoryBreakdowns = categoryBreakdowns,
            dailySeries = dailySeries,
            sixMonthTrend = sixMonthTrend,
            financialScore = score,
            promptContextText = promptContext
        )
    }

    /**
     * Transparent 0–100 score using 4 ratio-based pillars (25 points each).
     * Never penalizes or rewards raw income size or absolute spending volume alone.
     */
    fun calculateFinancialScore(
        monthExpenses: List<TransactionWithDetails>,
        totalIncomeMinor: Long,
        totalExpenseMinor: Long,
        netSavingsMinor: Long,
        budgetLimitMinor: Long?,
        savingsGoals: List<SavingsGoal>
    ): MonthlyFinancialScore {
        // 1. Budget Adherence (0-25)
        val budgetPillar = if (budgetLimitMinor != null && budgetLimitMinor > 0L) {
            val usageRatio = totalExpenseMinor.toDouble() / budgetLimitMinor.toDouble()
            val pts = when {
                usageRatio <= 0.85 -> 25
                usageRatio <= 1.00 -> 21 + ((1.00 - usageRatio) / 0.15 * 4.0).roundToInt()
                usageRatio <= 1.15 -> 14 + ((1.15 - usageRatio) / 0.15 * 6.0).roundToInt()
                usageRatio <= 1.35 -> 7 + ((1.35 - usageRatio) / 0.20 * 6.0).roundToInt()
                else -> 4
            }.coerceIn(0, 25)
            val pct = (usageRatio * 100.0).roundToInt()
            val desc = if (usageRatio <= 1.0) {
                "Used $pct% of your planned monthly budget."
            } else {
                "Spent $pct% of budget (${pct - 100}% over limit)."
            }
            RecapScorePillar("Budget Adherence", pts, 25, desc)
        } else {
            RecapScorePillar(
                title = "Budget Adherence",
                points = 14,
                maxPoints = 25,
                explanation = "Neutral baseline (no monthly budget limit set yet)."
            )
        }

        // 2. Savings Progress (0-25) — strictly ratio-based, independent of income size
        val savingsPillar = if (totalIncomeMinor > 0L) {
            val ratePct = (netSavingsMinor.toDouble() / totalIncomeMinor.toDouble()) * 100.0
            val pts = when {
                ratePct >= 25.0 -> 25
                ratePct >= 15.0 -> 20 + (((ratePct - 15.0) / 10.0) * 4.0).roundToInt()
                ratePct >= 5.0 -> 14 + (((ratePct - 5.0) / 10.0) * 5.0).roundToInt()
                ratePct >= 0.0 -> 10 + ((ratePct / 5.0) * 3.0).roundToInt()
                ratePct >= -20.0 -> 5 + (((ratePct + 20.0) / 20.0) * 4.0).roundToInt()
                else -> 2
            }.coerceIn(0, 25)
            val desc = if (netSavingsMinor >= 0L) {
                "Saved ${ratePct.roundToInt()}% of recorded monthly income."
            } else {
                "Expenses exceeded income by ${(-ratePct).roundToInt()}% this month."
            }
            RecapScorePillar("Savings Progress", pts, 25, desc)
        } else {
            RecapScorePillar(
                title = "Savings Progress",
                points = if (totalExpenseMinor == 0L) 13 else 12,
                maxPoints = 25,
                explanation = "Neutral baseline (no income recorded in this month)."
            )
        }

        // 3. Spending Consistency (0-25) — measures normalized daily concentration / volatility
        val consistencyPillar = if (monthExpenses.size >= 3 && totalExpenseMinor > 0L) {
            val dailyTotals = monthExpenses
                .groupBy { it.transaction.dateEpochDay }
                .values
                .map { dayList -> dayList.sumOf { it.transaction.amountMinor }.toDouble() }
            val mean = dailyTotals.average()
            val maxDay = dailyTotals.maxOrNull() ?: mean
            val peakShare = maxDay / totalExpenseMinor.toDouble()
            val variance = dailyTotals.map { (it - mean) * (it - mean) }.average()
            val cv = if (mean > 0.0) sqrt(variance) / mean else 0.0

            val pts = when {
                dailyTotals.size >= 4 && peakShare <= 0.35 && cv <= 0.9 -> 25
                peakShare <= 0.45 && cv <= 1.25 -> 20
                peakShare <= 0.60 && cv <= 1.6 -> 15
                peakShare <= 0.75 -> 11
                else -> 7
            }.coerceIn(0, 25)

            val peakPct = (peakShare * 100.0).roundToInt()
            val desc = if (peakShare <= 0.45) {
                "Steady pace across ${dailyTotals.size} spending days (top day = $peakPct% of spend)."
            } else {
                "Concentrated spending: ${peakPct}% occurred on a single peak day."
            }
            RecapScorePillar("Spending Consistency", pts, 25, desc)
        } else {
            RecapScorePillar(
                title = "Spending Consistency",
                points = 15,
                maxPoints = 25,
                explanation = "Neutral baseline (fewer than 3 expense entries to measure consistency)."
            )
        }

        // 4. Financial Goal Progress (0-25) — evaluates active goals & target pacing
        val goalPillar = if (savingsGoals.isNotEmpty()) {
            val avgCompletion = savingsGoals
                .filter { it.targetMinor > 0L }
                .map { (it.savedMinor.toDouble() / it.targetMinor.toDouble()).coerceIn(0.0, 1.0) }
                .ifEmpty { listOf(0.0) }
                .average()
            val totalMonthlyNeed = savingsGoals.sumOf { it.monthlyTargetMinor.coerceAtLeast(0L) }
            val paceMetBonus = when {
                totalMonthlyNeed > 0L && netSavingsMinor >= totalMonthlyNeed -> 6
                netSavingsMinor > 0L -> 3
                else -> 0
            }
            val baseFromCompletion = (8.0 + avgCompletion * 11.0).roundToInt()
            val pts = (baseFromCompletion + paceMetBonus).coerceIn(6, 25)
            val avgPct = (avgCompletion * 100.0).roundToInt()
            val desc = "${savingsGoals.size} active goal(s) averaging $avgPct% completion" +
                if (paceMetBonus >= 6) " and monthly saving target met." else "."
            RecapScorePillar("Financial Goal Progress", pts, 25, desc)
        } else {
            val pts = if (netSavingsMinor > 0L) 15 else 12
            RecapScorePillar(
                title = "Financial Goal Progress",
                points = pts,
                maxPoints = 25,
                explanation = "Baseline score (create a Savings Goal in Spendly AI to track up to 25 pts)."
            )
        }

        val pillars = listOf(budgetPillar, savingsPillar, consistencyPillar, goalPillar)
        val totalScore = pillars.sumOf { it.points }.coerceIn(0, 100)
        val grade = when {
            totalScore >= 85 -> "Excellent"
            totalScore >= 70 -> "Strong"
            totalScore >= 55 -> "Steady"
            totalScore >= 40 -> "Needs Focus"
            else -> "At Risk"
        }

        return MonthlyFinancialScore(
            totalScore = totalScore,
            gradeLabel = grade,
            pillars = pillars,
            summaryExplanation = "Calculated from Budget Adherence, Savings Rate %, Spending Consistency, and Goal Progress (never income size alone)."
        )
    }
}
