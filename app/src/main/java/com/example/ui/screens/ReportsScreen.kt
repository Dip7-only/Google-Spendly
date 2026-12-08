package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.export.ExportFileHelper
import com.example.data.export.ExportFilterConfig
import com.example.data.export.ExportFormat
import com.example.data.export.PreparedExportReport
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
import com.example.ui.components.SpendlyGlassPill
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.components.SpendlySectionHeader
import com.example.ui.components.TransactionRow
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.AiLoadState
import com.example.ui.viewmodel.SpendlyUiState
import kotlinx.coroutines.launch
import java.io.File
import java.io.OutputStream
import java.time.YearMonth
import kotlin.math.roundToInt

private enum class ReportFocusFilter(val label: String) {
    OVERVIEW("Overview"),
    CATEGORY_WISE("Categories"),
    INCOME_VS_EXPENSE("Trends"),
    SAVINGS("AI & Export")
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
    onDefaultExportConfig: () -> ExportFilterConfig,
    onWritePreparedExport: suspend (ExportFilterConfig, ExportFormat, OutputStream) -> Result<PreparedExportReport>,
    onGenerateShareExportFile: suspend (ExportFilterConfig, ExportFormat) -> Result<Pair<File, PreparedExportReport>>,
    onOpenExportCenter: () -> Unit = {},
    onNavigateToHistory: () -> Unit,
    onEditTransaction: (TransactionRecord) -> Unit,
    onMessage: (String) -> Unit,
    onOpenMonthlyRecap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report = state.analyticsReport ?: return
    val currency = state.settings.currency
    val spendlyColors = LocalSpendlyColors.current
    var focusFilter by remember { mutableStateOf(ReportFocusFilter.OVERVIEW) }
    var isExporting by remember { mutableStateOf(false) }

