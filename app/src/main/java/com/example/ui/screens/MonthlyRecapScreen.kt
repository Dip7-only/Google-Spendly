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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.domain.model.AiMonthlyRecapAnalysis
import com.example.domain.util.DateUtils
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.DailySpendingBarChart
import com.example.ui.components.IncomeExpenseGroupedChart
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlySymbolBadge
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.viewmodel.AiLoadState
import com.example.ui.viewmodel.SpendlyAiUiState
import com.example.ui.viewmodel.SpendlyUiState
import java.io.File
import java.io.OutputStream
import java.time.YearMonth

@Composable
fun MonthlyRecapScreen(
    appState: SpendlyUiState,
    aiState: SpendlyAiUiState,
    isOnline: Boolean,
    onBack: () -> Unit,
    onSelectRecapMonth: (YearMonth) -> Unit,
    onShiftRecapMonth: (Long) -> Unit,
    onAutoCheckCompletedRecap: () -> Unit,
    onClearTransientRecapState: () -> Unit,
    onGenerateRecapAi: () -> Unit,
    onGrantConsent: () -> Unit,
    onApplyNextMonthBudget: (YearMonth, Long) -> Unit,
    onGeneratePdfFile: (AiMonthlyRecapAnalysis?) -> File?,
    onWritePdfToStream: (OutputStream, AiMonthlyRecapAnalysis?) -> Boolean,
    onGenerateImageFile: (AiMonthlyRecapAnalysis?) -> File?,
    onWriteImageToStream: (OutputStream, AiMonthlyRecapAnalysis?) -> Boolean,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spendlyColors = LocalSpendlyColors.current
    val recap = appState.monthlyRecapReport ?: return
    val currency = appState.settings.currency
    val currentYm = remember { YearMonth.now() }

    val savedForMonth = appState.savedMonthlyRecaps[recap.monthKey]
    val activeAnalysis = (aiState.monthlyRecapAiState as? AiLoadState.Success)
        ?.data
        ?.takeIf { it.monthKey == recap.monthKey }
        ?: savedForMonth

    LaunchedEffect(recap.monthKey, appState.settings.aiEnabled, appState.settings.aiConsentGranted) {
        onClearTransientRecapState()
        onAutoCheckCompletedRecap()
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    onWritePdfToStream(out, activeAnalysis)
                } ?: false
            }.getOrDefault(false)
            onMessage(if (ok) "Monthly Recap PDF saved" else "Failed to save Monthly Recap PDF")
        }
    }

    val saveImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    onWriteImageToStream(out, activeAnalysis)
                } ?: false
            }.getOrDefault(false)
            onMessage(if (ok) "Recap image saved" else "Failed to save recap image")
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Bar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("recap_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        SpendlySymbolBadge(
                            containerSize = 36.dp,
                            symbolPadding = 6.dp,
                            cornerRadius = 10.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Monthly Recap",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Spendly • Track • Plan • Save",
                                style = MaterialTheme.typography.labelSmall,
                                color = spendlyColors.mintGreen
                            )
                        }
                    }

                    // Month Prev / Next Controls
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, spendlyColors.cardBorder)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onShiftRecapMonth(-1) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                            }
                            Text(
                                text = DateUtils.formatShortMonth(recap.month) + " " + recap.month.year,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                            IconButton(
                                onClick = { onShiftRecapMonth(1) },
                                enabled = recap.month.isBefore(currentYm),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                            }
                        }
                    }
                }
            }

            // Completed Months Chips + Current In-Progress Preview Chip
            item {
                val completedList = appState.availableRecapMonths
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(completedList, key = { it.toString() }) { month ->
                        val selected = month == recap.month
                        val hasSavedAi = appState.savedMonthlyRecaps.containsKey(DateUtils.monthKey(month))
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectRecapMonth(month) },
                            leadingIcon = if (hasSavedAi) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = spendlyColors.mintGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            label = { Text(DateUtils.formatMonthYear(month)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = spendlyColors.primaryGreen.copy(alpha = 0.22f),
                                selectedLabelColor = spendlyColors.mintGreen
                            )
                        )
                    }
                    item {
                        FilterChip(
                            selected = recap.month == currentYm,
                            onClick = { onSelectRecapMonth(currentYm) },
                            label = { Text("${DateUtils.formatShortMonth(currentYm)} (Preview)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = spendlyColors.warning.copy(alpha = 0.2f),
                                selectedLabelColor = spendlyColors.warning
                            )
                        )
                    }
                }
            }

            // Transparent Monthly Financial Score (0-100)
            item {
                FinancialScoreHeroCard(
                    score = recap.financialScore,
                    monthLabel = recap.monthLabel,
                    isCompletedMonth = recap.isCompletedMonth,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Calculated KPIs, Comparison, Highest Category & Largest Transaction
            item {
                RecapHighlightsSection(
                    recap = recap,
                    currency = currency,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Category Breakdown Donut & Bars
            if (recap.categoryBreakdowns.isNotEmpty()) {
                item {
                    SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = "Category-Wise Spending (${recap.monthLabel})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(12.dp))
                        CategoryDonutChart(
                            breakdowns = recap.categoryBreakdowns,
                            totalExpenseMinor = recap.totalExpenseMinor,
                            currency = currency
                        )
                    }
                }
            }

            // Daily Spending & 6-Month Cashflow Trends
            item {
                SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Daily Spending Pattern",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Outflow across every day of ${recap.monthLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    DailySpendingBarChart(
                        points = recap.dailySeries,
                        currency = currency
                    )
                }
            }

            item {
                SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "6-Month Income & Expense Trend",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Leading up to ${recap.monthLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    IncomeExpenseGroupedChart(
                        cashFlow = recap.sixMonthTrend,
                        currency = currency
                    )
                }
            }

            // AI Monthly Analysis (clearly distinct from calculated metrics)
            item {
                AiMonthlyAnalysisSection(
                    recap = recap,
                    savedAnalysis = savedForMonth,
                    loadState = aiState.monthlyRecapAiState,
                    currency = currency,
                    aiEnabled = appState.settings.aiEnabled,
                    aiConsentGranted = appState.settings.aiConsentGranted,
                    isOnline = isOnline,
                    onGenerateClick = onGenerateRecapAi,
                    onGrantConsent = onGrantConsent,
                    onApplyNextMonthBudget = onApplyNextMonthBudget,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Shareable Image & PDF Export Card
            item {
                RecapExportActionsCard(
                    monthLabel = recap.monthLabel,
                    onShareImage = {
                        val file = onGenerateImageFile(activeAnalysis)
                        if (file != null) {
                            shareRecapUri(context, file, "image/png", "Share ${recap.monthLabel} Spendly Recap")
                        } else {
                            onMessage("Could not generate recap image")
                        }
                    },
                    onSaveImage = {
                        saveImageLauncher.launch("SPENDLY_Recap_${recap.monthKey}.png")
                    },
                    onSharePdf = {
                        val file = onGeneratePdfFile(activeAnalysis)
                        if (file != null) {
                            shareRecapUri(context, file, "application/pdf", "Share ${recap.monthLabel} Spendly Recap PDF")
                        } else {
                            onMessage("Could not generate Monthly Recap PDF")
                        }
                    },
                    onSavePdf = {
                        savePdfLauncher.launch("SPENDLY_Monthly_Recap_${recap.monthKey}.pdf")
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

private fun shareRecapUri(context: Context, file: File, mimeType: String, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}
