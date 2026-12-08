package com.example.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.domain.model.AiMonthlyRecapAnalysis
import com.example.domain.model.AiReportNarrative
import com.example.domain.model.AnalyticsReport
import com.example.domain.model.CurrencyOption
import com.example.domain.model.EmiLoanOverview
import com.example.domain.model.MonthlyRecapReport
import com.example.domain.model.RecurringBill
import com.example.domain.model.SubscriptionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletBalanceSummary
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.roundToInt

class PdfReportGenerator(private val context: Context) {

    fun generatePreparedReportFile(
        prepared: PreparedExportReport,
        format: ExportFormat,
        wallets: List<WalletBalanceSummary> = emptyList(),
        emiOverviews: List<EmiLoanOverview> = emptyList(),
        subscriptions: List<SubscriptionRecord> = emptyList(),
        bills: List<RecurringBill> = emptyList(),
        aiNarrative: AiReportNarrative? = null
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeBase = prepared.suggestedFileBaseName.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(exportDir, "$safeBase.${format.extension}")
        FileOutputStream(file).use { out ->
            when (format) {
                ExportFormat.PDF -> writePreparedReportPdf(prepared, out, aiNarrative)
                ExportFormat.XLSX -> ReportExportEngine.writeXlsx(
                    prepared = prepared,
                    outputStream = out,
                    wallets = wallets,
                    emiOverviews = emiOverviews,
                    subscriptions = subscriptions,
                    bills = bills
                )
                ExportFormat.CSV -> {
                    out.write(ReportExportEngine.buildCsv(prepared).toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            }
        }
        return file
    }

    fun writePreparedReportPdf(
        prepared: PreparedExportReport,
        outputStream: OutputStream,
        aiNarrative: AiReportNarrative? = null
    ) {
        val renderedByAndroid = runCatching {
            writePreparedAndroidPdf(prepared, outputStream, aiNarrative)
            true
        }.getOrElse { false }

        if (!renderedByAndroid) {
            ReportExportEngine.writePortablePdf(prepared, outputStream)
        }
    }

    private fun writePreparedAndroidPdf(
        prepared: PreparedExportReport,
        outputStream: OutputStream,
        aiNarrative: AiReportNarrative?
    ) {
        val document = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 38f
            val maxTextWidth = pageWidth - margin * 2f

            val emeraldPaint = Paint().apply {
                color = Color.parseColor("#00A870")
                style = Paint.Style.FILL
                isAntiAlias = true
            }
            val boxFillPaint = Paint().apply {
                color = Color.parseColor("#F3F7F5")
                style = Paint.Style.FILL
                isAntiAlias = true
            }
            val boxStrokePaint = Paint().apply {
                color = Color.parseColor("#D8E6E0")
                style = Paint.Style.STROKE
                strokeWidth = 1f
                isAntiAlias = true
            }
            val titlePaint = Paint().apply {
                color = Color.parseColor("#050B12")
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subtitlePaint = Paint().apply {
                color = Color.parseColor("#5C6B73")
                textSize = 9.5f
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#008F5F")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1F2937")
                textSize = 9.5f
                isAntiAlias = true
            }
            val boldBodyPaint = Paint(bodyPaint).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val incomePaint = Paint(boldBodyPaint).apply {
                color = Color.parseColor("#008F5F")
            }
            val expensePaint = Paint(boldBodyPaint).apply {
                color = Color.parseColor("#D93848")
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#E5E7EB")
                strokeWidth = 0.9f
            }

            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = page.canvas
            var y = 44f

            fun drawPageFooter() {
                canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, linePaint)
                canvas.drawText(
                    "SPENDLY Financial Report • ${prepared.dateRangeLabel}",
                    margin,
                    pageHeight - 22f,
                    subtitlePaint
                )
                canvas.drawText(
                    "Page $pageNumber",
                    pageWidth - margin - 42f,
                    pageHeight - 22f,
                    subtitlePaint
                )
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 52f) {
                    drawPageFooter()
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    canvas.drawRect(0f, 0f, pageWidth.toFloat(), 6f, emeraldPaint)
                    y = 38f
                }
            }

            fun drawWrappedText(text: String, paint: Paint) {
                if (text.isBlank()) return
                val words = text.split(Regex("\\s+"))
                var line = ""
                for (w in words) {
                    val candidate = if (line.isEmpty()) w else "$line $w"
                    if (paint.measureText(candidate) > maxTextWidth) {
                        ensureSpace(15f)
                        canvas.drawText(line, margin, y, paint)
                        y += 14f
                        line = w
                    } else {
                        line = candidate
                    }
                }
                if (line.isNotEmpty()) {
                    ensureSpace(15f)
                    canvas.drawText(line, margin, y, paint)
                    y += 14f
                }
            }

            // Emerald top accent strip
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 10f, emeraldPaint)

            // Title & metadata
            canvas.drawText("SPENDLY — ${prepared.title}", margin, y, titlePaint)
            y += 16f
            canvas.drawText("Date Range: ${prepared.dateRangeLabel}", margin, y, subtitlePaint)
            y += 13f
            canvas.drawText("Filters: ${prepared.filterSummary}", margin, y, subtitlePaint)
            y += 12f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 16f

            // Bento Summary Strip (3 cards)
            val cardW = (maxTextWidth - 16f) / 3f
            val cardH = 48f
            val metrics = listOf(
                Triple("Total Income", MoneyFormatter.format(prepared.totalIncomeMinor, prepared.currency), incomePaint),
                Triple("Total Expenses", MoneyFormatter.format(prepared.totalExpenseMinor, prepared.currency), expensePaint),
                Triple(
                    "Net Balance (${prepared.savingsRatePercent.roundToInt()}%)",
                    MoneyFormatter.format(prepared.netMinor, prepared.currency),
                    if (prepared.netMinor >= 0L) incomePaint else expensePaint
                )
            )
            metrics.forEachIndexed { idx, (label, value, valPaint) ->
                val x = margin + idx * (cardW + 8f)
                val rect = RectF(x, y, x + cardW, y + cardH)
                canvas.drawRoundRect(rect, 8f, 8f, boxFillPaint)
                canvas.drawRoundRect(rect, 8f, 8f, boxStrokePaint)
                canvas.drawText(label, x + 10f, y + 17f, subtitlePaint)
                canvas.drawText(value.take(20), x + 10f, y + 36f, valPaint)
            }
            y += cardH + 20f

            // Optional AI narrative
            if (aiNarrative != null && aiNarrative.executiveSummary.isNotBlank()) {
                ensureSpace(56f)
                canvas.drawText("Spendly AI Executive Insights", margin, y, sectionPaint)
                y += 15f
                drawWrappedText(aiNarrative.executiveSummary, bodyPaint)
                aiNarrative.actionableTakeaways.take(4).forEach { tip ->
                    drawWrappedText("• $tip", subtitlePaint)
                }
                y += 10f
            }

            // Monthly / Yearly summary table
            if ((prepared.config.reportType == ExportReportType.MONTHLY_REPORT ||
                    prepared.config.reportType == ExportReportType.YEARLY_REPORT) &&
                prepared.periodRows.isNotEmpty()
            ) {
                ensureSpace(48f)
                val periodTitle = if (prepared.config.reportType == ExportReportType.YEARLY_REPORT) {
                    "Yearly Summary"
                } else {
                    "Monthly Summary"
                }
                canvas.drawText(periodTitle, margin, y, sectionPaint)
                y += 16f
                canvas.drawText("Period", margin, y, boldBodyPaint)
                canvas.drawText("Income", 160f, y, boldBodyPaint)
                canvas.drawText("Expense", 285f, y, boldBodyPaint)
                canvas.drawText("Net", 410f, y, boldBodyPaint)
                canvas.drawText("Entries", 515f, y, boldBodyPaint)
                y += 6f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                y += 13f

                prepared.periodRows.forEach { row ->
                    ensureSpace(16f)
                    canvas.drawText(row.periodLabel.take(16), margin, y, bodyPaint)
                    canvas.drawText(MoneyFormatter.format(row.incomeMinor, prepared.currency), 160f, y, incomePaint)
                    canvas.drawText(MoneyFormatter.format(row.expenseMinor, prepared.currency), 285f, y, expensePaint)
                    canvas.drawText(
                        MoneyFormatter.format(row.netMinor, prepared.currency),
                        410f,
                        y,
                        if (row.netMinor >= 0L) incomePaint else expensePaint
                    )
                    canvas.drawText(row.transactionCount.toString(), 522f, y, subtitlePaint)
                    y += 15f
                }
                y += 12f
            }

            // Category Breakdown
            if (prepared.categoryRows.isNotEmpty()) {
                ensureSpace(48f)
                canvas.drawText("Category Breakdown (${prepared.categoryRows.size})", margin, y, sectionPaint)
                y += 16f
                prepared.categoryRows.forEach { row ->
                    ensureSpace(16f)
                    canvas.drawText("${row.categoryName.take(26)} (${row.type.name})", margin, y, bodyPaint)
                    canvas.drawText("${row.transactionCount} entries", 270f, y, subtitlePaint)
                    canvas.drawText("${row.percentage.roundToInt()}%", 360f, y, subtitlePaint)
                    canvas.drawText(
                        MoneyFormatter.format(row.totalMinor, prepared.currency),
                        430f,
                        y,
                        if (row.type == TransactionType.INCOME) incomePaint else boldBodyPaint
                    )
                    y += 15f
                }
                y += 12f
            }

            // Full Transactions Ledger (ALL rows paginated — zero silent truncation)
            ensureSpace(48f)
            canvas.drawText("Transactions (${prepared.transactions.size})", margin, y, sectionPaint)
            y += 16f

            if (prepared.transactions.isEmpty()) {
                canvas.drawText(
                    "No transactions matched the selected filters and date range.",
                    margin,
                    y,
                    subtitlePaint
                )
                y += 16f
            } else {
                canvas.drawText("Date", margin, y, boldBodyPaint)
                canvas.drawText("Category", 108f, y, boldBodyPaint)
                canvas.drawText("Member", 220f, y, boldBodyPaint)
                canvas.drawText("Note", 295f, y, boldBodyPaint)
                canvas.drawText("Amount", 460f, y, boldBodyPaint)
                y += 6f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                y += 13f

                prepared.transactions.forEach { item ->
                    ensureSpace(16f)
                    val tx = item.transaction
                    val date = DateUtils.formatIsoDate(tx.dateEpochDay)
                    val cat = item.category?.name ?: "Other"
                    val member = item.member?.name ?: "Me"
                    val isIncome = tx.type == TransactionType.INCOME
                    val sign = if (isIncome) "+" else "-"
                    val amt = "$sign${MoneyFormatter.format(tx.amountMinor, prepared.currency)}"
                    val noteSnippet = tx.note.replace('\n', ' ').take(26)

                    canvas.drawText(date, margin, y, subtitlePaint)
                    canvas.drawText(cat.take(16), 108f, y, bodyPaint)
                    canvas.drawText(member.take(11), 220f, y, subtitlePaint)
                    canvas.drawText(noteSnippet, 295f, y, subtitlePaint)
                    canvas.drawText(amt, 460f, y, if (isIncome) incomePaint else expensePaint)
                    y += 15f
                }
            }

            drawPageFooter()
            document.finishPage(page)
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }

