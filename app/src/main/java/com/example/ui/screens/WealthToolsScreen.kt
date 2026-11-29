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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtRecord
import com.example.domain.model.SplitParticipantDraft
import com.example.domain.model.TransactionType
import com.example.domain.util.FinanceCalculators
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState
import java.util.Locale
import java.util.UUID

@Composable
fun WealthToolsScreen(
    state: SpendlyUiState,
    onBack: () -> Unit,
    onSaveDebt: (DebtRecord) -> Unit,
    onSettleDebt: (DebtRecord, Long, Boolean) -> Unit,
    onDeleteDebt: (Long) -> Unit,
    onCommitSplit: (title: String, totalMinor: Long, participants: List<SplitParticipantDraft>, equalSplit: Boolean, categoryId: Long, walletId: Long?, memberId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val currency = state.settings.currency
    var activeTab by remember { mutableIntStateOf(0) }
    var showAddDebt by remember { mutableStateOf(false) }
    var settlingDebt by remember { mutableStateOf<DebtRecord?>(null) }

    // Split calculator state
    var splitTitle by remember { mutableStateOf("") }
    var splitAmountText by remember { mutableStateOf("") }
    var equalSplit by remember { mutableStateOf(true) }
    var participants by remember {
        mutableStateOf(
            listOf(
                SplitParticipantDraft(id = "self", name = "Me", isSelf = true),
                SplitParticipantDraft(id = UUID.randomUUID().toString(), name = "Friend 1", isSelf = false)
            )
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("wealth_tools_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("wealth_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Wealth, Debts & Split", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Net Worth, Financial Health, Lending & Split Bills",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            TabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Net Worth") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Debts (${state.debtRecords.count { !it.isSettled }})") })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Split Bill") })
            }
        }

        when (activeTab) {
            0 -> {
                val nw = state.netWorthOverview
                val health = state.financialHealthOverview
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, spendlyColors.goldBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(spendlyColors.balanceCardGradient)
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Total Net Worth", style = MaterialTheme.typography.labelLarge, color = spendlyColors.gold)
                                Text(
                                    text = MoneyFormatter.format(nw?.netWorthMinor ?: 0L, currency),
                                    style = MaterialTheme.typography.headlineLarge.merge(TabularNumberStyle),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Assets ${MoneyFormatter.format(nw?.totalAssetsMinor ?: 0L, currency)}  −  Liabilities ${MoneyFormatter.format(nw?.totalLiabilitiesMinor ?: 0L, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    SpendlyCard {
                        Text("Assets Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = spendlyColors.income)
                        Spacer(Modifier.height(8.dp))
                        BreakdownRow("Wallets & Bank Accounts", MoneyFormatter.format(nw?.totalWalletsMinor ?: 0L, currency))
                        BreakdownRow("Savings Goals & Reserves", MoneyFormatter.format(nw?.totalSavingsGoalsMinor ?: 0L, currency))
                        BreakdownRow("Emergency Fund (included)", MoneyFormatter.format(nw?.emergencyFundMinor ?: 0L, currency))
                        BreakdownRow("Money Lent (Receivables)", MoneyFormatter.format(nw?.totalLentReceivableMinor ?: 0L, currency))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Text("Liabilities Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = spendlyColors.expense)
                        Spacer(Modifier.height(8.dp))
                        BreakdownRow("EMI & Loan Outstanding", MoneyFormatter.format(nw?.totalEmiOutstandingMinor ?: 0L, currency))
                        BreakdownRow("Money Borrowed (Payables)", MoneyFormatter.format(nw?.totalBorrowedPayableMinor ?: 0L, currency))
                    }
                }

                if (health != null) {
                    item {
                        SpendlyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Financial Health Score", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${health.score}/100 • ${health.gradeLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = spendlyColors.gold
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (health.score / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = spendlyColors.primaryGreen,
                                trackColor = spendlyColors.secondarySurface
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(health.summaryText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(10.dp))
                            BreakdownRow("Monthly Savings Rate", String.format(Locale.US, "%.1f%%", health.savingsRatePercent))
                            BreakdownRow("Debt-to-Asset Ratio", String.format(Locale.US, "%.1f%%", health.debtToAssetRatioPercent))
                            BreakdownRow("Emergency Fund Coverage", String.format(Locale.US, "%.1f months", health.emergencyFundMonthsCovered))
                            BreakdownRow("Fixed EMI & Bills Share", String.format(Locale.US, "%.1f%% of income", health.recurringCommitmentsPercent))
                        }
                    }
                }
            }

            1 -> {
                item {
                    val lentOpen = state.debtRecords.filter { !it.isSettled && it.direction == DebtDirection.LENT }.sumOf { it.remainingMinor }
                    val borrowedOpen = state.debtRecords.filter { !it.isSettled && it.direction == DebtDirection.BORROWED }.sumOf { it.remainingMinor }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SpendlyCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
                            Text("To Receive (Lent)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                MoneyFormatter.format(lentOpen, currency),
                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = spendlyColors.income
                            )
                        }
                        SpendlyCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
                            Text("To Pay (Borrowed)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                MoneyFormatter.format(borrowedOpen, currency),
                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = spendlyColors.expense
                            )
                        }
                    }
                }

                item {
                    SpendlyGradientButton(
                        text = "Add Lending / Borrowing Record",
                        icon = Icons.Rounded.Add,
                        onClick = { showAddDebt = true },
                        modifier = Modifier.testTag("add_debt_button")
                    )
                }

                if (state.debtRecords.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.VolunteerActivism,
                            title = "No Lending or Borrowing Records",
                            subtitle = "Track money lent to friends or borrowed from family, with partial or full settlement logging."
                        )
                    }
                } else {
                    items(state.debtRecords, key = { it.id }) { debt ->
                        SpendlyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(debt.personName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (debt.isSettled) MaterialTheme.colorScheme.primaryContainer
                                            else if (debt.direction == DebtDirection.LENT) spendlyColors.goldContainer
                                            else MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = if (debt.isSettled) "Settled" else if (debt.direction == DebtDirection.LENT) "Lent" else "Borrowed",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (debt.note.isNotBlank()) {
                                        Text(debt.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = "Remaining: ${MoneyFormatter.format(debt.remainingMinor, currency)} of ${MoneyFormatter.format(debt.totalAmountMinor, currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (debt.direction == DebtDirection.LENT) spendlyColors.income else spendlyColors.expense
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!debt.isSettled) {
                                        Button(
                                            onClick = { settlingDebt = debt },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Settle")
                                        }
                                    }
                                    IconButton(onClick = { onDeleteDebt(debt.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete debt")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                val totalMinor = MoneyFormatter.parseAmountToMinor(splitAmountText) ?: 0L
                val shares = FinanceCalculators.computeSplitShares(totalMinor, participants, equalSplit)
                val expenseCatId = state.categories.firstOrNull { it.type == TransactionType.EXPENSE && it.name.equals("Food", true) }?.id
                    ?: state.categories.firstOrNull { it.type == TransactionType.EXPENSE }?.id ?: 1L
                val defaultWalletId = state.wallets.firstOrNull { it.isDefault }?.id
                val defaultMemberId = state.members.firstOrNull { it.isDefault }?.id ?: state.members.firstOrNull()?.id ?: 1L

                item {
                    SpendlyCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Group, contentDescription = null, tint = spendlyColors.gold)
                            Text("Split Expense Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = splitTitle,
                            onValueChange = { splitTitle = it },
                            label = { Text("Expense Title") },
                            placeholder = { Text("e.g., Team Dinner, Weekend Trip") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = splitAmountText,
                            onValueChange = { splitAmountText = it },
                            label = { Text("Total Bill Amount (${currency.symbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Equal Split", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = equalSplit, onCheckedChange = { equalSplit = it })
                        }
                        Spacer(Modifier.height(8.dp))

                        participants.forEachIndexed { idx, participant ->
                            val calculatedShare = shares.getOrNull(idx)?.second ?: 0L
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = participant.name,
                                    onValueChange = { newName ->
                                        participants = participants.mapIndexed { i, p ->
                                            if (i == idx) p.copy(name = newName) else p
                                        }
                                    },
                                    enabled = !participant.isSelf,
                                    label = { Text(if (participant.isSelf) "You" else "Person $idx") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (equalSplit) {
                                    Text(
                                        text = MoneyFormatter.format(calculatedShare, currency),
                                        style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                        fontWeight = FontWeight.Bold,
                                        color = spendlyColors.primaryGreen
                                    )
                                } else {
                                    var customStr by remember(participant.id, participant.customAmountMinor) {
                                        mutableStateOf(if (participant.customAmountMinor > 0L) (participant.customAmountMinor / 100.0).toString() else "")
                                    }
                                    OutlinedTextField(
                                        value = customStr,
                                        onValueChange = { txt ->
                                            customStr = txt
                                            val minor = MoneyFormatter.parseAmountToMinor(txt) ?: 0L
                                            participants = participants.mapIndexed { i, p ->
                                                if (i == idx) p.copy(customAmountMinor = minor) else p
                                            }
                                        },
                                        label = { Text(currency.symbol) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.width(105.dp)
                                    )
                                }
                                if (!participant.isSelf && participants.size > 2) {
                                    IconButton(onClick = { participants = participants.filterIndexed { i, _ -> i != idx } }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove person")
                                    }
                                }
                            }
                        }

                        TextButton(
                            onClick = {
                                participants = participants + SplitParticipantDraft(
                                    id = UUID.randomUUID().toString(),
                                    name = "Friend ${participants.size}",
                                    isSelf = false
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Person")
                        }

                        Spacer(Modifier.height(8.dp))
                        SpendlyGradientButton(
                            text = "Save My Expense & Receivable Shares",
                            enabled = splitTitle.isNotBlank() && totalMinor > 0L && participants.size >= 2,
                            onClick = {
                                onCommitSplit(
                                    splitTitle.trim(),
                                    totalMinor,
                                    participants,
                                    equalSplit,
                                    expenseCatId,
                                    defaultWalletId,
                                    defaultMemberId
                                )
                                splitTitle = ""
                                splitAmountText = ""
                            },
                            modifier = Modifier.testTag("commit_split_expense_button")
                        )
                    }
                }
            }
        }
    }

    if (showAddDebt) {
        AddDebtDialog(
            currencySymbol = currency.symbol,
            onDismiss = { showAddDebt = false },
            onSave = {
                onSaveDebt(it)
                showAddDebt = false
            }
        )
    }

    settlingDebt?.let { target ->
        SettleDebtDialog(
            debt = target,
            currencySymbol = currency.symbol,
            onDismiss = { settlingDebt = null },
            onConfirm = { amountMinor, logTx ->
                onSettleDebt(target, amountMinor, logTx)
                settlingDebt = null
            }
        )
    }
}

@Composable
private fun BreakdownRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AddDebtDialog(
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (DebtRecord) -> Unit
) {
    var person by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(DebtDirection.LENT) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Lending / Borrowing Record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = direction == DebtDirection.LENT,
                        onClick = { direction = DebtDirection.LENT },
                        label = { Text("I Lent") }
                    )
                    FilterChip(
                        selected = direction == DebtDirection.BORROWED,
                        onClick = { direction = DebtDirection.BORROWED },
                        label = { Text("I Borrowed") }
                    )
                }
                OutlinedTextField(
                    value = person,
                    onValueChange = { person = it },
                    label = { Text("Person Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reason / Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val minor = MoneyFormatter.parseAmountToMinor(amountText) ?: 0L
            Button(
                enabled = person.isNotBlank() && minor > 0L,
                onClick = {
                    onSave(
                        DebtRecord(
                            personName = person.trim(),
                            direction = direction,
                            totalAmountMinor = minor,
                            note = note.trim()
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SettleDebtDialog(
    debt: DebtRecord,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Long, Boolean) -> Unit
) {
    var amountText by remember { mutableStateOf((debt.remainingMinor / 100.0).toString()) }
    var logAsTx by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settle with ${debt.personName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Settlement Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Log in transaction ledger", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = logAsTx, onCheckedChange = { logAsTx = it })
                }
            }
        },
        confirmButton = {
            val minor = MoneyFormatter.parseAmountToMinor(amountText) ?: 0L
            Button(
                enabled = minor > 0L,
                onClick = { onConfirm(minor, logAsTx) }
            ) { Text("Confirm") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
