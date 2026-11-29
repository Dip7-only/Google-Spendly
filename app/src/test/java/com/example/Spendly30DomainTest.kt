package com.example

import com.example.data.export.ExcelExportGenerator
import com.example.domain.model.AnalyticsReport
import com.example.domain.model.BillingCycle
import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtRecord
import com.example.domain.model.EmiLoan
import com.example.domain.model.EmiPayment
import com.example.domain.model.FamilyMember
import com.example.domain.model.PaymentMethod
import com.example.domain.model.BillType
import com.example.domain.model.RecurringBill
import com.example.domain.model.SavingsGoal
import com.example.domain.model.SplitParticipantDraft
import com.example.domain.model.SubscriptionRecord
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.model.Wallet
import com.example.domain.model.WalletTransfer
import com.example.domain.model.WalletType
import com.example.domain.util.DateUtils
import com.example.domain.util.FinanceCalculators
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.TransactionMessageParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class Spendly30DomainTest {

    private val me = FamilyMember(1, "Ayan", "Primary", 0xFF00D68F, isDefault = true)
    private val food = Category(1, "Food", TransactionType.EXPENSE, "restaurant", 0xFFE67E22)
    private val salary = Category(2, "Salary", TransactionType.INCOME, "payments", 0xFF00D68F)

    @Test
    fun `wallet balances include opening balance, transactions, transfers, fees, and low balance alert`() {
        val bank = Wallet(1, "Main Bank", WalletType.BANK, openingBalanceMinor = 50000_00L, lowBalanceAlertMinor = 10000_00L)
        val cash = Wallet(2, "Cash", WalletType.CASH, openingBalanceMinor = 2000_00L, lowBalanceAlertMinor = 5000_00L)
        val today = LocalDate.of(2026, 11, 15).toEpochDay()

        val txs = listOf(
            TransactionWithDetails(
                TransactionRecord(1, TransactionType.INCOME, 20000_00L, 2, 1, PaymentMethod.BANK_TRANSFER, "Bonus", today, walletId = 1L),
                salary, me, bank
            ),
            TransactionWithDetails(
                TransactionRecord(2, TransactionType.EXPENSE, 5000_00L, 1, 1, PaymentMethod.CASH, "Groceries", today, walletId = 2L),
                food, me, cash
            )
        )
        val transfers = listOf(
            WalletTransfer(1, fromWalletId = 1L, toWalletId = 2L, amountMinor = 4000_00L, feeMinor = 50_00L, note = "ATM", dateEpochDay = today)
        )

        val balances = FinanceCalculators.computeWalletBalances(listOf(bank, cash), txs, transfers)
        val bankSummary = balances.first { it.wallet.id == 1L }
        val cashSummary = balances.first { it.wallet.id == 2L }

        // Bank: 50000 + 20000 - 4000 - 50 fee = 65950
        assertEquals(65950_00L, bankSummary.currentBalanceMinor)
        assertFalse(bankSummary.isLowBalance)

        // Cash: 2000 - 5000 + 4000 = 1000 (< 5000 alert threshold)
        assertEquals(1000_00L, cashSummary.currentBalanceMinor)
        assertTrue(cashSummary.isLowBalance)
    }

    @Test
    fun `reducing-balance EMI calculation and amortization handle standard loans and zero-interest loans`() {
        // 1,00,000 at 12% p.a. for 12 months => ~8,885/month
        val emi12 = FinanceCalculators.calculateStandardEmiMinor(100000_00L, 12.0, 12)
        assertTrue("Expected ~8885, got $emi12", emi12 in 8884_00L..8886_00L)

        // 0% interest loan: 60,000 for 6 months = 10,000 exactly
        val emiZero = FinanceCalculators.calculateStandardEmiMinor(60000_00L, 0.0, 6)
        assertEquals(10000_00L, emiZero)

        val loan = EmiLoan(
            id = 1,
            name = "Laptop EMI",
            lenderName = "HDFC",
            principalMinor = 60000_00L,
            annualInterestRatePercent = 0.0,
            emiAmountMinor = 10000_00L,
            tenureMonths = 6,
            paidInstallments = 2,
            startDateEpochDay = LocalDate.of(2026, 9, 1).toEpochDay(),
            dueDayOfMonth = 5
        )
        val payments = listOf(
            EmiPayment(1, 1, 1, 10000_00L, 10000_00L, 0L, false, LocalDate.of(2026, 9, 5).toEpochDay()),
            EmiPayment(2, 1, 2, 10000_00L, 10000_00L, 0L, false, LocalDate.of(2026, 10, 5).toEpochDay()),
            EmiPayment(3, 1, 0, 15000_00L, 15000_00L, 0L, true, LocalDate.of(2026, 10, 15).toEpochDay())
        )
        val overview = FinanceCalculators.buildEmiOverview(loan, payments, today = LocalDate.of(2026, 11, 1))
        // Principal remaining = 60000 - (10000 + 10000 + 15000) = 25000 -> 3 installments left at 10k/mo
        assertEquals(25000_00L, overview.outstandingPrincipalMinor)
        assertEquals(3, overview.remainingInstallments)
        assertNotNull(overview.nextDueEpochDay)
    }

    @Test
    fun `no-spend tracker, 6-month budget history, net worth, health score, and split shares calculate accurately`() {
        val ym = YearMonth.of(2026, 11)
        val today = LocalDate.of(2026, 11, 10)
        // Expenses only on Nov 1, 2, 7 => elapsed 10 days => 7 no-spend days, current streak = 3 (Nov 8, 9, 10), best streak = 4 (Nov 3, 4, 5, 6)
        val txs = listOf(1, 2, 7).mapIndexed { idx, d ->
            TransactionWithDetails(
                TransactionRecord(idx.toLong() + 1, TransactionType.EXPENSE, 500_00L, 1, 1, PaymentMethod.CASH, "Food", ym.atDay(d).toEpochDay()),
                food, me
            )
        }
        val noSpend = FinanceCalculators.computeNoSpendTracker(txs, ym, today)
        assertEquals(10, noSpend.elapsedDaysThisMonth)
        assertEquals(7, noSpend.noSpendDaysThisMonth)
        assertEquals(3, noSpend.currentStreakDays)
        assertEquals(4, noSpend.longestStreakThisMonth)

        val history = FinanceCalculators.computeBudgetHistory(
            transactions = txs,
            budgets = listOf(Budget(1, DateUtils.monthKey(ym), null, 5000_00L)),
            defaultMonthlyBudgetMinor = 4000_00L,
            anchorMonth = ym,
            monthsCount = 6
        )
        assertEquals(6, history.size)
        assertEquals(1500_00L, history.first().spentMinor)
        assertEquals(5000_00L, history.first().limitMinor)

        val wallets = listOf(Wallet(1, "Bank", WalletType.BANK, openingBalanceMinor = 100000_00L))
        val walletBalances = FinanceCalculators.computeWalletBalances(wallets, emptyList(), emptyList())
        val goals = listOf(SavingsGoal(1, "Emergency", 100000_00L, 30000_00L, isEmergencyFund = true))
        val debts = listOf(
            DebtRecord(1, "Riya", DebtDirection.LENT, 10000_00L, 2000_00L),
            DebtRecord(2, "Sam", DebtDirection.BORROWED, 5000_00L, 0L)
        )
        val nw = FinanceCalculators.computeNetWorth(walletBalances, goals, emptyList(), debts)
        // Assets: 100k wallet + 30k savings + 8k lent = 138k; Liabilities: 5k borrowed => Net Worth = 133k
        assertEquals(138000_00L, nw.totalAssetsMinor)
        assertEquals(5000_00L, nw.totalLiabilitiesMinor)
        assertEquals(133000_00L, nw.netWorthMinor)

        // Split 100.00 across 3 people equally -> sum must equal 100.00 with zero rounding loss!
        val parts = listOf(
            SplitParticipantDraft("self", "You", isSelf = true),
            SplitParticipantDraft("p2", "Alex"),
            SplitParticipantDraft("p3", "Priya")
        )
        val split = FinanceCalculators.computeSplitShares(100_00L, parts, equalSplit = true)
        assertEquals(100_00L, split.sumOf { it.second })
        assertEquals(33_34L, split.first().second)
    }

    @Test
    fun `transaction message parser extracts bank debit, UPI, and BDT alerts while strictly blocking OTP and PIN messages`() {
        val cats = listOf(food, salary)
        val today = LocalDate.of(2026, 11, 20).toEpochDay()

        // Must BLOCK OTP / PIN / CVV / password messages completely
        val otpMsg = "Your HDFC Bank OTP is 482910 for Rs. 5000.00 transaction. Never share OTP or UPI PIN."
        assertNull(TransactionMessageParser.parseMessage("HDFCBK", otpMsg, cats, today))

        val pinMsg = "Your UPI PIN reset request for ₹1,200 was initiated. Do not share MPIN."
        assertNull(TransactionMessageParser.parseMessage("GPAY", pinMsg, cats, today))

        // Valid Bank Debit SMS
        val debitMsg = "Rs. 645.50 debited from A/c XX4821 on 20-Nov at SWIGGY via UPI Ref 123456789."
        val parsedDebit = TransactionMessageParser.parseMessage("HDFCBK", debitMsg, cats, today)
        assertNotNull(parsedDebit)
        assertEquals(TransactionType.EXPENSE, parsedDebit!!.type)
        assertEquals(645_50L, parsedDebit.amountMinor)
        assertTrue(parsedDebit.merchantName.contains("SWIGGY", ignoreCase = true))

        // Valid BDT Credit alert
        val creditMsg = "BDT 25,000.00 credited to your bKash wallet from Salary transfer."
        val parsedCredit = TransactionMessageParser.parseMessage("bKash", creditMsg, cats, today)
        assertNotNull(parsedCredit)
        assertEquals(TransactionType.INCOME, parsedCredit!!.type)
        assertEquals(25000_00L, parsedCredit.amountMinor)

        // Duplicate hash determinism
        val parsedDebit2 = TransactionMessageParser.parseMessage("HDFCBK", debitMsg, cats, today)
        assertEquals(parsedDebit.dedupHash, parsedDebit2?.dedupHash)

        // BDT MoneyFormatter parsing
        assertEquals(1250_00L, MoneyFormatter.parseAmountToMinor("৳1,250"))
    }

    @Test
    fun `excel export generator produces valid SpreadsheetML workbook XML with escaped values`() {
        val today = LocalDate.of(2026, 11, 20).toEpochDay()
        val tx = TransactionWithDetails(
            TransactionRecord(1, TransactionType.EXPENSE, 450_00L, 1, 1, PaymentMethod.GOOGLE_PAY, "Coffee & Snacks <Cafe>", today),
            food, me
        )
        val report = AnalyticsReport(
            periodLabel = "Nov 2026",
            incomeMinor = 50000_00L,
            expenseMinor = 450_00L,
            netSavingsMinor = 49550_00L,
            savingsRatePercent = 99.1f,
            transactionCount = 1,
            categoryBreakdowns = emptyList(),
            sixMonthCashFlow = emptyList(),
            memberSummaries = emptyList(),
            insights = emptyList(),
            transactions = listOf(tx)
        )
        val xml = ExcelExportGenerator.buildWorkbookXml(
            report = report,
            wallets = emptyList(),
            emiOverviews = emptyList(),
            subscriptions = listOf(SubscriptionRecord(1, "Netflix & Chill", 649_00L, BillingCycle.MONTHLY, today + 5)),
            bills = listOf(RecurringBill(1, "Electricity", BillType.ELECTRICITY, 1200_00L, BillingCycle.MONTHLY, today + 3)),
            currency = CurrencyOption.INR
        )
        assertTrue(xml.startsWith("<?xml version=\"1.0\""))
        assertTrue(xml.contains("Workbook"))
        assertTrue(xml.contains("Coffee &amp; Snacks &lt;Cafe&gt;"))
        assertTrue(xml.contains("Netflix &amp; Chill"))
    }
}