    fun generateToCacheFile(
        report: AnalyticsReport,
        currency: CurrencyOption,
        scopeLabel: String,
        aiNarrative: AiReportNarrative? = null
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeLabel = report.periodLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(exportDir, "SPENDLY_Report_$safeLabel.pdf")
        FileOutputStream(file).use { out ->
            writePdf(report, currency, scopeLabel, out, aiNarrative)
        }
        return file
    }

    fun writePdf(
        report: AnalyticsReport,
        currency: CurrencyOption,
        scopeLabel: String,
        outputStream: OutputStream,
        aiNarrative: AiReportNarrative? = null
    ) {
        val prepared = PreparedExportReport(
            config = ExportFilterConfig(reportType = ExportReportType.ALL_TRANSACTIONS),
            title = "Financial Report — ${report.periodLabel}",
            dateRangeLabel = report.periodLabel,
            filterSummary = "Scope: $scopeLabel | Records: ${report.transactions.size}",
            currency = currency,
            generatedAtMillis = System.currentTimeMillis(),
            transactions = report.transactions,
            totalIncomeMinor = report.incomeMinor,
            totalExpenseMinor = report.expenseMinor,
            netMinor = report.netSavingsMinor,
            savingsRatePercent = report.savingsRatePercent,
            categoryRows = report.categoryBreakdowns.map {
                ExportCategoryRow(
                    categoryName = it.category.name,
                    type = TransactionType.EXPENSE,
                    transactionCount = it.transactionCount,
                    totalMinor = it.totalMinor,
                    percentage = it.percentage
                )
            },
            periodRows = emptyList(),
            suggestedFileBaseName = "SPENDLY_Report_${report.periodLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")}"
        )
        writePreparedReportPdf(prepared, outputStream, aiNarrative)
    }

    fun generateMonthlyRecapPdfCacheFile(
        recap: MonthlyRecapReport,
        currency: CurrencyOption,
        aiAnalysis: AiMonthlyRecapAnalysis?
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "SPENDLY_Monthly_Recap_${recap.monthKey}.pdf")
        FileOutputStream(file).use { out ->
            writeMonthlyRecapPdf(recap, currency, aiAnalysis, out)
        }
        return file
    }

    fun writeMonthlyRecapPdf(
        recap: MonthlyRecapReport,
        currency: CurrencyOption,
        aiAnalysis: AiMonthlyRecapAnalysis?,
        outputStream: OutputStream
    ) {
        val document = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 40f
            val maxTextWidth = pageWidth - margin * 2f

            val titlePaint = Paint().apply {
                color = Color.parseColor("#050B12")
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subtitlePaint = Paint().apply {
                color = Color.parseColor("#6B7280")
                textSize = 11f
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#009C68")
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1F2937")
                textSize = 10.5f
                isAntiAlias = true
            }
            val boldBodyPaint = Paint(bodyPaint).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#E5E7EB")
                strokeWidth = 1f
            }

            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = page.canvas
            var y = 48f

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 40f) {
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 48f
                }
            }

            fun drawWrappedText(text: String, paint: Paint) {
                if (text.isBlank()) return
                val words = text.split(Regex("\\s+"))
                var line = ""
                for (w in words) {
                    val candidate = if (line.isEmpty()) w else "$line $w"
                    if (paint.measureText(candidate) > maxTextWidth) {
                        ensureSpace(16f)
                        canvas.drawText(line, margin, y, paint)
                        y += 15f
                        line = w
                    } else {
                        line = candidate
                    }
                }
                if (line.isNotEmpty()) {
                    ensureSpace(16f)
                    canvas.drawText(line, margin, y, paint)
                    y += 15f
                }
            }

            // Header
            canvas.drawText("Spendly — Monthly Financial Recap", margin, y, titlePaint)
            y += 18f
            val statusBadge = if (recap.isCompletedMonth) "Completed Month" else "In-Progress Manual Preview"
            canvas.drawText("${recap.monthLabel}   |   $statusBadge   |   Track • Plan • Save", margin, y, subtitlePaint)
            y += 12f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 22f

            // Calculated Summary
            canvas.drawText("Calculated Monthly Totals", margin, y, sectionPaint)
            y += 18f
            canvas.drawText("Total Income:", margin, y, bodyPaint)
            canvas.drawText(MoneyFormatter.format(recap.totalIncomeMinor, currency), 210f, y, boldBodyPaint)
            y += 16f
            canvas.drawText("Total Expenses:", margin, y, bodyPaint)
            canvas.drawText(MoneyFormatter.format(recap.totalExpenseMinor, currency), 210f, y, boldBodyPaint)
            y += 16f
            canvas.drawText("Net Savings:", margin, y, bodyPaint)
            canvas.drawText("${MoneyFormatter.format(recap.netSavingsMinor, currency)} (${recap.savingsRatePercent.roundToInt()}%)", 210f, y, boldBodyPaint)
            y += 16f
            recap.budgetLimitMinor?.let { limit ->
                canvas.drawText("Monthly Budget Usage:", margin, y, bodyPaint)
                canvas.drawText(
                    "${recap.budgetUsagePercent?.roundToInt() ?: 0}% of ${MoneyFormatter.format(limit, currency)}",
                    210f,
                    y,
                    boldBodyPaint
                )
                y += 16f
            }
            canvas.drawText("Vs Previous Month Expenses:", margin, y, bodyPaint)
            val deltaText = "${MoneyFormatter.format(recap.expenseDeltaMinor, currency)}" +
                (recap.expenseDeltaPercent?.let { " (${it.roundToInt()}%)" } ?: "")
            canvas.drawText(deltaText, 210f, y, boldBodyPaint)
            y += 16f
            recap.highestSpendingCategory?.let { top ->
                canvas.drawText("Highest Spending Category:", margin, y, bodyPaint)
                canvas.drawText("${top.category.name} (${MoneyFormatter.format(top.totalMinor, currency)})", 210f, y, boldBodyPaint)
                y += 16f
            }
            recap.largestExpenseTransaction?.let { lg ->
                canvas.drawText("Largest Transaction:", margin, y, bodyPaint)
                canvas.drawText(
                    "${MoneyFormatter.format(lg.transaction.amountMinor, currency)} • ${lg.category?.name ?: "Other"} (${DateUtils.formatCompactDate(lg.transaction.dateEpochDay)})",
                    210f,
                    y,
                    boldBodyPaint
                )
                y += 16f
            }
            y += 10f

            // Financial Score (0-100)
            ensureSpace(95f)
            canvas.drawText("Monthly Financial Score: ${recap.financialScore.totalScore}/100 (${recap.financialScore.gradeLabel})", margin, y, sectionPaint)
            y += 16f
            drawWrappedText(recap.financialScore.summaryExplanation, subtitlePaint)
            y += 4f
            recap.financialScore.pillars.forEach { pillar ->
                ensureSpace(16f)
                drawWrappedText("• ${pillar.title}: ${pillar.points}/${pillar.maxPoints} — ${pillar.explanation}", bodyPaint)
            }
            y += 10f

            // Category Breakdown
            if (recap.categoryBreakdowns.isNotEmpty()) {
                ensureSpace(60f)
                canvas.drawText("Category-Wise Spending", margin, y, sectionPaint)
                y += 18f
                recap.categoryBreakdowns.forEach { item ->
                    ensureSpace(18f)
                    canvas.drawText(item.category.name, margin, y, bodyPaint)
                    canvas.drawText("${item.percentage.roundToInt()}%", 260f, y, subtitlePaint)
                    canvas.drawText(MoneyFormatter.format(item.totalMinor, currency), 360f, y, boldBodyPaint)
                    y += 16f
                }
                y += 12f
            }

            // AI Analysis
            if (aiAnalysis != null) {
                ensureSpace(80f)
                canvas.drawText("Spendly AI Monthly Analysis (Advisory Suggestions)", margin, y, sectionPaint)
                y += 16f
                drawWrappedText(aiAnalysis.monthlyOverview, bodyPaint)
                y += 4f
                if (aiAnalysis.spendingBehaviorAnalysis.isNotBlank()) {
                    drawWrappedText("Spending Behavior: ${aiAnalysis.spendingBehaviorAnalysis}", bodyPaint)
                    y += 4f
                }
                if (aiAnalysis.positiveHabits.isNotEmpty()) {
                    drawWrappedText("Positive Habits:", boldBodyPaint)
                    aiAnalysis.positiveHabits.forEach { drawWrappedText("• $it", bodyPaint) }
                    y += 4f
                }
                if (aiAnalysis.areasForImprovement.isNotEmpty()) {
                    drawWrappedText("Areas to Improve:", boldBodyPaint)
                    aiAnalysis.areasForImprovement.forEach { drawWrappedText("• $it", bodyPaint) }
                    y += 4f
                }
                if (aiAnalysis.unusualObservations.isNotEmpty()) {
                    drawWrappedText("Unusual Spending Observations:", boldBodyPaint)
                    aiAnalysis.unusualObservations.forEach { drawWrappedText("• $it", bodyPaint) }
                    y += 4f
                }
                if (aiAnalysis.savingSuggestions.isNotEmpty()) {
                    drawWrappedText("Personalised Saving Suggestions:", boldBodyPaint)
                    aiAnalysis.savingSuggestions.forEach { drawWrappedText("• $it", bodyPaint) }
                    y += 4f
                }
                if (aiAnalysis.nextMonthSuggestedBudgetMinor > 0L) {
                    drawWrappedText(
                        "Suggested Next-Month Budget: ${MoneyFormatter.format(aiAnalysis.nextMonthSuggestedBudgetMinor, currency)} — ${aiAnalysis.nextMonthBudgetRationale}",
                        boldBodyPaint
                    )
                }
                y += 6f
                drawWrappedText(aiAnalysis.disclaimer, subtitlePaint)
            }

            document.finishPage(page)
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }
}
