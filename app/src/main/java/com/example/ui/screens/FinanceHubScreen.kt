package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.util.FinanceCalculators
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGlassPill
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.LocalSpendlyStrings
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState

@Composable
fun FinanceHubScreen(
    state: SpendlyUiState,
    onOpenWallets: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenEmiLoans: () -> Unit,
    onOpenSubscriptionsBills: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenWealthTools: () -> Unit,
    onOpenAutoTrack: () -> Unit,
    onOpenAiHub: () -> Unit,
    onOpenMonthlyRecap: () -> Unit,
    onOpenTransactions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val strings = LocalSpendlyStrings.current
    val currency = state.settings.currency
    val netWorth = state.netWorthOverview
    val health = state.financialHealthOverview
    val pendingCount = state.pendingAutoTransactions.size
    val activeLoans = state.emiOverviews.count { !it.loan.isCompleted }
    val monthlySubsAndBills = FinanceCalculators.computeMonthlyRecurringSubscriptionsMinor(state.subscriptions) +
        FinanceCalculators.computeMonthlyRecurringBillsMinor(state.recurringBills)
    val totalWalletBalance = state.walletBalances.sumOf { it.currentBalanceMinor }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("finance_hub_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            item(key = "hub_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.navFinance,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "SPENDLY Finance Ecosystem",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SpendlyGlassPill(
                        text = "Score ${health?.score ?: 0}/100",
                        tint = spendlyColors.gold,
                        onClick = onOpenMonthlyRecap
                    )
                }
            }

            // Net Worth Hero Glass Bento Card
            item(key = "hub_net_worth") {
                Surface(
                    onClick = onOpenWealthTools,
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, spendlyColors.glassBorderBrush),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hub_net_worth_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(spendlyColors.balanceCardGradient)
                            .background(spendlyColors.glassSpecularSheen)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Net Worth",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Wealth Tools →",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = spendlyColors.gold
                                )
                            }
                            Text(
                                text = MoneyFormatter.format(netWorth?.netWorthMinor ?: 0L, currency),
                                style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                CompactMetricLabel(
                                    label = "Assets",
                                    value = MoneyFormatter.formatCompact(netWorth?.totalAssetsMinor ?: 0L, currency),
                                    color = spendlyColors.income
                                )
                                CompactMetricLabel(
                                    label = "Liabilities",
                                    value = MoneyFormatter.formatCompact(netWorth?.totalLiabilitiesMinor ?: 0L, currency),
                                    color = spendlyColors.expense
                                )
                                CompactMetricLabel(
                                    label = "Receivables",
                                    value = MoneyFormatter.formatCompact(netWorth?.totalLentReceivableMinor ?: 0L, currency),
                                    color = spendlyColors.gold
                                )
                            }
                        }
                    }
                }
            }

            // Bento Row 1: Wallets | Budgets & Goals
            item(key = "bento_row_1") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FinanceBentoModuleTile(
                        title = "Wallets",
                        metric = MoneyFormatter.formatCompact(totalWalletBalance, currency),
                        subtitle = "${state.walletBalances.size} account(s)",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accent = spendlyColors.primaryGreen,
                        onClick = onOpenWallets,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_wallets")
                    )
                    FinanceBentoModuleTile(
                        title = "Budgets & Goals",
                        metric = "${state.allBudgets.size} caps",
                        subtitle = "${state.savingsGoals.size} savings goal(s)",
                        icon = Icons.Rounded.PieChart,
                        accent = spendlyColors.mintGreen,
                        onClick = onOpenBudgets,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_budgets")
                    )
                }
            }

            // Bento Row 2: EMI & Loans | Subscriptions & Bills
            item(key = "bento_row_2") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FinanceBentoModuleTile(
                        title = "EMI & Loans",
                        metric = "$activeLoans active",
                        subtitle = "${state.emiOverviews.size} total tracked",
                        icon = Icons.Rounded.AccountBalance,
                        accent = spendlyColors.expense,
                        onClick = onOpenEmiLoans,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_emi_loans")
                    )
                    FinanceBentoModuleTile(
                        title = "Bills & Subs",
                        metric = MoneyFormatter.formatCompact(monthlySubsAndBills, currency),
                        subtitle = "Monthly recurring",
                        icon = Icons.Rounded.EventRepeat,
                        accent = spendlyColors.gold,
                        onClick = onOpenSubscriptionsBills,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_subs_bills")
                    )
                }
            }

            // Bento Row 3: Expense Calendar | Wealth & Split Tools
            item(key = "bento_row_3") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FinanceBentoModuleTile(
                        title = "Calendar",
                        metric = "Daily View",
                        subtitle = "Heatmap & timeline",
                        icon = Icons.Rounded.CalendarMonth,
                        accent = spendlyColors.primaryGreen,
                        onClick = onOpenCalendar,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_calendar")
                    )
                    FinanceBentoModuleTile(
                        title = "Wealth & Split",
                        metric = "${state.debtRecords.size} splits",
                        subtitle = "Lend, borrow & calc",
                        icon = Icons.Rounded.VolunteerActivism,
                        accent = spendlyColors.gold,
                        onClick = onOpenWealthTools,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_wealth_tools")
                    )
                }
            }

            // Bento Row 4: Auto-Track | Monthly Recap
            item(key = "bento_row_4") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FinanceBentoModuleTile(
                        title = "Auto-Track",
                        metric = if (pendingCount > 0) "$pendingCount pending" else if (state.settings.autoTrackingEnabled) "Active" else "Off",
                        subtitle = "Smart payment inbox",
                        icon = Icons.Rounded.NotificationsActive,
                        accent = if (pendingCount > 0) spendlyColors.warning else spendlyColors.primaryGreen,
                        onClick = onOpenAutoTrack,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_auto_track")
                    )
                    FinanceBentoModuleTile(
                        title = "Monthly Recap",
                        metric = "Score ${health?.score ?: 0}",
                        subtitle = "Review & PDF card",
                        icon = Icons.Rounded.AutoGraph,
                        accent = spendlyColors.mintGreen,
                        onClick = onOpenMonthlyRecap,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_monthly_recap")
                    )
                }
            }

            // Bento Row 5: Ledger History | Spendly AI (optional)
            item(key = "bento_row_5") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FinanceBentoModuleTile(
                        title = "Transactions",
                        metric = "${state.allTransactions.size}",
                        subtitle = "Search & filter ledger",
                        icon = Icons.Rounded.ReceiptLong,
                        accent = spendlyColors.primaryGreen,
                        onClick = onOpenTransactions,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_transactions")
                    )
                    if (state.settings.aiEnabled) {
                        FinanceBentoModuleTile(
                            title = "Spendly AI",
                            metric = "Assistant",
                            subtitle = "Coach & planner",
                            icon = Icons.Rounded.AutoAwesome,
                            accent = spendlyColors.gold,
                            onClick = onOpenAiHub,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hub_ai_assistant")
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactMetricLabel(
    label: String,
    value: String,
    color: Color
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun FinanceBentoModuleTile(
    title: String,
    metric: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SpendlyCard(
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = metric,
            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
