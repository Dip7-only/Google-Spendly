package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AiMonthlyRecapAnalysis
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MonthlyFinancialScore
import com.example.domain.model.MonthlyRecapReport
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.SpendlySymbolBadge
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.AiLoadState
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun FinancialScoreHeroCard(
    score: MonthlyFinancialScore,
    monthLabel: String,
    isCompletedMonth: Boolean,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val animatedFraction by animateFloatAsState(
        targetValue = (score.totalScore / 100f).coerceIn(0f, 1f),
        animationSpec = tween(750),
        label = "recapScoreArc"
    )
    val scoreColor = when {
        score.totalScore >= 70 -> spendlyColors.mintGreen
        score.totalScore >= 45 -> spendlyColors.warning
        else -> spendlyColors.expense
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.45f)),
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .background(spendlyColors.balanceCardGradient)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = spendlyColors.secondarySurface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, spendlyColors.cardBorder)
                    ) {
                        Text(
                            text = if (isCompletedMonth) "CALCULATED COMPLETED RECAP" else "IN-PROGRESS MANUAL PREVIEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCompletedMonth) spendlyColors.mintGreen else spendlyColors.warning,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "$monthLabel Financial Score",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${score.gradeLabel} • Transparent 100-pt Index",
                        style = MaterialTheme.typography.bodySmall,
                        color = scoreColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // 0-100 Score Ring
                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = spendlyColors.secondarySurface
                    Canvas(modifier = Modifier.size(86.dp)) {
                        val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke
                        )
                        drawArc(
                            color = scoreColor,
                            startAngle = -90f,
                            sweepAngle = animatedFraction * 360f,
                            useCenter = false,
                            style = stroke
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${score.totalScore}",
                            style = MaterialTheme.typography.headlineSmall.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("recap_score_value")
                        )
                        Text(
                            text = "/ 100",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = score.summaryExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                score.pillars.forEach { pillar ->
                    val ratio = (pillar.points.toFloat() / pillar.maxPoints.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = pillar.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${pillar.points} / ${pillar.maxPoints}",
                                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                color = spendlyColors.mintGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = spendlyColors.primaryGreen,
                            trackColor = spendlyColors.secondarySurface,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                        Text(
                            text = pillar.explanation,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecapHighlightsSection(
    recap: MonthlyRecapReport,
    currency: CurrencyOption,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SpendlyCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Calculated Monthly Summary",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = spendlyColors.secondarySurface,
                    border = BorderStroke(1.dp, spendlyColors.cardBorder)
                ) {
                    Text(
                        text = "${recap.transactionCount} entries",
                        style = MaterialTheme.typography.labelSmall,
                        color = spendlyColors.mintGreen,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RecapStatTile(
                    label = "Total Income",
                    value = MoneyFormatter.format(recap.totalIncomeMinor, currency),
                    subLabel = recap.incomeDeltaPercent?.let { pct ->
                        val sign = if (pct >= 0f) "+" else ""
                        "$sign${pct.roundToInt()}% vs prior"
                    } ?: "Recorded income",
                    accent = spendlyColors.income,
                    modifier = Modifier.weight(1f)
                )
                RecapStatTile(
                    label = "Total Expenses",
                    value = MoneyFormatter.format(recap.totalExpenseMinor, currency),
                    subLabel = recap.expenseDeltaPercent?.let { pct ->
                        val sign = if (pct >= 0f) "+" else ""
                        "$sign${pct.roundToInt()}% vs prior"
                    } ?: "Recorded spending",
                    accent = spendlyColors.expense,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RecapStatTile(
                    label = "Net Savings",
                    value = MoneyFormatter.format(recap.netSavingsMinor, currency),
                    subLabel = "${recap.savingsRatePercent.roundToInt()}% savings rate",
                    accent = if (recap.netSavingsMinor >= 0L) spendlyColors.mintGreen else spendlyColors.expense,
                    modifier = Modifier.weight(1f)
                )
                RecapStatTile(
                    label = "Budget Usage",
                    value = recap.budgetUsagePercent?.let { "${it.roundToInt()}%" } ?: "No Cap",
                    subLabel = recap.budgetLimitMinor?.let { limit ->
                        "of ${MoneyFormatter.format(limit, currency)} cap"
                    } ?: "Set cap in Budgets",
                    accent = when {
                        recap.budgetUsagePercent == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        recap.budgetUsagePercent > 100f -> spendlyColors.expense
                        recap.budgetUsagePercent >= 85f -> spendlyColors.warning
                        else -> spendlyColors.primaryGreen
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Previous Month Comparison strip
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = spendlyColors.secondarySurface,
                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                val prevMonthLabel = DateUtils.formatMonthYear(recap.month.minusMonths(1))
                val isLowerExpense = recap.expenseDeltaMinor <= 0L
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isLowerExpense) Icons.Rounded.TrendingDown else Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = if (isLowerExpense) spendlyColors.mintGreen else spendlyColors.expense,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Compared with $prevMonthLabel",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        val deltaAbs = MoneyFormatter.format(kotlin.math.abs(recap.expenseDeltaMinor), currency)
                        val text = when {
                            recap.previousMonthExpenseMinor == 0L && recap.totalExpenseMinor == 0L ->
                                "No expenses recorded in either month."
                            recap.previousMonthExpenseMinor == 0L ->
                                "Expenses were $deltaAbs this month (none logged in $prevMonthLabel)."
                            recap.expenseDeltaMinor < 0L ->
                                "Spent $deltaAbs less than $prevMonthLabel (Prev: ${MoneyFormatter.format(recap.previousMonthExpenseMinor, currency)})."
                            recap.expenseDeltaMinor > 0L ->
                                "Spent $deltaAbs more than $prevMonthLabel (Prev: ${MoneyFormatter.format(recap.previousMonthExpenseMinor, currency)})."
                            else ->
                                "Matched $prevMonthLabel expenses (${MoneyFormatter.format(recap.previousMonthExpenseMinor, currency)})."
                        }
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Highest Category & Largest Transaction
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SpendlyCard(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "Highest Category",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val topCat = recap.highestSpendingCategory
                if (topCat != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryIconBadge(category = topCat.category, size = 30.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = topCat.category.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${MoneyFormatter.format(topCat.totalMinor, currency)} (${topCat.percentage.roundToInt()}%)",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = spendlyColors.mintGreen
                    )
                } else {
                    Text(
                        text = "No expenses",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SpendlyCard(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "Largest Expense",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                val largest = recap.largestExpenseTransaction
                if (largest != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = spendlyColors.expense,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = MoneyFormatter.format(largest.transaction.amountMinor, currency),
                            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = spendlyColors.expense
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${largest.category?.name ?: "Other"} • ${DateUtils.formatCompactDate(largest.transaction.dateEpochDay)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                } else {
                    Text(
                        text = "No expenses",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun RecapStatTile(
    label: String,
    value: String,
    subLabel: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = spendlyColors.secondarySurface,
        border = BorderStroke(1.dp, spendlyColors.cardBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun AiMonthlyAnalysisSection(
    recap: MonthlyRecapReport,
    savedAnalysis: AiMonthlyRecapAnalysis?,
    loadState: AiLoadState<AiMonthlyRecapAnalysis>,
    currency: CurrencyOption,
    aiEnabled: Boolean,
    aiConsentGranted: Boolean,
    isOnline: Boolean,
    onGenerateClick: () -> Unit,
    onGrantConsent: () -> Unit,
    onApplyNextMonthBudget: (YearMonth, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val resolvedAnalysis = (loadState as? AiLoadState.Success)?.data?.takeIf { it.monthKey == recap.monthKey }
        ?: savedAnalysis

    SpendlyCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(spendlyColors.primaryGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = spendlyColors.mintGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "AI Monthly Analysis",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "AI Advisory Suggestions • Distinct from calculated ledger figures",
                        style = MaterialTheme.typography.labelSmall,
                        color = spendlyColors.mintGreen
                    )
                }
            }
            if (aiEnabled && aiConsentGranted && recap.transactionCount > 0 && loadState !is AiLoadState.Loading) {
                TextButton(
                    onClick = onGenerateClick,
                    modifier = Modifier.testTag("recap_generate_ai_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (resolvedAnalysis != null) "Refresh" else "Generate")
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when {
            !aiEnabled -> {
                Text(
                    text = "Spendly AI is currently paused in Settings. Your calculated Monthly Recap metrics above remain available offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            !aiConsentGranted -> {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = spendlyColors.secondarySurface,
                    border = BorderStroke(1.dp, spendlyColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = spendlyColors.primaryGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Grant consent to generate AI Monthly Analysis",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "Only summarized monthly totals and category breakdowns are analyzed (no bank credentials or PINs).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onGrantConsent) {
                            Text("Enable AI Recap Analysis")
                        }
                    }
                }
            }
            recap.transactionCount == 0 -> {
                Text(
                    text = "No transactions were logged in ${recap.monthLabel}. Add records for this month or choose another month to generate an AI recap.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            loadState is AiLoadState.Loading -> {
                Row(
                    modifier = Modifier.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SpendlySymbolBadge(
                        containerSize = 28.dp,
                        symbolPadding = 5.dp,
                        cornerRadius = 8.dp
                    )
                    CircularProgressIndicator(
                        color = spendlyColors.primaryGreen,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Analyzing ${recap.monthLabel} spending behavior & habits...",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            resolvedAnalysis != null -> {
                AiAnalysisContentBlocks(
                    analysis = resolvedAnalysis,
                    recapMonth = recap.month,
                    currency = currency,
                    onApplyNextMonthBudget = onApplyNextMonthBudget
                )
                if (loadState is AiLoadState.Error) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Refresh failed (${loadState.message}). Showing your saved offline recap.",
                        style = MaterialTheme.typography.labelSmall,
                        color = spendlyColors.warning
                    )
                }
            }
            loadState is AiLoadState.Error -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (loadState.isOffline) Icons.Rounded.CloudOff else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = spendlyColors.expense,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = loadState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = spendlyColors.expense
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onGenerateClick) { Text("Retry Analysis") }
            }
            !isOnline -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "You're offline. All calculated charts and score pillars work offline; reconnect to generate Gemini AI insights.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                Text(
                    text = if (recap.isCompletedMonth) {
                        "Tap below to generate Gemini AI insights for ${recap.monthLabel}."
                    } else {
                        "${recap.monthLabel} is still in progress. It is not auto-generated as a completed recap, but you can manually run a preview anytime."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                SpendlyGradientButton(
                    text = if (recap.isCompletedMonth) "Generate AI Monthly Recap" else "Generate Manual Preview Recap",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onGenerateClick,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun AiAnalysisContentBlocks(
    analysis: AiMonthlyRecapAnalysis,
    recapMonth: YearMonth,
    currency: CurrencyOption,
    onApplyNextMonthBudget: (YearMonth, Long) -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Overview
        Text(
            text = analysis.monthlyOverview,
            style = MaterialTheme.typography.bodyMedium
        )

        // Spending Behavior
        if (analysis.spendingBehaviorAnalysis.isNotBlank()) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = spendlyColors.secondarySurface,
                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Spending Behavior Analysis",
                        style = MaterialTheme.typography.labelLarge,
                        color = spendlyColors.mintGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = analysis.spendingBehaviorAnalysis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        AiBulletBlock(
            title = "Positive Financial Habits",
            items = analysis.positiveHabits,
            icon = Icons.Rounded.CheckCircleOutline,
            accent = spendlyColors.mintGreen
        )
        AiBulletBlock(
            title = "Areas Needing Improvement",
            items = analysis.areasForImprovement,
            icon = Icons.Rounded.TrendingUp,
            accent = spendlyColors.warning
        )
        AiBulletBlock(
            title = "Unusual Spending Observations",
            items = analysis.unusualObservations,
            icon = Icons.Rounded.WarningAmber,
            accent = spendlyColors.expense
        )
        AiBulletBlock(
            title = "Personalised Saving Suggestions",
            items = analysis.savingSuggestions,
            icon = Icons.Rounded.Lightbulb,
            accent = spendlyColors.primaryGreen
        )

        // Suggested Next-Month Budget
        if (analysis.nextMonthSuggestedBudgetMinor > 0L) {
            val nextMonthLabel = DateUtils.formatMonthYear(recapMonth.plusMonths(1))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = spendlyColors.primaryGreen.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Savings, contentDescription = null, tint = spendlyColors.mintGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Suggested Budget for $nextMonthLabel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = MoneyFormatter.format(analysis.nextMonthSuggestedBudgetMinor, currency),
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = spendlyColors.mintGreen
                        )
                    }
                    if (analysis.nextMonthBudgetRationale.isNotBlank()) {
                        Text(
                            text = analysis.nextMonthBudgetRationale,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { onApplyNextMonthBudget(recapMonth, analysis.nextMonthSuggestedBudgetMinor) },
                        border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.6f))
                    ) {
                        Text("Apply to $nextMonthLabel Budget")
                    }
                }
            }
        }

        Text(
            text = analysis.disclaimer,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AiBulletBlock(
    title: String,
    items: List<String>,
    icon: ImageVector,
    accent: Color
) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
        items.forEach { bullet ->
            Text(
                text = "• $bullet",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 22.dp)
            )
        }
    }
}

@Composable
fun RecapExportActionsCard(
    monthLabel: String,
    onShareImage: () -> Unit,
    onSaveImage: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    SpendlyCard(modifier = modifier) {
        Text(
            text = "Share & Export $monthLabel Recap",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Share a visual Spendly recap card image or export a complete PDF summary.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        SpendlyGradientButton(
            text = "Share Visual Recap Image",
            icon = Icons.Rounded.Share,
            onClick = onShareImage,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("recap_share_image_button")
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSaveImage,
                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save PNG")
            }
            OutlinedButton(
                onClick = onSharePdf,
                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share PDF")
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onSavePdf,
            border = BorderStroke(1.dp, spendlyColors.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("recap_save_pdf_button")
        ) {
            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save Monthly Recap PDF")
        }
    }
}
