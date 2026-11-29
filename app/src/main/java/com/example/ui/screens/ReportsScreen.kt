package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.domain.model.AiReportNarrative
import com.example.domain.model.DailySpendPoint
import com.example.domain.model.ReportPeriod
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.DailySpendingBarChart
import com.example.ui.components.IncomeExpenseGroupedChart
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MemberFilterRow
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.components.TransactionRow
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.AiLoadState
import com.example.ui.viewmodel.SpendlyUiState
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

private enum class ReportFocusFilter(val label: String) {
    OVERVIEW("All Sections"),
    CATEGORY_WISE("Category-wise"),
    INCOME_VS_EXPENSE("Income vs Expense"),
    SAVINGS("Savings & AI")
}

@Composable
fun ReportsScreen(
    state: SpendlyUiState,
    aiNarrativeState: AiLoadState<AiReportNarrative> = AiLoadState.Idle,
    aiEnabled: Boolean = false,
    aiConsentGranted: Boolean = false,
    onGenerateAiReport: () -> Unit = {},
    onGrantAiConsent: () -> Unit = {},
    onSelectPeriod: (ReportPeriod) -> Unit,
    onShiftPeriod: (Long) -> Unit,
    onSelectMember: (Long?) -> Unit,
    onBuildCsv: () -> String,
    onBuildExcel: () -> String? = { null },
    onGeneratePdfFile: () -> File?,
    onWritePdfToStream: (OutputStream) -> Boolean,
    onNavigateToHistory: () -> Unit,
    onEditTransaction: (TransactionRecord) -> Unit,
    onMessage: (String) -> Unit,
    onOpenMonthlyRecap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val report = state.analyticsReport ?: return
    val currency = state.settings.currency
    val spendlyColors = LocalSpendlyColors.current
    var focusFilter by remember { mutableStateOf(ReportFocusFilter.OVERVIEW) }

    val monthlyDailyPoints = remember(report.transactions, state.reportPeriod, state.reportAnchorDate) {
        if (state.reportPeriod == ReportPeriod.MONTHLY) {
            val ym = YearMonth.from(state.reportAnchorDate)
            val days = ym.lengthOfMonth()
            (1..days).map { day ->
                val date = ym.atDay(day)
                val epoch = date.toEpochDay()
                val dayTxs = report.transactions.filter { it.transaction.dateEpochDay == epoch }
                DailySpendPoint(
                    dayOfMonth = day,
                    epochDay = epoch,
                    expenseMinor = dayTxs.filter { it.transaction.type == TransactionType.EXPENSE }
                        .sumOf { it.transaction.amountMinor },
                    incomeMinor = dayTxs.filter { it.transaction.type == TransactionType.INCOME }
                        .sumOf { it.transaction.amountMinor }
                )
            }
        } else {
            emptyList()
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onBuildCsv().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onMessage("CSV report saved")
            }.onFailure {
                onMessage("Failed to save CSV report")
            }
        }
    }

    val saveExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.ms-excel")
    ) { uri ->
        if (uri != null) {
            val xml = onBuildExcel()
            if (xml == null) {
                onMessage("Could not build Excel workbook")
            } else {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(xml.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    onMessage("Excel workbook (.xls) saved")
                }.onFailure {
                    onMessage("Failed to save Excel workbook")
                }
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    onWritePdfToStream(out)
                } ?: false
            }.getOrDefault(false)
            onMessage(if (ok) "PDF report saved" else "Failed to save PDF report")
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reports & Analytics",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${report.transactionCount} entries in selected period",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, spendlyColors.cardBorder)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onShiftPeriod(-1) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous period")
                            }
                            Text(
                                text = report.periodLabel,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(onClick = { onShiftPeriod(1) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next period")
                            }
                        }
                    }
                }
            }

            // Period Selector Tabs (Daily, Weekly, Monthly, Yearly)
            item {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    ReportPeriod.entries.forEachIndexed { idx, period ->
                        SegmentedButton(
                            selected = state.reportPeriod == period,
                            onClick = { onSelectPeriod(period) },
                            shape = SegmentedButtonDefaults.itemShape(idx, ReportPeriod.entries.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = spendlyColors.mintGreen,
                                inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Text(period.label, maxLines = 1)
                        }
                    }
                }
            }

            // Family member filter
            item {
                MemberFilterRow(
                    members = state.members,
                    selectedMemberId = state.selectedReportMemberId,
                    onSelectMember = onSelectMember
                )
            }

            // Report Focus Pills
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ReportFocusFilter.entries) { filter ->
                        FilterChip(
                            selected = focusFilter == filter,
                            onClick = { focusFilter = filter },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = spendlyColors.primaryGreen.copy(alpha = 0.2f),
                                selectedLabelColor = spendlyColors.mintGreen
                            )
                        )
                    }
                }
            }

            // AI Monthly Recap & Financial Score Banner
            state.monthlyRecapReport?.let { recap ->
                item {
                    Surface(
                        onClick = onOpenMonthlyRecap,
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("reports_open_monthly_recap")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "Monthly Recap",
                                    tint = spendlyColors.mintGreen,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "AI Monthly Recap & Score",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${recap.monthLabel} • ${recap.financialScore.totalScore}/100 (${recap.financialScore.gradeLabel})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = spendlyColors.mintGreen
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = spendlyColors.primaryGreen.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "Open Recap",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = spendlyColors.mintGreen,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Savings & Cashflow KPI Card
            item {
                SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Cashflow & Savings Summary",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReportStatTile(
                            label = "Income",
                            value = MoneyFormatter.format(report.incomeMinor, currency),
                            color = spendlyColors.income,
                            modifier = Modifier.weight(1f)
                        )
                        ReportStatTile(
                            label = "Expenses",
                            value = MoneyFormatter.format(report.expenseMinor, currency),
                            color = spendlyColors.expense,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReportStatTile(
                            label = "Net Savings",
                            value = MoneyFormatter.format(report.netSavingsMinor, currency),
                            color = if (report.netSavingsMinor >= 0) spendlyColors.mintGreen else spendlyColors.expense,
                            modifier = Modifier.weight(1f)
                        )
                        ReportStatTile(
                            label = "Savings Rate",
                            value = "${report.savingsRatePercent.roundToInt()}%",
                            color = spendlyColors.primaryGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Monthly Expense Chart (Interactive daily bars when in Monthly view)
            if ((focusFilter == ReportFocusFilter.OVERVIEW || focusFilter == ReportFocusFilter.INCOME_VS_EXPENSE) &&
                state.reportPeriod == ReportPeriod.MONTHLY && monthlyDailyPoints.isNotEmpty()
            ) {
                item {
                    SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = "Monthly Expense Chart",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Daily outflow across ${report.periodLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        DailySpendingBarChart(
                            points = monthlyDailyPoints,
                            currency = currency
                        )
                    }
                }
            }

            // 6-Month Income vs Expense Chart
            if (focusFilter == ReportFocusFilter.OVERVIEW || focusFilter == ReportFocusFilter.INCOME_VS_EXPENSE) {
                item {
                    SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = "Income vs Expense Comparison",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Rolling 6-month trend",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        IncomeExpenseGroupedChart(
                            cashFlow = report.sixMonthCashFlow,
                            currency = currency
                        )
                    }
                }
            }

            // Category-wise Spending
            if (focusFilter == ReportFocusFilter.OVERVIEW || focusFilter == ReportFocusFilter.CATEGORY_WISE) {
                item {
                    SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = "Category-Wise Spending",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(12.dp))
                        if (report.categoryBreakdowns.isEmpty()) {
                            Text(
                                text = "No expenses recorded in ${report.periodLabel}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            report.categoryBreakdowns.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryIconBadge(category = item.category, size = 34.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(item.category.name, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = "${MoneyFormatter.format(item.totalMinor, currency)} (${item.percentage.roundToInt()}%)",
                                                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                                fontWeight = FontWeight.SemiBold,
                                                color = spendlyColors.mintGreen
                                            )
                                        }
                                        Spacer(Modifier.height(5.dp))
                                        LinearProgressIndicator(
                                            progress = { (item.percentage / 100f).coerceIn(0f, 1f) },
                                            color = Color(item.category.colorHex),
                                            trackColor = spendlyColors.secondarySurface,
                                            strokeCap = StrokeCap.Round,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Family Member-wise Report
            item {
                SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Family Member Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Private on-device totals across household profiles",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    report.memberSummaries.forEachIndexed { idx, memberSummary ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MemberAvatar(member = memberSummary.member, size = 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${memberSummary.member.name} (${memberSummary.member.relationship})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${memberSummary.transactionCount} entries • ${memberSummary.expenseShare.roundToInt()}% of family spend",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "-${MoneyFormatter.format(memberSummary.expenseMinor, currency)}",
                                    style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                    color = spendlyColors.expense
                                )
                                Text(
                                    text = "+${MoneyFormatter.format(memberSummary.incomeMinor, currency)}",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    color = spendlyColors.income
                                )
                            }
                        }
                        if (idx < report.memberSummaries.lastIndex) {
                            HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                        }
                    }
                }
            }

            // AI Financial Report Executive Summary (Included in PDF exports once generated)
            if (aiEnabled && (focusFilter == ReportFocusFilter.OVERVIEW || focusFilter == ReportFocusFilter.SAVINGS)) {
                item {
                    SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = spendlyColors.mintGreen
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "AI Financial Report Summary",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Period: ${report.periodLabel} • Exported in PDF",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (aiConsentGranted && aiNarrativeState !is AiLoadState.Loading) {
                                TextButton(
                                    onClick = onGenerateAiReport,
                                    modifier = Modifier.testTag("reports_generate_ai_summary")
                                ) {
                                    Text(if (aiNarrativeState is AiLoadState.Success) "Refresh" else "Generate")
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        if (!aiConsentGranted) {
                            Text(
                                text = "Grant Spendly AI consent to generate an executive summary and actionable savings takeaways for ${report.periodLabel}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onGrantAiConsent,
                                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.5f))
                            ) {
                                Text("Enable AI Summaries")
                            }
                        } else {
                            when (aiNarrativeState) {
                                is AiLoadState.Idle -> {
                                    Button(
                                        onClick = onGenerateAiReport,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Generate AI Summary for ${report.periodLabel}")
                                    }
                                }
                                is AiLoadState.Loading -> {
                                    Row(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Text("Analyzing ${report.periodLabel} ledger...", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                is AiLoadState.Error -> {
                                    Text(
                                        text = aiNarrativeState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = spendlyColors.expense
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedButton(onClick = onGenerateAiReport) {
                                        Text("Retry")
                                    }
                                }
                                is AiLoadState.Success -> {
                                    val narrative = aiNarrativeState.data
                                    Text(
                                        text = narrative.executiveSummary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (narrative.keyComparisons.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "Key Comparisons",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = spendlyColors.mintGreen
                                        )
                                        narrative.keyComparisons.forEach { item ->
                                            Text(
                                                text = "• $item",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                        }
                                    }
                                    if (narrative.actionableTakeaways.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "Actionable Takeaways (Advisory)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = spendlyColors.primaryGreen
                                        )
                                        narrative.actionableTakeaways.forEach { item ->
                                            Text(
                                                text = "• $item",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Monthly Financial Insights
            if (focusFilter == ReportFocusFilter.OVERVIEW || focusFilter == ReportFocusFilter.SAVINGS) {
                item {
                    SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = null,
                                tint = spendlyColors.primaryGreen
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Calculated Financial Insights",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Calculated deterministically on-device from your ledger.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        report.insights.forEach { insight ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = MaterialTheme.shapes.small,
                                color = if (insight.isWarning) {
                                    spendlyColors.expense.copy(alpha = 0.12f)
                                } else {
                                    spendlyColors.secondarySurface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (insight.isWarning) spendlyColors.expense.copy(alpha = 0.35f)
                                    else spendlyColors.cardBorder
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = insight.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (insight.isWarning) spendlyColors.expense else spendlyColors.mintGreen
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = insight.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Spending History Preview + Full History Link
            item {
                SpendlyCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = spendlyColors.primaryGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Spending History",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = onNavigateToHistory,
                            modifier = Modifier.testTag("reports_open_history_button")
                        ) {
                            Text("Open Full History", color = spendlyColors.primaryGreen)
                        }
                    }

                    if (report.transactions.isEmpty()) {
                        Text(
                            text = "No transactions logged for ${report.periodLabel}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    } else {
                        val preview = report.transactions.take(4)
                        preview.forEachIndexed { idx, item ->
                            TransactionRow(
                                item = item,
                                currency = currency,
                                showMemberBadge = state.members.size > 1,
                                onClick = { onEditTransaction(item.transaction) }
                            )
                            if (idx < preview.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = spendlyColors.cardBorder.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }

            // Wallets, EMI & Recurring Snapshot Card
            item {
                val totalWalletMinor = state.walletBalances.sumOf { it.currentBalanceMinor }
                val activeLoans = state.emiOverviews.filter { !it.loan.isCompleted }
                val monthlyEmiMinor = activeLoans.sumOf { it.loan.emiAmountMinor }
                val activeSubs = state.subscriptions.filter { it.isActive }
                val activeBills = state.recurringBills.filter { it.isActive }
                val recurringMinor = activeSubs.sumOf { it.amountMinor } + activeBills.sumOf { it.amountMinor }

                SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Wallets, EMI & Recurring Snapshot",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReportStatTile(
                            label = "Wallets (${state.walletBalances.size})",
                            value = MoneyFormatter.formatCompact(totalWalletMinor, currency),
                            color = spendlyColors.mintGreen,
                            modifier = Modifier.weight(1f)
                        )
                        ReportStatTile(
                            label = "Active EMI (${activeLoans.size})",
                            value = MoneyFormatter.formatCompact(monthlyEmiMinor, currency),
                            color = spendlyColors.expense,
                            modifier = Modifier.weight(1f)
                        )
                        ReportStatTile(
                            label = "Subs & Bills",
                            value = MoneyFormatter.formatCompact(recurringMinor, currency),
                            color = spendlyColors.goldAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    state.netWorthOverview?.let { nw ->
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Estimated Net Worth",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = MoneyFormatter.format(nw.netWorthMinor, currency),
                                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = spendlyColors.goldAccent
                            )
                        }
                    }
                }
            }

            // CSV, Excel & PDF Export Card
            item {
                SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Export Report",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Save as PDF, multi-sheet Excel (.xls), or CSV, or share via Android share sheet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    SpendlyGradientButton(
                        text = "Save PDF Report",
                        icon = Icons.Rounded.PictureAsPdf,
                        onClick = {
                            val safeName = report.periodLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")
                            savePdfLauncher.launch("SPENDLY_$safeName.pdf")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_pdf_button")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val safeName = report.periodLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")
                                saveExcelLauncher.launch("SPENDLY_$safeName.xls")
                            },
                            border = BorderStroke(1.dp, spendlyColors.goldAccent.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_excel_button")
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, tint = spendlyColors.goldAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Excel", color = spendlyColors.goldAccent)
                        }
                        OutlinedButton(
                            onClick = {
                                val safeName = report.periodLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")
                                saveCsvLauncher.launch("SPENDLY_$safeName.csv")
                            },
                            border = BorderStroke(1.dp, spendlyColors.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_csv_button")
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save CSV")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                shareCsvFile(context, report.periodLabel, onBuildCsv(), onMessage)
                            },
                            border = BorderStroke(1.dp, spendlyColors.cardBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                val file = onGeneratePdfFile()
                                if (file != null) {
                                    shareFileUri(context, file, "application/pdf", "Share SPENDLY PDF Report")
                                } else {
                                    onMessage("Could not generate PDF report")
                                }
                            },
                            border = BorderStroke(1.dp, spendlyColors.cardBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share PDF")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStatTile(
    label: String,
    value: String,
    color: Color,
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
                color = color
            )
        }
    }
}

private fun shareCsvFile(
    context: Context,
    periodLabel: String,
    csvContent: String,
    onMessage: (String) -> Unit
) {
    runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safe = periodLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(exportDir, "SPENDLY_$safe.csv")
        file.writeText(csvContent, Charsets.UTF_8)
        shareFileUri(context, file, "text/csv", "Share SPENDLY CSV Report")
    }.onFailure {
        onMessage("Failed to share CSV report")
    }
}

private fun shareFileUri(context: Context, file: File, mimeType: String, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}
