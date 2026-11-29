package com.example.data.export

import com.example.domain.model.AnalyticsReport
import com.example.domain.model.CurrencyOption
import com.example.domain.model.EmiLoanOverview
import com.example.domain.model.RecurringBill
import com.example.domain.model.SubscriptionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletBalanceSummary
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import java.util.Locale

/**
 * Generates a native Microsoft Excel SpreadsheetML (.xls) multi-worksheet workbook
 * compatible with Microsoft Excel, Google Sheets, and LibreOffice Calc — offline, zero external JAR bloat.
 */
object ExcelExportGenerator {

    fun buildWorkbookXml(
        report: AnalyticsReport,
        wallets: List<WalletBalanceSummary>,
        emiOverviews: List<EmiLoanOverview>,
        subscriptions: List<SubscriptionRecord>,
        bills: List<RecurringBill>,
        currency: CurrencyOption
    ): String {
        val sb = StringBuilder(8192)
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<?mso-application progid="Excel.Sheet"?>""")
        sb.appendLine(
            """<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"
 xmlns:o="urn:schemas-microsoft-com:office:office"
 xmlns:x="urn:schemas-microsoft-com:office:excel"
 xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">"""
        )
        sb.appendLine(
            """<Styles>
 <Style ss:ID="Header"><Font ss:Bold="1" ss:Color="#FFFFFF"/><Interior ss:Color="#0C2B27" ss:Pattern="Solid"/></Style>
 <Style ss:ID="Currency"><NumberFormat ss:Format="#,##0.00"/></Style>
</Styles>"""
        )

        // Sheet 1: Summary
        sb.appendLine("""<Worksheet ss:Name="Summary"><Table>""")
        appendRow(sb, listOf("SPENDLY 3.0 Financial Report", report.periodLabel), header = true)
        appendRow(sb, listOf("Metric", "Amount (${currency.code})"), header = true)
        appendMetricRow(sb, "Total Income", report.incomeMinor)
        appendMetricRow(sb, "Total Expenses", report.expenseMinor)
        appendMetricRow(sb, "Net Savings", report.netSavingsMinor)
        appendRow(sb, listOf("Savings Rate (%)", String.format(Locale.US, "%.1f%%", report.savingsRatePercent)))
        appendRow(sb, listOf("Transaction Count", report.transactionCount.toString()))
        sb.appendLine("</Table></Worksheet>")

        // Sheet 2: Transactions
        sb.appendLine("""<Worksheet ss:Name="Transactions"><Table>""")
        appendRow(sb, listOf("Date", "Type", "Category", "Wallet", "Payment Method", "Member", "Amount (${currency.code})", "Note"), header = true)
        report.transactions.forEach { item ->
            val tx = item.transaction
            sb.append("<Row>")
            appendCell(sb, DateUtils.formatIsoDate(tx.dateEpochDay))
            appendCell(sb, tx.type.name)
            appendCell(sb, item.category?.name ?: "Other")
            appendCell(sb, item.wallet?.name ?: "Default")
            appendCell(sb, tx.paymentMethod.displayName)
            appendCell(sb, item.member?.name ?: "Me")
            appendNumberCell(sb, tx.amountMinor / 100.0)
            appendCell(sb, tx.note)
            sb.appendLine("</Row>")
        }
        sb.appendLine("</Table></Worksheet>")

        // Sheet 3: Wallets
        sb.appendLine("""<Worksheet ss:Name="Wallets"><Table>""")
        appendRow(sb, listOf("Wallet", "Type", "Opening Balance", "Income", "Expense", "Current Balance (${currency.code})"), header = true)
        wallets.forEach { w ->
            sb.append("<Row>")
            appendCell(sb, w.wallet.name)
            appendCell(sb, w.wallet.type.label)
            appendNumberCell(sb, w.wallet.openingBalanceMinor / 100.0)
            appendNumberCell(sb, w.totalIncomeMinor / 100.0)
            appendNumberCell(sb, w.totalExpenseMinor / 100.0)
            appendNumberCell(sb, w.currentBalanceMinor / 100.0)
            sb.appendLine("</Row>")
        }
        sb.appendLine("</Table></Worksheet>")

        // Sheet 4: EMIs & Loans
        sb.appendLine("""<Worksheet ss:Name="EMIs_and_Loans"><Table>""")
        appendRow(sb, listOf("Loan Name", "Lender", "Principal", "Rate (%)", "Monthly EMI", "Remaining EMIs", "Outstanding Principal", "Status"), header = true)
        emiOverviews.forEach { ov ->
            sb.append("<Row>")
            appendCell(sb, ov.loan.name)
            appendCell(sb, ov.loan.lenderName)
            appendNumberCell(sb, ov.loan.principalMinor / 100.0)
            appendNumberCell(sb, ov.loan.annualInterestRatePercent)
            appendNumberCell(sb, ov.loan.emiAmountMinor / 100.0)
            appendNumberCell(sb, ov.remainingInstallments.toDouble())
            appendNumberCell(sb, ov.outstandingPrincipalMinor / 100.0)
            appendCell(sb, if (ov.loan.isCompleted) "Completed" else "Active")
            sb.appendLine("</Row>")
        }
        sb.appendLine("</Table></Worksheet>")

        // Sheet 5: Subscriptions & Bills
        sb.appendLine("""<Worksheet ss:Name="Subscriptions_and_Bills"><Table>""")
        appendRow(sb, listOf("Kind", "Name", "Cycle", "Amount (${currency.code})", "Next Date", "Status"), header = true)
        subscriptions.forEach { sub ->
            sb.append("<Row>")
            appendCell(sb, "Subscription")
            appendCell(sb, sub.name)
            appendCell(sb, sub.billingCycle.label)
            appendNumberCell(sb, sub.amountMinor / 100.0)
            appendCell(sb, DateUtils.formatIsoDate(sub.nextRenewalEpochDay))
            appendCell(sb, if (sub.isActive) "Active" else "Cancelled")
            sb.appendLine("</Row>")
        }
        bills.forEach { bill ->
            sb.append("<Row>")
            appendCell(sb, "Bill (${bill.billType.label})")
            appendCell(sb, bill.name)
            appendCell(sb, bill.frequency.label)
            appendNumberCell(sb, bill.amountMinor / 100.0)
            appendCell(sb, DateUtils.formatIsoDate(bill.nextDueEpochDay))
            appendCell(sb, if (bill.isActive) "Active" else "Paused")
            sb.appendLine("</Row>")
        }
        sb.appendLine("</Table></Worksheet>")

        sb.appendLine("</Workbook>")
        return sb.toString()
    }

    private fun appendRow(sb: StringBuilder, values: List<String>, header: Boolean = false) {
        sb.append("<Row>")
        values.forEach { v -> appendCell(sb, v, header) }
        sb.appendLine("</Row>")
    }

    private fun appendMetricRow(sb: StringBuilder, label: String, amountMinor: Long) {
        sb.append("<Row>")
        appendCell(sb, label)
        appendNumberCell(sb, amountMinor / 100.0)
        sb.appendLine("</Row>")
    }

    private fun appendCell(sb: StringBuilder, value: String, header: Boolean = false) {
        val styleAttr = if (header) """ ss:StyleID="Header"""" else ""
        sb.append("""<Cell$styleAttr><Data ss:Type="String">${escapeXml(value)}</Data></Cell>""")
    }

    private fun appendNumberCell(sb: StringBuilder, value: Double) {
        val formatted = String.format(Locale.US, "%.2f", value)
        sb.append("""<Cell ss:StyleID="Currency"><Data ss:Type="Number">$formatted</Data></Cell>""")
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
