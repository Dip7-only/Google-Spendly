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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.EmiLoan
import com.example.domain.model.EmiLoanOverview
import com.example.domain.model.Wallet
import com.example.domain.util.DateUtils
import com.example.domain.util.FinanceCalculators
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState
import java.util.Locale

@Composable
fun EmiLoansScreen(
    state: SpendlyUiState,
    onBack: () -> Unit,
    onSaveLoan: (EmiLoan) -> Unit,
    onRecordPayment: (loanId: Long, amountMinor: Long, isPrepayment: Boolean, walletId: Long?, logTx: Boolean, note: String) -> Unit,
    onToggleCompleted: (EmiLoan, Boolean) -> Unit,
    onDeleteLoan: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val currency = state.settings.currency

    val activeOverviews = state.emiOverviews.filter { !it.loan.isCompleted }
    val totalMonthlyEmi = activeOverviews.sumOf { it.loan.emiAmountMinor }
    val totalOutstanding = activeOverviews.sumOf { it.outstandingPrincipalMinor }

    var showLoanDialog by remember { mutableStateOf(false) }
    var editingLoan by remember { mutableStateOf<EmiLoan?>(null) }
    var payingOverview by remember { mutableStateOf<Pair<EmiLoanOverview, Boolean>?>(null) } // overview to isPrepayment
    var deletingLoan by remember { mutableStateOf<EmiLoan?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("emi_loans_screen"),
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("emi_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text("EMI & Loan Manager", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Reducing-balance schedules, interest & prepayments",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Summary Hero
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
                        Text("Total Outstanding Principal", style = MaterialTheme.typography.labelLarge, color = spendlyColors.gold)
                        Text(
                            text = MoneyFormatter.format(totalOutstanding, currency),
                            style = MaterialTheme.typography.headlineLarge.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Monthly EMI Burden: ${MoneyFormatter.format(totalMonthlyEmi, currency)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = spendlyColors.expense
                            )
                            Text(
                                text = "${activeOverviews.size} Active",
                                style = MaterialTheme.typography.labelLarge,
                                color = spendlyColors.primaryGreen
                            )
                        }
                        SpendlyGradientButton(
                            text = "Add EMI / Loan",
                            icon = Icons.Rounded.Add,
                            onClick = {
                                editingLoan = null
                                showLoanDialog = true
                            },
                            modifier = Modifier.testTag("add_emi_loan_button")
                        )
                    }
                }
            }
        }

        if (state.emiOverviews.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalance,
                    title = "No Loans or EMIs Tracked",
                    subtitle = "Add your home, car, education, or gadget EMIs to automatically calculate interest, remaining installments, and due reminders."
                )
            }
        } else {
            items(state.emiOverviews, key = { it.loan.id }) { ov ->
                EmiLoanCard(
                    overview = ov,
                    currency = currency,
                    onPayInstallment = { payingOverview = ov to false },
                    onPrepay = { payingOverview = ov to true },
                    onToggleComplete = { onToggleCompleted(ov.loan, !ov.loan.isCompleted) },
                    onDelete = { deletingLoan = ov.loan }
                )
            }
        }
    }

    if (showLoanDialog) {
        EmiLoanEditorDialog(
            initial = editingLoan,
            wallets = state.wallets,
            currency = currency,
            onDismiss = { showLoanDialog = false },
            onSave = {
                onSaveLoan(it)
                showLoanDialog = false
            }
        )
    }

    payingOverview?.let { (ov, isPrepayment) ->
        EmiPaymentDialog(
            overview = ov,
            isPrepayment = isPrepayment,
            wallets = state.wallets,
            currencySymbol = currency.symbol,
            onDismiss = { payingOverview = null },
            onConfirm = { amountMinor, walletId, logTx, note ->
                onRecordPayment(ov.loan.id, amountMinor, isPrepayment, walletId, logTx, note)
                payingOverview = null
            }
        )
    }

    deletingLoan?.let { loan ->
        ConfirmationDialog(
            title = "Delete Loan?",
            message = "Remove \"${loan.name}\" and its EMI payment records? Linked expense transactions in your ledger will be preserved.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteLoan(loan.id)
                deletingLoan = null
            },
            onDismiss = { deletingLoan = null }
        )
    }
}

