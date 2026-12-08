package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.export.ExportFileHelper
import com.example.data.export.ExportFilterConfig
import com.example.data.export.ExportFormat
import com.example.data.export.ExportReportType
import com.example.data.export.PreparedExportReport
import com.example.data.export.ReportExportEngine
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyCompactTopBar
import com.example.ui.components.SpendlyGlassPill
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

private enum class ExtraCsvExportKind(val fileNamePrefix: String, val label: String) {
    CATEGORIES("SPENDLY_Categories", "Categories"),
    BUDGETS("SPENDLY_Budgets", "Budgets")
}

private enum class DatePreset(val label: String) {
    ALL_TIME("All Time"),
    THIS_MONTH("This Month"),
    LAST_3_MONTHS("Last 3M"),
    THIS_YEAR("This Year")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportDataCenterScreen(
    state: SpendlyUiState,
    onBack: () -> Unit,
    onWritePreparedExport: suspend (ExportFilterConfig, ExportFormat, OutputStream) -> Result<PreparedExportReport>,
    onGenerateShareExportFile: suspend (ExportFilterConfig, ExportFormat) -> Result<Pair<File, PreparedExportReport>>,
    onBuildCategoriesCsv: () -> String,
    onBuildBudgetsCsv: () -> String,
    onStartCsvImport: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val spendlyColors = LocalSpendlyColors.current
    val currency = state.settings.currency

    var reportType by remember { mutableStateOf(ExportReportType.ALL_TRANSACTIONS) }
    var activePreset by remember { mutableStateOf<DatePreset?>(DatePreset.ALL_TIME) }
    var startEpochDay by remember { mutableStateOf<Long?>(null) }
    var endEpochDay by remember { mutableStateOf<Long?>(null) }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var selectedMemberId by remember { mutableStateOf<Long?>(null) }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showMemberMenu by remember { mutableStateOf(false) }

    var pendingExtraCsvKind by remember { mutableStateOf<ExtraCsvExportKind?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    val stamp = remember { SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) }

    val activeConfig = remember(reportType, startEpochDay, endEpochDay, typeFilter, selectedCategoryId, selectedMemberId) {
        ExportFilterConfig(
            reportType = reportType,
            startEpochDay = startEpochDay,
            endEpochDay = endEpochDay,
            transactionType = when (reportType) {
                ExportReportType.INCOME_REPORT -> TransactionType.INCOME
                ExportReportType.EXPENSE_REPORT -> TransactionType.EXPENSE
                else -> typeFilter
            },
            categoryId = selectedCategoryId,
            memberId = selectedMemberId
        )
    }

    val previewReport = remember(state.allTransactions, state.categories, state.members, currency, activeConfig) {
        ReportExportEngine.buildPreparedReport(
            allTransactions = state.allTransactions,
            categories = state.categories,
            members = state.members,
            currency = currency,
            config = activeConfig
        )
    }

    fun applyDatePreset(preset: DatePreset) {
        activePreset = preset
        val today = LocalDate.now()
        when (preset) {
            DatePreset.ALL_TIME -> {
                startEpochDay = null
                endEpochDay = null
            }
            DatePreset.THIS_MONTH -> {
                val (s, e) = DateUtils.monthRange(YearMonth.from(today))
                startEpochDay = s
                endEpochDay = e
            }
            DatePreset.LAST_3_MONTHS -> {
                startEpochDay = today.minusMonths(3).toEpochDay()
                endEpochDay = today.toEpochDay()
            }
            DatePreset.THIS_YEAR -> {
                val (s, e) = DateUtils.yearRange(today.year)
                startEpochDay = s
                endEpochDay = e
            }
        }
    }

    fun saveFormattedReport(format: ExportFormat, uri: android.net.Uri?) {
        if (uri == null) return
        scope.launch {
            isBusy = true
            var count = 0
            val result = runCatching {
                val resolver = context.contentResolver
                val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
                    ?: resolver.openOutputStream(uri)
                    ?: error("Storage destination unavailable")
                stream.use { out ->
                    count = onWritePreparedExport(activeConfig, format, out).getOrThrow().transactions.size
                    out.flush()
                }
            }
            isBusy = false
            result.onSuccess {
                onMessage("${format.displayLabel} saved ($count record${if (count == 1) "" else "s"})")
            }.onFailure { err ->
                onMessage("${format.displayLabel} export failed: ${err.localizedMessage ?: "Write error"}")
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.PDF.mimeType)
    ) { uri -> saveFormattedReport(ExportFormat.PDF, uri) }

    val saveXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.XLSX.mimeType)
    ) { uri -> saveFormattedReport(ExportFormat.XLSX, uri) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType)
    ) { uri -> saveFormattedReport(ExportFormat.CSV, uri) }

    val extraCsvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType)
    ) { uri ->
        val kind = pendingExtraCsvKind
        pendingExtraCsvKind = null
        if (uri != null && kind != null) {
            isBusy = true
            scope.launch {
                val content = when (kind) {
                    ExtraCsvExportKind.CATEGORIES -> onBuildCategoriesCsv()
                    ExtraCsvExportKind.BUDGETS -> onBuildBudgetsCsv()
                }
                val result = withContext(Dispatchers.IO) {
                    ExportFileHelper.writeToSafUri(context, uri) { out ->
                        out.write(('\uFEFF' + content).toByteArray(Charsets.UTF_8))
                    }
                }
                isBusy = false
                result.onSuccess {
                    onMessage("${kind.label} exported as CSV")
                }.onFailure { err ->
                    onMessage("CSV export failed: ${err.localizedMessage ?: "Write error"}")
                }
            }
        }
    }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (!text.isNullOrBlank()) {
                    onStartCsvImport(text)
                } else {
                    onMessage("Selected CSV file is empty or unreadable")
                }
            }
        }
    }

    fun triggerSave(format: ExportFormat) {
        val suggested = "${previewReport.suggestedFileBaseName}.${format.extension}"
        when (format) {
            ExportFormat.PDF -> savePdfLauncher.launch(suggested)
            ExportFormat.XLSX -> saveXlsxLauncher.launch(suggested)
            ExportFormat.CSV -> saveCsvLauncher.launch(suggested)
        }
    }

    fun triggerShare(format: ExportFormat) {
        scope.launch {
            isBusy = true
            val result = onGenerateShareExportFile(activeConfig, format)
            isBusy = false
            result.onSuccess { (file, _) ->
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

    val selectedCategoryName = selectedCategoryId?.let { id ->
        state.categories.firstOrNull { it.id == id }?.name
    } ?: "All Categories"
    val selectedMemberName = selectedMemberId?.let { id ->
        state.members.firstOrNull { it.id == id }?.name
    } ?: "All Members"

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("export_data_center_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "export_top_bar") {
                SpendlyCompactTopBar(
                    title = "Export Reports",
                    subtitle = "Real PDF, Excel (.xlsx) & CSV with filters",
                    onBack = onBack,
                    trailing = {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = spendlyColors.primaryGreen
                            )
                        }
                    }
                )
            }

            // 1. Report Type Selector (All 6 types)
            item(key = "report_type_selector") {
                SpendlyCard(contentPadding = PaddingValues(13.dp)) {
                    Text(
                        text = "Report Type",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExportReportType.entries) { item ->
                            FilterChip(
                                selected = reportType == item,
                                onClick = {
                                    reportType = item
                                    if (item == ExportReportType.INCOME_REPORT) typeFilter = TransactionType.INCOME
                                    else if (item == ExportReportType.EXPENSE_REPORT) typeFilter = TransactionType.EXPENSE
                                },
                                label = { Text(item.shortLabel, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("export_type_${item.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 2. Filters Card (Date Range, Type, Category, Member)
            item(key = "filters_card") {
                SpendlyCard(contentPadding = PaddingValues(13.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Filters",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = {
                                reportType = ExportReportType.ALL_TRANSACTIONS
                                applyDatePreset(DatePreset.ALL_TIME)
                                typeFilter = null
                                selectedCategoryId = null
                                selectedMemberId = null
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Reset", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Date Presets
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DatePreset.entries) { preset ->
                            FilterChip(
                                selected = activePreset == preset,
                                onClick = { applyDatePreset(preset) },
                                label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Custom Start / End Date pickers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showStartDatePicker = true },
                            border = BorderStroke(1.dp, spendlyColors.cardBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_start_date_btn")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = startEpochDay?.let { DateUtils.formatCompactDate(it) } ?: "Start Date",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showEndDatePicker = true },
                            border = BorderStroke(1.dp, spendlyColors.cardBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_end_date_btn")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = endEpochDay?.let { DateUtils.formatCompactDate(it) } ?: "End Date",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Transaction Type Filter (when not locked by Income/Expense report)
                    if (reportType != ExportReportType.INCOME_REPORT && reportType != ExportReportType.EXPENSE_REPORT) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = typeFilter == null,
                                onClick = { typeFilter = null },
                                label = { Text("All Types", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = typeFilter == TransactionType.INCOME,
                                onClick = { typeFilter = TransactionType.INCOME },
                                label = { Text("Income", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = typeFilter == TransactionType.EXPENSE,
                                onClick = { typeFilter = TransactionType.EXPENSE },
                                label = { Text("Expense", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Category & Member dropdowns
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { showCategoryMenu = true },
                                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_category_filter")
                            ) {
                                Icon(Icons.Rounded.Category, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = selectedCategoryName,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            DropdownMenu(
                                expanded = showCategoryMenu,
                                onDismissRequest = { showCategoryMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Categories") },
                                    onClick = {
                                        selectedCategoryId = null
                                        showCategoryMenu = false
                                    }
                                )
                                state.categories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text("${cat.name} (${cat.type.name.lowercase()})") },
                                        onClick = {
                                            selectedCategoryId = cat.id
                                            showCategoryMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        if (state.members.size > 1) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { showMemberMenu = true },
                                    border = BorderStroke(1.dp, spendlyColors.cardBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("export_member_filter")
                                ) {
                                    Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = selectedMemberName,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMemberMenu,
                                    onDismissRequest = { showMemberMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("All Members") },
                                        onClick = {
                                            selectedMemberId = null
                                            showMemberMenu = false
                                        }
                                    )
                                    state.members.forEach { m ->
                                        DropdownMenuItem(
                                            text = { Text(m.name) },
                                            onClick = {
                                                selectedMemberId = m.id
                                                showMemberMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Live Preview Summary Bento Card
            item(key = "live_preview_card") {
                SpendlyCard(
                    accentTint = if (previewReport.isEmpty) spendlyColors.warning else spendlyColors.primaryGreen,
                    contentPadding = PaddingValues(13.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = previewReport.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = previewReport.dateRangeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SpendlyGlassPill(
                            text = "${previewReport.transactions.size} entries",
                            tint = if (previewReport.isEmpty) spendlyColors.warning else spendlyColors.primaryGreen
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Income", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = MoneyFormatter.formatCompact(previewReport.totalIncomeMinor, currency),
                                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = spendlyColors.income
                            )
                        }
                        Column {
                            Text("Expenses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = MoneyFormatter.formatCompact(previewReport.totalExpenseMinor, currency),
                                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = spendlyColors.expense
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Net Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = MoneyFormatter.formatCompact(previewReport.netMinor, currency),
                                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = if (previewReport.netMinor >= 0L) spendlyColors.primaryGreen else spendlyColors.expense
                            )
                        }
                    }
                    if (previewReport.isEmpty) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "No records match current filters. You can adjust filters above or still export an empty summary report.",
                            style = MaterialTheme.typography.labelSmall,
                            color = spendlyColors.warning
                        )
                    }
                }
            }

            // 4. Primary Format Actions (Save & Share: PDF, Excel .xlsx, CSV)
            item(key = "format_actions") {
                SpendlyCard(contentPadding = PaddingValues(13.dp)) {
                    Text(
                        text = "Generate & Share",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))

                    FormatActionRow(
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = spendlyColors.expense,
                        title = "PDF Financial Report (.pdf)",
                        subtitle = "Multi-page summary, category & full ledger",
                        enabled = !isBusy,
                        saveTag = "export_report_pdf_button",
                        shareTag = "share_report_pdf_button",
                        onSave = { triggerSave(ExportFormat.PDF) },
                        onShare = { triggerShare(ExportFormat.PDF) }
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 8.dp))
                    FormatActionRow(
                        icon = Icons.Rounded.TableChart,
                        tint = spendlyColors.gold,
                        title = "Excel Workbook (.xlsx)",
                        subtitle = "Native multi-sheet workbook (Excel & Sheets)",
                        enabled = !isBusy,
                        saveTag = "export_excel_button",
                        shareTag = "share_excel_button",
                        onSave = { triggerSave(ExportFormat.XLSX) },
                        onShare = { triggerShare(ExportFormat.XLSX) }
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 8.dp))
                    FormatActionRow(
                        icon = Icons.Rounded.Download,
                        tint = spendlyColors.primaryGreen,
                        title = "CSV Spreadsheet (.csv)",
                        subtitle = "UTF-8 BOM compatible with Excel & Calc",
                        enabled = !isBusy,
                        saveTag = "export_all_csv_button",
                        shareTag = "share_csv_button",
                        onSave = { triggerSave(ExportFormat.CSV) },
                        onShare = { triggerShare(ExportFormat.CSV) }
                    )
                }
            }

            // 5. Additional CSV Exports & Import
            item(key = "extra_csv_tools") {
                SpendlyCard(contentPadding = PaddingValues(13.dp)) {
                    Text(
                        text = "Reference Data & Import",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    ExportOptionRow(
                        icon = Icons.Rounded.Category,
                        iconTint = spendlyColors.mintGreen,
                        title = "Export Category Summary (CSV)",
                        subtitle = "${state.categories.size} categories with totals",
                        actionLabel = "CSV",
                        enabled = !isBusy,
                        testTag = "export_categories_csv_button",
                        onClick = {
                            if (state.categories.isEmpty()) {
                                onMessage("No categories to export")
                            } else {
                                pendingExtraCsvKind = ExtraCsvExportKind.CATEGORIES
                                extraCsvCreateLauncher.launch("SPENDLY_Categories_$stamp.csv")
                            }
                        }
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 6.dp))
                    ExportOptionRow(
                        icon = Icons.Rounded.Savings,
                        iconTint = spendlyColors.primaryGreen,
                        title = "Export Budgets (CSV)",
                        subtitle = "${state.allBudgets.size} budget cap(s)",
                        actionLabel = "CSV",
                        enabled = !isBusy,
                        testTag = "export_budgets_csv_button",
                        onClick = {
                            if (state.allBudgets.isEmpty()) {
                                onMessage("No budgets configured yet")
                            } else {
                                pendingExtraCsvKind = ExtraCsvExportKind.BUDGETS
                                extraCsvCreateLauncher.launch("SPENDLY_Budgets_$stamp.csv")
                            }
                        }
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 6.dp))
                    ExportOptionRow(
                        icon = Icons.Rounded.FileUpload,
                        iconTint = spendlyColors.gold,
                        title = "Import Bank / UPI CSV Statement",
                        subtitle = "Preview rows & skip duplicates safely",
                        actionLabel = "Import",
                        enabled = !isBusy,
                        testTag = "export_screen_import_csv_button",
                        onClick = { csvImportLauncher.launch(arrayOf("text/*", "application/csv", "*/*")) }
                    )
                }
            }
        }
    }

    if (showStartDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = startEpochDay?.let {
                LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            startEpochDay = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                            activePreset = null
                        }
                        showStartDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showEndDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = endEpochDay?.let {
                LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }
        )
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            endEpochDay = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                            activePreset = null
                        }
                        showEndDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun FormatActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    enabled: Boolean,
    saveTag: String,
    shareTag: String,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onSave,
                enabled = enabled,
                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag(saveTag)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Save to Device", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onShare,
                enabled = enabled,
                border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag(shareTag)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Share", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun ExportOptionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    actionLabel: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            border = BorderStroke(1.dp, spendlyColors.cardBorder),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(actionLabel)
        }
    }
}

@Composable
fun ManageFinancialDataScreen(
    state: SpendlyUiState,
    onBack: () -> Unit,
    onMeasureCacheBytes: suspend () -> Long,
    onClearTemporaryCache: (onDone: (Long) -> Unit) -> Unit,
    onClearAiCache: () -> Unit,
    onDeleteSelectedTransactions: (Set<Long>, onDone: () -> Unit) -> Unit,
    onClearAllData: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val scope = rememberCoroutineScope()

    var cacheBytes by remember { mutableLongStateOf(0L) }
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    var showClearCacheConfirm by remember { mutableStateOf(false) }
    var showDeleteSelectedConfirm by remember { mutableStateOf(false) }
    var clearAllStep by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        cacheBytes = onMeasureCacheBytes()
    }

    val filteredRecords = remember(state.allTransactions, searchQuery, typeFilter) {
        val q = searchQuery.trim().lowercase()
        state.allTransactions.filter { item ->
            val tx = item.transaction
            if (typeFilter != null && tx.type != typeFilter) return@filter false
            if (q.isEmpty()) return@filter true
            tx.note.lowercase().contains(q) ||
                (item.category?.name?.lowercase()?.contains(q) == true) ||
                tx.paymentMethod.displayName.lowercase().contains(q)
        }
    }

    val cacheLabel = remember(cacheBytes) {
        when {
            cacheBytes <= 0L -> "0 KB"
            cacheBytes < 1024L * 1024L -> "${(cacheBytes / 1024L).coerceAtLeast(1L)} KB"
            else -> String.format(Locale.US, "%.2f MB", cacheBytes / (1024.0 * 1024.0))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("manage_financial_data_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("manage_data_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text("Manage & Delete Data", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Clear cache, remove selected entries, or wipe local records",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 1. Clear Temporary & Cache Data
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = spendlyColors.goldAccent)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Clear Temporary & Cache Data", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Deletes temporary exported PDF/share previews ($cacheLabel) and clears in-memory AI session history. Your financial ledger is NOT deleted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showClearCacheConfirm = true },
                    border = BorderStroke(1.dp, spendlyColors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("data_clear_cache_button")
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear Temporary Cache ($cacheLabel)")
                }
            }
        }

        // 2. Delete Selected Financial Records
        item {
            SpendlyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = spendlyColors.expense)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Delete Selected Financial Records", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${selectedIds.size} selected of ${state.allTransactions.size} total transaction(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Filter by note, category, or payment method") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = typeFilter == null,
                        onClick = { typeFilter = null },
                        label = { Text("All") }
                    )
                    FilterChip(
                        selected = typeFilter == TransactionType.EXPENSE,
                        onClick = { typeFilter = TransactionType.EXPENSE },
                        label = { Text("Expense") }
                    )
                    FilterChip(
                        selected = typeFilter == TransactionType.INCOME,
                        onClick = { typeFilter = TransactionType.INCOME },
                        label = { Text("Income") }
                    )
                    Spacer(Modifier.weight(1f))
                    if (filteredRecords.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                val visibleIds = filteredRecords.map { it.transaction.id }.toSet()
                                selectedIds = if (visibleIds.all { it in selectedIds }) {
                                    selectedIds - visibleIds
                                } else {
                                    selectedIds + visibleIds
                                }
                            }
                        ) {
                            Text(if (filteredRecords.all { it.transaction.id in selectedIds }) "Clear" else "Select All")
                        }
                    }
                }

                if (selectedIds.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { showDeleteSelectedConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = spendlyColors.expense),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("data_delete_selected_button")
                    ) {
                        Text("Delete ${selectedIds.size} Selected Record(s)")
                    }
                }
            }
        }

        if (filteredRecords.isEmpty()) {
            item {
                SpendlyCard {
                    Text(
                        text = if (state.allTransactions.isEmpty()) {
                            "No financial transactions stored on this device."
                        } else {
                            "No transactions match your current filter."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredRecords.take(60), key = { it.transaction.id }) { item ->
                val tx = item.transaction
                val checked = tx.id in selectedIds
                SpendlyCard(
                    onClick = {
                        selectedIds = if (checked) selectedIds - tx.id else selectedIds + tx.id
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedIds = if (isChecked) selectedIds + tx.id else selectedIds - tx.id
                            }
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.note.ifBlank { item.category?.name ?: "Transaction" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${DateUtils.formatCompactDate(tx.dateEpochDay)} • ${item.category?.name ?: "Other"} • ${tx.paymentMethod.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${if (tx.type == TransactionType.INCOME) "+" else "-"}${MoneyFormatter.format(tx.amountMinor, state.settings.currency)}",
                            style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                            color = if (tx.type == TransactionType.INCOME) spendlyColors.income else spendlyColors.expense
                        )
                    }
                }
            }
            if (filteredRecords.size > 60) {
                item {
                    Text(
                        text = "Showing latest 60 matching records. Refine search above to locate older transactions.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // 3. Delete All Financial Records
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = spendlyColors.expense)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Delete All Financial Records",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = spendlyColors.expense
                        )
                        Text(
                            text = "Permanently deletes all transactions, wallets, transfers, budgets, savings goals, EMIs, subscriptions, bills, debts, recaps, and custom profiles on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { clearAllStep = 1 },
                    border = BorderStroke(1.dp, spendlyColors.expense.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("data_delete_all_button")
                ) {
                    Text("Erase All Financial Data", color = spendlyColors.expense)
                }
            }
        }

        // 4. Honest Account Deletion Disclosure
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = spendlyColors.mintGreen, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("No Remote Account to Delete", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "SPENDLY 5.1.0 does not create user accounts or store your ledger on any cloud server. Erasing all local records above (or uninstalling SPENDLY) permanently removes your financial data.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showClearCacheConfirm) {
        ConfirmationDialog(
            title = "Clear Temporary & Cache Data?",
            message = "This removes temporary preview files ($cacheLabel) and clears in-memory Spendly AI chat history. Your saved transactions, wallets, and budgets will NOT be affected.",
            confirmLabel = "Clear Cache",
            isDestructive = false,
            onConfirm = {
                showClearCacheConfirm = false
                onClearAiCache()
                onClearTemporaryCache {
                    scope.launch { cacheBytes = onMeasureCacheBytes() }
                }
            },
            onDismiss = { showClearCacheConfirm = false }
        )
    }

    if (showDeleteSelectedConfirm) {
        ConfirmationDialog(
            title = "Delete ${selectedIds.size} Selected Record(s)?",
            message = "This permanently removes the selected transaction(s) from your local Room database. Create a backup first if you may need them later.",
            confirmLabel = "Delete Selected",
            isDestructive = true,
            onConfirm = {
                val idsToDelete = selectedIds
                showDeleteSelectedConfirm = false
                onDeleteSelectedTransactions(idsToDelete) {
                    selectedIds = emptySet()
                }
            },
            onDismiss = { showDeleteSelectedConfirm = false }
        )
    }

    if (clearAllStep == 1) {
        ConfirmationDialog(
            title = "Erase All Financial Records?",
            message = "This will permanently remove all transactions, budgets, wallets, EMIs, subscriptions, bills, savings goals, and custom profiles on this device. Export a backup first if you want a copy.",
            confirmLabel = "Continue",
            isDestructive = true,
            onConfirm = { clearAllStep = 2 },
            onDismiss = { clearAllStep = 0 }
        )
    } else if (clearAllStep == 2) {
        ConfirmationDialog(
            title = "Final Confirmation — Delete Everything",
            message = "This action cannot be undone. Confirm to permanently erase all SPENDLY financial records and restore clean default categories.",
            confirmLabel = "Delete Everything",
            isDestructive = true,
            onConfirm = {
                clearAllStep = 0
                selectedIds = emptySet()
                onClearAiCache()
                onClearAllData()
            },
            onDismiss = { clearAllStep = 0 }
        )
    }
}
