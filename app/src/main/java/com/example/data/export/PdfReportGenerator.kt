package com.example.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.domain.model.AiMonthlyRecapAnalysis
import com.example.domain.model.AiReportNarrative
import com.example.domain.model.AnalyticsReport
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MonthlyRecapReport
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.roundToInt

class PdfReportGenerator(private val context: Context) {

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
        val document = PdfDocument()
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
        canvas.drawText("Spendly — Financial Report", margin, y, titlePaint)
        y += 18f
        canvas.drawText("Period: ${report.periodLabel}   |   Scope: $scopeLabel   |   Track • Plan • Save", margin, y, subtitlePaint)
        y += 12f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 22f

        // Summary block
        canvas.drawText("Summary", margin, y, sectionPaint)
        y += 18f
        canvas.drawText("Total Income:", margin, y, bodyPaint)
        canvas.drawText(MoneyFormatter.format(report.incomeMinor, currency), 200f, y, boldBodyPaint)
        y += 16f
        canvas.drawText("Total Expenses:", margin, y, bodyPaint)
        canvas.drawText(MoneyFormatter.format(report.expenseMinor, currency), 200f, y, boldBodyPaint)
        y += 16f
        canvas.drawText("Net Savings:", margin, y, bodyPaint)
        canvas.drawText(MoneyFormatter.format(report.netSavingsMinor, currency), 200f, y, boldBodyPaint)
        y += 16f
        canvas.drawText("Savings Rate:", margin, y, bodyPaint)
        canvas.drawText("${report.savingsRatePercent.roundToInt()}%", 200f, y, boldBodyPaint)
        y += 22f

        // Optional AI Narrative
        if (aiNarrative != null && aiNarrative.periodLabel == report.periodLabel) {
            ensureSpace(64f)
            canvas.drawText("Spendly AI Executive Insights", margin, y, sectionPaint)
            y += 16f
            drawWrappedText(aiNarrative.executiveSummary, bodyPaint)
            y += 6f
            aiNarrative.actionableTakeaways.forEach { tip ->
                drawWrappedText("• $tip", subtitlePaint)
            }
            y += 14f
        }

        // Category breakdown
        if (report.categoryBreakdowns.isNotEmpty()) {
            ensureSpace(60f)
            canvas.drawText("Expense Category Breakdown", margin, y, sectionPaint)
            y += 18f
            report.categoryBreakdowns.forEach { item ->
                ensureSpace(18f)
                canvas.drawText(item.category.name, margin, y, bodyPaint)
                canvas.drawText("${item.percentage.roundToInt()}%", 260f, y, subtitlePaint)
                canvas.drawText(MoneyFormatter.format(item.totalMinor, currency), 360f, y, boldBodyPaint)
                y += 16f
            }
            y += 14f
        }

        // Family member breakdown
        if (report.memberSummaries.isNotEmpty()) {
            ensureSpace(60f)
            canvas.drawText("Family Member Summary", margin, y, sectionPaint)
            y += 18f
            report.memberSummaries.forEach { m ->
                ensureSpace(18f)
                canvas.drawText("${m.member.name} (${m.member.relationship})", margin, y, bodyPaint)
                canvas.drawText("In: ${MoneyFormatter.format(m.incomeMinor, currency)}", 230f, y, subtitlePaint)
                canvas.drawText("Out: ${MoneyFormatter.format(m.expenseMinor, currency)}", 390f, y, boldBodyPaint)
                y += 16f
            }
            y += 14f
        }

        // Transactions table
        if (report.transactions.isNotEmpty()) {
            ensureSpace(60f)
            canvas.drawText("Transactions (${report.transactions.size})", margin, y, sectionPaint)
            y += 18f
            report.transactions.take(80).forEach { item ->
                ensureSpace(18f)
                val tx = item.transaction
                val date = DateUtils.formatCompactDate(tx.dateEpochDay)
                val cat = item.category?.name ?: "Other"
                val member = item.member?.name ?: "Me"
                val sign = if (tx.type == TransactionType.INCOME) "+" else "-"
                val amt = "$sign${MoneyFormatter.format(tx.amountMinor, currency)}"
                val noteSnippet = tx.note.take(24)

                canvas.drawText(date, margin, y, subtitlePaint)
                canvas.drawText(cat.take(14), 100f, y, bodyPaint)
                canvas.drawText(member.take(10), 210f, y, subtitlePaint)
                canvas.drawText(noteSnippet, 290f, y, subtitlePaint)
                canvas.drawText(amt, 465f, y, boldBodyPaint)
                y += 16f
            }
        }

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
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
        document.close()
    }
}
