package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.AiBudgetPlanResult
import com.example.domain.model.AiSavingsCoachingResult
import com.example.domain.model.AiSmartInsightsResult
import com.example.domain.model.CurrencyOption
import com.example.domain.model.SavingsGoal
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.components.SpendlySymbolBadge
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.AiLoadState
import com.example.ui.viewmodel.SpendlyAiUiState
import com.example.ui.viewmodel.SpendlyUiState
import kotlin.math.roundToInt

@Composable
fun AiSmartInsightsTab(
    appState: SpendlyUiState,
    aiState: SpendlyAiUiState,
    isOnline: Boolean,
    onAnalyze: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val snapshot = appState.financialSnapshot
    val currency = appState.settings.currency

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SpendlyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Smart Spending Insights",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Daily, weekly & monthly pattern analysis",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (snapshot != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = snapshot.healthScoreLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = spendlyColors.mintGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SpendlyGradientButton(
                    text = if (aiState.insightsState is AiLoadState.Success) "Refresh AI Insights" else "Analyze My Spending",
                    icon = Icons.Rounded.Insights,
                    enabled = isOnline && aiState.insightsState !is AiLoadState.Loading,
                    onClick = onAnalyze,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_analyze_insights_button")
                )
            }
        }

        // Local Deterministic Recurring & Unusual Pattern Preview (works offline too!)
        if (snapshot != null && (snapshot.recurringCandidates.isNotEmpty() || snapshot.unusualSpends.isNotEmpty())) {
            item {
                SpendlyCard {
                    Text(
                        text = "On-Device Pattern Signals",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = spendlyColors.mintGreen
                    )
                    Spacer(Modifier.height(8.dp))
                    snapshot.unusualSpends.take(3).forEach { alert ->
                        Text(
                            text = "• ${alert.categoryName} is up +${alert.increasePercent}% vs last month (${MoneyFormatter.format(alert.currentMinor, currency)} vs ${MoneyFormatter.format(alert.previousMinor, currency)}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = spendlyColors.warning
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    snapshot.recurringCandidates.take(3).forEach { rec ->
                        Text(
                            text = "• Recurring: ${rec.label} (${rec.categoryName}) ~${MoneyFormatter.format(rec.averageMinor, currency)} (${rec.occurrences}x)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }

        when (val s = aiState.insightsState) {
            AiLoadState.Idle -> {}
            AiLoadState.Loading -> item {
                AiLoadingCard("Analyzing your categories, recurring expenses, and monthly deltas...")
            }
            is AiLoadState.Error -> item {
                AiErrorCard(message = s.message, onRetry = onAnalyze)
            }
            is AiLoadState.Success -> {
                val res: AiSmartInsightsResult = s.data
                item {
                    SpendlyCard {
                        Text(
                            text = res.healthScoreLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = spendlyColors.mintGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(res.summary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (res.highSpendingHighlights.isNotEmpty()) {
                    item { InsightListCard("High-Spending Categories", res.highSpendingHighlights, spendlyColors.primaryGreen) }
                }
                if (res.unusualPatterns.isNotEmpty()) {
                    item { InsightListCard("Unusual Spending Patterns", res.unusualPatterns, spendlyColors.warning) }
                }
                if (res.recurringExpenses.isNotEmpty()) {
                    item { InsightListCard("Recurring Expenses", res.recurringExpenses, spendlyColors.mintGreen) }
                }
                if (res.unnecessarySpendingFlags.isNotEmpty()) {
                    item { InsightListCard("Potential Unnecessary Spending", res.unnecessarySpendingFlags, spendlyColors.expense) }
                }
                if (res.savingSuggestions.isNotEmpty()) {
                    item { InsightListCard("Personalized Saving Suggestions", res.savingSuggestions, spendlyColors.primaryGreen) }
                }
                item {
                    Text(
                        text = res.disclaimer,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AiBudgetPlannerTab(
    appState: SpendlyUiState,
    aiState: SpendlyAiUiState,
    isOnline: Boolean,
    onGenerate: () -> Unit,
    onAcceptOverall: (Long?) -> Unit,
    onRejectOverall: () -> Unit,
    onAcceptCategory: (Long?, Long?) -> Unit,
    onRejectCategory: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val currency = appState.settings.currency
    var editTarget by remember { mutableStateOf<Triple<String, Long, (Long) -> Unit>?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SpendlyCard {
                Text(
                    text = "AI Budget Planner",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Suggests personalized monthly & category limits. Nothing changes unless you tap Accept or Edit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                SpendlyGradientButton(
                    text = if (aiState.budgetPlanState is AiLoadState.Success) "Regenerate Plan" else "Generate Smart Budget Plan",
                    icon = Icons.Rounded.PieChart,
                    enabled = isOnline && aiState.budgetPlanState !is AiLoadState.Loading,
                    onClick = onGenerate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_generate_budget_button")
                )
            }
        }

        when (val s = aiState.budgetPlanState) {
            AiLoadState.Idle -> {}
            AiLoadState.Loading -> item {
                AiLoadingCard("Evaluating your past spending habits and category averages...")
            }
            is AiLoadState.Error -> item {
                AiErrorCard(message = s.message, onRetry = onGenerate)
            }
            is AiLoadState.Success -> {
                val plan: AiBudgetPlanResult = s.data
                item {
                    SpendlyCard {
                        Text(
                            text = "Suggested Monthly Budget",
                            style = MaterialTheme.typography.labelLarge,
                            color = spendlyColors.mintGreen
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = MoneyFormatter.format(plan.overallSuggestedMinor, currency),
                            style = MaterialTheme.typography.headlineSmall.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(plan.overallRationale, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Suggested monthly savings target: ${MoneyFormatter.format(plan.suggestedMonthlySavingsGoalMinor, currency)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = spendlyColors.primaryGreen
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = plan.readinessNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        ProposalActionRow(
                            acceptedState = plan.overallAccepted,
                            onAccept = { onAcceptOverall(null) },
                            onEdit = {
                                editTarget = Triple(
                                    "Edit Overall Monthly Budget",
                                    plan.overallSuggestedMinor
                                ) { editedMinor -> onAcceptOverall(editedMinor) }
                            },
                            onReject = onRejectOverall
                        )
                    }
                }

                items(plan.categoryProposals.size) { index ->
                    val prop = plan.categoryProposals[index]
                    SpendlyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = prop.categoryName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Limit: ${MoneyFormatter.format(prop.suggestedLimitMinor, currency)}",
                                style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                color = spendlyColors.mintGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Current month spent: ${MoneyFormatter.format(prop.currentSpentMinor, currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(prop.rationale, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))
                        ProposalActionRow(
                            acceptedState = prop.accepted,
                            onAccept = { onAcceptCategory(prop.categoryId, null) },
                            onEdit = {
                                editTarget = Triple(
                                    "Edit ${prop.categoryName} Budget",
                                    prop.suggestedLimitMinor
                                ) { editedMinor -> onAcceptCategory(prop.categoryId, editedMinor) }
                            },
                            onReject = { onRejectCategory(prop.categoryId) }
                        )
                    }
                }
            }
        }
    }

    editTarget?.let { (title, currentMinor, onSave) ->
        EditProposedAmountDialog(
            title = title,
            initialMinor = currentMinor,
            currency = currency,
            onSave = {
                onSave(it)
                editTarget = null
            },
            onDismiss = { editTarget = null }
        )
    }
}

@Composable
fun AiSavingsCoachTab(
    appState: SpendlyUiState,
    aiState: SpendlyAiUiState,
    isOnline: Boolean,
    onRefreshCoaching: () -> Unit,
    onSaveGoal: (SavingsGoal) -> Unit,
    onDeleteGoal: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val currency = appState.settings.currency
    var showGoalDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SpendlyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Savings Goals",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Track targets alongside your actual cashflow",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { editingGoal = null; showGoalDialog = true },
                        border = BorderStroke(1.dp, spendlyColors.primaryGreen),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("ai_new_goal_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Goal", color = spendlyColors.mintGreen)
                    }
                }

                if (appState.savingsGoals.isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "No savings goals yet. Tap New Goal to set a target (e.g. Emergency Fund ₹10,000).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(appState.savingsGoals.size, key = { appState.savingsGoals[it].id }) { idx ->
            val goal = appState.savingsGoals[idx]
            val ratio = (goal.savedMinor.toFloat() / goal.targetMinor.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val animProgress by animateFloatAsState(ratio, tween(600), label = "goalBar")
            val remaining = (goal.targetMinor - goal.savedMinor).coerceAtLeast(0L)
            val estMonthsText = if (remaining == 0L) {
                "Goal reached!"
            } else if (goal.monthlyTargetMinor > 0L) {
                val months = kotlin.math.ceil(remaining.toDouble() / goal.monthlyTargetMinor.toDouble()).toInt()
                "~${months} month(s) at ${MoneyFormatter.format(goal.monthlyTargetMinor, currency)}/mo"
            } else {
                "Set a monthly target to estimate completion"
            }

            SpendlyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(goal.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Saved ${MoneyFormatter.format(goal.savedMinor, currency)} of ${MoneyFormatter.format(goal.targetMinor, currency)}",
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                            color = spendlyColors.mintGreen
                        )
                    }
                    Row {
                        IconButton(onClick = { editingGoal = goal; showGoalDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit goal", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteGoal(goal.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete goal", tint = spendlyColors.expense)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { animProgress },
                    color = spendlyColors.primaryGreen,
                    trackColor = spendlyColors.secondarySurface,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Remaining: ${MoneyFormatter.format(remaining, currency)}",
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${(ratio * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                        color = spendlyColors.mintGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = estMonthsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // AI Coaching Section
        item {
            SpendlyCard {
                Text(
                    text = "Spendly AI Savings Coach",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Generates weekly savings pacing & realistic spending adjustments from real transactions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                SpendlyGradientButton(
                    text = if (aiState.savingsCoachState is AiLoadState.Success) "Refresh Savings Coaching" else "Get AI Savings Coaching",
                    icon = Icons.Rounded.Savings,
                    enabled = isOnline && aiState.savingsCoachState !is AiLoadState.Loading,
                    onClick = onRefreshCoaching,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_get_coaching_button")
                )
            }
        }

        when (val s = aiState.savingsCoachState) {
            AiLoadState.Idle -> {}
            AiLoadState.Loading -> item {
                AiLoadingCard("Calculating savings pace and realistic adjustments...")
            }
            is AiLoadState.Error -> item {
                AiErrorCard(message = s.message, onRetry = onRefreshCoaching)
            }
            is AiLoadState.Success -> {
                val res: AiSavingsCoachingResult = s.data
                item {
                    SpendlyCard {
                        Text("Coach Summary", style = MaterialTheme.typography.labelLarge, color = spendlyColors.mintGreen)
                        Spacer(Modifier.height(6.dp))
                        Text(res.summary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        Text("Weekly Savings Report", style = MaterialTheme.typography.labelLarge, color = spendlyColors.primaryGreen)
                        Spacer(Modifier.height(4.dp))
                        Text(res.weeklySavingsReport, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (res.goalProjections.isNotEmpty()) {
                    item { InsightListCard("Goal Timelines", res.goalProjections, spendlyColors.mintGreen) }
                }
                if (res.realisticAdjustments.isNotEmpty()) {
                    item { InsightListCard("Realistic Adjustments", res.realisticAdjustments, spendlyColors.primaryGreen) }
                }
                item {
                    Text(
                        text = res.disclaimer,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showGoalDialog) {
        SavingsGoalDialog(
            editing = editingGoal,
            currency = currency,
            onSave = {
                onSaveGoal(it)
                showGoalDialog = false
            },
            onDismiss = { showGoalDialog = false }
        )
    }
}

@Composable
private fun ProposalActionRow(
    acceptedState: Boolean?,
    onAccept: () -> Unit,
    onEdit: () -> Unit,
    onReject: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    when (acceptedState) {
        true -> Surface(
            shape = RoundedCornerShape(10.dp),
            color = spendlyColors.primaryGreen.copy(alpha = 0.16f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = spendlyColors.primaryGreen, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Accepted & saved to Budgets", style = MaterialTheme.typography.labelMedium, color = spendlyColors.mintGreen)
            }
        }
        false -> Text(
            text = "Rejected",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(
                    containerColor = spendlyColors.primaryGreen,
                    contentColor = Color(0xFF031A12)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Accept", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onEdit,
                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Edit")
            }
            TextButton(onClick = onReject) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(2.dp))
                Text("Reject")
            }
        }
    }
}

@Composable
private fun InsightListCard(
    title: String,
    items: List<String>,
    accent: Color
) {
    SpendlyCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent)
        }
        Spacer(Modifier.height(8.dp))
        items.forEach { bullet ->
            Text(
                text = "• $bullet",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun AiLoadingCard(message: String) {
    val spendlyColors = LocalSpendlyColors.current
    SpendlyCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SpendlySymbolBadge(
                containerSize = 28.dp,
                symbolPadding = 5.dp,
                cornerRadius = 8.dp
            )
            Spacer(Modifier.width(10.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.5.dp,
                color = spendlyColors.primaryGreen
            )
            Spacer(Modifier.width(12.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AiErrorCard(message: String, onRetry: () -> Unit) {
    val spendlyColors = LocalSpendlyColors.current
    SpendlyCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = spendlyColors.expense)
            Spacer(Modifier.width(8.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onRetry, border = BorderStroke(1.dp, spendlyColors.cardBorder)) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Retry")
        }
    }
}

@Composable
private fun EditProposedAmountDialog(
    title: String,
    initialMinor: Long,
    currency: CurrencyOption,
    onSave: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialMinor) {
        mutableStateOf(MoneyFormatter.formatEditableAmount(initialMinor))
    }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { s ->
                    val clean = s.filter { it.isDigit() || it == '.' }
                    if (clean.count { it == '.' } <= 1) { text = clean; err = null }
                },
                label = { Text("Budget Limit (${currency.symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = err != null,
                supportingText = err?.let { { Text(it) } }
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val minor = MoneyFormatter.parseToMinorUnits(text)
                    if (minor == null || minor <= 0L) err = "Enter a valid positive amount"
                    else onSave(minor)
                }
            ) { Text("Accept & Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SavingsGoalDialog(
    editing: SavingsGoal?,
    currency: CurrencyOption,
    onSave: (SavingsGoal) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(editing) { mutableStateOf(editing?.title.orEmpty()) }
    var targetText by remember(editing) {
        mutableStateOf(editing?.let { MoneyFormatter.formatEditableAmount(it.targetMinor) }.orEmpty())
    }
    var savedText by remember(editing) {
        mutableStateOf(editing?.let { MoneyFormatter.formatEditableAmount(it.savedMinor) } ?: "0")
    }
    var monthlyText by remember(editing) {
        mutableStateOf(editing?.takeIf { it.monthlyTargetMinor > 0L }?.let { MoneyFormatter.formatEditableAmount(it.monthlyTargetMinor) }.orEmpty())
    }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (editing == null) "Create Savings Goal" else "Edit Savings Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; err = null },
                    label = { Text("Goal Name (e.g. Emergency Fund)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { s ->
                        val clean = s.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) { targetText = clean; err = null }
                    },
                    label = { Text("Target Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = savedText,
                    onValueChange = { s ->
                        val clean = s.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) { savedText = clean; err = null }
                    },
                    label = { Text("Saved So Far (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = monthlyText,
                    onValueChange = { s ->
                        val clean = s.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) { monthlyText = clean; err = null }
                    },
                    label = { Text("Planned Monthly Saving (${currency.symbol}, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = err != null,
                    supportingText = err?.let { { Text(it) } }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetMinor = MoneyFormatter.parseToMinorUnits(targetText)
                    val savedMinor = MoneyFormatter.parseToMinorUnits(savedText) ?: 0L
                    val monthlyMinor = MoneyFormatter.parseToMinorUnits(monthlyText) ?: 0L
                    when {
                        title.trim().isEmpty() -> err = "Enter a goal name"
                        targetMinor == null || targetMinor <= 0L -> err = "Enter a valid target amount"
                        else -> onSave(
                            SavingsGoal(
                                id = editing?.id ?: 0L,
                                title = title.trim(),
                                targetMinor = targetMinor,
                                savedMinor = savedMinor.coerceAtLeast(0L),
                                monthlyTargetMinor = monthlyMinor.coerceAtLeast(0L),
                                createdAt = editing?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    }
                }
            ) { Text("Save Goal") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
