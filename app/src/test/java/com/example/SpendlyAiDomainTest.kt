package com.example

import com.example.data.ai.AiRateLimiter
import com.example.data.ai.FinancialContextBuilder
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SpendlyAiDomainTest {

    @Test
    fun `sanitizeText redacts card numbers and PIN patterns while preserving normal notes`() {
        val raw = "Paid electricity bill pin: 4829 and card 4532 1234 5678 9012"
        val clean = FinancialContextBuilder.sanitizeText(raw)
        assertFalse(clean.contains("4829"))
        assertFalse(clean.contains("9012"))
        assertTrue(clean.contains("[REDACTED]"))
        assertTrue(clean.contains("Paid electricity bill"))
    }

    @Test
    fun `buildSnapshot calculates month comparison, unusual spend, recurring bills, and savings goal context`() {
        val currentMonth = YearMonth.of(2026, 11)
        val prevMonth = currentMonth.minusMonths(1)
        val today = LocalDate.of(2026, 11, 20)

        val me = FamilyMember(id = 1, name = "Ayan", relationship = "Primary", avatarColorHex = 0xFF00D68F, isDefault = true)
        val food = Category(id = 1, name = "Food", type = TransactionType.EXPENSE, iconKey = "restaurant", colorHex = 0xFFE67E22)
        val bills = Category(id = 2, name = "Bills", type = TransactionType.EXPENSE, iconKey = "receipt", colorHex = 0xFF3498DB)
        val salary = Category(id = 3, name = "Salary", type = TransactionType.INCOME, iconKey = "payments", colorHex = 0xFF00D68F)

        val txs = listOf(
            // Prev month food = ₹1,000, prev month recurring WiFi = ₹799
            TransactionWithDetails(
                TransactionRecord(1, TransactionType.EXPENSE, 100000L, 1, 1, PaymentMethod.GOOGLE_PAY, "Lunch", prevMonth.atDay(10).toEpochDay()),
                food, me
            ),
            TransactionWithDetails(
                TransactionRecord(2, TransactionType.EXPENSE, 79900L, 2, 1, PaymentMethod.BANK_TRANSFER, "Fiber WiFi", prevMonth.atDay(5).toEpochDay()),
                bills, me
            ),
            // Current month salary = ₹60,000
            TransactionWithDetails(
                TransactionRecord(3, TransactionType.INCOME, 6000000L, 3, 1, PaymentMethod.BANK_TRANSFER, "Monthly Salary", currentMonth.atDay(1).toEpochDay()),
                salary, me
            ),
            // Current month food = ₹3,000 (+200% -> unusual spend!)
            TransactionWithDetails(
                TransactionRecord(4, TransactionType.EXPENSE, 300000L, 1, 1, PaymentMethod.PHONEPE, "Family Dinner", currentMonth.atDay(18).toEpochDay()),
                food, me
            ),
            // Current month recurring WiFi = ₹799
            TransactionWithDetails(
                TransactionRecord(5, TransactionType.EXPENSE, 79900L, 2, 1, PaymentMethod.BANK_TRANSFER, "Fiber WiFi", currentMonth.atDay(5).toEpochDay()),
                bills, me
            )
        )

        val goals = listOf(
            SavingsGoal(id = 1, title = "Emergency Fund", targetMinor = 10000000L, savedMinor = 2500000L, monthlyTargetMinor = 500000L)
        )
        val budgets = listOf(
            Budget(id = 1, monthKey = DateUtils.monthKey(currentMonth), categoryId = null, limitMinor = 2000000L)
        )

        val snapshot = FinancialContextBuilder.buildSnapshot(
            allTransactions = txs,
            budgets = budgets,
            categories = listOf(food, bills, salary),
            members = listOf(me),
            savingsGoals = goals,
            settings = AppSettings(currency = CurrencyOption.INR),
            selectedMonth = currentMonth,
            today = today
        )

        assertEquals(6000000L, snapshot.currentMonthIncomeMinor)
        assertEquals(379900L, snapshot.currentMonthExpenseMinor)
        assertEquals(179900L, snapshot.previousMonthExpenseMinor)
        assertEquals("Food", snapshot.highestCategoryName)
        assertEquals(300000L, snapshot.highestCategoryMinor)
        assertEquals("Strong", snapshot.healthScoreLabel)
        assertTrue(snapshot.unusualSpends.any { it.categoryName == "Food" && it.increasePercent == 200 })
        assertTrue(snapshot.recurringCandidates.any { it.label == "Fiber WiFi" && it.occurrences == 2 })
        assertTrue(snapshot.promptText.contains("Emergency Fund"))
    }

    @Test
    fun `checkDuplicateCandidate and detectPaymentMethodFromText handle English and Bengali inputs`() {
        val food = Category(id = 1, name = "Food", type = TransactionType.EXPENSE, iconKey = "restaurant", colorHex = 0xFFE67E22)
        val me = FamilyMember(id = 1, name = "Me", relationship = "Primary", avatarColorHex = 0xFF00D68F, isDefault = true)
        val day = LocalDate.of(2026, 11, 20).toEpochDay()
        val existing = listOf(
            TransactionWithDetails(
                TransactionRecord(10, TransactionType.EXPENSE, 45000L, 1, 1, PaymentMethod.GOOGLE_PAY, "Groceries", day),
                food, me
            )
        )

        val dupWarning = FinancialContextBuilder.checkDuplicateCandidate(
            amountMinor = 45000L,
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            epochDay = day + 1,
            existingTransactions = existing
        )
        assertNotNull(dupWarning)

        val noDupWarning = FinancialContextBuilder.checkDuplicateCandidate(
            amountMinor = 99000L,
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            epochDay = day,
            existingTransactions = existing
        )
        assertNull(noDupWarning)

        assertEquals(PaymentMethod.GOOGLE_PAY, FinancialContextBuilder.detectPaymentMethodFromText("Paid via GPay 450"))
        assertEquals(PaymentMethod.CASH, FinancialContextBuilder.detectPaymentMethodFromText("নগদ ৪৫০ টাকা"))
        assertEquals(PaymentMethod.BANK_TRANSFER, FinancialContextBuilder.detectPaymentMethodFromText("NEFT bank transfer"))
    }

    @Test
    fun `rateLimiter enforces cooldown and per-minute cap`() {
        val limiter = AiRateLimiter(minCooldownMillis = 1_000L, maxRequestsPerMinute = 3)
        assertNull(limiter.checkAndRecord(1_000L))
        assertNotNull(limiter.checkAndRecord(1_500L)) // cooldown violation
        assertNull(limiter.checkAndRecord(2_100L))
        assertNull(limiter.checkAndRecord(3_200L))
        assertNotNull(limiter.checkAndRecord(4_500L)) // per-minute cap reached
        assertNull(limiter.checkAndRecord(62_000L)) // expired old window
    }
}
