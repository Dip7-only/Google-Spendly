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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.Wallet
import com.example.domain.model.WalletBalanceSummary
import com.example.domain.model.WalletTransfer
import com.example.domain.model.WalletType
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState

@Composable
fun WalletsScreen(
    state: SpendlyUiState,
    onBack: () -> Unit,
    onSaveWallet: (Wallet) -> Unit,
    onDeleteWallet: (Wallet) -> Unit,
    onAddTransfer: (WalletTransfer) -> Unit,
    onDeleteTransfer: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val currency = state.settings.currency
    val totalBalance = state.walletBalances.sumOf { it.currentBalanceMinor }

    var editingWallet by remember { mutableStateOf<Wallet?>(null) }
    var showWalletDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var deletingWallet by remember { mutableStateOf<Wallet?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("wallets_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("wallets_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = "Wallets & Accounts",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Automatic live balances across all accounts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Combined Total Balance Hero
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
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Total Liquidity Across ${state.wallets.size} Accounts",
                            style = MaterialTheme.typography.labelLarge,
                            color = spendlyColors.gold
                        )
                        Text(
                            text = MoneyFormatter.format(totalBalance, currency),
                            style = MaterialTheme.typography.headlineLarge.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpendlyGradientButton(
                                text = "Add Wallet",
                                icon = Icons.Rounded.Add,
                                onClick = {
                                    editingWallet = null
                                    showWalletDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_wallet_button")
                            )
                            OutlinedButton(
                                onClick = { showTransferDialog = true },
                                enabled = state.wallets.size >= 2,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("transfer_wallet_button")
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Transfer")
                            }
                        }
                    }
                }
            }
        }

        // Wallet Cards
        items(state.walletBalances, key = { it.wallet.id }) { summary ->
            WalletSummaryCard(
                summary = summary,
                currency = currency,
                onEdit = {
                    editingWallet = summary.wallet
                    showWalletDialog = true
                },
                onDelete = if (!summary.wallet.isDefault) {
                    { deletingWallet = summary.wallet }
                } else null
            )
        }

        // Transfer History Section
        item {
            Text(
                text = "Recent Account Transfers",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (state.walletTransfers.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.SwapHoriz,
                    title = "No Transfers Yet",
                    subtitle = "Move funds between Bank, Cash, UPI, or Cards without inflating your income or expense totals."
                )
            }
        } else {
            val walletNames = state.wallets.associate { it.id to it.name }
            items(state.walletTransfers.take(25), key = { it.id }) { tr ->
                SpendlyCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${walletNames[tr.fromWalletId] ?: "Wallet"} → ${walletNames[tr.toWalletId] ?: "Wallet"}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = buildString {
                                    append(DateUtils.formatEpochDay(tr.dateEpochDay))
                                    if (tr.feeMinor > 0L) append(" • Fee ${MoneyFormatter.format(tr.feeMinor, currency)}")
                                    if (tr.note.isNotBlank()) append(" • ${tr.note}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = MoneyFormatter.format(tr.amountMinor, currency),
                            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = spendlyColors.gold
                        )
                        IconButton(onClick = { onDeleteTransfer(tr.id) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete transfer",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWalletDialog) {
        WalletEditorDialog(
            initial = editingWallet,
            currencySymbol = currency.symbol,
            onDismiss = { showWalletDialog = false },
            onSave = { wallet ->
                onSaveWallet(wallet)
                showWalletDialog = false
            }
        )
    }

    if (showTransferDialog && state.wallets.size >= 2) {
        WalletTransferDialog(
            wallets = state.wallets,
            currencySymbol = currency.symbol,
            onDismiss = { showTransferDialog = false },
            onConfirm = { transfer ->
                onAddTransfer(transfer)
                showTransferDialog = false
            }
        )
    }

    deletingWallet?.let { target ->
        ConfirmationDialog(
            title = "Delete Wallet?",
            message = "Transactions in \"${target.name}\" will be safely reassigned to your default wallet.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteWallet(target)
                deletingWallet = null
            },
            onDismiss = { deletingWallet = null }
        )
    }
}

@Composable
private fun WalletSummaryCard(
    summary: WalletBalanceSummary,
    currency: com.example.domain.model.CurrencyOption,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val spendlyColors = LocalSpendlyColors.current
    val tint = Color(summary.wallet.colorHex)
    val icon = when (summary.wallet.type) {
        WalletType.BANK -> Icons.Rounded.AccountBalance
        WalletType.CASH -> Icons.Rounded.Payments
        WalletType.UPI -> Icons.Rounded.QrCode2
        WalletType.CARD -> Icons.Rounded.CreditCard
        WalletType.WALLET -> Icons.Rounded.AccountBalanceWallet
    }

    SpendlyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = summary.wallet.name, tint = tint)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = summary.wallet.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (summary.wallet.isDefault) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Default",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = summary.wallet.type.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoneyFormatter.format(summary.currentBalanceMinor, currency),
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    fontWeight = FontWeight.Bold,
                    color = if (summary.currentBalanceMinor < 0L) spendlyColors.expense else spendlyColors.income
                )
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit wallet", modifier = Modifier.size(18.dp))
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete wallet",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "In: ${MoneyFormatter.format(summary.totalIncomeMinor + summary.totalTransferInMinor, currency)}",
                style = MaterialTheme.typography.bodySmall,
                color = spendlyColors.income
            )
            Text(
                text = "Out: ${MoneyFormatter.format(summary.totalExpenseMinor + summary.totalTransferOutMinor, currency)}",
                style = MaterialTheme.typography.bodySmall,
                color = spendlyColors.expense
            )
        }
        if (summary.isLowBalance) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = spendlyColors.warning,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Low balance alert (below ${MoneyFormatter.format(summary.wallet.lowBalanceAlertMinor, currency)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = spendlyColors.warning
                )
            }
        }
    }
}