    val monthlyDailyPoints = remember(report.transactions, state.reportPeriod, state.reportAnchorDate) {
        if (state.reportPeriod == ReportPeriod.MONTHLY) {
            val ym = YearMonth.from(state.reportAnchorDate)
            val days = ym.lengthOfMonth()
            (1..days).map { day ->
                val epoch = ym.atDay(day).toEpochDay()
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

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.PDF.mimeType)
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                val config = onDefaultExportConfig()
                var count = 0
                val result = runCatching {
                    val resolver = context.contentResolver
                    val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: resolver.openOutputStream(uri)
                        ?: error("Storage stream unavailable")
                    stream.use { out ->
                        count = onWritePreparedExport(config, ExportFormat.PDF, out).getOrThrow().transactions.size
                        out.flush()
                    }
                }
                isExporting = false
                result.onSuccess {
                    onMessage("PDF Report saved ($count record${if (count == 1) "" else "s"})")
                }.onFailure { err ->
                    onMessage("PDF export failed: ${err.localizedMessage ?: "Storage error"}")
                }
            }
        }
    }

    val saveXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.XLSX.mimeType)
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                val config = onDefaultExportConfig()
                var count = 0
                val result = runCatching {
                    val resolver = context.contentResolver
                    val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: resolver.openOutputStream(uri)
                        ?: error("Storage stream unavailable")
                    stream.use { out ->
                        count = onWritePreparedExport(config, ExportFormat.XLSX, out).getOrThrow().transactions.size
                        out.flush()
                    }
                }
                isExporting = false
                result.onSuccess {
                    onMessage("Excel (.xlsx) saved ($count record${if (count == 1) "" else "s"})")
                }.onFailure { err ->
                    onMessage("Excel export failed: ${err.localizedMessage ?: "Storage error"}")
                }
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType)
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                val config = onDefaultExportConfig()
                var count = 0
                val result = runCatching {
                    val resolver = context.contentResolver
                    val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: resolver.openOutputStream(uri)
                        ?: error("Storage stream unavailable")
                    stream.use { out ->
                        count = onWritePreparedExport(config, ExportFormat.CSV, out).getOrThrow().transactions.size
                        out.flush()
                    }
                }
                isExporting = false
                result.onSuccess {
                    onMessage("CSV Report saved ($count record${if (count == 1) "" else "s"})")
                }.onFailure { err ->
                    onMessage("CSV export failed: ${err.localizedMessage ?: "Storage error"}")
                }
            }
        }
    }

    fun shareCurrentReport(format: ExportFormat) {
        scope.launch {
            isExporting = true
            val config = onDefaultExportConfig()
            val generated = onGenerateShareExportFile(config, format)
            isExporting = false
            generated.onSuccess { (file, _) ->
                ExportFileHelper.shareExportedFile(
                    context = context,
                    file = file,
                    mimeType = format.mimeType,
                    chooserTitle = "Share SPENDLY ${format.displayLabel}"
                ).onFailure { err ->
                    onMessage(err.localizedMessage ?: "Could not open Share Sheet")
                }
            }.onFailure { err ->
                onMessage("Could not prepare ${format.displayLabel}: ${err.localizedMessage ?: "IO error"}")
            }
        }
    }

    val safePeriodSlug = report.periodLabel.replace(Regex("[^A-Za-z0-9_-]"), "_")

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("reports_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item(key = "reports_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Reports",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SpendlyGlassPill(
                            text = "Recap",
                            icon = Icons.Rounded.AutoGraph,
                            tint = spendlyColors.gold,
                            onClick = onOpenMonthlyRecap,
                            modifier = Modifier.testTag("reports_recap_pill")
                        )
                        SpendlyGlassPill(
                            text = "Export",
                            icon = Icons.Rounded.FileDownload,
                            tint = spendlyColors.primaryGreen,
                            onClick = onOpenExportCenter,
                            modifier = Modifier.testTag("reports_open_export_center")
                        )
                    }
                }
            }

            // Period Selector + Compact Navigator
            item(key = "period_selector") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ReportPeriod.entries.forEachIndexed { index, period ->
                            SegmentedButton(
                                selected = state.reportPeriod == period,
                                onClick = { onSelectPeriod(period) },
                                shape = SegmentedButtonDefaults.itemShape(index, ReportPeriod.entries.size),
                                modifier = Modifier.testTag("report_period_${period.name.lowercase()}")
                            ) {
                                Text(period.label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    SpendlyCard(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onShiftPeriod(-1) }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous period")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = report.periodLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${report.transactionCount} transaction(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onShiftPeriod(1) }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next period")
                            }
                        }
                    }
                }
            }

            if (state.members.size > 1) {
                item(key = "member_filter") {
                    MemberFilterRow(
                        members = state.members,
                        selectedMemberId = state.selectedReportMemberId,
                        onSelectMember = onSelectMember
                    )
                }
            }

            // Focus Section Chips
            item(key = "focus_chips") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ReportFocusFilter.entries) { filter ->
                        FilterChip(
                            selected = focusFilter == filter,
                            onClick = { focusFilter = filter },
                            label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            // Bento Summary Strip
            item(key = "report_summary_bento") {
                SpendlyCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ReportMetricCol(
                            label = "Income",
                            value = MoneyFormatter.formatCompact(report.incomeMinor, currency),
                            color = spendlyColors.income
                        )
                        ReportMetricCol(
                            label = "Expenses",
                            value = MoneyFormatter.formatCompact(report.expenseMinor, currency),
                            color = spendlyColors.expense
                        )
                        ReportMetricCol(
                            label = "Net (${report.savingsRatePercent.roundToInt()}%)",
                            value = MoneyFormatter.formatCompact(report.netSavingsMinor, currency),
                            color = if (report.netSavingsMinor >= 0L) spendlyColors.primaryGreen else spendlyColors.expense
                        )
                    }
                }
            }

            // Upgraded Quick Export Card (Real PDF, XLSX, CSV + Share + Filters)
            if (focusFilter == ReportFocusFilter.OVERVIEW || focusFilter == ReportFocusFilter.SAVINGS) {
                item(key = "export_report_card") {
                    SpendlyCard(
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.testTag("reports_export_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Export Report",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Real PDF, Excel (.xlsx) & CSV • ${report.periodLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = spendlyColors.primaryGreen
                                )
                            } else {
                                SpendlyGlassPill(
                                    text = "Filters",
                                    icon = Icons.Rounded.Tune,
                                    tint = spendlyColors.primaryGreen,
                                    onClick = onOpenExportCenter,
                                    modifier = Modifier.testTag("reports_custom_export_button")
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { savePdfLauncher.launch("SPENDLY_${safePeriodSlug}.pdf") },
                                enabled = !isExporting,
                                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_pdf_button")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { saveXlsxLauncher.launch("SPENDLY_${safePeriodSlug}.xlsx") },
                                enabled = !isExporting,
                                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_excel_button")
                            ) {
                                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("XLSX", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { saveCsvLauncher.launch("SPENDLY_${safePeriodSlug}.csv") },
                                enabled = !isExporting,
                                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_csv_button")
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { shareCurrentReport(ExportFormat.PDF) },
                                enabled = !isExporting,
                                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.4f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_pdf_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Share PDF", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { shareCurrentReport(ExportFormat.XLSX) },
                                enabled = !isExporting,
                                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_xlsx_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Share XLSX", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Charts (Income vs Expense & Daily Spending)
            if (focusFilter == ReportFocusFilter.OVERVIEW || focusFilter == ReportFocusFilter.INCOME_VS_EXPENSE) {
                if (report.sixMonthCashFlow.isNotEmpty()) {
                    item(key = "income_vs_expense_chart") {
                        SpendlyCard(contentPadding = PaddingValues(14.dp)) {
                            Text(
                                text = "Income vs Expense",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(10.dp))
                            IncomeExpenseGroupedChart(
                                cashFlow = report.sixMonthCashFlow,
                                currency = currency,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (monthlyDailyPoints.isNotEmpty() && monthlyDailyPoints.any { it.expenseMinor > 0L }) {
                    item(key = "daily_spending_chart") {
                        SpendlyCard(contentPadding = PaddingValues(14.dp)) {
                            Text(
                                text = "Daily Expense Trend",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(10.dp))
                            DailySpendingBarChart(
                                points = monthlyDailyPoints,
                                currency = currency,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Category Breakdown
            if (focusFilter == ReportFocusFilter.OVERVIEW || focusFilter == ReportFocusFilter.CATEGORY_WISE) {
                if (report.categoryBreakdowns.isNotEmpty()) {
                    item(key = "category_breakdown") {
                        SpendlyCard(contentPadding = PaddingValues(14.dp)) {
                            Text(
                                text = "Category Breakdown",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                report.categoryBreakdowns.forEach { cat ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CategoryIconBadge(category = cat.category, size = 34.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = cat.category.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "${MoneyFormatter.format(cat.totalMinor, currency)} (${cat.percentage.roundToInt()}%)",
                                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            LinearProgressIndicator(
                                                progress = { (cat.percentage / 100f).coerceIn(0f, 1f) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(CircleShape),
                                                color = androidx.compose.ui.graphics.Color(cat.category.colorHex),
                                                trackColor = spendlyColors.secondarySurface,
                                                strokeCap = StrokeCap.Round
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Family Member Summary (when >1 member)
            if (report.memberSummaries.size > 1 &&
                (focusFilter == ReportFocusFilter.OVERVIEW || focusFilter == ReportFocusFilter.CATEGORY_WISE)
            ) {
                item(key = "member_summary") {
                    SpendlyCard(contentPadding = PaddingValues(14.dp)) {
                        Text(
                            text = "Household Members",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            report.memberSummaries.forEach { ms ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatar(member = ms.member, size = 32.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ms.member.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = ms.member.relationship,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "+${MoneyFormatter.formatCompact(ms.incomeMinor, currency)}",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                            color = spendlyColors.income
                                        )
                                        Text(
                                            text = "-${MoneyFormatter.formatCompact(ms.expenseMinor, currency)}",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                            color = spendlyColors.expense
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Optional Spendly AI Narrative Card
            if (aiEnabled && (focusFilter == ReportFocusFilter.OVERVIEW || focusFilter == ReportFocusFilter.SAVINGS)) {
                item(key = "ai_report_card") {
                    SpendlyCard(
                        accentTint = spendlyColors.primaryGreen,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = spendlyColors.primaryGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "AI Executive Summary",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (aiConsentGranted && aiNarrativeState !is AiLoadState.Loading) {
                                SpendlyGlassPill(
                                    text = if (aiNarrativeState is AiLoadState.Success) "Refresh" else "Generate",
                                    tint = spendlyColors.primaryGreen,
                                    onClick = onGenerateAiReport
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (!aiConsentGranted) {
                            Text(
                                text = "Grant optional AI summary consent to generate executive insights.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            SpendlyGradientButton(
                                text = "Enable AI Insights",
                                icon = Icons.Rounded.AutoAwesome,
                                onClick = {
                                    onGrantAiConsent()
                                    onGenerateAiReport()
                                }
                            )
                        } else {
                            when (aiNarrativeState) {
                                is AiLoadState.Loading -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Text("Generating report insights...", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                is AiLoadState.Success -> {
                                    val narrative = aiNarrativeState.data
                                    Text(
                                        text = narrative.executiveSummary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (narrative.actionableTakeaways.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        narrative.actionableTakeaways.take(3).forEach { tip ->
                                            Text(
                                                text = "• $tip",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                is AiLoadState.Error -> {
                                    Text(
                                        text = aiNarrativeState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = spendlyColors.expense
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "Tap Generate for an AI summary of this period.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Period Transactions Preview
            if (report.transactions.isNotEmpty()) {
                item(key = "period_tx_header") {
                    SpendlySectionHeader(
                        title = "Period Entries (${report.transactions.size})",
                        actionLabel = "Full Ledger",
                        onAction = onNavigateToHistory
                    )
                }
                item(key = "period_tx_card") {
                    SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        val preview = report.transactions.take(6)
                        preview.forEachIndexed { idx, item ->
                            TransactionRow(
                                item = item,
                                currency = currency,
                                showMemberBadge = state.members.size > 1,
                                onClick = { onEditTransaction(item.transaction) }
                            )
                            if (idx < preview.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    color = spendlyColors.cardBorder.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMetricCol(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}
