package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.CategoryBreakdown
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DailySpendPoint
import com.example.domain.model.MonthlyCashFlow
import com.example.domain.util.MoneyFormatter
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import kotlin.math.roundToInt

@Composable
fun DailySpendingBarChart(
    points: List<DailySpendPoint>,
    currency: CurrencyOption,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val maxExpense = remember(points) { points.maxOfOrNull { it.expenseMinor }?.coerceAtLeast(1L) ?: 1L }
    var selectedDayIndex by remember(points) { mutableIntStateOf(-1) }

    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "dailyBarAnim"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        val highlighted = points.getOrNull(selectedDayIndex)
            ?: points.maxByOrNull { it.expenseMinor }?.takeIf { it.expenseMinor > 0L }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (highlighted != null && highlighted.expenseMinor > 0L) {
                    "Day ${highlighted.dayOfMonth}: ${MoneyFormatter.format(highlighted.expenseMinor, currency)}"
                } else {
                    "No expenses recorded this month"
                },
                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                color = if (highlighted != null && highlighted.expenseMinor > 0L) {
                    spendlyColors.mintGreen
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = "Tap bars to inspect",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }

        Spacer(Modifier.height(12.dp))

        val barBrush = Brush.verticalGradient(
            colors = listOf(spendlyColors.mintGreen, spendlyColors.primaryGreen)
        )
        val peakBrush = Brush.verticalGradient(
            colors = listOf(spendlyColors.expense, spendlyColors.expense.copy(alpha = 0.75f))
        )
        val trackColor = spendlyColors.secondarySurface.copy(alpha = 0.65f)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isNotEmpty()) {
                            val idx = ((offset.x / size.width) * points.size).toInt().coerceIn(0, points.lastIndex)
                            selectedDayIndex = idx
                        }
                    }
                }
        ) {
            if (points.isEmpty()) return@Canvas
            val count = points.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.56f).coerceIn(3f, 18f)
            val chartHeight = size.height

            points.forEachIndexed { idx, pt ->
                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, chartHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )

                if (pt.expenseMinor > 0L) {
                    val ratio = (pt.expenseMinor.toFloat() / maxExpense.toFloat()).coerceIn(0.08f, 1f)
                    val barHeight = chartHeight * ratio * animProgress
                    val isPeakOrSelected = idx == selectedDayIndex || (selectedDayIndex == -1 && pt.expenseMinor == maxExpense)
                    drawRoundRect(
                        brush = if (isPeakOrSelected) peakBrush else barBrush,
                        topLeft = Offset(x, chartHeight - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("10", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("20", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${points.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CategoryDonutChart(
    breakdowns: List<CategoryBreakdown>,
    totalExpenseMinor: Long,
    currency: CurrencyOption,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val animSweep by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "donutAnim"
    )

    if (breakdowns.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(140.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Add expenses to see category distribution",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val trackColor = spendlyColors.secondarySurface
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(138.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 18.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth)
                )

                var startAngle = -90f
                val gap = if (breakdowns.size > 1) 3.5f else 0f
                breakdowns.forEach { item ->
                    val rawSweep = (item.percentage / 100f) * 360f * animSweep
                    val sweep = (rawSweep - gap).coerceAtLeast(1f)
                    drawArc(
                        color = Color(item.category.colorHex),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += rawSweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Spent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = MoneyFormatter.formatCompact(totalExpenseMinor, currency),
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            breakdowns.take(5).forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(item.category.colorHex))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.category.name,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${item.percentage.roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = spendlyColors.mintGreen
                    )
                }
            }
        }
    }
}

@Composable
fun IncomeExpenseGroupedChart(
    cashFlow: List<MonthlyCashFlow>,
    currency: CurrencyOption,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val maxVal = remember(cashFlow) {
        cashFlow.maxOfOrNull { maxOf(it.incomeMinor, it.expenseMinor) }?.coerceAtLeast(1L) ?: 1L
    }
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "groupedChartAnim"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LegendDot(label = "Income", color = spendlyColors.income)
                LegendDot(label = "Expense", color = spendlyColors.expense)
            }
            Text(
                text = "Max ${MoneyFormatter.formatCompact(maxVal, currency)}",
                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(14.dp))

        val gridLineColor = spendlyColors.cardBorder.copy(alpha = 0.65f)
        val incomeBrush = Brush.verticalGradient(listOf(spendlyColors.mintGreen, spendlyColors.primaryGreen))
        val expenseBrush = Brush.verticalGradient(listOf(spendlyColors.expense, spendlyColors.expense.copy(alpha = 0.72f)))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
        ) {
            if (cashFlow.isEmpty()) return@Canvas
            val h = size.height
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = h * (1f - frac)
                drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            val groupWidth = size.width / cashFlow.size
            val barWidth = (groupWidth * 0.28f).coerceIn(8f, 26f)
            val gap = barWidth * 0.25f

            cashFlow.forEachIndexed { idx, month ->
                val centerX = idx * groupWidth + groupWidth / 2f
                val incRatio = (month.incomeMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val expRatio = (month.expenseMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)

                val incH = (h * incRatio * animProgress).coerceAtLeast(if (month.incomeMinor > 0L) 6f else 0f)
                val expH = (h * expRatio * animProgress).coerceAtLeast(if (month.expenseMinor > 0L) 6f else 0f)

                if (incH > 0f) {
                    drawRoundRect(
                        brush = incomeBrush,
                        topLeft = Offset(centerX - barWidth - gap / 2f, h - incH),
                        size = Size(barWidth, incH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
                if (expH > 0f) {
                    drawRoundRect(
                        brush = expenseBrush,
                        topLeft = Offset(centerX + gap / 2f, h - expH),
                        size = Size(barWidth, expH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            cashFlow.forEach { m ->
                Text(
                    text = m.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
