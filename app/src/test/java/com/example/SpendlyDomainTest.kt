package com.example

import com.example.data.security.BackupCrypto
import com.example.domain.model.Budget
import com.example.domain.model.BudgetAlertStatus
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FamilyMember
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ReportPeriod
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.util.AnalyticsEngine
import com.example.domain.util.CsvProcessor
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SpendlyDomainTest {

    @Test
    fun `money formatter formats INR Indian grouping and parses minor units`() {
        assertEquals("₹1,24,500", MoneyFormatter.format(12450000L, CurrencyOption.INR))
        assertEquals("₹1,250.50", MoneyFormatter.format(125050L, CurrencyOption.INR))
        assertEquals(125050L, MoneyFormatter.parseToMinorUnits("1,250.50"))
        assertNull(MoneyFormatter.parseToMinorUnits("0"))
        assertNull(MoneyFormatter.parseToMinorUnits("-10"))
    }

    @Test
    fun `analytics computes dashboard totals, budgets, and family breakdown accurately`() {
        val ym = YearMonth.of(2026, 11)
        val day1 = ym.atDay(1).toEpochDay()
        val day5 = ym.atDay(5).toEpochDay()

        val me = FamilyMember(id = 1, name = "Me", relationship = "Primary", avatarColorHex = 0xFFD4AF37, isDefault = true)
        val partner = FamilyMember(id = 2, name = "Partner", relationship = "Spouse", avatarColorHex = 0xFF10B981)
        val food = Category(id = 1, name = "Food", type = TransactionType.EXPENSE, iconKey = "restaurant", colorHex = 0xFFE67E22)
        val salary = Category(id = 2, name = "Salary", type = TransactionType.INCOME, iconKey = "payments", colorHex = 0xFF10B981)

        val txs = listOf(
            TransactionWithDetails(
                TransactionRecord(1, TransactionType.INCOME, 5000000L, 2, 1, PaymentMethod.BANK_TRANSFER, "Nov Salary", day1),
                salary,
                me
            ),
            TransactionWithDetails(
                TransactionRecord(2, TransactionType.EXPENSE, 450000L, 1, 1, PaymentMethod.GOOGLE_PAY, "Dinner", day5),
                food,
                me
            ),
            TransactionWithDetails(
                TransactionRecord(3, TransactionType.EXPENSE, 500000L, 1, 2, PaymentMethod.PHONEPE, "Groceries", day5),
                food,
                partner
            )
        )

        val budgets = listOf(
            Budget(id = 1, monthKey = DateUtils.monthKey(ym), categoryId = null, limitMinor = 1000000L)
        )

        val summary = AnalyticsEngine.buildDashboardSummary(
            allTransactions = txs,
            budgetsForMonth = budgets,
            categories = listOf(food, salary),
            selectedMonth = ym,
            selectedMemberId = null,
            alertThresholdPercent = 85,
            defaultMonthlyBudgetMinor = 0L
        )

        assertEquals(5000000L, summary.monthIncomeMinor)
        assertEquals(950000L, summary.monthExpenseMinor)
        assertEquals(4050000L, summary.allTimeBalanceMinor)
        assertNotNull(summary.overallBudgetStatus)
        assertEquals(BudgetAlertStatus.APPROACHING, summary.overallBudgetStatus?.status)

        val report = AnalyticsEngine.buildReport(
            allTransactions = txs,
            members = listOf(me, partner),
            period = ReportPeriod.MONTHLY,
            anchorDate = LocalDate.of(2026, 11, 10),
            selectedMemberId = null,
            currency = CurrencyOption.INR
        )
        assertEquals(2, report.memberSummaries.size)
        assertEquals(500000L, report.memberSummaries.first().expenseMinor)
    }

    @Test
    fun `csv processor exports, parses, and prevents duplicates`() {
        val food = Category(id = 1, name = "Food", type = TransactionType.EXPENSE, iconKey = "restaurant", colorHex = 0xFFE67E22)
        val salary = Category(id = 2, name = "Salary", type = TransactionType.INCOME, iconKey = "payments", colorHex = 0xFF10B981)
        val csv = """
            Date,Description,Debit,Credit,PaymentMethod
            2026-11-10,"Swiggy Dinner, Cafe",450.00,,Google Pay
            2026-11-11,Monthly Salary,,50000.00,Bank Transfer
            2026-11-10,"Swiggy Dinner, Cafe",450.00,,Google Pay
        """.trimIndent()

        val parsed = CsvProcessor.parseCsvStatement(csv, listOf(food, salary), emptySet())
        assertEquals(3, parsed.size)
        assertEquals(TransactionType.EXPENSE, parsed[0].type)
        assertEquals(45000L, parsed[0].amountMinor)
        assertEquals(PaymentMethod.GOOGLE_PAY, parsed[0].paymentMethod)
        assertEquals(1L, parsed[0].suggestedCategoryId)
        assertFalse(parsed[0].isDuplicate)

        assertEquals(TransactionType.INCOME, parsed[1].type)
        assertEquals(5000000L, parsed[1].amountMinor)
        assertTrue(parsed[2].isDuplicate)
    }

    @Test
    fun `pin hashing and backup encryption round-trip succeeds`() {
        val (salt, hash) = BackupCrypto.hashPin("2580")
        assertTrue(BackupCrypto.verifyPin("2580", salt, hash))
        assertFalse(BackupCrypto.verifyPin("1234", salt, hash))

        val payload = "{\"version\":1,\"test\":\"spendly\"}"
        val encrypted = BackupCrypto.encryptBackup(payload, "SecretPass#2026")
        assertTrue(BackupCrypto.isEncryptedBackup(encrypted))
        assertEquals(payload, BackupCrypto.decryptBackup(encrypted, "SecretPass#2026"))
    }
}
