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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.BillType
import com.example.domain.model.BillingCycle
import com.example.domain.model.RecurringBill
import com.example.domain.model.SubscriptionRecord
import com.example.domain.model.Wallet
import com.example.domain.util.DateUtils
import com.example.domain.util.FinanceCalculators
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState

@Composable
fun SubscriptionsBillsScreen(
    state: SpendlyUiState,
    onBack: () -> Unit,
    onSaveSubscription: (SubscriptionRecord) -> Unit,
    onPaySubscription: (SubscriptionRecord) -> Unit,
    onDeleteSubscription: (Long) -> Unit,
    onSaveBill: (RecurringBill) -> Unit,
    onPayBill: (RecurringBill) -> Unit,
    onDeleteBill: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val currency = state.settings.currency
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddSub by remember { mutableStateOf(false) }
    var showAddBill by remember { mutableStateOf(false) }

    val monthlySubs = FinanceCalculators.computeMonthlyRecurringSubscriptionsMinor(state.subscriptions)
    val monthlyBills = FinanceCalculators.computeMonthlyRecurringBillsMinor(state.recurringBills)
    val today = DateUtils.todayEpochDay()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("subscriptions_bills_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("subs_bills_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Subscriptions & Bills", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Recurring commitments, renewals & 1-tap bill pay",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Combined Recurring Burn Card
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
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Monthly Recurring Total", style = MaterialTheme.typography.labelLarge, color = spendlyColors.gold)
                        Text(
                            text = MoneyFormatter.format(monthlySubs + monthlyBills, currency),
                            style = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Subscriptions: ${MoneyFormatter.format(monthlySubs, currency)}/mo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Bills: ${MoneyFormatter.format(monthlyBills, currency)}/mo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Subscriptions (${state.subscriptions.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Bills (${state.recurringBills.size})") }
                )
            }
        }

        if (selectedTab == 0) {
            item {
                SpendlyGradientButton(
                    text = "Add Subscription",
                    icon = Icons.Rounded.Add,
                    onClick = { showAddSub = true },
                    modifier = Modifier.testTag("add_subscription_button")
                )
            }
            if (state.subscriptions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.EventRepeat,
                        title = "No Subscriptions Tracked",
                        subtitle = "Track Netflix, Spotify, cloud storage, gym memberships, and get renewal alerts."
                    )
                }
            } else {
                items(state.subscriptions, key = { it.id }) { sub ->
                    val daysLeft = sub.nextRenewalEpochDay - today
                    SpendlyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(sub.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (sub.isActive) MaterialTheme.colorScheme.primaryContainer else spendlyColors.secondarySurface
                                    ) {
                                        Text(
                                            text = if (sub.isActive) sub.billingCycle.label else "Cancelled",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (sub.isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (sub.isActive) {
                                        val dueTxt = when {
                                            daysLeft < 0 -> "Overdue by ${-daysLeft}d"
                                            daysLeft == 0L -> "Renews today"
                                            else -> "Renews in ${daysLeft}d (${DateUtils.formatEpochDay(sub.nextRenewalEpochDay)})"
                                        }
                                        dueTxt
                                    } else "Subscription paused / cancelled",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (daysLeft <= 3 && sub.isActive) spendlyColors.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = MoneyFormatter.format(sub.amountMinor, currency),
                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = spendlyColors.expense
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (sub.isActive) {
                                Button(
                                    onClick = { onPaySubscription(sub) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Log Renewal")
                                }
                            }
                            OutlinedButton(
                                onClick = { onSaveSubscription(sub.copy(isActive = !sub.isActive)) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    if (sub.isActive) Icons.Rounded.PauseCircleOutline else Icons.Rounded.PlayCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (sub.isActive) "Cancel" else "Resume")
                            }
                            IconButton(onClick = { onDeleteSubscription(sub.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete subscription")
                            }
                        }
                    }
                }
            }
        } else {
            item {
                SpendlyGradientButton(
                    text = "Add Recurring Bill",
                    icon = Icons.Rounded.Add,
                    onClick = { showAddBill = true },
                    modifier = Modifier.testTag("add_bill_button")
                )
            }
            if (state.recurringBills.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Receipt,
                        title = "No Bills Scheduled",
                        subtitle = "Track Electricity, Internet, Mobile, Rent, Water, Education & Gas bills with 1-tap payment logging."
                    )
                }
            } else {
                items(state.recurringBills, key = { it.id }) { bill ->
                    val daysLeft = bill.nextDueEpochDay - today
                    SpendlyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bill.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${bill.billType.label} • ${bill.frequency.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = spendlyColors.gold
                                )
                                Text(
                                    text = when {
                                        daysLeft < 0 -> "Overdue by ${-daysLeft}d (${DateUtils.formatEpochDay(bill.nextDueEpochDay)})"
                                        daysLeft == 0L -> "Due Today"
                                        else -> "Due in ${daysLeft}d (${DateUtils.formatEpochDay(bill.nextDueEpochDay)})"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (daysLeft <= 3) spendlyColors.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                bill.lastPaidEpochDay?.let { paid ->
                                    Text(
                                        text = "Last paid: ${DateUtils.formatEpochDay(paid)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = spendlyColors.income
                                    )
                                }
                            }
                            Text(
                                text = MoneyFormatter.format(bill.amountMinor, currency),
                                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                fontWeight = FontWeight.Bold,
                                color = spendlyColors.expense
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onPayBill(bill) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pay Bill & Log Expense")
                            }
                            IconButton(onClick = { onDeleteBill(bill.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bill")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSub) {
        AddSubscriptionDialog(
            wallets = state.wallets,
            currencySymbol = currency.symbol,
            onDismiss = { showAddSub = false },
            onSave = {
                onSaveSubscription(it)
                showAddSub = false
            }
        )
    }

    if (showAddBill) {
        AddBillDialog(
            wallets = state.wallets,
            currencySymbol = currency.symbol,
            onDismiss = { showAddBill = false },
            onSave = {
                onSaveBill(it)
                showAddBill = false
            }
        )
    }
}

@Composable
private fun AddSubscriptionDialog(
    wallets: List<Wallet>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (SubscriptionRecord) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var cycle by remember { mutableStateOf(BillingCycle.MONTHLY) }
    var daysUntilText by remember { mutableStateOf("15") }
    var walletId by remember { mutableStateOf(wallets.firstOrNull { it.isDefault }?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Subscription") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Service Name") },
                    placeholder = { Text("e.g., Netflix, Spotify, iCloud") },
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BillingCycle.entries) { c ->
                        FilterChip(selected = cycle == c, onClick = { cycle = c }, label = { Text(c.label) })
                    }
                }
                OutlinedTextField(
                    value = daysUntilText,
                    onValueChange = { daysUntilText = it },
                    label = { Text("Days until next renewal (0 = today)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amountMinor = MoneyFormatter.parseAmountToMinor(amountText) ?: 0L
            Button(
                enabled = name.isNotBlank() && amountMinor > 0L,
                onClick = {
                    val days = (daysUntilText.toLongOrNull() ?: 0L).coerceIn(0L, 365L)
                    onSave(
                        SubscriptionRecord(
                            name = name.trim(),
                            amountMinor = amountMinor,
                            billingCycle = cycle,
                            nextRenewalEpochDay = DateUtils.todayEpochDay() + days,
                            walletId = walletId
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddBillDialog(
    wallets: List<Wallet>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (RecurringBill) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var billType by remember { mutableStateOf(BillType.ELECTRICITY) }
    var amountText by remember { mutableStateOf("") }
    var cycle by remember { mutableStateOf(BillingCycle.MONTHLY) }
    var daysUntilText by remember { mutableStateOf("5") }
    var walletId by remember { mutableStateOf(wallets.firstOrNull { it.isDefault }?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Recurring Bill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Bill Name") },
                    placeholder = { Text("e.g., Home Electricity, Fiber Wi-Fi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BillType.entries) { bt ->
                        FilterChip(selected = billType == bt, onClick = { billType = bt }, label = { Text(bt.label) })
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Estimated Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BillingCycle.entries) { c ->
                        FilterChip(selected = cycle == c, onClick = { cycle = c }, label = { Text(c.label) })
                    }
                }
                OutlinedTextField(
                    value = daysUntilText,
                    onValueChange = { daysUntilText = it },
                    label = { Text("Days until due date (0 = today)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amountMinor = MoneyFormatter.parseAmountToMinor(amountText) ?: 0L
            Button(
                enabled = name.isNotBlank() && amountMinor > 0L,
                onClick = {
                    val days = (daysUntilText.toLongOrNull() ?: 0L).coerceIn(0L, 365L)
                    onSave(
                        RecurringBill(
                            name = name.trim(),
                            billType = billType,
                            amountMinor = amountMinor,
                            frequency = cycle,
                            nextDueEpochDay = DateUtils.todayEpochDay() + days,
                            walletId = walletId
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
