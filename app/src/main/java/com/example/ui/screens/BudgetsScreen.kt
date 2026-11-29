package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.BudgetAlertStatus
import com.example.domain.model.BudgetStatus
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.SavingsGoal
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState
import kotlin.math.roundToInt

@Composable
fun BudgetsScreen(
    state: SpendlyUiState,
    onShiftMonth: (Long) -> Unit,
    onSaveBudget: (monthKey: String, categoryId: Long?, limitMinor: Long) -> Unit,
    onDeleteBudget: (Long) -> Unit,
    onSaveSavingsGoal: (SavingsGoal) -> Unit = {},
    onDeleteSavingsGoal: (Long) -> Unit = {},
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val summary = state.dashboardSummary
    val currency = state.settings.currency
    val spendlyColors = LocalSpendlyColors.current
    val monthKey = DateUtils.monthKey(state.selectedMonth)

    var showOverallDialog by remember { mutableStateOf(false) }
    var editingCategoryBudget by remember { mutableStateOf<Pair<Category?, Long?>?>(null) }
    var pendingDeleteBudgetId by remember { mutableStateOf<Long?>(null) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showAddGoalDialog by remember { mutableStateOf(false) }
    var pendingDeleteGoalId by remember { mutableStateOf<Long?>(null) }

    val expenseCategories = remember(state.categories) {
        state.categories.filter { it.type == TransactionType.EXPENSE }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("budgets_back_button")) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                        Text(
                            text = "Budgets & Savings",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, spendlyColors.cardBorder)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onShiftMonth(-1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                            }
                            Text(
                                text = DateUtils.formatMonthYear(state.selectedMonth),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(onClick = { onShiftMonth(1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                            }
                        }
                    }
                }
            }

            // Monthly Budget Overview Card
            item {
                val overall = summary?.overallBudgetStatus
                SpendlyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Monthly Budget",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Alert at ${state.settings.budgetAlertThresholdPercent}% usage",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            if (overall != null && overall.budget.id > 0L) {
                                IconButton(onClick = { pendingDeleteBudgetId = overall.budget.id }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete overall budget",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showOverallDialog = true },
                                modifier = Modifier.testTag("edit_overall_budget_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit overall budget", tint = spendlyColors.primaryGreen)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    if (overall == null) {
                        Text(
                            text = "No monthly spending cap configured yet. Set a limit to track remaining balance and trigger warnings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        SpendlyGradientButton(
                            text = "Set Monthly Budget",
                            onClick = { showOverallDialog = true }
                        )
                    } else {
                        BudgetProgressBlock(status = overall, currency = currency)
                    }
                }
            }

            // Category Budgets Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Category-Wise Budgets",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = { editingCategoryBudget = Pair(null, null) },
                        border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("add_category_budget_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = spendlyColors.primaryGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Limit", color = spendlyColors.primaryGreen)
                    }
                }
            }

            val catBudgets = summary?.categoryBudgets.orEmpty()
            if (catBudgets.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.PieChart,
                        title = "No category budgets yet",
                        subtitle = "Set limits for Food, Shopping, Bills, or any custom category to monitor spending automatically.",
                        actionLabel = "Add Category Budget",
                        onAction = { editingCategoryBudget = Pair(null, null) }
                    )
                }
            } else {
                items(catBudgets, key = { it.budget.id }) { item ->
                    SpendlyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryIconBadge(category = item.category)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.category?.name ?: "Category",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Limit: ${MoneyFormatter.format(item.budget.limitMinor, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingCategoryBudget = Pair(item.category, item.budget.limitMinor)
                                }
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit category budget", tint = spendlyColors.primaryGreen)
                            }
                            IconButton(onClick = { pendingDeleteBudgetId = item.budget.id }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete category budget",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        BudgetProgressBlock(status = item, currency = currency)
                    }
                }
            }

            // No-Spending Day Tracker Card
            item {
                val ns = state.noSpendSummary
                SpendlyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = spendlyColors.goldAccent
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "No-Spending Day Tracker",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Zero-expense days in ${DateUtils.formatMonthYear(state.selectedMonth)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NoSpendMetricPill(
                            label = "No-Spend Days",
                            value = "${ns.noSpendDaysThisMonth}/${ns.elapsedDaysThisMonth}",
                            color = spendlyColors.mintGreen,
                            modifier = Modifier.weight(1f)
                        )
                        NoSpendMetricPill(
                            label = "Current Streak",
                            value = "${ns.currentStreakDays}d",
                            color = spendlyColors.goldAccent,
                            modifier = Modifier.weight(1f)
                        )
                        NoSpendMetricPill(
                            label = "Best Streak",
                            value = "${ns.longestStreakThisMonth}d",
                            color = spendlyColors.primaryGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 6-Month Budget History Card
            if (state.budgetHistory.isNotEmpty()) {
                item {
                    SpendlyCard {
                        Text(
                            text = "6-Month Budget History",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Historical spending against monthly caps",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        state.budgetHistory.forEach { h ->
                            val ratio = if (h.limitMinor > 0L) {
                                (h.spentMinor.toFloat() / h.limitMinor.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val pct = if (h.limitMinor > 0L) {
                                ((h.spentMinor.toDouble() / h.limitMinor.toDouble()) * 100.0).roundToInt()
                            } else 0
                            val barColor = when {
                                h.limitMinor <= 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                                h.spentMinor >= h.limitMinor -> spendlyColors.expense
                                pct >= 80 -> spendlyColors.warning
                                else -> spendlyColors.primaryGreen
                            }
                            Column(modifier = Modifier.padding(vertical = 5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(h.monthLabel, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        text = if (h.limitMinor > 0L) {
                                            "${MoneyFormatter.format(h.spentMinor, currency)} / ${MoneyFormatter.format(h.limitMinor, currency)} ($pct%)"
                                        } else {
                                            "${MoneyFormatter.format(h.spentMinor, currency)} • No cap"
                                        },
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = barColor
                                    )
                                }
                                if (h.limitMinor > 0L) {
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        color = barColor,
                                        trackColor = spendlyColors.secondarySurface,
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Savings Goals & Emergency Fund Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Savings Goals & Emergency Fund",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = { showAddGoalDialog = true },
                        border = BorderStroke(1.dp, spendlyColors.goldAccent.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("add_savings_goal_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = spendlyColors.goldAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Goal", color = spendlyColors.goldAccent)
                    }
                }
            }

            if (state.savingsGoals.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Savings,
                        title = "No savings goals yet",
                        subtitle = "Create an Emergency Fund or personal target to track your monthly saving progress.",
                        actionLabel = "Add Savings Goal",
                        onAction = { showAddGoalDialog = true }
                    )
                }
            } else {
                items(state.savingsGoals, key = { "goal_${it.id}" }) { goal ->
                    val ratio = if (goal.targetMinor > 0L) {
                        (goal.savedMinor.toFloat() / goal.targetMinor.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val pct = (ratio * 100).roundToInt()
                    val accent = if (goal.isEmergencyFund) spendlyColors.goldAccent else spendlyColors.mintGreen
                    SpendlyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (goal.isEmergencyFund) Icons.Rounded.Shield else Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = accent
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (goal.isEmergencyFund) "Emergency Reserve • $pct%" else "Savings Goal • $pct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                            IconButton(onClick = { editingGoal = goal }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit savings goal", tint = spendlyColors.primaryGreen)
                            }
                            IconButton(onClick = { pendingDeleteGoalId = goal.id }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete savings goal", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = accent,
                            trackColor = spendlyColors.secondarySurface,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Saved: ${MoneyFormatter.format(goal.savedMinor, currency)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = accent
                            )
                            Text(
                                text = "Target: ${MoneyFormatter.format(goal.targetMinor, currency)}",
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOverallDialog) {
        val currentLimit = summary?.overallBudgetStatus?.budget?.limitMinor
        BudgetAmountDialog(
            title = "Monthly Budget Limit",
            categories = emptyList(),
            preselectedCategory = null,
            initialLimitMinor = currentLimit,
            currency = currency,
            requireCategory = false,
            onSave = { _, limitMinor ->
                onSaveBudget(monthKey, null, limitMinor)
                showOverallDialog = false
            },
            onDismiss = { showOverallDialog = false }
        )
    }

    editingCategoryBudget?.let { (preCat, limit) ->
        BudgetAmountDialog(
            title = if (preCat == null) "Set Category Budget" else "Edit ${preCat.name} Budget",
            categories = expenseCategories,
            preselectedCategory = preCat,
            initialLimitMinor = limit,
            currency = currency,
            requireCategory = true,
            onSave = { catId, limitMinor ->
                if (catId != null) {
                    onSaveBudget(monthKey, catId, limitMinor)
                }
                editingCategoryBudget = null
            },
            onDismiss = { editingCategoryBudget = null }
        )
    }

    pendingDeleteBudgetId?.let { id ->
        ConfirmationDialog(
            title = "Remove Budget?",
            message = "This will remove the budget limit for ${DateUtils.formatMonthYear(state.selectedMonth)}.",
            confirmLabel = "Remove",
            onConfirm = {
                onDeleteBudget(id)
                pendingDeleteBudgetId = null
            },
            onDismiss = { pendingDeleteBudgetId = null }
        )
    }

    if (showAddGoalDialog || editingGoal != null) {
        SavingsGoalEditorDialog(
            existing = editingGoal,
            currency = currency,
            onSave = { g ->
                onSaveSavingsGoal(g)
                showAddGoalDialog = false
                editingGoal = null
            },
            onDismiss = {
                showAddGoalDialog = false
                editingGoal = null
            }
        )
    }

    pendingDeleteGoalId?.let { id ->
        ConfirmationDialog(
            title = "Delete Savings Goal?",
            message = "This removes the savings goal tracker without deleting any logged transactions.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteSavingsGoal(id)
                pendingDeleteGoalId = null
            },
            onDismiss = { pendingDeleteGoalId = null }
        )
    }
}

@Composable
private fun NoSpendMetricPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = spendlyColors.secondarySurface,
        border = BorderStroke(1.dp, spendlyColors.cardBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SavingsGoalEditorDialog(
    existing: SavingsGoal?,
    currency: CurrencyOption,
    onSave: (SavingsGoal) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var targetText by remember(existing) {
        mutableStateOf(existing?.let { MoneyFormatter.formatEditableAmount(it.targetMinor) }.orEmpty())
    }
    var savedText by remember(existing) {
        mutableStateOf(existing?.let { MoneyFormatter.formatEditableAmount(it.savedMinor) } ?: "0")
    }
    var monthlyText by remember(existing) {
        mutableStateOf(existing?.let { MoneyFormatter.formatEditableAmount(it.monthlyTargetMinor) }.orEmpty())
    }
    var isEmergency by remember(existing) { mutableStateOf(existing?.isEmergencyFund ?: false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (existing == null) "New Savings Goal" else "Edit Savings Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Goal Name (e.g. Emergency Fund)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { s ->
                        val c = s.filter { it.isDigit() || it == '.' }
                        if (c.count { it == '.' } <= 1) { targetText = c; error = null }
                    },
                    label = { Text("Target Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = savedText,
                    onValueChange = { s ->
                        val c = s.filter { it.isDigit() || it == '.' }
                        if (c.count { it == '.' } <= 1) { savedText = c; error = null }
                    },
                    label = { Text("Saved So Far (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = monthlyText,
                    onValueChange = { s ->
                        val c = s.filter { it.isDigit() || it == '.' }
                        if (c.count { it == '.' } <= 1) monthlyText = c
                    },
                    label = { Text("Monthly Contribution Target (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mark as Emergency Fund", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isEmergency, onCheckedChange = { isEmergency = it })
                }
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = MoneyFormatter.parseToMinorUnits(targetText)
                    val saved = if (savedText.isBlank() || savedText == "0") 0L else (MoneyFormatter.parseToMinorUnits(savedText) ?: 0L)
                    val monthly = if (monthlyText.isBlank()) 0L else (MoneyFormatter.parseToMinorUnits(monthlyText) ?: 0L)
                    when {
                        title.trim().isEmpty() -> error = "Enter a goal name"
                        target == null || target <= 0L -> error = "Enter a valid target amount"
                        else -> onSave(
                            SavingsGoal(
                                id = existing?.id ?: 0L,
                                title = title.trim(),
                                targetMinor = target,
                                savedMinor = saved,
                                monthlyTargetMinor = monthly,
                                targetDateEpochDay = existing?.targetDateEpochDay,
                                isEmergencyFund = isEmergency,
                                createdAt = existing?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun BudgetProgressBlock(
    status: BudgetStatus,
    currency: CurrencyOption
) {
    val spendlyColors = LocalSpendlyColors.current
    val ratio by animateFloatAsState(
        targetValue = status.progressRatio.coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "budgetBar"
    )
    val statusColor = when (status.status) {
        BudgetAlertStatus.EXCEEDED -> spendlyColors.expense
        BudgetAlertStatus.APPROACHING -> spendlyColors.warning
        BudgetAlertStatus.SAFE -> spendlyColors.primaryGreen
    }
    val pct = (status.progressRatio * 100).roundToInt()
    val statusLabel = when {
        status.status == BudgetAlertStatus.EXCEEDED -> "100%+ Exceeded"
        pct >= 80 -> "80%+ Alert"
        pct >= 50 -> "50% Milestone"
        else -> "On Track"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${MoneyFormatter.format(status.spentMinor, currency)} spent",
            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
            fontWeight = FontWeight.Bold
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = statusColor.copy(alpha = 0.16f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (status.status != BudgetAlertStatus.SAFE) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = "$statusLabel (${(status.progressRatio * 100).roundToInt()}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    LinearProgressIndicator(
        progress = { ratio },
        color = statusColor,
        trackColor = spendlyColors.secondarySurface,
        strokeCap = StrokeCap.Round,
        modifier = Modifier
            .fillMaxWidth()
            .height(9.dp)
    )
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (status.remainingMinor >= 0) {
                "Remaining: ${MoneyFormatter.format(status.remainingMinor, currency)}"
            } else {
                "Over by: ${MoneyFormatter.format(-status.remainingMinor, currency)}"
            },
            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
            color = statusColor
        )
        Text(
            text = "Budget: ${MoneyFormatter.format(status.budget.limitMinor, currency)}",
            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetAmountDialog(
    title: String,
    categories: List<Category>,
    preselectedCategory: Category?,
    initialLimitMinor: Long?,
    currency: CurrencyOption,
    requireCategory: Boolean,
    onSave: (categoryId: Long?, limitMinor: Long) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCatId by remember(preselectedCategory, categories) {
        mutableLongStateOf(preselectedCategory?.id ?: categories.firstOrNull()?.id ?: 0L)
    }
    var amountText by remember(initialLimitMinor) {
        mutableStateOf(initialLimitMinor?.let { MoneyFormatter.formatEditableAmount(it) }.orEmpty())
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (requireCategory && preselectedCategory == null && categories.isNotEmpty()) {
                    Text("Select Category", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = cat.id == selectedCatId,
                                onClick = { selectedCatId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        val cleaned = input.filter { it.isDigit() || it == '.' }
                        if (cleaned.count { it == '.' } <= 1) {
                            amountText = cleaned
                            error = null
                        }
                    },
                    label = { Text("Monthly Limit (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_limit_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minor = MoneyFormatter.parseToMinorUnits(amountText)
                    if (minor == null || minor <= 0L) {
                        error = "Enter a valid budget limit"
                    } else if (requireCategory && selectedCatId == 0L) {
                        error = "Select a category"
                    } else {
                        onSave(if (requireCategory) selectedCatId else null, minor)
                    }
                },
                modifier = Modifier.testTag("save_budget_confirm")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
