package com.example.domain.util

import com.example.domain.model.BillingCycle
import com.example.domain.model.Budget
import com.example.domain.model.BudgetHistoryEntry
import com.example.domain.model.CalendarDayOverview
import com.example.domain.model.CalendarEventType
import com.example.domain.model.CalendarScheduledEvent
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtRecord
import com.example.domain.model.EmiLoan
import com.example.domain.model.EmiLoanOverview
import com.example.domain.model.EmiPayment
import com.example.domain.model.FinancialHealthOverview
import com.example.domain.model.NetWorthOverview
import com.example.domain.model.NoSpendTrackerSummary
import com.example.domain.model.RecurringBill
import com.example.domain.model.SavingsGoal
import com.example.domain.model.SplitParticipantDraft
import com.example.domain.model.SubscriptionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.model.Wallet
import com.example.domain.model.WalletBalanceSummary
import com.example.domain.model.WalletTransfer
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object FinanceCalculators {

    /**
     * Computes live running balance for every wallet.
     * Legacy transactions with walletId == null are attributed to the default wallet
     * so existing SPENDLY 2.0 user data transitions seamlessly without losing balances.
     */
    fun computeWalletBalances(
        wallets: List<Wallet>,
        transactions: List<TransactionWithDetails>,
        transfers: List<WalletTransfer>
    ): List<WalletBalanceSummary> {
        if (wallets.isEmpty()) return emptyList()
        val defaultWalletId = wallets.firstOrNull { it.isDefault }?.id ?: wallets.first().id

        return wallets.map { wallet ->
            val walletTxs = transactions.filter { item ->
                val resolvedId = item.transaction.walletId ?: defaultWalletId
                resolvedId == wallet.id
            }
            val income = walletTxs
                .filter { it.transaction.type == TransactionType.INCOME }
                .sumOf { it.transaction.amountMinor }
            val expense = walletTxs
                .filter { it.transaction.type == TransactionType.EXPENSE }
                .sumOf { it.transaction.amountMinor }
            val transferIn = transfers
                .filter { it.toWalletId == wallet.id }
                .sumOf { it.amountMinor }
            val transferOut = transfers
                .filter { it.fromWalletId == wallet.id }
                .sumOf { it.amountMinor + it.feeMinor }

            val balance = wallet.openingBalanceMinor + income - expense + transferIn - transferOut
            val isLow = wallet.lowBalanceAlertMinor > 0L && balance <= wallet.lowBalanceAlertMinor

            WalletBalanceSummary(
                wallet = wallet,
                currentBalanceMinor = balance,
                totalIncomeMinor = income,
                totalExpenseMinor = expense,
                totalTransferInMinor = transferIn,
                totalTransferOutMinor = transferOut,
                isLowBalance = isLow
            )
        }
    }

    /**
     * Standard reducing-balance EMI formula:
     * EMI = P * r * (1 + r)^n / ((1 + r)^n - 1)
     */
    fun calculateStandardEmiMinor(
        principalMinor: Long,
        annualInterestRatePercent: Double,
        tenureMonths: Int
    ): Long {
        if (principalMinor <= 0L || tenureMonths <= 0) return 0L
        if (annualInterestRatePercent <= 0.0) {
            return (principalMinor.toDouble() / tenureMonths.toDouble()).roundToLong()
        }
        val monthlyRate = annualInterestRatePercent / 12.0 / 100.0
        val factor = (1.0 + monthlyRate).pow(tenureMonths.toDouble())
        val emi = principalMinor.toDouble() * monthlyRate * factor / (factor - 1.0)
        return emi.roundToLong().coerceAtLeast(1L)
    }

    /**
     * Computes exact principal & interest components for the next monthly installment.
     */
    fun computeNextEmiSplit(
        loan: EmiLoan,
        outstandingPrincipalMinor: Long,
        paymentAmountMinor: Long = loan.emiAmountMinor
    ): Pair<Long, Long> {
        if (outstandingPrincipalMinor <= 0L || paymentAmountMinor <= 0L) return 0L to 0L
        val monthlyRate = (loan.annualInterestRatePercent.coerceAtLeast(0.0)) / 12.0 / 100.0
        val interestMinor = (outstandingPrincipalMinor.toDouble() * monthlyRate).roundToLong()
            .coerceIn(0L, paymentAmountMinor)
        val principalMinor = (paymentAmountMinor - interestMinor)
            .coerceIn(0L, outstandingPrincipalMinor)
        return principalMinor to interestMinor
    }

    /**
     * Builds complete live amortization & payment status for an EMI loan.
     */
    fun buildEmiOverview(
        loan: EmiLoan,
        allPayments: List<EmiPayment>,
        today: LocalDate = LocalDate.now()
    ): EmiLoanOverview {
        val payments = allPayments
            .filter { it.loanId == loan.id }
            .sortedByDescending { it.paidDateEpochDay }

        val principalPaidFromRecords = payments.sumOf { it.principalComponentMinor }
        val interestPaidFromRecords = payments.sumOf { it.interestComponentMinor }
        val totalPaidRecords = payments.sumOf { it.amountMinor }

        // If the user recorded historical paidInstallments prior to adding payment rows,
        // simulate standard amortization for those unlogged prior installments.
        val loggedRegularCount = payments.count { !it.isEarlyPrepayment }
        val unloggedPriorCount = (loan.paidInstallments - loggedRegularCount).coerceAtLeast(0)

        var runningPrincipal = loan.principalMinor.toDouble()
        val monthlyRate = (loan.annualInterestRatePercent.coerceAtLeast(0.0)) / 12.0 / 100.0
        var priorInterestMinor = 0L

        repeat(unloggedPriorCount) {
            if (runningPrincipal <= 0.0) return@repeat
            val interest = runningPrincipal * monthlyRate
            val principalComp = (loan.emiAmountMinor.toDouble() - interest).coerceIn(0.0, runningPrincipal)
            runningPrincipal -= principalComp
            priorInterestMinor += interest.roundToLong()
        }

        // Subtract recorded payments & prepayments
        val outstandingPrincipal = if (loan.isCompleted) {
            0L
        } else {
            (runningPrincipal.roundToLong() - principalPaidFromRecords - loan.totalPrepaidMinor)
                .coerceAtLeast(0L)
        }

        val effectiveRemainingInstallments = if (loan.isCompleted || outstandingPrincipal <= 0L) {
            0
        } else {
            val nominalRemaining = (loan.tenureMonths - loan.paidInstallments).coerceAtLeast(0)
            if (loan.emiAmountMinor > 0L && monthlyRate > 0.0) {
                // Estimate remaining months considering early prepayments
                var simPrincipal = outstandingPrincipal.toDouble()
                var months = 0
                while (simPrincipal > 1.0 && months < nominalRemaining.coerceAtLeast(loan.tenureMonths)) {
                    val interest = simPrincipal * monthlyRate
                    val principalComp = loan.emiAmountMinor.toDouble() - interest
                    if (principalComp <= 0.0) {
                        months = nominalRemaining
                        break
                    }
                    simPrincipal -= principalComp
                    months++
                }
                months.coerceAtLeast(1)
            } else if (loan.emiAmountMinor > 0L) {
                ceil(outstandingPrincipal.toDouble() / loan.emiAmountMinor.toDouble()).toInt().coerceAtLeast(1)
            } else {
                nominalRemaining
            }
        }

        // Estimate remaining interest
        var remInterest = 0L
        if (!loan.isCompleted && outstandingPrincipal > 0L && loan.emiAmountMinor > 0L && monthlyRate > 0.0) {
            var simP = outstandingPrincipal.toDouble()
            repeat(effectiveRemainingInstallments) {
                if (simP <= 0.0) return@repeat
                val i = simP * monthlyRate
                val p = (loan.emiAmountMinor.toDouble() - i).coerceIn(0.0, simP)
                remInterest += i.roundToLong()
                simP -= p
            }
        }

        val totalPrincipalCleared = (loan.principalMinor - outstandingPrincipal).coerceAtLeast(0L)
        val completionProgress = if (loan.isCompleted) {
            1f
        } else if (loan.principalMinor > 0L) {
            (totalPrincipalCleared.toFloat() / loan.principalMinor.toFloat()).coerceIn(0f, 1f)
        } else 0f

        val nextDueDay = if (loan.isCompleted || outstandingPrincipal <= 0L) {
            null
        } else {
            computeNextDueEpochDay(loan.dueDayOfMonth, today)
        }

        val totalPaid = totalPaidRecords + (unloggedPriorCount.toLong() * loan.emiAmountMinor) + loan.totalPrepaidMinor

        return EmiLoanOverview(
            loan = loan,
            remainingInstallments = effectiveRemainingInstallments,
            outstandingPrincipalMinor = outstandingPrincipal,
            totalInterestPaidMinor = interestPaidFromRecords + priorInterestMinor,
            estimatedRemainingInterestMinor = remInterest,
            totalPaidMinor = totalPaid,
            nextDueEpochDay = nextDueDay,
            completionProgress = completionProgress,
            payments = payments
        )
    }

    fun computeNextDueEpochDay(dueDayOfMonth: Int, today: LocalDate = LocalDate.now()): Long {
        val safeDayThisMonth = dueDayOfMonth.coerceIn(1, today.lengthOfMonth())
        val candidate = today.withDayOfMonth(safeDayThisMonth)
        return if (!candidate.isBefore(today)) {
            candidate.toEpochDay()
        } else {
            val nextMonth = today.plusMonths(1)
            nextMonth.withDayOfMonth(dueDayOfMonth.coerceIn(1, nextMonth.lengthOfMonth())).toEpochDay()
        }
    }

    fun advanceDateByCycle(epochDay: Long, cycle: BillingCycle): Long {
        val date = LocalDate.ofEpochDay(epochDay)
        val next = when (cycle) {
            BillingCycle.WEEKLY -> date.plusWeeks(1)
            BillingCycle.MONTHLY -> date.plusMonths(1)
            BillingCycle.QUARTERLY -> date.plusMonths(3)
            BillingCycle.YEARLY -> date.plusYears(1)
        }
        return next.toEpochDay()
    }

    fun computeMonthlyRecurringSubscriptionsMinor(subscriptions: List<SubscriptionRecord>): Long {
        return subscriptions
            .filter { it.isActive }
            .sumOf { (it.amountMinor.toDouble() * it.billingCycle.monthlyMultiplier).roundToLong() }
    }

    fun computeMonthlyRecurringBillsMinor(bills: List<RecurringBill>): Long {
        return bills
            .filter { it.isActive }
            .sumOf { (it.amountMinor.toDouble() * it.frequency.monthlyMultiplier).roundToLong() }
    }

    /**
     * Counts zero-expense days in a month and consecutive no-spend streak.
     */
    fun computeNoSpendTracker(
        transactions: List<TransactionWithDetails>,
        month: YearMonth,
        today: LocalDate = LocalDate.now()
    ): NoSpendTrackerSummary {
        val elapsedDays = when {
            month.isBefore(YearMonth.from(today)) -> month.lengthOfMonth()
            month.isAfter(YearMonth.from(today)) -> 0
            else -> today.dayOfMonth
        }
        if (elapsedDays <= 0) {
            return NoSpendTrackerSummary(0, 0, 0, 0)
        }

        val (startDay, endDay) = DateUtils.monthRange(month)
        val expenseDays = transactions
            .asSequence()
            .filter { it.transaction.type == TransactionType.EXPENSE && it.transaction.dateEpochDay in startDay..endDay }
            .map { LocalDate.ofEpochDay(it.transaction.dateEpochDay).dayOfMonth }
            .toSet()

        var noSpendCount = 0
        var longestStreak = 0
        var runningStreak = 0
        for (day in 1..elapsedDays) {
            if (day !in expenseDays) {
                noSpendCount++
                runningStreak++
                if (runningStreak > longestStreak) longestStreak = runningStreak
            } else {
                runningStreak = 0
            }
        }

        return NoSpendTrackerSummary(
            noSpendDaysThisMonth = noSpendCount,
            elapsedDaysThisMonth = elapsedDays,
            currentStreakDays = runningStreak,
            longestStreakThisMonth = longestStreak
        )
    }

    /**
     * Past N months budget vs actual history.
     */
    fun computeBudgetHistory(
        transactions: List<TransactionWithDetails>,
        budgets: List<Budget>,
        defaultMonthlyBudgetMinor: Long,
        anchorMonth: YearMonth = YearMonth.now(),
        monthsCount: Int = 6
    ): List<BudgetHistoryEntry> {
        return (0 until monthsCount).mapNotNull { offset ->
            val ym = anchorMonth.minusMonths(offset.toLong())
            val key = DateUtils.monthKey(ym)
            val explicit = budgets.firstOrNull { it.monthKey == key && it.categoryId == null }
            val limit = explicit?.limitMinor ?: defaultMonthlyBudgetMinor
            val (s, e) = DateUtils.monthRange(ym)
            val spent = transactions
                .filter { it.transaction.type == TransactionType.EXPENSE && it.transaction.dateEpochDay in s..e }
                .sumOf { it.transaction.amountMinor }

            if (limit <= 0L && spent <= 0L) return@mapNotNull null
            val pct = if (limit > 0L) (spent.toFloat() / limit.toFloat()) * 100f else 0f
            BudgetHistoryEntry(
                monthKey = key,
                monthLabel = DateUtils.formatMonthYear(ym),
                limitMinor = limit,
                spentMinor = spent,
                usagePercent = pct
            )
        }
    }

    /**
     * Builds per-day map for the Expense Calendar combining transactions, EMIs, subscriptions, bills, and debts.
     */
    fun buildCalendarMonthMap(
        month: YearMonth,
        transactions: List<TransactionWithDetails>,
        emiOverviews: List<EmiLoanOverview>,
        subscriptions: List<SubscriptionRecord>,
        bills: List<RecurringBill>,
        debts: List<DebtRecord>
    ): Map<Long, CalendarDayOverview> {
        val (startDay, endDay) = DateUtils.monthRange(month)
        val txsByDay = transactions
            .filter { it.transaction.dateEpochDay in startDay..endDay }
            .groupBy { it.transaction.dateEpochDay }

        val eventsByDay = mutableMapOf<Long, MutableList<CalendarScheduledEvent>>()

        // EMI due dates in this month
        emiOverviews.filter { !it.loan.isCompleted && it.outstandingPrincipalMinor > 0L }.forEach { ov ->
            val dueDay = ov.loan.dueDayOfMonth.coerceIn(1, month.lengthOfMonth())
            val epoch = month.atDay(dueDay).toEpochDay()
            eventsByDay.getOrPut(epoch) { mutableListOf() }.add(
                CalendarScheduledEvent(
                    id = "emi_${ov.loan.id}_$epoch",
                    title = "${ov.loan.name} EMI",
                    amountMinor = ov.loan.emiAmountMinor,
                    epochDay = epoch,
                    type = CalendarEventType.EMI_DUE,
                    subtitle = ov.loan.lenderName.ifBlank { "${ov.remainingInstallments} left" }
                )
            )
        }

        // Subscription renewals
        subscriptions.filter { it.isActive && it.nextRenewalEpochDay in startDay..endDay }.forEach { sub ->
            eventsByDay.getOrPut(sub.nextRenewalEpochDay) { mutableListOf() }.add(
                CalendarScheduledEvent(
                    id = "sub_${sub.id}",
                    title = sub.name,
                    amountMinor = sub.amountMinor,
                    epochDay = sub.nextRenewalEpochDay,
                    type = CalendarEventType.SUBSCRIPTION_RENEWAL,
                    subtitle = "${sub.billingCycle.label} renewal"
                )
            )
        }

        // Recurring bills
        bills.filter { it.isActive && it.nextDueEpochDay in startDay..endDay }.forEach { bill ->
            eventsByDay.getOrPut(bill.nextDueEpochDay) { mutableListOf() }.add(
                CalendarScheduledEvent(
                    id = "bill_${bill.id}",
                    title = bill.name,
                    amountMinor = bill.amountMinor,
                    epochDay = bill.nextDueEpochDay,
                    type = CalendarEventType.BILL_DUE,
                    subtitle = bill.billType.label
                )
            )
        }

        // Debt due dates
        debts.filter { !it.isSettled && it.dueDateEpochDay != null && it.dueDateEpochDay in startDay..endDay }.forEach { debt ->
            val epoch = debt.dueDateEpochDay!!
            eventsByDay.getOrPut(epoch) { mutableListOf() }.add(
                CalendarScheduledEvent(
                    id = "debt_${debt.id}",
                    title = "${debt.personName} (${if (debt.direction == DebtDirection.LENT) "Receivable" else "Payable"})",
                    amountMinor = debt.remainingMinor,
                    epochDay = epoch,
                    type = CalendarEventType.DEBT_DUE,
                    subtitle = debt.note
                )
            )
        }

        val result = LinkedHashMap<Long, CalendarDayOverview>(month.lengthOfMonth())
        for (day in 1..month.lengthOfMonth()) {
            val epoch = month.atDay(day).toEpochDay()
            val dayTxs = txsByDay[epoch].orEmpty()
            val income = dayTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
            val expense = dayTxs.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
            result[epoch] = CalendarDayOverview(
                epochDay = epoch,
                incomeMinor = income,
                expenseMinor = expense,
                transactions = dayTxs,
                scheduledEvents = eventsByDay[epoch].orEmpty()
            )
        }
        return result
    }

    fun computeNetWorth(
        walletBalances: List<WalletBalanceSummary>,
        savingsGoals: List<SavingsGoal>,
        emiOverviews: List<EmiLoanOverview>,
        debts: List<DebtRecord>
    ): NetWorthOverview {
        val totalWallets = walletBalances.sumOf { it.currentBalanceMinor }
        val totalGoals = savingsGoals.sumOf { it.savedMinor }
        val emergencySaved = savingsGoals.filter { it.isEmergencyFund }.sumOf { it.savedMinor }
        val emergencyTarget = savingsGoals.filter { it.isEmergencyFund }.sumOf { it.targetMinor }
        val totalLent = debts
            .filter { !it.isSettled && it.direction == DebtDirection.LENT }
            .sumOf { it.remainingMinor }
        val totalAssets = totalWallets + totalGoals + totalLent

        val totalEmi = emiOverviews
            .filter { !it.loan.isCompleted }
            .sumOf { it.outstandingPrincipalMinor }
        val totalBorrowed = debts
            .filter { !it.isSettled && it.direction == DebtDirection.BORROWED }
            .sumOf { it.remainingMinor }
        val totalLiabilities = totalEmi + totalBorrowed

        return NetWorthOverview(
            totalWalletsMinor = totalWallets,
            totalSavingsGoalsMinor = totalGoals,
            emergencyFundMinor = emergencySaved,
            emergencyFundTargetMinor = emergencyTarget,
            totalLentReceivableMinor = totalLent,
            totalAssetsMinor = totalAssets,
            totalEmiOutstandingMinor = totalEmi,
            totalBorrowedPayableMinor = totalBorrowed,
            totalLiabilitiesMinor = totalLiabilities,
            netWorthMinor = totalAssets - totalLiabilities
        )
    }

    fun computeFinancialHealth(
        netWorth: NetWorthOverview,
        monthlyIncomeMinor: Long,
        monthlyExpenseMinor: Long,
        monthlyEmiMinor: Long,
        monthlyRecurringMinor: Long
    ): FinancialHealthOverview {
        val savingsRate = if (monthlyIncomeMinor > 0L) {
            (((monthlyIncomeMinor - monthlyExpenseMinor).toDouble() / monthlyIncomeMinor.toDouble()) * 100.0).toFloat()
        } else 0f

        val debtToAsset = if (netWorth.totalAssetsMinor > 0L) {
            ((netWorth.totalLiabilitiesMinor.toDouble() / netWorth.totalAssetsMinor.toDouble()) * 100.0).toFloat()
        } else if (netWorth.totalLiabilitiesMinor > 0L) 100f else 0f

        val emergencyMonths = if (monthlyExpenseMinor > 0L) {
            (netWorth.emergencyFundMinor.toDouble() / monthlyExpenseMinor.toDouble()).toFloat()
        } else 0f

        val recurringPct = if (monthlyIncomeMinor > 0L) {
            (((monthlyEmiMinor + monthlyRecurringMinor).toDouble() / monthlyIncomeMinor.toDouble()) * 100.0).toFloat()
        } else 0f

        // Transparent 0-100 health score (4 pillars x 25 points)
        val savingsScore = when {
            savingsRate >= 30f -> 25
            savingsRate >= 20f -> 21
            savingsRate >= 10f -> 15
            savingsRate > 0f -> 10
            else -> 4
        }
        val debtScore = when {
            netWorth.totalLiabilitiesMinor == 0L -> 25
            debtToAsset <= 20f -> 22
            debtToAsset <= 40f -> 17
            debtToAsset <= 65f -> 11
            else -> 5
        }
        val emergencyScore = when {
            emergencyMonths >= 6f -> 25
            emergencyMonths >= 3f -> 20
            emergencyMonths >= 1f -> 13
            netWorth.emergencyFundMinor > 0L -> 8
            else -> 4
        }
        val commitmentsScore = when {
            recurringPct <= 25f -> 25
            recurringPct <= 40f -> 19
            recurringPct <= 55f -> 12
            else -> 6
        }

        val totalScore = (savingsScore + debtScore + emergencyScore + commitmentsScore).coerceIn(0, 100)
        val grade = when {
            totalScore >= 85 -> "Excellent"
            totalScore >= 70 -> "Strong"
            totalScore >= 55 -> "Steady"
            totalScore >= 40 -> "Needs Attention"
            else -> "At Risk"
        }
        val summary = when {
            totalScore >= 80 -> "Strong cashflow discipline, manageable commitments, and solid reserves."
            totalScore >= 60 -> "Healthy financial footing. Growing your emergency buffer or trimming recurring costs will push you higher."
            else -> "Focus on building an emergency reserve and reducing monthly fixed commitments relative to income."
        }

        return FinancialHealthOverview(
            score = totalScore,
            gradeLabel = grade,
            savingsRatePercent = savingsRate,
            debtToAssetRatioPercent = debtToAsset,
            emergencyFundMonthsCovered = emergencyMonths,
            recurringCommitmentsPercent = recurringPct,
            summaryText = summary
        )
    }

    /**
     * Computes exact minor-unit shares for a split expense so the sum always equals totalMinor.
     */
    fun computeSplitShares(
        totalMinor: Long,
        participants: List<SplitParticipantDraft>,
        equalSplit: Boolean
    ): List<Pair<SplitParticipantDraft, Long>> {
        if (totalMinor <= 0L || participants.isEmpty()) return emptyList()
        if (!equalSplit) {
            return participants.map { it to it.customAmountMinor.coerceAtLeast(0L) }
        }
        val count = participants.size
        val baseShare = totalMinor / count
        val remainder = totalMinor - (baseShare * count)
        return participants.mapIndexed { idx, p ->
            val share = if (idx == 0) baseShare + remainder else baseShare
            p to share
        }
    }
}
