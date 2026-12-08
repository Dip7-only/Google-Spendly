package com.example

import com.example.data.export.ExportFilterConfig
import com.example.data.export.ExportReportType
import com.example.data.export.ReportExportEngine
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FamilyMember
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.model.Wallet
import com.example.domain.model.WalletBalanceSummary
import com.example.domain.model.WalletType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream

class Spendly51ExportAndDesignTest {

    private val catSalary = Category(id = 1, name = "Salary", type = TransactionType.INCOME, iconKey = "work", colorHex = 0xFF00D68FL)
    private val catFood = Category(id = 2, name = "Food & Dining", type = TransactionType.EXPENSE, iconKey = "restaurant", colorHex = 0xFFFF4D6DL)
    private val catRent = Category(id = 3, name = "Home Rent", type = TransactionType.EXPENSE, iconKey = "home", colorHex = 0xFFE5B94BL)
    private val categories = listOf(catSalary, catFood, catRent)

    private val memberA = FamilyMember(id = 1, name = "Aarav", relationship = "Self", avatarColorHex = 0xFF00D68FL, isDefault = true)
    private val memberB = FamilyMember(id = 2, name = "Meera", relationship = "Spouse", avatarColorHex = 0xFFE5B94BL)
    private val members = listOf(memberA, memberB)

    private val walletBank = Wallet(id = 1, name = "Primary Bank", type = WalletType.BANK, openingBalanceMinor = 10000_00L)

    private fun sampleTransactions(): List<TransactionWithDetails> = listOf(
        TransactionWithDetails(
            transaction = TransactionRecord(
                id = 1,
                type = TransactionType.INCOME,
                amountMinor = 80000_00L,
                categoryId = catSalary.id,
                memberId = memberA.id,
                walletId = walletBank.id,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                note = "Monthly salary, Q1 bonus",
                dateEpochDay = LocalDate.of(2026, 3, 1).toEpochDay()
            ),
            category = catSalary,
            member = memberA,
            wallet = walletBank
        ),
        TransactionWithDetails(
            transaction = TransactionRecord(
                id = 2,
                type = TransactionType.EXPENSE,
                amountMinor = 25000_00L,
                categoryId = catRent.id,
                memberId = memberA.id,
                walletId = walletBank.id,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                note = "March rent",
                dateEpochDay = LocalDate.of(2026, 3, 5).toEpochDay()
            ),
            category = catRent,
            member = memberA,
            wallet = walletBank
        ),
        TransactionWithDetails(
            transaction = TransactionRecord(
                id = 3,
                type = TransactionType.EXPENSE,
                amountMinor = 4500_50L,
                categoryId = catFood.id,
                memberId = memberB.id,
                walletId = walletBank.id,
                paymentMethod = PaymentMethod.GOOGLE_PAY,
                note = "Dinner & groceries \"special\"",
                dateEpochDay = LocalDate.of(2026, 4, 10).toEpochDay()
            ),
            category = catFood,
            member = memberB,
            wallet = walletBank
        )
    )

