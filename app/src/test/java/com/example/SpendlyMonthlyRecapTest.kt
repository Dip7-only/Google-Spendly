package com.example

import com.example.data.preferences.AppSettings
import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FamilyMember
import com.example.domain.model.PaymentMethod
import com.example.domain.model.SavingsGoal
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.util.DateUtils
import com.example.domain.util.MonthlyRecapEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class SpendlyMonthlyRecapTest {

    private val me = FamilyMember(1, "Ayan", "Primary", 0xFF00D68F, isDefault = true)
    private val food = Category(1, "Food", TransactionType.EXPENSE, "restaurant", 0xFFE67E22)
    private val bills = Category(2, "Bills", TransactionType.EXPENSE, "receipt", 0xFF3498DB)
    private val salary = Category(3, "Salary", TransactionType.INCOME, "payments", 0xFF00D68F)

    @Test
    fun `availableCompletedMonths excludes current and future months`() {
        val currentMonth = YearMonth.of(2026, 11)
        val txs = listOf(
            TransactionWithDetails(
                TransactionRecord(1, TransactionType.EXPENSE, 10000L, 1, 1, PaymentMethod.CASH, "Aug food", YearMonth.of(2026, 8).atDay(12).toEpochDay()),
                food, me
            ),
            TransactionWithDetails(
                TransactionRecord(2, TransactionType.EXPENSE, 20000L, 1, 1, PaymentMethod.CASH, "Nov food", YearMonth.of(2026, 11).atDay(5).toEpochDay()),
                food, me
            ),
            TransactionWithDetails(
                TransactionRecord(3, TransactionType.EXPENSE, 20000L, 1, 1, PaymentMethod.CASH, "Dec future", YearMonth.of(2026, 12).atDay(1).toEpochDay()),
                food, me
            )
        )

        val completed = MonthlyRecapEngine.availableCompletedMonths(txs, currentMonth = currentMonth)

        assertFalse(completed.contains(YearMonth.of(2026, 11)))
        assertFalse(completed.contains(YearMonth.of(2026, 12)))
        assertTrue(completed.contains(YearMonth.of(2026, 10)))
        assertTrue(completed.contains(YearMonth.of(2026, 8)))
        assertEquals(YearMonth.of(2026, 10), completed.first())
    }

    @Test
    fun `buildMonthlyRecap computes totals, comparison, highest category, largest tx, and 6-month trend`() {
        val currentMonth = YearMonth.of(2026, 11)
        val oct = YearMonth.of(2026, 10)
        val sep = YearMonth.of(2026, 9)

        val txs = listOf(
            // Sep baseline: Income 50,000, Expense 20,000
            TransactionWithDetails(
                TransactionRecord(1, TransactionType.INCOME, 50000_00L, 3, 1, PaymentMethod.BANK_TRANSFER, "Sep Salary", sep.atDay(1).toEpochDay()),
                salary, me
            ),
            TransactionWithDetails(
                TransactionRecord(2, TransactionType.EXPENSE, 20000_00L, 2, 1, PaymentMethod.BANK_TRANSFER, "Sep Rent", sep.atDay(3).toEpochDay()),
                bills, me
            ),
            // Oct completed month: Income 60,000, Expenses 15,000 (Bills) + 5,000 + 3,000 + 2,000 = 25,000
            TransactionWithDetails(
                TransactionRecord(3, TransactionType.INCOME, 60000_00L, 3, 1, PaymentMethod.BANK_TRANSFER, "Oct Salary", oct.atDay(1).toEpochDay()),
                salary, me
            ),
            TransactionWithDetails(
                TransactionRecord(4, TransactionType.EXPENSE, 15000_00L, 2, 1, PaymentMethod.BANK_TRANSFER, "Oct Rent pin: 4321", oct.atDay(2).toEpochDay()),
                bills, me
            ),
            TransactionWithDetails(
                TransactionRecord(5, TransactionType.EXPENSE, 5000_00L, 1, 1, PaymentMethod.GOOGLE_PAY, "Groceries", oct.atDay(8).toEpochDay()),
                food, me
            ),
            TransactionWithDetails(
                TransactionRecord(6, TransactionType.EXPENSE, 3000_00L, 1, 1, PaymentMethod.CASH, "Dinner", oct.atDay(15).toEpochDay()),
                food, me
            ),
            TransactionWithDetails(
                TransactionRecord(7, TransactionType.EXPENSE, 2000_00L, 1, 1, PaymentMethod.PHONEPE, "Lunch", oct.atDay(22).toEpochDay()),
                food, me
            )
        )

        val budgets = listOf(
            Budget(1, DateUtils.monthKey(oct), null, 30000_00L)
        )
        val goals = listOf(
            SavingsGoal(1, "Emergency Fund", 100000_00L, 50000_00L, 10000_00L)
        )

        val octRecap = MonthlyRecapEngine.buildMonthlyRecap(
            targetMonth = oct,
            allTransactions = txs,
            budgets = budgets,
            savingsGoals = goals,
            settings = AppSettings(currency = CurrencyOption.INR),
            currentMonth = currentMonth
        )

        assertTrue(octRecap.isCompletedMonth)
        assertEquals(60000_00L, octRecap.totalIncomeMinor)
        assertEquals(25000_00L, octRecap.totalExpenseMinor)
        assertEquals(35000_00L, octRecap.netSavingsMinor)
        assertEquals(5000_00L, octRecap.expenseDeltaMinor)
        assertEquals(10000_00L, octRecap.incomeDeltaMinor)
        assertEquals("Bills", octRecap.highestSpendingCategory?.category?.name)
        assertEquals(15000_00L, octRecap.highestSpendingCategory?.totalMinor)
        assertNotNull(octRecap.largestExpenseTransaction)
        assertEquals(15000_00L, octRecap.largestExpenseTransaction?.transaction?.amountMinor)
        assertEquals(6, octRecap.sixMonthTrend.size)
        assertEquals(oct.lengthOfMonth(), octRecap.dailySeries.size)
        assertFalse(octRecap.promptContextText.contains("4321"))
        assertTrue(octRecap.promptContextText.contains("[REDACTED]"))

        val novPreview = MonthlyRecapEngine.buildMonthlyRecap(
            targetMonth = currentMonth,
            allTransactions = txs,
            budgets = budgets,
            savingsGoals = goals,
            settings = AppSettings(currency = CurrencyOption.INR),
            currentMonth = currentMonth
        )
        assertFalse(novPreview.isCompletedMonth)
    }

    @Test
    fun `calculateFinancialScore is transparent and independent of raw income size`() {
        val oct = YearMonth.of(2026, 10)
        // Modest-income user earning 10,000, spending 7,000 evenly across 4 days within an 8,000 budget (30% savings rate)
        val modestExpenses = listOf(1, 7, 14, 21).mapIndexed { idx, day ->
            TransactionWithDetails(
                TransactionRecord(idx.toLong() + 1, TransactionType.EXPENSE, 1750_00L, 1, 1, PaymentMethod.CASH, "Day $day", oct.atDay(day).toEpochDay()),
                food, me
            )
        }
        val modestScore = MonthlyRecapEngine.calculateFinancialScore(
            monthExpenses = modestExpenses,
            totalIncomeMinor = 10000_00L,
            totalExpenseMinor = 7000_00L,
            netSavingsMinor = 3000_00L,
            budgetLimitMinor = 8000_00L,
            savingsGoals = listOf(SavingsGoal(1, "Laptop", 20000_00L, 15000_00L, 2500_00L))
        )

        // High-income user earning 200,000, overspending 230,000 vs 150,000 budget mostly in 1 spike day (-15% savings rate)
        val highEarnerOverspend = listOf(
            TransactionWithDetails(TransactionRecord(10, TransactionType.EXPENSE, 200000_00L, 2, 1, PaymentMethod.CREDIT_CARD, "Spike", oct.atDay(5).toEpochDay()), bills, me),
            TransactionWithDetails(TransactionRecord(11, TransactionType.EXPENSE, 15000_00L, 1, 1, PaymentMethod.CREDIT_CARD, "Dinner", oct.atDay(12).toEpochDay()), food, me),
            TransactionWithDetails(TransactionRecord(12, TransactionType.EXPENSE, 15000_00L, 1, 1, PaymentMethod.CREDIT_CARD, "Trip", oct.atDay(20).toEpochDay()), food, me)
        )
        val overspendScore = MonthlyRecapEngine.calculateFinancialScore(
            monthExpenses = highEarnerOverspend,
            totalIncomeMinor = 200000_00L,
            totalExpenseMinor = 230000_00L,
            netSavingsMinor = -30000_00L,
            budgetLimitMinor = 150000_00L,
            savingsGoals = listOf(SavingsGoal(1, "Laptop", 20000_00L, 15000_00L, 2500_00L))
        )

        assertEquals(4, modestScore.pillars.size)
        assertEquals(modestScore.pillars.sumOf { it.points }, modestScore.totalScore)
        assertTrue(modestScore.totalScore in 85..100)
        assertTrue(modestScore.totalScore > overspendScore.totalScore)
        assertTrue(overspendScore.totalScore < 55)
    }
}
