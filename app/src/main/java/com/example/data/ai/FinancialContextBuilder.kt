package com.example.data.ai

import com.example.data.preferences.AppSettings
import com.example.domain.model.AnalyticsReport
import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FamilyMember
import com.example.domain.model.PaymentMethod
import com.example.domain.model.SavingsGoal
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.util.AnalyticsEngine
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt

data class RecurringCandidate(
    val label: String,
    val categoryName: String,
    val averageMinor: Long,
    val occurrences: Int
)

data class UnusualSpendAlert(
    val categoryName: String,
    val currentMinor: Long,
    val previousMinor: Long,
    val increasePercent: Int
)

data class FinancialSnapshotSummary(
    val promptText: String,
    val healthScoreLabel: String,
    val currentMonthIncomeMinor: Long,
    val currentMonthExpenseMinor: Long,
    val currentMonthSavingsMinor: Long,
    val previousMonthExpenseMinor: Long,
    val highestCategoryName: String?,
    val highestCategoryMinor: Long,
    val recurringCandidates: List<RecurringCandidate>,
    val unusualSpends: List<UnusualSpendAlert>,
    val categoryCurrentSpendMap: Map<Long, Long>
)

object FinancialContextBuilder {

    private val sensitivePattern = Regex(
        """\b(?:\d[ -]?){12,19}\b|(?i)(pin|otp|password|cvv|mpin|upi\s*pin)\s*[:=]?\s*\d{3,8}"""
    )

    fun sanitizeText(input: String): String {
        val trimmed = input.trim().take(180)
        return sensitivePattern.replace(trimmed, "[REDACTED]")
    }

    fun buildSnapshot(
        allTransactions: List<TransactionWithDetails>,
        budgets: List<Budget>,
        categories: List<Category>,
        members: List<FamilyMember>,
        savingsGoals: List<SavingsGoal>,
        settings: AppSettings,
        selectedMonth: YearMonth = YearMonth.now(),
        today: LocalDate = LocalDate.now()
    ): FinancialSnapshotSummary {
        val currency = settings.currency
        val prevMonth = selectedMonth.minusMonths(1)
        val currentMonthKey = DateUtils.monthKey(selectedMonth)
        val prevMonthKey = DateUtils.monthKey(prevMonth)

        val (curStart, curEnd) = DateUtils.monthRange(selectedMonth)
        val (prevStart, prevEnd) = DateUtils.monthRange(prevMonth)
        val todayEpoch = today.toEpochDay()
        val weekStart = today.minusDays(6).toEpochDay()
        val priorWeekStart = today.minusDays(13).toEpochDay()
        val priorWeekEnd = today.minusDays(7).toEpochDay()

        val curTxs = allTransactions.filter { it.transaction.dateEpochDay in curStart..curEnd }
        val prevTxs = allTransactions.filter { it.transaction.dateEpochDay in prevStart..prevEnd }

        val allIncome = allTransactions.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
        val allExpense = allTransactions.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
        val netBalance = allIncome - allExpense

        val curIncome = curTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
        val curExpense = curTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
        val curSavings = curIncome - curExpense
        val curSavingsRate = if (curIncome > 0L) ((curSavings.toDouble() / curIncome) * 100.0).roundToInt() else 0

        val prevIncome = prevTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
        val prevExpense = prevTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }

        val todayExpense = allTransactions
            .filter { it.transaction.type == TransactionType.EXPENSE && it.transaction.dateEpochDay == todayEpoch }
            .sumOf { it.transaction.amountMinor }
        val last7DaysExpense = allTransactions
            .filter { it.transaction.type == TransactionType.EXPENSE && it.transaction.dateEpochDay in weekStart..todayEpoch }
            .sumOf { it.transaction.amountMinor }
        val prior7DaysExpense = allTransactions
            .filter { it.transaction.type == TransactionType.EXPENSE && it.transaction.dateEpochDay in priorWeekStart..priorWeekEnd }
            .sumOf { it.transaction.amountMinor }