@Composable
private fun EmiLoanCard(
    overview: EmiLoanOverview,
    currency: com.example.domain.model.CurrencyOption,
    onPayInstallment: () -> Unit,
    onPrepay: () -> Unit,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val loan = overview.loan

    SpendlyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(loan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (loan.isCompleted) {
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                "Paid Off",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = buildString {
                        if (loan.lenderName.isNotBlank()) append("${loan.lenderName} • ")
                        append("${String.format(Locale.US, "%.2f", loan.annualInterestRatePercent)}% p.a. • Due day ${loan.dueDayOfMonth}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete loan", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { overview.completionProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = if (loan.isCompleted) spendlyColors.income else spendlyColors.gold,
            trackColor = spendlyColors.secondarySurface
        )

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Monthly EMI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    MoneyFormatter.format(loan.emiAmountMinor, currency),
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Outstanding", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    MoneyFormatter.format(overview.outstandingPrincipalMinor, currency),
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                    fontWeight = FontWeight.Bold,
                    color = spendlyColors.expense
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Remaining", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${overview.remainingInstallments} EMIs",
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                    fontWeight = FontWeight.Bold,
                    color = spendlyColors.gold
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "Interest paid: ${MoneyFormatter.format(overview.totalInterestPaidMinor, currency)} • Est. remaining interest: ${MoneyFormatter.format(overview.estimatedRemainingInterestMinor, currency)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        overview.nextDueEpochDay?.let { due ->
            Text(
                text = "Next EMI Due: ${DateUtils.formatEpochDay(due)}",
                style = MaterialTheme.typography.labelMedium,
                color = spendlyColors.gold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (!loan.isCompleted) {
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPayInstallment,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pay EMI")
                }
                OutlinedButton(
                    onClick = onPrepay,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Prepay")
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onToggleComplete) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reopen Loan")
            }
        }

        if (overview.payments.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Recent Payments (${overview.payments.size})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            overview.payments.take(3).forEach { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${DateUtils.formatEpochDay(p.paidDateEpochDay)} • ${if (p.isEarlyPrepayment) "Prepayment" else "EMI #${p.installmentNumber}"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = MoneyFormatter.format(p.amountMinor, currency),
                        style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun EmiLoanEditorDialog(
    initial: EmiLoan?,
    wallets: List<Wallet>,
    currency: com.example.domain.model.CurrencyOption,
    onDismiss: () -> Unit,
    onSave: (EmiLoan) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var lender by remember { mutableStateOf(initial?.lenderName ?: "") }
    var principalText by remember { mutableStateOf(if (initial != null) (initial.principalMinor / 100.0).toString() else "") }
    var rateText by remember { mutableStateOf(initial?.annualInterestRatePercent?.toString() ?: "9.5") }
    var tenureText by remember { mutableStateOf(initial?.tenureMonths?.toString() ?: "24") }
    var dueDayText by remember { mutableStateOf(initial?.dueDayOfMonth?.toString() ?: "5") }
    var selectedWalletId by remember { mutableStateOf(initial?.walletId ?: wallets.firstOrNull { it.isDefault }?.id) }

    val principalMinor = MoneyFormatter.parseAmountToMinor(principalText) ?: 0L
    val rate = rateText.toDoubleOrNull() ?: 0.0
    val tenure = tenureText.toIntOrNull() ?: 0
    val previewEmi = FinanceCalculators.calculateStandardEmiMinor(principalMinor, rate, tenure)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add EMI / Loan" else "Edit Loan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Loan Name") },
                    placeholder = { Text("e.g., Home Loan, Car EMI, Laptop EMI") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lender,
                    onValueChange = { lender = it },
                    label = { Text("Bank / Lender (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it },
                    label = { Text("Loan Principal (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Rate % p.a.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tenureText,
                        onValueChange = { tenureText = it },
                        label = { Text("Months") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it },
                        label = { Text("Due Day") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (previewEmi > 0L) {
                    Text(
                        text = "Calculated Monthly EMI: ${MoneyFormatter.format(previewEmi, currency)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = LocalSpendlyColors.current.primaryGreen
                    )
                }
                if (wallets.isNotEmpty()) {
                    Text("Default Debit Wallet", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(wallets, key = { it.id }) { w ->
                            FilterChip(
                                selected = selectedWalletId == w.id,
                                onClick = { selectedWalletId = w.id },
                                label = { Text(w.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && principalMinor > 0L && tenure > 0,
                onClick = {
                    onSave(
                        (initial ?: EmiLoan(
                            name = name.trim(),
                            principalMinor = principalMinor,
                            annualInterestRatePercent = rate,
                            emiAmountMinor = previewEmi,
                            tenureMonths = tenure,
                            startDateEpochDay = DateUtils.todayEpochDay()
                        )).copy(
                            name = name.trim(),
                            lenderName = lender.trim(),
                            principalMinor = principalMinor,
                            annualInterestRatePercent = rate,
                            emiAmountMinor = previewEmi,
                            tenureMonths = tenure,
                            dueDayOfMonth = (dueDayText.toIntOrNull() ?: 5).coerceIn(1, 28),
                            walletId = selectedWalletId
                        )
                    )
                }
            ) {
                Text("Save Loan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EmiPaymentDialog(
    overview: EmiLoanOverview,
    isPrepayment: Boolean,
    wallets: List<Wallet>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long?, Boolean, String) -> Unit
) {
    var amountText by remember {
        mutableStateOf(
            if (isPrepayment) "" else (overview.loan.emiAmountMinor / 100.0).toString()
        )
    }
    var walletId by remember { mutableStateOf(overview.loan.walletId ?: wallets.firstOrNull { it.isDefault }?.id) }
    var logAsExpense by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isPrepayment) "Early Prepayment — ${overview.loan.name}" else "Log EMI — ${overview.loan.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = logAsExpense, onCheckedChange = { logAsExpense = it })
                    Text("Also record as Expense transaction & deduct wallet", style = MaterialTheme.typography.bodySmall)
                }
                if (logAsExpense && wallets.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(wallets, key = { it.id }) { w ->
                            FilterChip(
                                selected = walletId == w.id,
                                onClick = { walletId = w.id },
                                label = { Text(w.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val amountMinor = MoneyFormatter.parseAmountToMinor(amountText) ?: 0L
            Button(
                enabled = amountMinor > 0L,
                onClick = { onConfirm(amountMinor, walletId, logAsExpense, note) }
            ) {
                Text(if (isPrepayment) "Record Prepayment" else "Confirm Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
