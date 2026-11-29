package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.FinancialSnapshotSummary
import com.example.domain.model.AiHubTab
import com.example.domain.model.BudgetAlertStatus
import com.example.domain.model.CurrencyOption
import com.example.domain.model.SavingsGoal
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.DailySpendingBarChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberFilterRow
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyHeaderBrandPill
import com.example.ui.components.SpendlyLoadingScreen
import com.example.ui.components.TransactionRow
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.LocalSpendlyStrings
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState
import java.time.LocalTime
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    state: SpendlyUiState,
    onShiftMonth: (Long) -> Unit,
    onSelectMember: (Long?) -> Unit,
    onLockNow: () -> Unit,
    onAddTransactionClick: (TransactionType) -> Unit,
    onEditTransaction: (TransactionRecord) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onNavigateToTransactions: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onOpenAiHub: (AiHubTab) -> Unit,
    onOpenMonthlyRecap: () -> Unit = {},
    onOpenWallets: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenAutoTrack: () -> Unit = {},
    onOpenFinanceHub: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val summary = state.dashboardSummary
    val currency = state.settings.currency
    val spendlyColors = LocalSpendlyColors.current
    val strings = LocalSpendlyStrings.current
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }

    if (state.isLoading || summary == null) {
        SpendlyLoadingScreen(
            message = "Loading your financial dashboard...",
            modifier = modifier
        )
        return
    }

    val activeProfileName = remember(state.members, state.selectedDashboardMemberId) {
        state.members.firstOrNull { it.id == state.selectedDashboardMemberId }?.name
            ?: state.members.firstOrNull { it.isDefault }?.name
            ?: "there"
    }

    val greeting = remember {
        val hour = LocalTime.now().hour
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Branded Top Row: Official Symbol + Wordmark Lockup, AI Shortcut, Lock & Month Switcher
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SpendlyHeaderBrandPill(
                            symbolSize = 24.dp,
                            wordmarkHeight = 13.dp
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (state.settings.aiEnabled) {
                                Surface(
                                    onClick = { onOpenAiHub(AiHubTab.CHAT) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = spendlyColors.primaryGreen.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.5f)),
                                    modifier = Modifier.testTag("home_ai_shortcut")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = "Open Spendly AI",
                                            tint = spendlyColors.mintGreen,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "AI",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = spendlyColors.mintGreen
                                        )
                                    }
                                }
                            }
                            if (state.settings.pinLockEnabled) {
                                IconButton(
                                    onClick = onLockNow,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("home_lock_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Lock app now",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, spendlyColors.cardBorder)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onShiftMonth(-1) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                            contentDescription = "Previous month"
                                        )
                                    }
                                    Text(
                                        text = DateUtils.formatMonthYear(state.selectedMonth),
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 2.dp)
                                    )
                                    IconButton(
                                        onClick = { onShiftMonth(1) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Next month"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$greeting, $activeProfileName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "TRACK • PLAN • SAVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = spendlyColors.primaryGreen,
                            maxLines = 1
                        )
                    }
                }
            }

            // Family Member Filter Chips
            item {
                MemberFilterRow(
                    members = state.members,
                    selectedMemberId = state.selectedDashboardMemberId,
                    onSelectMember = onSelectMember
                )
            }

            // Hero Total Balance Card (Subtle Emerald-to-Mint Gradient)
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.38f)),
                    shadowElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .background(spendlyColors.balanceCardGradient)
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.totalBalance,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (summary.monthSavingsMinor >= 0L) {
                                    spendlyColors.primaryGreen.copy(alpha = 0.16f)
                                } else {
                                    spendlyColors.expense.copy(alpha = 0.16f)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Savings,
                                        contentDescription = null,
                                        tint = if (summary.monthSavingsMinor >= 0L) spendlyColors.mintGreen else spendlyColors.expense,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "${summary.savingsRatePercent.roundToInt()}% saved",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = if (summary.monthSavingsMinor >= 0L) spendlyColors.mintGreen else spendlyColors.expense,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        val walletTotalMinor = state.walletBalances.sumOf { it.currentBalanceMinor }
                        val heroBalanceMinor = if (state.selectedDashboardMemberId == null && state.walletBalances.isNotEmpty()) {
                            walletTotalMinor
                        } else {
                            summary.allTimeBalanceMinor
                        }
                        Text(
                            text = MoneyFormatter.format(heroBalanceMinor, currency),
                            style = MaterialTheme.typography.displaySmall.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("home_total_balance")
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (state.members.size > 1 && state.selectedDashboardMemberId == null) {
                                    "Combined balance across ${state.walletBalances.size} wallet(s)"
                                } else {
                                    "Net available balance"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            state.netWorthOverview?.let { nw ->
                                Surface(
                                    onClick = onOpenFinanceHub,
                                    shape = RoundedCornerShape(14.dp),
                                    color = spendlyColors.goldAccent.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, spendlyColors.goldAccent.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "${strings.netWorth}: ${MoneyFormatter.formatCompact(nw.netWorthMinor, currency)}",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = spendlyColors.goldAccent,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Pending Auto-Track Confirmation Banner
            if (state.pendingAutoTransactions.isNotEmpty()) {
                item {
                    Surface(
                        onClick = onOpenAutoTrack,
                        shape = MaterialTheme.shapes.medium,
                        color = spendlyColors.goldAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, spendlyColors.goldAccent.copy(alpha = 0.48f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_pending_autotrack_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Pending auto-detected transactions",
                                tint = spendlyColors.goldAccent
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${state.pendingAutoTransactions.size} Auto-Detected Transaction(s)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = spendlyColors.goldAccent
                                )
                                Text(
                                    text = "Tap to review & confirm into your ledger",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Total Income Card & Total Expense Card
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IncomeExpenseSummaryCard(
                        label = strings.totalIncome,
                        amount = MoneyFormatter.format(summary.monthIncomeMinor, currency),
                        subtitle = DateUtils.formatShortMonth(state.selectedMonth),
                        icon = Icons.Rounded.ArrowDownward,
                        accentColor = spendlyColors.income,
                        onClick = { onAddTransactionClick(TransactionType.INCOME) },
                        modifier = Modifier.weight(1f)
                    )
                    IncomeExpenseSummaryCard(
                        label = strings.totalExpense,
                        amount = MoneyFormatter.format(summary.monthExpenseMinor, currency),
                        subtitle = DateUtils.formatShortMonth(state.selectedMonth),
                        icon = Icons.Rounded.ArrowUpward,
                        accentColor = spendlyColors.expense,
                        onClick = { onAddTransactionClick(TransactionType.EXPENSE) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Wallets & Accounts Quick Strip
            if (state.walletBalances.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.wallets,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = onOpenWallets,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("home_manage_wallets")
                            ) {
                                Text("Manage", color = spendlyColors.primaryGreen)
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.walletBalances, key = { it.wallet.id }) { wb ->
                                val accent = Color(wb.wallet.colorHex)
                                Surface(
                                    onClick = onOpenWallets,
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (wb.isLowBalance) spendlyColors.expense.copy(alpha = 0.6f)
                                        else spendlyColors.cardBorder
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(min = 134.dp)
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(accent)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = wb.wallet.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = MoneyFormatter.format(wb.currentBalanceMinor, currency),
                                            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                            fontWeight = FontWeight.Bold,
                                            color = if (wb.isLowBalance) spendlyColors.expense else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (wb.isLowBalance) "Low balance" else wb.wallet.type.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (wb.isLowBalance) spendlyColors.expense else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Action Buttons
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        label = strings.addExpense,
                        icon = Icons.Rounded.RemoveCircleOutline,
                        accent = spendlyColors.expense,
                        onClick = { onAddTransactionClick(TransactionType.EXPENSE) },
                        modifier = Modifier.weight(1f),
                        testTag = "quick_add_expense"
                    )
                    QuickActionTile(
                        label = strings.addIncome,
                        icon = Icons.Rounded.AddCircleOutline,
                        accent = spendlyColors.primaryGreen,
                        onClick = { onAddTransactionClick(TransactionType.INCOME) },
                        modifier = Modifier.weight(1f),
                        testTag = "quick_add_income"
                    )
                    QuickActionTile(
                        label = strings.wallets,
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accent = spendlyColors.goldAccent,
                        onClick = onOpenWallets,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_wallets"
                    )
                    QuickActionTile(
                        label = strings.calendar,
                        icon = Icons.Rounded.CalendarMonth,
                        accent = spendlyColors.mintGreen,
                        onClick = onOpenCalendar,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_calendar"
                    )
                }
            }

            // Spendly AI Dashboard Widgets (Local Calculated Summary + One-Tap AI Launch)
            state.financialSnapshot?.let { snapshot ->
                item {
                    HomeAiDashboardWidgetCard(
                        snapshot = snapshot,
                        goals = state.savingsGoals,
                        currency = currency,
                        aiEnabled = state.settings.aiEnabled,
                        onOpenAiHub = onOpenAiHub,
                        onOpenMonthlyRecap = onOpenMonthlyRecap,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // Monthly Recap & Score Banner
            state.monthlyRecapReport?.let { recap ->
                item {
                    Surface(
                        onClick = onOpenMonthlyRecap,
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_monthly_recap_card")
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
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(spendlyColors.primaryGreen.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = "Monthly Recap",
                                        tint = spendlyColors.mintGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "${recap.monthLabel} Recap",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (recap.isCompletedMonth) {
                                            "Completed month summary & AI insights"
                                        } else {
                                            "In-progress month preview"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = spendlyColors.primaryGreen.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "${recap.financialScore.totalScore}/100",
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = spendlyColors.mintGreen,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Budget Warning Banner (if approaching or exceeded)
            val alertBudgets = buildList {
                summary.overallBudgetStatus?.takeIf { it.status != BudgetAlertStatus.SAFE }?.let { add(it) }
                addAll(summary.categoryBudgets.filter { it.status != BudgetAlertStatus.SAFE })
            }
            if (alertBudgets.isNotEmpty()) {
                item {
                    AnimatedVisibility(visible = true) {
                        val hasExceeded = alertBudgets.any { it.status == BudgetAlertStatus.EXCEEDED }
                        val alertColor = if (hasExceeded) spendlyColors.expense else spendlyColors.warning
                        Surface(
                            onClick = onNavigateToBudgets,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = alertColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, alertColor.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Budget warning",
                                    tint = alertColor
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (hasExceeded) "Budget Limit Exceeded" else "Approaching Budget Limit",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = alertColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val first = alertBudgets.first()
                                    val label = first.category?.name ?: "Overall Monthly"
                                    Text(
                                        text = "$label is at ${(first.progressRatio * 100).roundToInt()}% (${MoneyFormatter.format(first.spentMinor, currency)} / ${MoneyFormatter.format(first.budget.limitMinor, currency)})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Monthly Savings & Budget Overview Card
            item {
                SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Monthly Financial Overview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Savings: ${MoneyFormatter.format(summary.monthSavingsMinor, currency)}",
                                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                color = if (summary.monthSavingsMinor >= 0L) spendlyColors.mintGreen else spendlyColors.expense
                            )
                        }
                        TextButton(onClick = onNavigateToBudgets) {
                            Text("Budgets")
                        }
                    }

                    val overall = summary.overallBudgetStatus
                    if (overall == null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Set a monthly budget limit to track remaining allowance and receive spending alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Spacer(Modifier.height(10.dp))
                        val ratio by animateFloatAsState(
                            targetValue = overall.progressRatio.coerceIn(0f, 1f),
                            animationSpec = tween(600),
                            label = "overallBudgetBar"
                        )
                        val barColor = when (overall.status) {
                            BudgetAlertStatus.EXCEEDED -> spendlyColors.expense
                            BudgetAlertStatus.APPROACHING -> spendlyColors.warning
                            BudgetAlertStatus.SAFE -> spendlyColors.primaryGreen
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Monthly Budget Spent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${MoneyFormatter.format(overall.spentMinor, currency)} / ${MoneyFormatter.format(overall.budget.limitMinor, currency)}",
                                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = barColor,
                            trackColor = spendlyColors.secondarySurface,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (overall.remainingMinor >= 0) {
                                "Remaining budget: ${MoneyFormatter.format(overall.remainingMinor, currency)}"
                            } else {
                                "Overspent by ${MoneyFormatter.format(-overall.remainingMinor, currency)}"
                            },
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                            color = barColor
                        )
                    }
                }
            }

            // Monthly Spending Trend Chart
            item {
                SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Monthly Spending Chart",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    DailySpendingBarChart(
                        points = summary.dailySeries,
                        currency = currency
                    )
                }
            }

            // Expense Category Breakdown
            item {
                SpendlyCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Category Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(14.dp))
                    CategoryDonutChart(
                        breakdowns = summary.categoryBreakdown,
                        totalExpenseMinor = summary.monthExpenseMinor,
                        currency = currency
                    )
                }
            }

            // Recent Transactions
            item {
                if (summary.recentTransactions.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "No transactions yet",
                        subtitle = "Tap Expense, Income, or the green + button below to record your first entry.",
                        actionLabel = "Add First Transaction",
                        onAction = { onAddTransactionClick(TransactionType.EXPENSE) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    SpendlyCard(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.recentTransactions,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = onNavigateToTransactions,
                                modifier = Modifier.testTag("home_view_all_transactions")
                            ) {
                                Text(strings.viewAll)
                            }
                        }
                        summary.recentTransactions.forEachIndexed { idx, item ->
                            TransactionRow(
                                item = item,
                                currency = currency,
                                showMemberBadge = state.members.size > 1,
                                onClick = { onEditTransaction(item.transaction) },
                                onDeleteClick = { pendingDeleteId = item.transaction.id }
                            )
                            if (idx < summary.recentTransactions.lastIndex) {
                                HorizontalDivider(
                                    color = spendlyColors.cardBorder.copy(alpha = 0.65f),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteId?.let { txId ->
        ConfirmationDialog(
            title = "Delete Transaction?",
            message = "Are you sure you want to delete this record? This action cannot be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteTransaction(txId)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
}

@Composable
private fun IncomeExpenseSummaryCard(
    label: String,
    amount: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SpendlyCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = amount,
            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
            fontWeight = FontWeight.Bold,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val spendlyColors = LocalSpendlyColors.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, spendlyColors.cardBorder),
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeAiDashboardWidgetCard(
    snapshot: FinancialSnapshotSummary,
    goals: List<SavingsGoal>,
    currency: CurrencyOption,
    aiEnabled: Boolean,
    onOpenAiHub: (AiHubTab) -> Unit,
    onOpenMonthlyRecap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val healthColor = when (snapshot.healthScoreLabel) {
        "Strong" -> spendlyColors.mintGreen
        "Balanced" -> spendlyColors.primaryGreen
        "Over Budget", "Deficit Alert" -> spendlyColors.expense
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val deltaMinor = snapshot.currentMonthExpenseMinor - snapshot.previousMonthExpenseMinor
    val comparisonLine = when {
        snapshot.previousMonthExpenseMinor == 0L && snapshot.currentMonthExpenseMinor == 0L ->
            "Log expenses to unlock monthly trend and category guidance."
        snapshot.previousMonthExpenseMinor == 0L ->
            "Top category so far: ${snapshot.highestCategoryName ?: "General"} (${MoneyFormatter.format(snapshot.highestCategoryMinor, currency)})."
        deltaMinor > 0L ->
            "Spending is up ${MoneyFormatter.format(deltaMinor, currency)} vs last month" +
                (snapshot.highestCategoryName?.let { " • Top: $it" } ?: ".")
        deltaMinor < 0L ->
            "Spending is down ${MoneyFormatter.format(-deltaMinor, currency)} vs last month" +
                (snapshot.highestCategoryName?.let { " • Top: $it" } ?: ".")
        else ->
            "Spending matches last month's pace" +
                (snapshot.highestCategoryName?.let { " • Top: $it" } ?: ".")
    }

    val recommendationLine = when {
        snapshot.unusualSpends.isNotEmpty() -> {
            val spike = snapshot.unusualSpends.first()
            "${spike.categoryName} spend rose +${spike.increasePercent}% vs last month — check in Spendly AI."
        }
        snapshot.recurringCandidates.isNotEmpty() -> {
            val rec = snapshot.recurringCandidates.first()
            "Recurring bill detected: ${rec.label} (~${MoneyFormatter.format(rec.averageMinor, currency)})."
        }
        snapshot.currentMonthSavingsMinor < 0L ->
            "Expenses exceed income this month. Ask AI Budget Plan to rebalance limits."
        else ->
            "Ask Spendly AI for personalized savings targets, Bengali/English Q&A, or budget plans."
    }

    SpendlyCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                        text = "Spendly AI Insights",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (aiEnabled) "Financial Health: ${snapshot.healthScoreLabel}" else "AI paused in Settings",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (aiEnabled) healthColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                onClick = { onOpenAiHub(AiHubTab.CHAT) },
                shape = RoundedCornerShape(16.dp),
                color = spendlyColors.primaryGreen.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("home_ask_spendly_ai")
            ) {
                Text(
                    text = "Ask Spendly AI",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = spendlyColors.mintGreen,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            shape = MaterialTheme.shapes.small,
            color = spendlyColors.secondarySurface,
            border = BorderStroke(1.dp, spendlyColors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = spendlyColors.mintGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = comparisonLine,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(
                    text = recommendationLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val topGoal = goals.firstOrNull()
        if (topGoal != null) {
            Spacer(Modifier.height(10.dp))
            val ratio = if (topGoal.targetMinor > 0L) {
                (topGoal.savedMinor.toFloat() / topGoal.targetMinor.toFloat()).coerceIn(0f, 1f)
            } else 0f
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenAiHub(AiHubTab.COACH) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Goal: ${topGoal.title}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${MoneyFormatter.format(topGoal.savedMinor, currency)} / ${MoneyFormatter.format(topGoal.targetMinor, currency)}",
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                    color = spendlyColors.mintGreen
                )
            }
            Spacer(Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { ratio },
                color = spendlyColors.primaryGreen,
                trackColor = spendlyColors.secondarySurface,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )
        }

        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                AiHubTab.INSIGHTS to "Insights",
                AiHubTab.PLANNER to "Budget Plan",
                AiHubTab.COACH to "Savings Coach"
            ).forEach { (tab, label) ->
                AssistChip(
                    onClick = { onOpenAiHub(tab) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = spendlyColors.secondarySurface,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, spendlyColors.cardBorder)
                )
            }
            AssistChip(
                onClick = onOpenMonthlyRecap,
                label = { Text("Monthly Recap", style = MaterialTheme.typography.labelSmall, color = spendlyColors.mintGreen) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = spendlyColors.primaryGreen.copy(alpha = 0.14f),
                    labelColor = spendlyColors.mintGreen
                ),
                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("home_chip_monthly_recap")
            )
        }
    }
}