    @Test
    fun filtersByDateRangeTypeCategoryAndMemberAccurately() {
        val txs = sampleTransactions()

        // 1. Income report
        val incomeReport = ReportExportEngine.buildPreparedReport(
            allTransactions = txs,
            categories = categories,
            members = members,
            currency = CurrencyOption.INR,
            config = ExportFilterConfig(reportType = ExportReportType.INCOME_REPORT)
        )
        assertEquals(1, incomeReport.transactions.size)
        assertEquals(80000_00L, incomeReport.totalIncomeMinor)
        assertEquals(0L, incomeReport.totalExpenseMinor)
        assertEquals(80000_00L, incomeReport.netMinor)

        // 2. Expense report filtered by memberB
        val memberBExpenses = ReportExportEngine.buildPreparedReport(
            allTransactions = txs,
            categories = categories,
            members = members,
            currency = CurrencyOption.INR,
            config = ExportFilterConfig(
                reportType = ExportReportType.EXPENSE_REPORT,
                memberId = memberB.id
            )
        )
        assertEquals(1, memberBExpenses.transactions.size)
        assertEquals(4500_50L, memberBExpenses.totalExpenseMinor)
        assertEquals("Food & Dining", memberBExpenses.categoryRows.first().categoryName)

        // 3. Date range filter (March 2026 only) + inverted dates normalization
        val marStart = LocalDate.of(2026, 3, 1).toEpochDay()
        val marEnd = LocalDate.of(2026, 3, 31).toEpochDay()
        val marchReport = ReportExportEngine.buildPreparedReport(
            allTransactions = txs,
            categories = categories,
            members = members,
            currency = CurrencyOption.INR,
            config = ExportFilterConfig(
                reportType = ExportReportType.MONTHLY_REPORT,
                startEpochDay = marEnd, // intentionally inverted to verify swap safety
                endEpochDay = marStart
            )
        )
        assertEquals(2, marchReport.transactions.size)
        assertEquals(80000_00L, marchReport.totalIncomeMinor)
        assertEquals(25000_00L, marchReport.totalExpenseMinor)
        assertEquals(55000_00L, marchReport.netMinor)
        assertEquals(1, marchReport.periodRows.size)
        assertEquals("Mar 2026", marchReport.periodRows.first().periodLabel)

        // 4. Category filter
        val rentOnly = ReportExportEngine.buildPreparedReport(
            allTransactions = txs,
            categories = categories,
            members = members,
            currency = CurrencyOption.INR,
            config = ExportFilterConfig(
                reportType = ExportReportType.CATEGORY_WISE,
                categoryId = catRent.id
            )
        )
        assertEquals(1, rentOnly.transactions.size)
        assertEquals(25000_00L, rentOnly.totalExpenseMinor)
    }

    @Test
    fun csvExportIncludesUtf8BomProperEscapingAndAllReportTypes() {
        val txs = sampleTransactions()
        for (type in ExportReportType.entries) {
            val prepared = ReportExportEngine.buildPreparedReport(
                allTransactions = txs,
                categories = categories,
                members = members,
                currency = CurrencyOption.INR,
                config = ExportFilterConfig(reportType = type)
            )
            val csv = ReportExportEngine.buildCsv(prepared)
            assertTrue("CSV must start with UTF-8 BOM for $type", csv.startsWith("\uFEFF"))
            assertTrue("CSV must contain report title for $type", csv.contains(type.title))
            assertTrue("CSV must contain currency code INR", csv.contains("INR"))
        }

        val allCsv = ReportExportEngine.buildCsv(
            ReportExportEngine.buildPreparedReport(
                allTransactions = txs,
                categories = categories,
                members = members,
                currency = CurrencyOption.INR,
                config = ExportFilterConfig(reportType = ExportReportType.ALL_TRANSACTIONS)
            )
        )
        assertTrue("Comma field must be RFC-4180 quoted", allCsv.contains("\"Monthly salary, Q1 bonus\""))
        assertTrue("Double quotes must be escaped", allCsv.contains("\"Dinner & groceries \"\"special\"\"\""))
    }

