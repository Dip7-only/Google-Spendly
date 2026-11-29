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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.rounded.Savings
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("finance_hub_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = strings.navFinance,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "SPENDLY 3.0 Complete Money Ecosystem",
                        style = MaterialTheme.typography.bodySmall,
                        color = spendlyColors.gold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = spendlyColors.goldContainer,
                    border = BorderStroke(1.dp, spendlyColors.goldBorder)
                ) {
                    Text(
                        text = "Score ${health?.score ?: 0}/100",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = spendlyColors.gold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Net Worth & Health Hero Card
        item {
            Surface(
                onClick = onOpenWealthTools,
                shape = MaterialTheme.shapes.large,
                color = Color.Transparent,
                border = BorderStroke(1.dp, spendlyColors.goldBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hub_net_worth_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(spendlyColors.balanceCardGradient)
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.netWorth,
                                style = MaterialTheme.typography.labelLarge,
                                color = spendlyColors.gold
                            )
                            Text(
                                text = health?.gradeLabel ?: "Healthy",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = spendlyColors.primaryGreen
                            )
                        }
                        Text(
                            text = MoneyFormatter.format(netWorth?.netWorthMinor ?: 0L, currency),
                            style = MaterialTheme.typography.headlineLarge.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MiniHeroStat(
                                label = "Assets",
                                value = MoneyFormatter.format(netWorth?.totalAssetsMinor ?: 0L, currency),
                                tint = spendlyColors.income,
                                modifier = Modifier.weight(1f)
                            )
                            MiniHeroStat(
                                label = "Liabilities",
                                value = MoneyFormatter.format(netWorth?.totalLiabilitiesMinor ?: 0L, currency),
                                tint = spendlyColors.expense,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Pending Auto-Track Banner if items awaiting confirmation
        if (pendingCount > 0) {
            item {
                SpendlyCard(
                    onClick = onOpenAutoTrack,
                    modifier = Modifier.testTag("hub_pending_autotrack_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(spendlyColors.goldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = spendlyColors.gold
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$pendingCount Detected Transaction(s)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap to review & confirm automatically parsed alerts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Grid Rows
        item {
            HubTileRow(
                left = HubTileData(
                    title = strings.wallets,
                    subtitle = "${state.wallets.size} accounts • ${MoneyFormatter.format(netWorth?.totalWalletsMinor ?: 0L, currency)}",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    tint = spendlyColors.primaryGreen,
                    testTag = "hub_tile_wallets",
                    onClick = onOpenWallets
                ),
                right = HubTileData(
                    title = strings.calendar,
                    subtitle = "Daily spend & due dates",
                    icon = Icons.Rounded.CalendarMonth,
                    tint = spendlyColors.gold,
                    testTag = "hub_tile_calendar",
                    onClick = onOpenCalendar
                )
            )
        }

        item {
            HubTileRow(
                left = HubTileData(
                    title = strings.emiLoans,
                    subtitle = if (activeLoans > 0) "$activeLoans active loan(s)" else "Track loans & prepayments",
                    icon = Icons.Rounded.AccountBalance,
                    tint = Color(0xFFFF8A4C),
                    testTag = "hub_tile_emi",
                    onClick = onOpenEmiLoans
                ),
                right = HubTileData(
                    title = "${strings.subscriptions} & ${strings.bills}",
                    subtitle = "${MoneyFormatter.format(monthlySubsAndBills, currency)}/mo",
                    icon = Icons.Rounded.EventRepeat,
                    tint = Color(0xFF7C8BFF),
                    testTag = "hub_tile_subs_bills",
                    onClick = onOpenSubscriptionsBills
                )
            )
        }

        item {
            HubTileRow(
                left = HubTileData(
                    title = "${strings.budgets} & ${strings.savings}",
                    subtitle = "${state.noSpendSummary.noSpendDaysThisMonth} no-spend days",
                    icon = Icons.Rounded.Savings,
                    tint = spendlyColors.mintGreen,
                    testTag = "hub_tile_budgets",
                    onClick = onOpenBudgets
                ),
                right = HubTileData(
                    title = "${strings.debts} & ${strings.splitExpense}",
                    subtitle = "${state.debtRecords.count { !it.isSettled }} open records",
                    icon = Icons.Rounded.VolunteerActivism,
                    tint = spendlyColors.gold,
                    testTag = "hub_tile_wealth",
                    onClick = onOpenWealthTools
                )
            )
        }

        item {
            HubTileRow(
                left = HubTileData(
                    title = strings.autoTrack,
                    subtitle = if (state.settings.autoTrackingEnabled) "Active • $pendingCount pending" else "SMS & Alert Parser",
                    icon = Icons.Rounded.NotificationsActive,
                    tint = Color(0xFF38BDF8),
                    testTag = "hub_tile_autotrack",
                    onClick = onOpenAutoTrack
                ),
                right = HubTileData(
                    title = strings.spendlyAi,
                    subtitle = "Chat, Coach & Receipt Scan",
                    icon = Icons.Rounded.AutoAwesome,
                    tint = spendlyColors.primaryGreen,
                    testTag = "hub_tile_ai",
                    onClick = onOpenAiHub
                )
            )
        }

        item {
            HubTileRow(
                left = HubTileData(
                    title = "Monthly Recap",
                    subtitle = "Score & AI visual report",
                    icon = Icons.Rounded.AutoGraph,
                    tint = spendlyColors.gold,
                    testTag = "hub_tile_recap",
                    onClick = onOpenMonthlyRecap
                ),
                right = HubTileData(
                    title = "All Transactions",
                    subtitle = "${state.allTransactions.size} total entries",
                    icon = Icons.Rounded.ReceiptLong,
                    tint = Color(0xFF94A3B8),
                    testTag = "hub_tile_transactions",
                    onClick = onOpenTransactions
                )
            )
        }
    }
}

private data class HubTileData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun HubTileRow(left: HubTileData, right: HubTileData) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HubTileCard(data = left, modifier = Modifier.weight(1f))
        HubTileCard(data = right, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun HubTileCard(data: HubTileData, modifier: Modifier = Modifier) {
    SpendlyCard(
        onClick = data.onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier.testTag(data.testTag)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(data.tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = data.icon,
                contentDescription = data.title,
                tint = data.tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = data.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = data.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniHeroStat(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
