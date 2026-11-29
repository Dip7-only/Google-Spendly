package com.example.data.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.R
import com.example.domain.model.AiMonthlyRecapAnalysis
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MonthlyRecapReport
import com.example.domain.util.MoneyFormatter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.roundToInt

object RecapShareExporter {

    fun generateShareImageToCache(
        context: Context,
        recap: MonthlyRecapReport,
        currency: CurrencyOption,
        aiAnalysis: AiMonthlyRecapAnalysis?
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "SPENDLY_Recap_${recap.monthKey}.png")
        val bitmap = renderRecapBitmap(context, recap, currency, aiAnalysis)
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    fun writeShareImageToStream(
        context: Context,
        recap: MonthlyRecapReport,
        currency: CurrencyOption,
        aiAnalysis: AiMonthlyRecapAnalysis?,
        outputStream: OutputStream
    ): Boolean {
        val bitmap = renderRecapBitmap(context, recap, currency, aiAnalysis)
        return try {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
        } finally {
            bitmap.recycle()
        }
    }

    private fun renderRecapBitmap(
        context: Context,
        recap: MonthlyRecapReport,
        currency: CurrencyOption,
        aiAnalysis: AiMonthlyRecapAnalysis?
    ): Bitmap {
        val width = 1080
        val height = 1380
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Deep Obsidian / Midnight background
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.parseColor("#050B12"),
                    Color.parseColor("#0A1622"),
                    Color.parseColor("#050B12")
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#101C29")
        }
        val surfaceBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#172432")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#24394E")
        }
        val emeraldBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#00D68F")
        }

        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val secondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A7B2C2")
        }
        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#63F58A")
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF4567")
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val pad = 56f
        // Header: Official Page 2 Symbol Badge + Official Page 3 Wordmark
        val badgeRect = RectF(pad, 52f, pad + 92f, 144f)
        canvas.drawRoundRect(badgeRect, 22f, 22f, cardBgPaint)
        canvas.drawRoundRect(badgeRect, 22f, 22f, emeraldBorderPaint)
        val symbolBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.spendly_official_symbol)
        }.getOrNull()
        if (symbolBitmap != null) {
            val inset = 14f
            val symRect = RectF(
                badgeRect.left + inset,
                badgeRect.top + inset,
                badgeRect.right - inset,
                badgeRect.bottom - inset
            )
            canvas.drawBitmap(symbolBitmap, null, symRect, Paint(Paint.FILTER_BITMAP_FLAG))
            symbolBitmap.recycle()
        }

        val wordmarkBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.spendly_official_wordmark)
        }.getOrNull()
        if (wordmarkBitmap != null) {
            val wmHeight = 32f
            val wmWidth = wmHeight * (wordmarkBitmap.width.toFloat() / wordmarkBitmap.height.coerceAtLeast(1).toFloat())
            val wmRect = RectF(pad + 114f, 60f, pad + 114f + wmWidth, 60f + wmHeight)
            canvas.drawBitmap(wordmarkBitmap, null, wmRect, Paint(Paint.FILTER_BITMAP_FLAG))
            wordmarkBitmap.recycle()
        } else {
            whitePaint.textSize = 42f
            canvas.drawText("SPENDLY.", pad + 114f, 92f, whitePaint)
        }
        greenPaint.textSize = 24f
        val statusText = if (recap.isCompletedMonth) "AI Monthly Recap" else "Monthly Recap Preview"
        canvas.drawText("$statusText  •  ${recap.monthLabel}", pad + 114f, 132f, greenPaint)

        // Hero Financial Score Card
        val heroRect = RectF(pad, 180f, width - pad, 420f)
        canvas.drawRoundRect(heroRect, 32f, 32f, cardBgPaint)
        canvas.drawRoundRect(heroRect, 32f, 32f, emeraldBorderPaint)

        secondaryPaint.textSize = 24f
        canvas.drawText("MONTHLY FINANCIAL SCORE", pad + 36f, 234f, secondaryPaint)
        whitePaint.textSize = 54f
        canvas.drawText("${recap.financialScore.totalScore} / 100", pad + 36f, 304f, whitePaint)
        greenPaint.textSize = 30f
        canvas.drawText(recap.financialScore.gradeLabel, pad + 36f, 350f, greenPaint)
        secondaryPaint.textSize = 22f
        canvas.drawText("Budget • Savings Rate • Consistency • Goals", pad + 36f, 390f, secondaryPaint)

        // Circular Gauge Ring on right side of Hero Card
        val cx = width - pad - 130f
        val cy = 300f
        val radius = 78f
        val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 18f
            color = Color.parseColor("#1D3144")
        }
        val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 18f
            strokeCap = Paint.Cap.ROUND
            color = when {
                recap.financialScore.totalScore >= 70 -> Color.parseColor("#00D68F")
                recap.financialScore.totalScore >= 45 -> Color.parseColor("#F59E0B")
                else -> Color.parseColor("#FF4567")
            }
        }
        canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)
        canvas.drawArc(arcRect, -90f, (recap.financialScore.totalScore / 100f) * 360f, false, progressPaint)
        whitePaint.textSize = 38f
        val scoreStr = "${recap.financialScore.totalScore}"
        val scoreW = whitePaint.measureText(scoreStr)
        canvas.drawText(scoreStr, cx - scoreW / 2f, cy + 13f, whitePaint)

        // 3 KPI Tiles (Income, Expense, Net Savings)
        val tileTop = 452f
        val tileBottom = 610f
        val gap = 20f
        val tileWidth = (width - pad * 2 - gap * 2) / 3f

        fun drawKpiTile(index: Int, label: String, value: String, valuePaint: Paint) {
            val left = pad + index * (tileWidth + gap)
            val rect = RectF(left, tileTop, left + tileWidth, tileBottom)
            canvas.drawRoundRect(rect, 24f, 24f, cardBgPaint)
            canvas.drawRoundRect(rect, 24f, 24f, borderPaint)
            secondaryPaint.textSize = 22f
            canvas.drawText(label, left + 22f, tileTop + 46f, secondaryPaint)
            valuePaint.textSize = 32f
            canvas.drawText(value, left + 22f, tileTop + 106f, valuePaint)
        }

        drawKpiTile(0, "INCOME", MoneyFormatter.format(recap.totalIncomeMinor, currency), greenPaint)
        drawKpiTile(1, "EXPENSES", MoneyFormatter.format(recap.totalExpenseMinor, currency), redPaint)
        val savingsPaint = if (recap.netSavingsMinor >= 0L) greenPaint else redPaint
        drawKpiTile(2, "NET SAVINGS", MoneyFormatter.format(recap.netSavingsMinor, currency), savingsPaint)

        // Top Categories Card
        val catCardRect = RectF(pad, 640f, width - pad, 980f)
        canvas.drawRoundRect(catCardRect, 28f, 28f, cardBgPaint)
        canvas.drawRoundRect(catCardRect, 28f, 28f, borderPaint)

        whitePaint.textSize = 28f
        canvas.drawText("Top Spending Categories", pad + 32f, 694f, whitePaint)
        val topCatLabel = recap.highestSpendingCategory?.let {
            "Highest: ${it.category.name} (${it.percentage.roundToInt()}%)"
        } ?: "No expenses logged"
        secondaryPaint.textSize = 22f
        canvas.drawText(topCatLabel, pad + 32f, 730f, secondaryPaint)

        var catY = 776f
        recap.categoryBreakdowns.take(4).forEach { cat ->
            whitePaint.textSize = 24f
            canvas.drawText(cat.category.name, pad + 32f, catY, whitePaint)
            val amtText = "${MoneyFormatter.format(cat.totalMinor, currency)} (${cat.percentage.roundToInt()}%)"
            greenPaint.textSize = 22f
            val amtW = greenPaint.measureText(amtText)
            canvas.drawText(amtText, width - pad - 32f - amtW, catY, greenPaint)

            val barRect = RectF(pad + 32f, catY + 12f, width - pad - 32f, catY + 24f)
            canvas.drawRoundRect(barRect, 6f, 6f, surfaceBgPaint)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cat.category.colorHex.toInt()
            }
            val fillWidth = (barRect.width() * (cat.percentage / 100f).coerceIn(0.04f, 1f))
            canvas.drawRoundRect(
                RectF(barRect.left, barRect.top, barRect.left + fillWidth, barRect.bottom),
                6f, 6f, fillPaint
            )
            catY += 54f
        }

        // Bottom AI Highlight / Comparison Card
        val aiRect = RectF(pad, 1010f, width - pad, 1275f)
        canvas.drawRoundRect(aiRect, 28f, 28f, cardBgPaint)
        canvas.drawRoundRect(aiRect, 28f, 28f, borderPaint)

        greenPaint.textSize = 26f
        val bottomTitle = if (aiAnalysis != null) "Spendly AI Takeaway" else "Monthly Score Breakdown"
        canvas.drawText(bottomTitle, pad + 32f, 1062f, greenPaint)

        val bodyText = aiAnalysis?.monthlyOverview?.ifBlank { null }
            ?: aiAnalysis?.savingSuggestions?.firstOrNull()
            ?: recap.financialScore.summaryExplanation
        drawWrappedCanvasText(
            canvas = canvas,
            text = bodyText,
            paint = secondaryPaint.apply { textSize = 24f },
            x = pad + 32f,
            startY = 1108f,
            maxWidth = width - (pad + 32f) * 2f,
            lineHeight = 34f,
            maxLines = 4
        )

        // Footer
        secondaryPaint.textSize = 22f
        canvas.drawText("Spendly  •  Track • Plan • Save  •  Private On-Device Ledger", pad, 1336f, secondaryPaint)

        return bitmap
    }

    private fun drawWrappedCanvasText(
        canvas: Canvas,
        text: String,
        paint: Paint,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        maxLines: Int
    ) {
        val words = text.split(Regex("\\s+"))
        var line = ""
        var y = startY
        var linesDrawn = 0
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth) {
                canvas.drawText(line, x, y, paint)
                linesDrawn++
                if (linesDrawn >= maxLines) return
                y += lineHeight
                line = word
            } else {
                line = candidate
            }
        }
        if (line.isNotEmpty() && linesDrawn < maxLines) {
            canvas.drawText(line, x, y, paint)
        }
    }
}
