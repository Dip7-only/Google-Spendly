package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AiHubTab
import com.example.domain.model.BudgetAlertStatus
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberFilterRow
import com.example.ui.components.SpendlyBentoTile
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGlassPill
import com.example.ui.components.SpendlyHeaderBrandPill
import com.example.ui.components.SpendlyLoadingScreen
import com.example.ui.components.SpendlySectionHeader
import com.example.ui.components.TransactionRow
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.LocalSpendlyStrings
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState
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

    val totalWalletBalanceMinor = remember(state.walletBalances) {
        state.walletBalances.sumOf { it.currentBalanceMinor }
    }
    val hasWalletBalances = state.walletBalances.isNotEmpty()
    val displayTotalBalanceMinor = if (hasWalletBalances) totalWalletBalanceMinor else summary.allTimeBalanceMinor
    val monthlyNetMinor = summary.monthIncomeMinor - summary.monthExpenseMinor
    val savingsRatePercent = if (summary.monthIncomeMinor > 0L) {
        ((monthlyNetMinor.toDouble() / summary.monthIncomeMinor.toDouble()) * 100.0).roundToInt()
    } else 0

    val monthIncomeCount = remember(summary.recentTransactions, state.allTransactions, state.selectedMonth) {
        val (start, end) = DateUtils.monthRange(state.selectedMonth)
        state.allTransactions.count {
            it.transaction.dateEpochDay in start..end && it.transaction.type == TransactionType.INCOME
        }
    }
    val monthExpenseCount = remember(summary.recentTransactions, state.allTransactions, state.selectedMonth) {
        val (start, end) = DateUtils.monthRange(state.selectedMonth)
        state.allTransactions.count {
            it.transaction.dateEpochDay in start..end && it.transaction.type == TransactionType.EXPENSE
        }
    }

    val overallBudget = summary.overallBudgetStatus
    val budgetRatio = (overallBudget?.progressRatio ?: 0f).coerceIn(0f, 1f)
    val animatedBudgetProgress by animateFloatAsState(
        targetValue = budgetRatio,
        animationSpec = tween(550),
        label = "home_budget_progress"
    )
    val healthScore = state.financialHealthOverview?.score

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("home_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Minimal Brand Header + Inline Month Pill
            item(key = "home_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpendlyHeaderBrandPill(symbolSize = 22.dp, wordmarkHeight = 13.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Compact Month Switcher Pill
                        Surface(
                            shape = CircleShape,
                            color = spendlyColors.glassSurfaceElevated,
                            border = BorderStroke(1.dp, spendlyColors.glassBorderBrush)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
                            ) {
                                IconButton(
                                    onClick = { onShiftMonth(-1) },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .testTag("home_prev_month")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = "Previous month",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = DateUtils.formatMonthYear(state.selectedMonth),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                IconButton(
                                    onClick = { onShiftMonth(1) },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .testTag("home_next_month")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Next month",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (state.settings.aiEnabled) {
                            Surface(
                                onClick = { onOpenAiHub(AiHubTab.CHAT) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("home_ai_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = strings.spendlyAi,
                                        tint = spendlyColors.primaryGreen,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }

                        if (state.settings.pinLockEnabled) {
                            Surface(
                                onClick = onLockNow,
                                shape = CircleShape,
                                color = spendlyColors.glassSurfaceElevated,
                                border = BorderStroke(1.dp, spendlyColors.glassBorderBrush),
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("home_lock_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Lock Spendly",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional Family Member filter (only when >1 member)
            if (state.members.size > 1) {
                item(key = "member_filter") {
                    MemberFilterRow(
                        members = state.members,
                        selectedMemberId = state.selectedDashboardMemberId,
                        onSelectMember = onSelectMember
                    )
                }
            }

            // Optional Auto-Track pending review compact strip
            if (state.pendingAutoTransactions.isNotEmpty()) {
                item(key = "auto_track_banner") {
                    SpendlyCard(
                        onClick = onOpenAutoTrack,
                        accentTint = spendlyColors.gold,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                        modifier = Modifier.testTag("home_pending_auto_banner")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = spendlyColors.gold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${state.pendingAutoTransactions.size} detected payment(s) awaiting review",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Review",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = spendlyColors.gold
                            )
                        }
                    }
                }
            }

            // 2. BENTO ROW 1: Hero Total Balance Glass Card
            item(key = "hero_balance") {
                Surface(
                    onClick = onOpenWallets,
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, spendlyColors.glassBorderBrush),
                    shadowElevation = if (spendlyColors.isDark) 0.dp else 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hero_balance_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(spendlyColors.balanceCardGradient)
                            .background(spendlyColors.glassSpecularSheen)
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Total Balance",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SpendlyGlassPill(
                                    text = if (summary.monthIncomeMinor > 0L) "Saved $savingsRatePercent%" else "Month Net",
                                    tint = if (monthlyNetMinor >= 0L) spendlyColors.primaryGreen else spendlyColors.expense
                                )
                            }

                            Text(
                                text = MoneyFormatter.format(displayTotalBalanceMinor, currency),
                                style = MaterialTheme.typography.displaySmall.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Month Net",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = MoneyFormatter.format(monthlyNetMinor, currency, showPlusSign = monthlyNetMinor > 0L),
                                        style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (monthlyNetMinor >= 0L) spendlyColors.income else spendlyColors.expense
                                    )
                                }
                                state.netWorthOverview?.let { nw ->
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Net Worth",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = MoneyFormatter.formatCompact(nw.netWorthMinor, currency),
                                            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                            fontWeight = FontWeight.SemiBold,
                                            color = spendlyColors.gold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. BENTO ROW 2: Income & Expense 2-Column Tiles
            item(key = "bento_income_expense") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SpendlyBentoTile(
                        title = "Income",
                        value = MoneyFormatter.formatCompact(summary.monthIncomeMinor, currency),
                        subtitle = "$monthIncomeCount entr${if (monthIncomeCount == 1) "y" else "ies"}",
                        icon = Icons.Rounded.ArrowDownward,
                        accentColor = spendlyColors.income,
                        onClick = { onAddTransactionClick(TransactionType.INCOME) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bento_income_tile")
                    )
                    SpendlyBentoTile(
                        title = "Expenses",
                        value = MoneyFormatter.formatCompact(summary.monthExpenseMinor, currency),
                        subtitle = "$monthExpenseCount entr${if (monthExpenseCount == 1) "y" else "ies"}",
                        icon = Icons.Rounded.ArrowUpward,
                        accentColor = spendlyColors.expense,
                        onClick = { onAddTransactionClick(TransactionType.EXPENSE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bento_expense_tile")
                    )
                }
            }

            // 4. BENTO ROW 3: Monthly Budget + Financial Insights/Recap
            item(key = "bento_budget_insights") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Left: Monthly Budget
                    val budgetColor = when (overallBudget?.status) {
                        BudgetAlertStatus.EXCEEDED -> spendlyColors.expense
                        BudgetAlertStatus.APPROACHING -> spendlyColors.warning
                        else -> spendlyColors.primaryGreen
                    }
                    SpendlyCard(
                        onClick = onNavigateToBudgets,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .testTag("bento_budget_tile")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Budget",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = "Budget",
                                tint = budgetColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        if (overallBudget != null) {
                            val pct = (overallBudget.progressRatio * 100f).roundToInt()
                            Text(
                                text = "$pct% used",
                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = budgetColor
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { animatedBudgetProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = budgetColor,
                                trackColor = spendlyColors.secondarySurface,
                                strokeCap = StrokeCap.Round
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${MoneyFormatter.formatCompact(overallBudget.spentMinor, currency)} / ${MoneyFormatter.formatCompact(overallBudget.budget.limitMinor, currency)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Set Cap",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Tap to track monthly limits",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }

                    // Right: Monthly Recap & Health Score
                    SpendlyCard(
                        onClick = onOpenMonthlyRecap,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("bento_recap_tile")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Insights",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = "Monthly Recap",
                                tint = spendlyColors.gold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (healthScore != null) "$healthScore/100" else "Recap",
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = spendlyColors.gold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Monthly Recap & Score",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 5. Compact Quick Actions Strip (Single Clean Row)
            item(key = "quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactQuickPill(
                        label = "Expense",
                        icon = Icons.Rounded.RemoveCircleOutline,
                        tint = spendlyColors.expense,
                        onClick = { onAddTransactionClick(TransactionType.EXPENSE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_expense")
                    )
                    CompactQuickPill(
                        label = "Income",
                        icon = Icons.Rounded.AddCircleOutline,
                        tint = spendlyColors.income,
                        onClick = { onAddTransactionClick(TransactionType.INCOME) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_income")
                    )
                    CompactQuickPill(
                        label = "Wallets",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        tint = spendlyColors.gold,
                        onClick = onOpenWallets,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_wallets")
                    )
                    CompactQuickPill(
                        label = "Calendar",
                        icon = Icons.Rounded.CalendarMonth,
                        tint = spendlyColors.primaryGreen,
                        onClick = onOpenCalendar,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_calendar")
                    )
                }
            }

            // 6. Compact Wallets Strip (Horizontal Scroll when wallets exist)
            if (state.walletBalances.isNotEmpty()) {
                item(key = "wallets_strip") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SpendlySectionHeader(
                            title = "Wallets",
                            actionLabel = "All",
                            onAction = onOpenWallets
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.walletBalances, key = { it.wallet.id }) { wb ->
                                Surface(
                                    onClick = onOpenWallets,
                                    shape = RoundedCornerShape(16.dp),
                                    color = spendlyColors.glassSurface,
                                    border = BorderStroke(1.dp, spendlyColors.glassBorderBrush)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(wb.wallet.colorHex))
                                        )
                                        Column {
                                            Text(
                                                text = wb.wallet.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = MoneyFormatter.formatCompact(wb.currentBalanceMinor, currency),
                                                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Compact Expense Breakdown Bento Card
            if (summary.categoryBreakdown.isNotEmpty()) {
                item(key = "expense_breakdown") {
                    SpendlyCard(
                        onClick = onOpenFinanceHub,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        SpendlySectionHeader(
                            title = "Expense Breakdown",
                            actionLabel = "Budgets",
                            onAction = onNavigateToBudgets
                        )
                        Spacer(Modifier.height(10.dp))
                        CategoryDonutChart(
                            breakdowns = summary.categoryBreakdown,
                            totalExpenseMinor = summary.monthExpenseMinor,
                            currency = currency,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 8. Recent Transactions Bento Card
            item(key = "recent_transactions_header") {
                SpendlySectionHeader(
                    title = "Recent Transactions",
                    actionLabel = "See all",
                    onAction = onNavigateToTransactions
                )
            }

            if (summary.recentTransactions.isEmpty()) {
                item(key = "empty_transactions") {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = "No transactions this month",
                        subtitle = "Tap + below to log your first income or expense.",
                        actionLabel = "Add Transaction",
                        onAction = { onAddTransactionClick(TransactionType.EXPENSE) }
                    )
                }
            } else {
                item(key = "recent_transactions_list") {
                    SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        val recent = summary.recentTransactions.take(5)
                        recent.forEachIndexed { idx, item ->
                            TransactionRow(
                                item = item,
                                currency = currency,
                                showMemberBadge = state.members.size > 1,
                                onClick = { onEditTransaction(item.transaction) },
                                onDeleteClick = { pendingDeleteId = item.transaction.id }
                            )
                            if (idx < recent.lastIndex) {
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

    pendingDeleteId?.let { idToDelete ->
        ConfirmationDialog(
            title = "Delete Transaction?",
            message = "This entry will be removed from your local SPENDLY ledger.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteTransaction(idToDelete)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
}

@Composable
private fun CompactQuickPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = spendlyColors.glassSurface,
        border = BorderStroke(1.dp, spendlyColors.glassBorderBrush),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
