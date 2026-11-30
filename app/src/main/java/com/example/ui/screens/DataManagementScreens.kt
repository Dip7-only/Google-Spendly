package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.SpendlyCard
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CsvExportKind(val fileNamePrefix: String, val label: String) {
    ALL_TRANSACTIONS("SPENDLY_Transactions", "All transactions"),
    INCOME("SPENDLY_Income", "Income records"),
    EXPENSES("SPENDLY_Expenses", "Expense records"),
    CATEGORIES("SPENDLY_Categories", "Categories"),
    BUDGETS("SPENDLY_Budgets", "Budgets")
}

@Composable
fun ExportDataCenterScreen(
    state: SpendlyUiState,
    onBack: () -> Unit,
    onBuildAllCsv: () -> String,
    onBuildIncomeCsv: () -> String,
    onBuildExpenseCsv: () -> String,
    onBuildCategoriesCsv: () -> String,
    onBuildBudgetsCsv: () -> String,
    onBuildExcel: () -> String?,
    onWritePdfToStream: (OutputStream) -> Boolean,
    onStartCsvImport: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val spendlyColors = LocalSpendlyColors.current

    var pendingCsvKind by remember { mutableStateOf<CsvExportKind?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val incomeCount = remember(state.allTransactions) {
        state.allTransactions.count { it.transaction.type == TransactionType.INCOME }
    }
    val expenseCount = remember(state.allTransactions) {
        state.allTransactions.count { it.transaction.type == TransactionType.EXPENSE }
    }
    val stamp = remember { SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) }

    val csvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val kind = pendingCsvKind
        pendingCsvKind = null
        if (uri != null && kind != null) {
            isBusy = true
            scope.launch {
                val content = when (kind) {
                    CsvExportKind.ALL_TRANSACTIONS -> onBuildAllCsv()
                    CsvExportKind.INCOME -> onBuildIncomeCsv()
                    CsvExportKind.EXPENSES -> onBuildExpenseCsv()
                    CsvExportKind.CATEGORIES -> onBuildCategoriesCsv()
                    CsvExportKind.BUDGETS -> onBuildBudgetsCsv()
                }
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open output stream")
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

    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            onWritePdfToStream(out)
                        } ?: false
                    }.getOrDefault(false)
                }
                isBusy = false
                if (ok) {
                    onMessage("Financial report PDF saved successfully")
                } else {
                    onMessage("PDF export failed — add at least one transaction or try again")
                }
            }
        }
    }

    val excelCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.ms-excel")
    ) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val workbook = onBuildExcel()
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        require(!workbook.isNullOrBlank()) { "No report data available yet" }
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(workbook.toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open output stream")
                    }
                }
                isBusy = false
                result.onSuccess {
                    onMessage("Excel financial workbook exported")
                }.onFailure { err ->
                    onMessage("Excel export failed: ${err.localizedMessage ?: "Write error"}")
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

    fun launchCsvExport(kind: CsvExportKind, recordCount: Int) {
        if (recordCount <= 0) {
            onMessage("No ${kind.label.lowercase()} available to export yet")
            return
        }
        pendingCsvKind = kind
        csvCreateLauncher.launch("${kind.fileNamePrefix}_$stamp.csv")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("export_data_center_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("export_data_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Export Financial Data", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Offline CSV, PDF & Excel exports saved directly via Android file picker",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
        }

        // Primary Transaction & PDF Exports
        item {
            SpendlyCard {
                Text("Reports & Complete Ledger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                ExportOptionRow(
                    icon = Icons.Rounded.TableChart,
                    iconTint = spendlyColors.primaryGreen,
                    title = "Export All Transactions (CSV)",
                    subtitle = "${state.allTransactions.size} total entries with categories, payment modes & duplicate hashes",
                    actionLabel = "CSV",
                    enabled = !isBusy,
                    testTag = "export_all_csv_button",
                    onClick = { launchCsvExport(CsvExportKind.ALL_TRANSACTIONS, state.allTransactions.size) }
                )
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                ExportOptionRow(
                    icon = Icons.Rounded.PictureAsPdf,
                    iconTint = spendlyColors.expense,
                    title = "Export Financial Report (PDF)",
                    subtitle = "Formatted summary for ${state.analyticsReport?.periodLabel ?: "Current Period"} with category charts",
                    actionLabel = "PDF",
                    enabled = !isBusy,
                    testTag = "export_report_pdf_button",
                    onClick = {
                        if (state.analyticsReport == null) {
                            onMessage("Report summary is still loading. Try again in a moment.")
                        } else {
                            pdfCreateLauncher.launch("SPENDLY_Financial_Report_$stamp.pdf")
                        }
                    }
                )
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                ExportOptionRow(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    iconTint = spendlyColors.goldAccent,
                    title = "Export Full Excel Workbook (.xls)",
                    subtitle = "Multi-sheet ledger with transactions, wallets, EMIs, subscriptions & bills",
                    actionLabel = "XLS",
                    enabled = !isBusy,
                    testTag = "export_excel_button",
                    onClick = { excelCreateLauncher.launch("SPENDLY_Workbook_$stamp.xls") }
                )
            }
        }

        // Targeted Data Exports (Income, Expense, Categories, Budgets)
        item {
            SpendlyCard {
                Text("Targeted CSV Exports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                ExportOptionRow(
                    icon = Icons.Rounded.ArrowDownward,
                    iconTint = spendlyColors.income,
                    title = "Export Income Records (CSV)",
                    subtitle = "$incomeCount income record(s) ready to export",
                    actionLabel = "CSV",
                    enabled = !isBusy,
                    testTag = "export_income_csv_button",
                    onClick = { launchCsvExport(CsvExportKind.INCOME, incomeCount) }
                )
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                ExportOptionRow(
                    icon = Icons.Rounded.ArrowUpward,
                    iconTint = spendlyColors.expense,
                    title = "Export Expense Records (CSV)",
                    subtitle = "$expenseCount expense record(s) ready to export",
                    actionLabel = "CSV",
                    enabled = !isBusy,
                    testTag = "export_expense_csv_button",
                    onClick = { launchCsvExport(CsvExportKind.EXPENSES, expenseCount) }
                )
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                ExportOptionRow(
                    icon = Icons.Rounded.Category,
                    iconTint = spendlyColors.mintGreen,
                    title = "Export Category Summary (CSV)",
                    subtitle = "${state.categories.size} categories with transaction counts & totals",
                    actionLabel = "CSV",
                    enabled = !isBusy,
                    testTag = "export_categories_csv_button",
                    onClick = { launchCsvExport(CsvExportKind.CATEGORIES, state.categories.size) }
                )
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                ExportOptionRow(
                    icon = Icons.Rounded.Savings,
                    iconTint = spendlyColors.primaryGreen,
                    title = "Export Budget Information (CSV)",
                    subtitle = "${state.allBudgets.size} monthly & category budget record(s) with utilization %",
                    actionLabel = "CSV",
                    enabled = !isBusy,
                    testTag = "export_budgets_csv_button",
                    onClick = { launchCsvExport(CsvExportKind.BUDGETS, state.allBudgets.size) }
                )
            }
        }

        // CSV Statement Import
        item {
            SpendlyCard {
                ExportOptionRow(
                    icon = Icons.Rounded.FileUpload,
                    iconTint = spendlyColors.mintGreen,
                    title = "Import Bank / UPI CSV Statement",
                    subtitle = "Preview rows and skip duplicates before saving to your ledger",
                    actionLabel = "Import",
                    enabled = !isBusy,
                    testTag = "export_screen_import_csv_button",
                    onClick = { csvImportLauncher.launch(arrayOf("text/*", "application/csv", "*/*")) }
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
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
                            text = "SPENDLY 5.0.0 does not create user accounts or store your ledger on any cloud server. Erasing all local records above (or uninstalling SPENDLY) permanently removes your financial data.",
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