@Composable
private fun WalletEditorDialog(
    initial: Wallet?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (Wallet) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: WalletType.BANK) }
    var openingText by remember {
        mutableStateOf(if (initial != null && initial.openingBalanceMinor != 0L) (initial.openingBalanceMinor / 100.0).toString() else "")
    }
    var lowAlertText by remember {
        mutableStateOf(if (initial != null && initial.lowBalanceAlertMinor > 0L) (initial.lowBalanceAlertMinor / 100.0).toString() else "")
    }

    val paletteColors = listOf(0xFF00D68FL, 0xFFD4AF37L, 0xFF38BDF8L, 0xFFA855F7L, 0xFFFF8A4CL)
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: paletteColors.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Wallet / Account" else "Edit Wallet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account Name") },
                    placeholder = { Text("e.g., HDFC Bank, Cash, bKash") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Account Type", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WalletType.entries) { wt ->
                        FilterChip(
                            selected = type == wt,
                            onClick = { type = wt },
                            label = { Text(wt.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text("Opening Balance ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lowAlertText,
                    onValueChange = { lowAlertText = it },
                    label = { Text("Low Balance Alert ($currencySymbol, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val openingMinor = MoneyFormatter.parseAmountToMinor(openingText) ?: 0L
                    val lowMinor = MoneyFormatter.parseAmountToMinor(lowAlertText) ?: 0L
                    onSave(
                        (initial ?: Wallet(name = name.trim())).copy(
                            name = name.trim(),
                            type = type,
                            openingBalanceMinor = openingMinor,
                            lowBalanceAlertMinor = lowMinor,
                            colorHex = colorHex,
                            iconKey = type.defaultIconKey
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun WalletTransferDialog(
    wallets: List<Wallet>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (WalletTransfer) -> Unit
) {
    var fromId by remember { mutableStateOf(wallets.first().id) }
    var toId by remember { mutableStateOf(wallets.getOrNull(1)?.id ?: wallets.first().id) }
    var amountText by remember { mutableStateOf("") }
    var feeText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Account-to-Account Transfer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("From Account", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(wallets, key = { it.id }) { w ->
                        FilterChip(
                            selected = fromId == w.id,
                            onClick = {
                                fromId = w.id
                                if (toId == w.id) {
                                    toId = wallets.firstOrNull { it.id != w.id }?.id ?: toId
                                }
                            },
                            label = { Text(w.name) }
                        )
                    }
                }
                Text("To Account", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(wallets.filter { it.id != fromId }, key = { it.id }) { w ->
                        FilterChip(
                            selected = toId == w.id,
                            onClick = { toId = w.id },
                            label = { Text(w.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Transfer Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it },
                    label = { Text("Transfer Fee ($currencySymbol, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amountMinor = MoneyFormatter.parseAmountToMinor(amountText) ?: 0L
            Button(
                enabled = amountMinor > 0L && fromId != toId,
                onClick = {
                    val feeMinor = MoneyFormatter.parseAmountToMinor(feeText) ?: 0L
                    onConfirm(
                        WalletTransfer(
                            fromWalletId = fromId,
                            toWalletId = toId,
                            amountMinor = amountMinor,
                            feeMinor = feeMinor,
                            note = note.trim(),
                            dateEpochDay = DateUtils.todayEpochDay()
                        )
                    )
                }
            ) {
                Text("Transfer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
