package com.example.data.export

import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.EmiLoanOverview
import com.example.domain.model.FamilyMember
import com.example.domain.model.RecurringBill
import com.example.domain.model.SubscriptionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.model.WalletBalanceSummary
import com.example.domain.util.DateUtils
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ExportFormat(
    val displayLabel: String,
    val extension: String,
    val mimeType: String
) {
    PDF("PDF Report", "pdf", "application/pdf"),
    XLSX("Excel (.xlsx)", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    CSV("CSV Spreadsheet", "csv", "text/csv")
}

enum class ExportReportType(
    val title: String,
    val shortLabel: String,
    val fileSlug: String
) {
    ALL_TRANSACTIONS("All Transactions Report", "All", "All_Transactions"),
    INCOME_REPORT("Income Report", "Income", "Income_Report"),
    EXPENSE_REPORT("Expense Report", "Expense", "Expense_Report"),
    CATEGORY_WISE("Category-wise Report", "Categories", "Category_Wise"),
    MONTHLY_REPORT("Monthly Report", "Monthly", "Monthly_Report"),
    YEARLY_REPORT("Yearly Report", "Yearly", "Yearly_Report")
}

data class ExportFilterConfig(
    val reportType: ExportReportType = ExportReportType.ALL_TRANSACTIONS,
    val startEpochDay: Long? = null,
    val endEpochDay: Long? = null,
    val transactionType: TransactionType? = null,
    val categoryId: Long? = null,
    val memberId: Long? = null
)

data class ExportCategoryRow(
    val categoryName: String,
    val type: TransactionType,
    val transactionCount: Int,
    val totalMinor: Long,
    val percentage: Float
)

data class ExportPeriodRow(
    val periodKey: String,
    val periodLabel: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netMinor: Long,
    val transactionCount: Int
)

data class PreparedExportReport(
    val config: ExportFilterConfig,
    val title: String,
    val dateRangeLabel: String,
    val filterSummary: String,
    val currency: CurrencyOption,
    val generatedAtMillis: Long,
    val transactions: List<TransactionWithDetails>,
    val totalIncomeMinor: Long,
    val totalExpenseMinor: Long,
    val netMinor: Long,
    val savingsRatePercent: Float,
    val categoryRows: List<ExportCategoryRow>,
    val periodRows: List<ExportPeriodRow>,
    val suggestedFileBaseName: String
) {
    val isEmpty: Boolean get() = transactions.isEmpty()
}

/**
 * Production-grade offline report generator supporting:
 * - Genuine OOXML Excel (.xlsx) ZIP workbooks
 * - UTF-8 BOM RFC-4180 CSV exports
 * - Pure-JVM multi-page PDF 1.4 documents (fallback + unit-testable)
 * Zero external heavy libraries; handles empty and multi-thousand-row datasets cleanly.
 */
object ReportExportEngine {

    private val monthLabelFmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)

    fun buildPreparedReport(
        allTransactions: List<TransactionWithDetails>,
        categories: List<Category>,
        members: List<FamilyMember>,
        currency: CurrencyOption,
        config: ExportFilterConfig,
        generatedAtMillis: Long = System.currentTimeMillis()
    ): PreparedExportReport {
        val effectiveType: TransactionType? = when (config.reportType) {
            ExportReportType.INCOME_REPORT -> TransactionType.INCOME
            ExportReportType.EXPENSE_REPORT -> TransactionType.EXPENSE
            else -> config.transactionType
        }

        val normalizedStart = config.startEpochDay
        val normalizedEnd = config.endEpochDay
        val (safeStart, safeEnd) = if (normalizedStart != null && normalizedEnd != null && normalizedStart > normalizedEnd) {
            normalizedEnd to normalizedStart
        } else {
            normalizedStart to normalizedEnd
        }

        val filtered = allTransactions
            .asSequence()
            .filter { item ->
                val tx = item.transaction
                if (effectiveType != null && tx.type != effectiveType) return@filter false
                if (safeStart != null && tx.dateEpochDay < safeStart) return@filter false
                if (safeEnd != null && tx.dateEpochDay > safeEnd) return@filter false
                if (config.categoryId != null && tx.categoryId != config.categoryId) return@filter false
                if (config.memberId != null && tx.memberId != config.memberId) return@filter false
                true
            }
            .sortedWith(
                compareByDescending<TransactionWithDetails> { it.transaction.dateEpochDay }
                    .thenByDescending { it.transaction.createdAt }
            )
            .toList()

        val totalIncome = filtered
            .asSequence()
            .filter { it.transaction.type == TransactionType.INCOME }
            .sumOf { it.transaction.amountMinor }

        val totalExpense = filtered
            .asSequence()
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .sumOf { it.transaction.amountMinor }

        val net = totalIncome - totalExpense
        val savingsRate = if (totalIncome > 0L) {
            ((net.toDouble() / totalIncome.toDouble()) * 100.0).toFloat()
        } else {
            0f
        }

        // Category breakdown
        val groupedByCat = filtered.groupBy { item ->
            (item.category?.name ?: "Other") to item.transaction.type
        }
        val categoryRows = groupedByCat.map { (key, list) ->
            val (name, type) = key
            val sum = list.sumOf { it.transaction.amountMinor }
            val denom = if (type == TransactionType.INCOME) totalIncome else totalExpense
            val pct = if (denom > 0L) ((sum.toDouble() / denom.toDouble()) * 100.0).toFloat() else 0f
            ExportCategoryRow(
                categoryName = name,
                type = type,
                transactionCount = list.size,
                totalMinor = sum,
                percentage = pct
            )
        }.sortedWith(
            compareBy<ExportCategoryRow> { if (it.type == TransactionType.EXPENSE) 0 else 1 }
                .thenByDescending { it.totalMinor }
        )

        // Period breakdown (Monthly or Yearly)
        val groupByYear = config.reportType == ExportReportType.YEARLY_REPORT
        val periodRows = if (groupByYear) {
            filtered.groupBy { LocalDate.ofEpochDay(it.transaction.dateEpochDay).year }
                .entries
                .sortedByDescending { it.key }
                .map { (year, list) ->
                    val inc = list.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
                    val exp = list.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
                    ExportPeriodRow(
                        periodKey = year.toString(),
                        periodLabel = year.toString(),
                        incomeMinor = inc,
                        expenseMinor = exp,
                        netMinor = inc - exp,
                        transactionCount = list.size
                    )
                }
        } else {
            filtered.groupBy { YearMonth.from(LocalDate.ofEpochDay(it.transaction.dateEpochDay)) }
                .entries
                .sortedByDescending { it.key }
                .map { (ym, list) ->
                    val inc = list.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
                    val exp = list.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
                    ExportPeriodRow(
                        periodKey = DateUtils.monthKey(ym),
                        periodLabel = ym.format(monthLabelFmt),
                        incomeMinor = inc,
                        expenseMinor = exp,
                        netMinor = inc - exp,
                        transactionCount = list.size
                    )
                }
        }

        val dateRangeLabel = when {
            safeStart != null && safeEnd != null ->
                "${DateUtils.formatFullDate(safeStart)} - ${DateUtils.formatFullDate(safeEnd)}"
            safeStart != null -> "From ${DateUtils.formatFullDate(safeStart)}"
            safeEnd != null -> "Up to ${DateUtils.formatFullDate(safeEnd)}"
            filtered.isNotEmpty() -> {
                val minDay = filtered.minOf { it.transaction.dateEpochDay }
                val maxDay = filtered.maxOf { it.transaction.dateEpochDay }
                "${DateUtils.formatFullDate(minDay)} - ${DateUtils.formatFullDate(maxDay)} (All Time)"
            }
            else -> "All Time"
        }

        val filterParts = mutableListOf<String>()
        filterParts += when (effectiveType) {
            TransactionType.INCOME -> "Type: Income"
            TransactionType.EXPENSE -> "Type: Expense"
            null -> "Type: All"
        }
        val categoryLabel = config.categoryId?.let { id ->
            categories.firstOrNull { it.id == id }?.name
        } ?: "All Categories"
        filterParts += "Category: $categoryLabel"

        val memberLabel = config.memberId?.let { id ->
            members.firstOrNull { it.id == id }?.name
        } ?: "All Members"
        filterParts += "Member: $memberLabel"

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(generatedAtMillis))
        val suggestedBase = "SPENDLY_${config.reportType.fileSlug}_$stamp"

        return PreparedExportReport(
            config = config.copy(startEpochDay = safeStart, endEpochDay = safeEnd),
            title = config.reportType.title,
            dateRangeLabel = dateRangeLabel,
            filterSummary = filterParts.joinToString(" | "),
            currency = currency,
            generatedAtMillis = generatedAtMillis,
            transactions = filtered,
            totalIncomeMinor = totalIncome,
            totalExpenseMinor = totalExpense,
            netMinor = net,
            savingsRatePercent = savingsRate,
            categoryRows = categoryRows,
            periodRows = periodRows,
            suggestedFileBaseName = suggestedBase
        )
    }

    // =========================================================================
    // 1. CSV EXPORT (UTF-8 BOM + RFC-4180 compliant)
    // =========================================================================

    fun buildCsv(prepared: PreparedExportReport): String {
        val sb = StringBuilder(4096)
        // UTF-8 BOM ensures Excel / Google Sheets render Unicode currency symbols cleanly
        sb.append('\uFEFF')

        val code = prepared.currency.code
        sb.appendLine(csvRow("SPENDLY Financial Report", prepared.title))
        sb.appendLine(csvRow("Date Range", prepared.dateRangeLabel))
        sb.appendLine(csvRow("Filters", prepared.filterSummary))
        sb.appendLine(csvRow("Currency", "${prepared.currency.code} (${prepared.currency.symbol})"))
        sb.appendLine(csvRow("Records", prepared.transactions.size.toString()))
        sb.appendLine(csvRow("Total Income ($code)", formatDecimal(prepared.totalIncomeMinor)))
        sb.appendLine(csvRow("Total Expenses ($code)", formatDecimal(prepared.totalExpenseMinor)))
        sb.appendLine(csvRow("Net Balance ($code)", formatDecimal(prepared.netMinor)))
        sb.appendLine()

        when (prepared.config.reportType) {
            ExportReportType.CATEGORY_WISE -> {
                sb.appendLine(csvRow("Category", "Type", "Transactions", "Amount ($code)", "Share (%)"))
                prepared.categoryRows.forEach { row ->
                    sb.appendLine(
                        csvRow(
                            row.categoryName,
                            row.type.name,
                            row.transactionCount.toString(),
                            formatDecimal(row.totalMinor),
                            String.format(Locale.US, "%.1f", row.percentage)
                        )
                    )
                }
                if (prepared.transactions.isNotEmpty()) {
                    sb.appendLine()
                    appendTransactionsCsvTable(sb, prepared)
                }
            }

            ExportReportType.MONTHLY_REPORT, ExportReportType.YEARLY_REPORT -> {
                val periodHeader = if (prepared.config.reportType == ExportReportType.YEARLY_REPORT) "Year" else "Month"
                sb.appendLine(csvRow(periodHeader, "Income ($code)", "Expenses ($code)", "Net ($code)", "Transactions"))
                prepared.periodRows.forEach { row ->
                    sb.appendLine(
                        csvRow(
                            row.periodLabel,
                            formatDecimal(row.incomeMinor),
                            formatDecimal(row.expenseMinor),
                            formatDecimal(row.netMinor),
                            row.transactionCount.toString()
                        )
                    )
                }
                if (prepared.transactions.isNotEmpty()) {
                    sb.appendLine()
                    appendTransactionsCsvTable(sb, prepared)
                }
            }

            else -> {
                appendTransactionsCsvTable(sb, prepared)
            }
        }

        return sb.toString()
    }

    private fun appendTransactionsCsvTable(sb: StringBuilder, prepared: PreparedExportReport) {
        val code = prepared.currency.code
        sb.appendLine(
            csvRow(
                "Date",
                "Type",
                "Category",
                "Amount ($code)",
                "Payment Method",
                "Wallet",
                "Member",
                "Note"
            )
        )
        prepared.transactions.forEach { item ->
            val tx = item.transaction
            sb.appendLine(
                csvRow(
                    DateUtils.formatIsoDate(tx.dateEpochDay),
                    tx.type.name,
                    item.category?.name ?: "Other",
                    formatDecimal(tx.amountMinor),
                    tx.paymentMethod.displayName,
                    item.wallet?.name ?: "Default",
                    item.member?.name ?: "Me",
                    tx.note
                )
            )
        }
    }

    private fun csvRow(vararg fields: String): String =
        fields.joinToString(",") { escapeCsv(it) }

    private fun escapeCsv(value: String): String {
        val sanitized = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        return if (sanitized.contains(',') || sanitized.contains('"')) {
            "\"${sanitized.replace("\"", "\"\"")}\""
        } else {
            sanitized
        }
    }

    // =========================================================================
    // 2. REAL OOXML EXCEL (.xlsx) WORKBOOK WRITER
    // =========================================================================

    private data class XlsxSheet(
        val name: String,
        val xml: String
    )

    private sealed class XlsxCell {
        data class Text(val value: String, val styleId: Int = 0) : XlsxCell()
        data class Number(val value: Double, val styleId: Int = 2) : XlsxCell()
        data class Integer(val value: Long, val styleId: Int = 3) : XlsxCell()
    }

    fun writeXlsx(
        prepared: PreparedExportReport,
        outputStream: OutputStream,
        wallets: List<WalletBalanceSummary> = emptyList(),
        emiOverviews: List<EmiLoanOverview> = emptyList(),
        subscriptions: List<SubscriptionRecord> = emptyList(),
        bills: List<RecurringBill> = emptyList()
    ) {
        val sheets = mutableListOf<XlsxSheet>()
        val code = prepared.currency.code

        // Sheet 1: Summary
        val summaryRows = mutableListOf<List<XlsxCell>>()
        summaryRows += listOf(XlsxCell.Text("SPENDLY Financial Report", 1), XlsxCell.Text(prepared.title, 1))
        summaryRows += listOf(XlsxCell.Text("Date Range"), XlsxCell.Text(prepared.dateRangeLabel))
        summaryRows += listOf(XlsxCell.Text("Filters"), XlsxCell.Text(prepared.filterSummary))
        summaryRows += listOf(XlsxCell.Text("Currency"), XlsxCell.Text("${prepared.currency.code} (${prepared.currency.symbol})"))
        summaryRows += listOf(XlsxCell.Text("Generated On"), XlsxCell.Text(formatTimestamp(prepared.generatedAtMillis)))
        summaryRows += listOf(XlsxCell.Text(""), XlsxCell.Text(""))
        summaryRows += listOf(XlsxCell.Text("Metric", 1), XlsxCell.Text("Value ($code)", 1))
        summaryRows += listOf(XlsxCell.Text("Total Income"), XlsxCell.Number(prepared.totalIncomeMinor / 100.0, 2))
        summaryRows += listOf(XlsxCell.Text("Total Expenses"), XlsxCell.Number(prepared.totalExpenseMinor / 100.0, 2))
        summaryRows += listOf(XlsxCell.Text("Net Balance"), XlsxCell.Number(prepared.netMinor / 100.0, 2))
        summaryRows += listOf(XlsxCell.Text("Savings Rate (%)"), XlsxCell.Number(prepared.savingsRatePercent.toDouble(), 2))
        summaryRows += listOf(XlsxCell.Text("Transaction Count"), XlsxCell.Integer(prepared.transactions.size.toLong(), 3))
        sheets += XlsxSheet("Summary", buildWorksheetXml(summaryRows, listOf(28.0, 42.0)))

        // Sheet 2: Report-type specific summary (Period or Category) when applicable
        if (prepared.config.reportType == ExportReportType.MONTHLY_REPORT ||
            prepared.config.reportType == ExportReportType.YEARLY_REPORT
        ) {
            val label = if (prepared.config.reportType == ExportReportType.YEARLY_REPORT) "Year" else "Month"
            val periodSheetName = if (prepared.config.reportType == ExportReportType.YEARLY_REPORT) "Yearly_Summary" else "Monthly_Summary"
            val pRows = mutableListOf<List<XlsxCell>>()
            pRows += listOf(
                XlsxCell.Text(label, 1),
                XlsxCell.Text("Income ($code)", 1),
                XlsxCell.Text("Expenses ($code)", 1),
                XlsxCell.Text("Net ($code)", 1),
                XlsxCell.Text("Transactions", 1)
            )
            prepared.periodRows.forEach { row ->
                pRows += listOf(
                    XlsxCell.Text(row.periodLabel),
                    XlsxCell.Number(row.incomeMinor / 100.0, 2),
                    XlsxCell.Number(row.expenseMinor / 100.0, 2),
                    XlsxCell.Number(row.netMinor / 100.0, 2),
                    XlsxCell.Integer(row.transactionCount.toLong(), 3)
                )
            }
            sheets += XlsxSheet(periodSheetName, buildWorksheetXml(pRows, listOf(18.0, 18.0, 18.0, 18.0, 14.0)))
        }

        // Category Breakdown sheet
        if (prepared.categoryRows.isNotEmpty() || prepared.config.reportType == ExportReportType.CATEGORY_WISE) {
            val cRows = mutableListOf<List<XlsxCell>>()
            cRows += listOf(
                XlsxCell.Text("Category", 1),
                XlsxCell.Text("Type", 1),
                XlsxCell.Text("Transactions", 1),
                XlsxCell.Text("Amount ($code)", 1),
                XlsxCell.Text("Share (%)", 1)
            )
            prepared.categoryRows.forEach { row ->
                cRows += listOf(
                    XlsxCell.Text(row.categoryName),
                    XlsxCell.Text(row.type.name),
                    XlsxCell.Integer(row.transactionCount.toLong(), 3),
                    XlsxCell.Number(row.totalMinor / 100.0, 2),
                    XlsxCell.Number(row.percentage.toDouble(), 2)
                )
            }
            sheets += XlsxSheet("Categories", buildWorksheetXml(cRows, listOf(24.0, 12.0, 14.0, 18.0, 12.0)))
        }

        // Transactions sheet
        val txRows = mutableListOf<List<XlsxCell>>()
        txRows += listOf(
            XlsxCell.Text("Date", 1),
            XlsxCell.Text("Type", 1),
            XlsxCell.Text("Category", 1),
            XlsxCell.Text("Wallet", 1),
            XlsxCell.Text("Payment Method", 1),
            XlsxCell.Text("Member", 1),
            XlsxCell.Text("Amount ($code)", 1),
            XlsxCell.Text("Note", 1)
        )
        prepared.transactions.forEach { item ->
            val tx = item.transaction
            txRows += listOf(
                XlsxCell.Text(DateUtils.formatIsoDate(tx.dateEpochDay)),
                XlsxCell.Text(tx.type.name),
                XlsxCell.Text(item.category?.name ?: "Other"),
                XlsxCell.Text(item.wallet?.name ?: "Default"),
                XlsxCell.Text(tx.paymentMethod.displayName),
                XlsxCell.Text(item.member?.name ?: "Me"),
                XlsxCell.Number(tx.amountMinor / 100.0, 2),
                XlsxCell.Text(tx.note)
            )
        }
        sheets += XlsxSheet("Transactions", buildWorksheetXml(txRows, listOf(14.0, 11.0, 20.0, 16.0, 16.0, 15.0, 16.0, 34.0)))

        // Wallets sheet (optional when wallets exist)
        if (wallets.isNotEmpty()) {
            val wRows = mutableListOf<List<XlsxCell>>()
            wRows += listOf(
                XlsxCell.Text("Wallet", 1),
                XlsxCell.Text("Type", 1),
                XlsxCell.Text("Opening ($code)", 1),
                XlsxCell.Text("Income ($code)", 1),
                XlsxCell.Text("Expense ($code)", 1),
                XlsxCell.Text("Balance ($code)", 1)
            )
            wallets.forEach { w ->
                wRows += listOf(
                    XlsxCell.Text(w.wallet.name),
                    XlsxCell.Text(w.wallet.type.label),
                    XlsxCell.Number(w.wallet.openingBalanceMinor / 100.0, 2),
                    XlsxCell.Number(w.totalIncomeMinor / 100.0, 2),
                    XlsxCell.Number(w.totalExpenseMinor / 100.0, 2),
                    XlsxCell.Number(w.currentBalanceMinor / 100.0, 2)
                )
            }
            sheets += XlsxSheet("Wallets", buildWorksheetXml(wRows, listOf(22.0, 14.0, 16.0, 16.0, 16.0, 16.0)))
        }

        // Loans & Bills sheet (optional when present)
        if (emiOverviews.isNotEmpty() || subscriptions.isNotEmpty() || bills.isNotEmpty()) {
            val lbRows = mutableListOf<List<XlsxCell>>()
            lbRows += listOf(
                XlsxCell.Text("Kind", 1),
                XlsxCell.Text("Name", 1),
                XlsxCell.Text("Schedule / Details", 1),
                XlsxCell.Text("Amount ($code)", 1),
                XlsxCell.Text("Status", 1)
            )
            emiOverviews.forEach { ov ->
                lbRows += listOf(
                    XlsxCell.Text("EMI / Loan"),
                    XlsxCell.Text(ov.loan.name),
                    XlsxCell.Text("${ov.remainingInstallments} EMIs left • ${ov.loan.lenderName}"),
                    XlsxCell.Number(ov.loan.emiAmountMinor / 100.0, 2),
                    XlsxCell.Text(if (ov.loan.isCompleted) "Completed" else "Active")
                )
            }
            subscriptions.forEach { sub ->
                lbRows += listOf(
                    XlsxCell.Text("Subscription"),
                    XlsxCell.Text(sub.name),
                    XlsxCell.Text("${sub.billingCycle.label} • Next ${DateUtils.formatIsoDate(sub.nextRenewalEpochDay)}"),
                    XlsxCell.Number(sub.amountMinor / 100.0, 2),
                    XlsxCell.Text(if (sub.isActive) "Active" else "Cancelled")
                )
            }
            bills.forEach { bill ->
                lbRows += listOf(
                    XlsxCell.Text("Bill (${bill.billType.label})"),
                    XlsxCell.Text(bill.name),
                    XlsxCell.Text("${bill.frequency.label} • Due ${DateUtils.formatIsoDate(bill.nextDueEpochDay)}"),
                    XlsxCell.Number(bill.amountMinor / 100.0, 2),
                    XlsxCell.Text(if (bill.isActive) "Active" else "Paused")
                )
            }
            sheets += XlsxSheet("Loans_and_Bills", buildWorksheetXml(lbRows, listOf(18.0, 24.0, 30.0, 16.0, 14.0)))
        }

        val zip = ZipOutputStream(outputStream)
        writeZipEntry(zip, "[Content_Types].xml", buildContentTypesXml(sheets.size))
        writeZipEntry(zip, "_rels/.rels", buildRootRelsXml())
        writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml(sheets))
        writeZipEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size))
        writeZipEntry(zip, "xl/styles.xml", buildStylesXml())
        sheets.forEachIndexed { index, sheet ->
            writeZipEntry(zip, "xl/worksheets/sheet${index + 1}.xml", sheet.xml)
        }
        zip.finish()
        zip.flush()
    }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildContentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun buildRootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun buildWorkbookXml(sheets: List<XlsxSheet>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheets.forEachIndexed { idx, sheet ->
            val safeName = sanitizeSheetName(sheet.name)
            append("""<sheet name="${escapeXml(safeName)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun buildStylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="2">""" +
            """<font><sz val="11"/><color rgb="FF1F2937"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="3">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FF0C2B27"/><bgColor indexed="64"/></patternFill></fill>""" +
            """</fills>""" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="4">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>""" +
            """<xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
            """<xf numFmtId="1" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
            """</cellXfs>""" +
            """</styleSheet>"""

    private fun buildWorksheetXml(rows: List<List<XlsxCell>>, colWidths: List<Double>): String = buildString(4096) {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (colWidths.isNotEmpty()) {
            append("<cols>")
            colWidths.forEachIndexed { idx, width ->
                append("""<col min="${idx + 1}" max="${idx + 1}" width="$width" customWidth="1"/>""")
            }
            append("</cols>")
        }
        append("<sheetData>")
        rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, cell ->
                val ref = "${columnLetters(cIdx)}$rowNum"
                when (cell) {
                    is XlsxCell.Text -> {
                        val sAttr = if (cell.styleId != 0) """ s="${cell.styleId}"""" else ""
                        append("""<c r="$ref" t="inlineStr"$sAttr><is><t xml:space="preserve">${escapeXml(cell.value)}</t></is></c>""")
                    }
                    is XlsxCell.Number -> {
                        val num = String.format(Locale.US, "%.2f", cell.value)
                        append("""<c r="$ref" t="n" s="${cell.styleId}"><v>$num</v></c>""")
                    }
                    is XlsxCell.Integer -> {
                        append("""<c r="$ref" t="n" s="${cell.styleId}"><v>${cell.value}</v></c>""")
                    }
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun columnLetters(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.append(('A'.code + (i % 26)).toChar())
            i = (i / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun sanitizeSheetName(name: String): String =
        name.replace(Regex("[\\\\/*?:\\[\\]]"), "_").take(31).ifBlank { "Sheet" }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length + 16)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    val code = ch.code
                    // Filter out illegal XML 1.0 control characters
                    if (code == 0x09 || code == 0x0A || code == 0x0D || code >= 0x20) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    // =========================================================================
    // 3. PURE-JVM MULTI-PAGE PDF 1.4 WRITER (Fallback + Unit Testable)
    // =========================================================================

    fun writePortablePdf(
        prepared: PreparedExportReport,
        outputStream: OutputStream
    ) {
        val pages = mutableListOf<StringBuilder>()
        var current = StringBuilder(2048)
        var y = 785f
        val left = 42f
        val bottomMargin = 54f

        fun startNewPage() {
            current = StringBuilder(2048)
            pages += current
            y = 785f
        }

        fun ensureSpace(needed: Float) {
            if (y - needed < bottomMargin) {
                startNewPage()
            }
        }

        fun drawText(x: Float, yPos: Float, text: String, size: Int = 10, bold: Boolean = false) {
            val font = if (bold) "F2" else "F1"
            val escaped = escapePdfText(text)
            current.append("BT /$font $size Tf ${fmtPdfNum(x)} ${fmtPdfNum(yPos)} Td ($escaped) Tj ET\n")
        }

        fun drawRule(yPos: Float) {
            current.append("0.85 0.88 0.87 RG 0.8 w ${fmtPdfNum(left)} ${fmtPdfNum(yPos)} m 553 ${fmtPdfNum(yPos)} l S\n")
        }

        startNewPage()

        // Emerald top accent bar
        current.append("0.00 0.66 0.44 rg 0 830 595 12 re f 0 0 0 rg\n")

        // Header
        drawText(left, y, "SPENDLY - ${prepared.title}", size = 16, bold = true)
        y -= 18f
        drawText(left, y, "Period: ${prepared.dateRangeLabel}", size = 9, bold = false)
        y -= 13f
        drawText(left, y, "Filters: ${prepared.filterSummary}", size = 9, bold = false)
        y -= 10f
        drawRule(y)
        y -= 18f

        // Summary
        drawText(left, y, "Summary (${prepared.currency.code})", size = 12, bold = true)
        y -= 16f
        drawText(left, y, "Total Income:   ${formatAsciiMoney(prepared.totalIncomeMinor, prepared.currency)}", size = 10, bold = true)
        y -= 14f
        drawText(left, y, "Total Expenses: ${formatAsciiMoney(prepared.totalExpenseMinor, prepared.currency)}", size = 10, bold = true)
        y -= 14f
        drawText(left, y, "Net Balance:    ${formatAsciiMoney(prepared.netMinor, prepared.currency)}", size = 10, bold = true)
        y -= 14f
        drawText(
            left,
            y,
            "Savings Rate:   ${prepared.savingsRatePercent.roundToInt()}%   |   Records: ${prepared.transactions.size}",
            size = 10,
            bold = false
        )
        y -= 18f

        // Period summary when Monthly/Yearly
        if ((prepared.config.reportType == ExportReportType.MONTHLY_REPORT ||
                prepared.config.reportType == ExportReportType.YEARLY_REPORT) &&
            prepared.periodRows.isNotEmpty()
        ) {
            ensureSpace(44f)
            val heading = if (prepared.config.reportType == ExportReportType.YEARLY_REPORT) "Yearly Breakdown" else "Monthly Breakdown"
            drawText(left, y, heading, size = 12, bold = true)
            y -= 16f
            drawText(left, y, "Period", size = 9, bold = true)
            drawText(160f, y, "Income", size = 9, bold = true)
            drawText(285f, y, "Expense", size = 9, bold = true)
            drawText(410f, y, "Net", size = 9, bold = true)
            drawText(515f, y, "Count", size = 9, bold = true)
            y -= 12f
            prepared.periodRows.forEach { row ->
                ensureSpace(16f)
                drawText(left, y, row.periodLabel.take(16), size = 9)
                drawText(160f, y, formatAsciiMoney(row.incomeMinor, prepared.currency), size = 9)
                drawText(285f, y, formatAsciiMoney(row.expenseMinor, prepared.currency), size = 9)
                drawText(410f, y, formatAsciiMoney(row.netMinor, prepared.currency), size = 9, bold = true)
                drawText(520f, y, row.transactionCount.toString(), size = 9)
                y -= 14f
            }
            y -= 10f
        }

        // Category Breakdown
        if (prepared.categoryRows.isNotEmpty()) {
            ensureSpace(44f)
            drawText(left, y, "Category Breakdown (${prepared.categoryRows.size})", size = 12, bold = true)
            y -= 16f
            prepared.categoryRows.forEach { row ->
                ensureSpace(16f)
                drawText(left, y, "${row.categoryName.take(26)} (${row.type.name})", size = 9)
                drawText(280f, y, "${row.transactionCount} entries", size = 9)
                drawText(360f, y, "${row.percentage.roundToInt()}%", size = 9)
                drawText(425f, y, formatAsciiMoney(row.totalMinor, prepared.currency), size = 9, bold = true)
                y -= 14f
            }
            y -= 10f
        }

        // Full Transactions Table (NO silent truncation!)
        ensureSpace(44f)
        drawText(left, y, "Transactions (${prepared.transactions.size})", size = 12, bold = true)
        y -= 16f

        if (prepared.transactions.isEmpty()) {
            drawText(left, y, "No transactions matched the selected filters and date range.", size = 10)
            y -= 16f
        } else {
            drawText(left, y, "Date", size = 9, bold = true)
            drawText(112f, y, "Category", size = 9, bold = true)
            drawText(224f, y, "Member", size = 9, bold = true)
            drawText(302f, y, "Note", size = 9, bold = true)
            drawText(448f, y, "Amount", size = 9, bold = true)
            y -= 12f

            prepared.transactions.forEach { item ->
                ensureSpace(16f)
                val tx = item.transaction
                val sign = if (tx.type == TransactionType.INCOME) "+" else "-"
                drawText(left, y, DateUtils.formatIsoDate(tx.dateEpochDay), size = 9)
                drawText(112f, y, (item.category?.name ?: "Other").take(17), size = 9)
                drawText(224f, y, (item.member?.name ?: "Me").take(12), size = 9)
                drawText(302f, y, tx.note.take(24), size = 9)
                drawText(448f, y, "$sign${formatAsciiMoney(tx.amountMinor, prepared.currency)}", size = 9, bold = true)
                y -= 14f
            }
        }

        // Add footer page numbers to every page
        val totalPages = pages.size
        pages.forEachIndexed { idx, sb ->
            val footer = escapePdfText("Generated by SPENDLY | Page ${idx + 1} of $totalPages")
            sb.append("BT /F1 8 Tf 42 26 Td ($footer) Tj ET\n")
        }

        writePdf14Document(pages.map { it.toString() }, outputStream)
    }

    private fun writePdf14Document(pageStreams: List<String>, outputStream: OutputStream) {
        // Object layout:
        // 1 = Catalog
        // 2 = Pages
        // 3 = Font Helvetica (/F1)
        // 4 = Font Helvetica-Bold (/F2)
        // For each page i in 0 until N:
        //   pageObj = 5 + i * 2
        //   contentObj = 6 + i * 2
        val pageCount = pageStreams.size
        val totalObjects = 4 + pageCount * 2
        val offsets = IntArray(totalObjects + 1)
        val buf = ByteArrayOutputStream(8192)

        fun writeAscii(s: String) {
            buf.write(s.toByteArray(Charsets.ISO_8859_1))
        }

        fun startObj(id: Int) {
            offsets[id] = buf.size()
            writeAscii("$id 0 obj\n")
        }

        writeAscii("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n")

        startObj(1)
        writeAscii("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        val kids = (0 until pageCount).joinToString(" ") { "${5 + it * 2} 0 R" }
        startObj(2)
        writeAscii("<< /Type /Pages /Kids [$kids] /Count $pageCount >>\nendobj\n")

        startObj(3)
        writeAscii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n")

        startObj(4)
        writeAscii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >>\nendobj\n")

        pageStreams.forEachIndexed { idx, streamContent ->
            val pageObjId = 5 + idx * 2
            val contentObjId = 6 + idx * 2
            val streamBytes = streamContent.toByteArray(Charsets.ISO_8859_1)

            startObj(pageObjId)
            writeAscii(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] " +
                    "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> " +
                    "/Contents $contentObjId 0 R >>\nendobj\n"
            )

            startObj(contentObjId)
            writeAscii("<< /Length ${streamBytes.size} >>\nstream\n")
            buf.write(streamBytes)
            writeAscii("\nendstream\nendobj\n")
        }

        val xrefOffset = buf.size()
        writeAscii("xref\n0 ${totalObjects + 1}\n")
        writeAscii("0000000000 65535 f \n")
        for (id in 1..totalObjects) {
            writeAscii(String.format(Locale.US, "%010d 00000 n \n", offsets[id]))
        }
        writeAscii("trailer\n<< /Size ${totalObjects + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")

        outputStream.write(buf.toByteArray())
        outputStream.flush()
    }

    private fun escapePdfText(input: String): String {
        val sb = StringBuilder(input.length + 8)
        for (ch in input) {
            val mapped = when {
                ch == '\\' -> "\\\\"
                ch == '(' -> "\\("
                ch == ')' -> "\\)"
                ch.code in 32..126 -> ch.toString()
                ch == '₹' -> "Rs."
                ch == '€' -> "EUR "
                ch == '£' -> "GBP "
                ch == '¥' -> "JPY "
                ch == '৳' -> "BDT "
                ch == '•' || ch == '–' || ch == '—' -> "-"
                else -> " "
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    private fun fmtPdfNum(v: Float): String = String.format(Locale.US, "%.1f", v)

    fun formatAsciiMoney(amountMinor: Long, currency: CurrencyOption): String {
        val sign = if (amountMinor < 0L) "-" else ""
        val absMinor = abs(amountMinor)
        val major = absMinor / 100
        val minor = absMinor % 100
        val grouped = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US)).format(major)
        return if (currency == CurrencyOption.JPY || minor == 0L) {
            "$sign${currency.code} $grouped"
        } else {
            "$sign${currency.code} $grouped.${minor.toString().padStart(2, '0')}"
        }
    }

    private fun formatDecimal(amountMinor: Long): String {
        val sign = if (amountMinor < 0L) "-" else ""
        val absMinor = abs(amountMinor)
        return "$sign${absMinor / 100}.${(absMinor % 100).toString().padStart(2, '0')}"
    }

    private fun formatTimestamp(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))
}