        val curCatBreakdown = AnalyticsEngine.computeCategoryBreakdown(curTxs, TransactionType.EXPENSE)
        val prevCatTotals = prevTxs
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .groupBy { it.transaction.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.transaction.amountMinor } }

        val categorySpendMap = curTxs
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .groupBy { it.transaction.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.transaction.amountMinor } }

        val highestCat = curCatBreakdown.firstOrNull()

        // Unusual category spikes vs previous month (>= 30% increase and meaningful amount)
        val unusualSpends = curCatBreakdown.mapNotNull { item ->
            val prevAmt = prevCatTotals[item.category.id] ?: 0L
            if (prevAmt > 0L && item.totalMinor > prevAmt) {
                val pct = (((item.totalMinor - prevAmt).toDouble() / prevAmt) * 100.0).roundToInt()
                if (pct >= 30) {
                    UnusualSpendAlert(item.category.name, item.totalMinor, prevAmt, pct)
                } else null
            } else null
        }

        // Deterministic recurring expense detection across all history
        val recurringCandidates = detectRecurringExpenses(allTransactions)

        // Budgets for current month
        val monthBudgets = budgets.filter { it.monthKey == currentMonthKey }
        val overallBudget = monthBudgets.firstOrNull { it.categoryId == null }
            ?: if (settings.defaultMonthlyBudgetMinor > 0L) {
                Budget(0, currentMonthKey, null, settings.defaultMonthlyBudgetMinor)
            } else null

        val catMap = categories.associateBy { it.id }

        val healthLabel = when {
            allTransactions.isEmpty() -> "Getting Started"
            overallBudget != null && curExpense > overallBudget.limitMinor -> "Over Budget"
            curIncome > 0L && curSavingsRate >= 20 -> "Strong"
            curIncome > 0L && curSavings >= 0L -> "Balanced"
            curExpense > curIncome && curIncome > 0L -> "Deficit Alert"
            else -> "Tracking"
        }

        val sb = StringBuilder()
        sb.appendLine("=== VERIFIED SPENDLY ON-DEVICE SUMMARY (NO RAW CREDENTIALS) ===")
        sb.appendLine("Currency: ${currency.code} (${currency.symbol})")
        sb.appendLine("Today: $today | Active Month: $currentMonthKey | Previous Month: $prevMonthKey")
        sb.appendLine("Total Recorded Transactions: ${allTransactions.size}")
        sb.appendLine("All-Time Net Balance: ${MoneyFormatter.format(netBalance, currency)}")
        sb.appendLine("Today's Expenses: ${MoneyFormatter.format(todayExpense, currency)}")
        sb.appendLine("Last 7 Days Expenses: ${MoneyFormatter.format(last7DaysExpense, currency)} (Prior 7 Days: ${MoneyFormatter.format(prior7DaysExpense, currency)})")
        sb.appendLine()
        sb.appendLine("ACTIVE MONTH ($currentMonthKey):")
        sb.appendLine("- Income: ${MoneyFormatter.format(curIncome, currency)}")
        sb.appendLine("- Expenses: ${MoneyFormatter.format(curExpense, currency)}")
        sb.appendLine("- Net Savings: ${MoneyFormatter.format(curSavings, currency)} (Savings Rate: $curSavingsRate%)")
        sb.appendLine("- Transactions this month: ${curTxs.size}")
        sb.appendLine()
        sb.appendLine("PREVIOUS MONTH ($prevMonthKey):")
        sb.appendLine("- Income: ${MoneyFormatter.format(prevIncome, currency)}")
        sb.appendLine("- Expenses: ${MoneyFormatter.format(prevExpense, currency)}")
        sb.appendLine("- Net Savings: ${MoneyFormatter.format(prevIncome - prevExpense, currency)}")
        sb.appendLine()
        sb.appendLine("CATEGORY EXPENSES ($currentMonthKey):")
        if (curCatBreakdown.isEmpty()) {
            sb.appendLine("- None recorded in $currentMonthKey")
        } else {
            curCatBreakdown.forEach { item ->
                val prevAmt = prevCatTotals[item.category.id] ?: 0L
                sb.appendLine("- ${item.category.name}: ${MoneyFormatter.format(item.totalMinor, currency)} (${item.percentage.roundToInt()}%, ${item.transactionCount} tx; prev month: ${MoneyFormatter.format(prevAmt, currency)})")
            }
        }
        sb.appendLine()
        sb.appendLine("BUDGET STATUS ($currentMonthKey):")
        if (overallBudget != null) {
            val rem = overallBudget.limitMinor - curExpense
            sb.appendLine("- Overall Monthly Budget: Limit ${MoneyFormatter.format(overallBudget.limitMinor, currency)}, Spent ${MoneyFormatter.format(curExpense, currency)}, Remaining ${MoneyFormatter.format(rem, currency)}")
        } else {
            sb.appendLine("- Overall Monthly Budget: Not set")
        }
        monthBudgets.filter { it.categoryId != null }.forEach { b ->
            val name = catMap[b.categoryId]?.name ?: "Category"
            val spent = categorySpendMap[b.categoryId] ?: 0L
            sb.appendLine("- $name Budget: Limit ${MoneyFormatter.format(b.limitMinor, currency)}, Spent ${MoneyFormatter.format(spent, currency)}, Remaining ${MoneyFormatter.format(b.limitMinor - spent, currency)}")
        }
        sb.appendLine()
        sb.appendLine("SAVINGS GOALS (${savingsGoals.size}):")
        if (savingsGoals.isEmpty()) {
            sb.appendLine("- No savings goals set yet.")
        } else {
            savingsGoals.forEach { g ->
                val remaining = (g.targetMinor - g.savedMinor).coerceAtLeast(0L)
                sb.appendLine("- ${sanitizeText(g.title)}: Target ${MoneyFormatter.format(g.targetMinor, currency)}, Saved ${MoneyFormatter.format(g.savedMinor, currency)}, Remaining ${MoneyFormatter.format(remaining, currency)}, Monthly Target ${MoneyFormatter.format(g.monthlyTargetMinor, currency)}")
            }
        }
        sb.appendLine()
        sb.appendLine("RECURRING EXPENSE PATTERNS DETECTED:")
        if (recurringCandidates.isEmpty()) {
            sb.appendLine("- None clearly detected yet.")
        } else {
            recurringCandidates.take(5).forEach { r ->
                sb.appendLine("- ${r.label} (${r.categoryName}): ~${MoneyFormatter.format(r.averageMinor, currency)} x${r.occurrences} times")
            }
        }
        sb.appendLine()
        sb.appendLine("BIGGEST EXPENSES ($currentMonthKey):")
        val topExpenses = curTxs
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .sortedByDescending { it.transaction.amountMinor }
            .take(6)
        if (topExpenses.isEmpty()) {
            sb.appendLine("- None recorded.")
        } else {
            topExpenses.forEach { item ->
                val notePart = sanitizeText(item.transaction.note).ifBlank { "No note" }
                sb.appendLine("- ${DateUtils.formatFullDate(item.transaction.dateEpochDay)}: ${item.category?.name ?: "Other"} | ${MoneyFormatter.format(item.transaction.amountMinor, currency)} | ${item.transaction.paymentMethod.displayName} | $notePart")
            }
        }
        if (members.size > 1) {
            sb.appendLine()
            sb.appendLine("FAMILY PROFILES ($currentMonthKey):")
            members.forEach { m ->
                val mTxs = curTxs.filter { it.transaction.memberId == m.id }
                val mExp = mTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
                val mInc = mTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
                sb.appendLine("- ${sanitizeText(m.name)} (${m.relationship}): Expense ${MoneyFormatter.format(mExp, currency)}, Income ${MoneyFormatter.format(mInc, currency)}")
            }
        }

        return FinancialSnapshotSummary(
            promptText = sb.toString(),
            healthScoreLabel = healthLabel,
            currentMonthIncomeMinor = curIncome,
            currentMonthExpenseMinor = curExpense,
            currentMonthSavingsMinor = curSavings,
            previousMonthExpenseMinor = prevExpense,
            highestCategoryName = highestCat?.category?.name,
            highestCategoryMinor = highestCat?.totalMinor ?: 0L,
            recurringCandidates = recurringCandidates,
            unusualSpends = unusualSpends,
            categoryCurrentSpendMap = categorySpendMap
        )
    }

    fun buildReportPromptContext(
        report: AnalyticsReport,
        currency: CurrencyOption
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Period: ${report.periodLabel}")
        sb.appendLine("Currency: ${currency.code} (${currency.symbol})")
        sb.appendLine("Total Income: ${MoneyFormatter.format(report.incomeMinor, currency)}")
        sb.appendLine("Total Expenses: ${MoneyFormatter.format(report.expenseMinor, currency)}")
        sb.appendLine("Net Savings / Balance Change: ${MoneyFormatter.format(report.netSavingsMinor, currency)} (${report.savingsRatePercent.roundToInt()}%)")
        sb.appendLine("Total Transactions: ${report.transactionCount}")
        val topCat = report.categoryBreakdowns.firstOrNull()
        if (topCat != null) {
            sb.appendLine("Highest Spending Category: ${topCat.category.name} (${MoneyFormatter.format(topCat.totalMinor, currency)}, ${topCat.percentage.roundToInt()}%)")
        }
        sb.appendLine("Category Breakdown:")
        report.categoryBreakdowns.take(8).forEach {
            sb.appendLine("- ${it.category.name}: ${MoneyFormatter.format(it.totalMinor, currency)} (${it.percentage.roundToInt()}%)")
        }
        if (report.sixMonthCashFlow.isNotEmpty()) {
            sb.appendLine("Recent Monthly Trend:")
            report.sixMonthCashFlow.forEach { m ->
                sb.appendLine("- ${m.shortLabel}: Income ${MoneyFormatter.format(m.incomeMinor, currency)}, Expense ${MoneyFormatter.format(m.expenseMinor, currency)}")
            }
        }
        return sb.toString()
    }

    fun detectRecurringExpenses(allTransactions: List<TransactionWithDetails>): List<RecurringCandidate> {
        val expenses = allTransactions.filter { it.transaction.type == TransactionType.EXPENSE }
        if (expenses.size < 2) return emptyList()

        return expenses
            .groupBy { item ->
                val normalizedNote = sanitizeText(item.transaction.note)
                    .lowercase()
                    .replace(Regex("[^a-z0-9\\u0980-\\u09FF ]"), " ")
                    .trim()
                    .take(24)
                val bucketAmount = (item.transaction.amountMinor / 100L) // round to whole unit
                val keyText = if (normalizedNote.isNotBlank()) normalizedNote else (item.category?.name ?: "expense")
                "${item.transaction.categoryId}|$keyText|${bucketAmount / 10}"
            }
            .mapNotNull { (_, group) ->
                val distinctDates = group.map { it.transaction.dateEpochDay }.distinct()
                if (group.size >= 2 && distinctDates.size >= 2) {
                    val sample = group.first()
                    val avg = group.map { it.transaction.amountMinor }.average().toLong()
                    val label = sanitizeText(sample.transaction.note).ifBlank { sample.category?.name ?: "Recurring" }
                    RecurringCandidate(
                        label = label,
                        categoryName = sample.category?.name ?: "Other",
                        averageMinor = avg,
                        occurrences = group.size
                    )
                } else null
            }
            .sortedByDescending { it.occurrences * it.averageMinor }
    }

    fun checkDuplicateCandidate(
        amountMinor: Long,
        type: TransactionType,
        categoryId: Long,
        epochDay: Long,
        existingTransactions: List<TransactionWithDetails>
    ): String? {
        if (amountMinor <= 0L) return null
        val match = existingTransactions.firstOrNull { item ->
            val tx = item.transaction
            tx.type == type &&
                tx.amountMinor == amountMinor &&
                abs(tx.dateEpochDay - epochDay) <= 3L &&
                (tx.categoryId == categoryId || abs(tx.dateEpochDay - epochDay) <= 1L)
        }
        return match?.let {
            val dateStr = DateUtils.formatFullDate(it.transaction.dateEpochDay)
            "Possible duplicate: similar ${it.category?.name ?: "entry"} on $dateStr."
        }
    }

    fun detectPaymentMethodFromText(raw: String): PaymentMethod {
        val lower = raw.lowercase()
        return when {
            lower.contains("gpay") || lower.contains("google pay") || lower.contains("জি-পে") -> PaymentMethod.GOOGLE_PAY
            lower.contains("phonepe") || lower.contains("ফোনপে") -> PaymentMethod.PHONEPE
            lower.contains("paytm") || lower.contains("পেটিএম") -> PaymentMethod.PAYTM
            lower.contains("cash") || lower.contains("নগদ") || lower.contains("ক্যাশ") -> PaymentMethod.CASH
            lower.contains("credit") || lower.contains("ক্রেডিট") -> PaymentMethod.CREDIT_CARD
            lower.contains("debit") || lower.contains("ডেবিট") -> PaymentMethod.DEBIT_CARD
            lower.contains("bank") || lower.contains("neft") || lower.contains("imps") || lower.contains("transfer") || lower.contains("ব্যাংক") -> PaymentMethod.BANK_TRANSFER
            else -> PaymentMethod.OTHER
        }
    }
}