    @Test
    fun xlsxExportGeneratesValidOoxmlZipArchiveWithAccurateSheets() {
        val txs = sampleTransactions()
        val prepared = ReportExportEngine.buildPreparedReport(
            allTransactions = txs,
            categories = categories,
            members = members,
            currency = CurrencyOption.INR,
            config = ExportFilterConfig(reportType = ExportReportType.MONTHLY_REPORT)
        )
        val wallets = listOf(
            WalletBalanceSummary(
                wallet = walletBank,
                currentBalanceMinor = 60499_50L,
                totalIncomeMinor = 80000_00L,
                totalExpenseMinor = 29500_50L,
                totalTransferInMinor = 0L,
                totalTransferOutMinor = 0L,
                isLowBalance = false
            )
        )

        val out = ByteArrayOutputStream()
        ReportExportEngine.writeXlsx(prepared = prepared, outputStream = out, wallets = wallets)
        val bytes = out.toByteArray()
        assertTrue("XLSX must start with ZIP PK header", bytes.size > 200 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte())

        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/_rels/workbook.xml.rels"))
        assertTrue(entries.containsKey("xl/styles.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet2.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet3.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet4.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet5.xml"))

        val workbookXml = entries["xl/workbook.xml"]!!
        assertTrue(workbookXml.contains("Summary"))
        assertTrue(workbookXml.contains("Monthly_Summary"))
        assertTrue(workbookXml.contains("Categories"))
        assertTrue(workbookXml.contains("Transactions"))
        assertTrue(workbookXml.contains("Wallets"))

        val summarySheet = entries["xl/worksheets/sheet1.xml"]!!
        assertTrue(summarySheet.contains("80000.00"))
        assertTrue(summarySheet.contains("29500.50"))
        assertTrue(summarySheet.contains("50499.50"))

        val txSheet = entries["xl/worksheets/sheet4.xml"]!!
        assertTrue("XML ampersand must be escaped", txSheet.contains("Food &amp; Dining"))
        assertTrue("Exact expense amount must appear", txSheet.contains("4500.50"))
    }

    @Test
    fun portablePdfHandlesEmptyAndLargeMultiPageDatasetsWithoutTruncation() {
        // Empty dataset check
        val emptyPrepared = ReportExportEngine.buildPreparedReport(
            allTransactions = emptyList(),
            categories = categories,
            members = members,
            currency = CurrencyOption.USD,
            config = ExportFilterConfig(reportType = ExportReportType.ALL_TRANSACTIONS)
        )
        val emptyOut = ByteArrayOutputStream()
        ReportExportEngine.writePortablePdf(emptyPrepared, emptyOut)
        val emptyPdfStr = emptyOut.toByteArray().toString(Charsets.ISO_8859_1)
        assertTrue(emptyPdfStr.startsWith("%PDF-1.4"))
        assertTrue(emptyPdfStr.trimEnd().endsWith("%%EOF"))
        assertTrue(emptyPdfStr.contains("No transactions matched"))

        // Large 150-row dataset check (proving zero 80-row silent truncation!)
        val baseDay = LocalDate.of(2026, 1, 1).toEpochDay()
        val largeList = (1..150).map { i ->
            TransactionWithDetails(
                transaction = TransactionRecord(
                    id = i.toLong(),
                    type = TransactionType.EXPENSE,
                    amountMinor = 100_00L,
                    categoryId = catFood.id,
                    memberId = memberA.id,
                    walletId = walletBank.id,
                    paymentMethod = PaymentMethod.CASH,
                    note = "Entry #$i",
                    dateEpochDay = baseDay + (i % 60)
                ),
                category = catFood,
                member = memberA,
                wallet = walletBank
            )
        }
        val largePrepared = ReportExportEngine.buildPreparedReport(
            allTransactions = largeList,
            categories = categories,
            members = members,
            currency = CurrencyOption.INR,
            config = ExportFilterConfig(reportType = ExportReportType.EXPENSE_REPORT)
        )
        val largeOut = ByteArrayOutputStream()
        ReportExportEngine.writePortablePdf(largePrepared, largeOut)
        val largePdfStr = largeOut.toByteArray().toString(Charsets.ISO_8859_1)

        assertTrue(largePdfStr.startsWith("%PDF-1.4"))
        assertTrue(largePdfStr.trimEnd().endsWith("%%EOF"))
        assertTrue("Must paginate across multiple pages", largePdfStr.contains("Page 3 of"))
        assertTrue("Must contain row #150 (no 80-row truncation)", largePdfStr.contains("Entry #150"))
        assertTrue("Must contain accurate total INR 15,000", largePdfStr.contains("INR 15,000"))
        assertFalse("Must not truncate at 80", largePrepared.transactions.size == 80)
    }
}
