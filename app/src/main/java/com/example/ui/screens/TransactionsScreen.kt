package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SpendlyCard
import com.example.ui.components.TransactionRow
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.DateRangeFilter
import com.example.ui.viewmodel.SpendlyUiState
import com.example.ui.viewmodel.TransactionsFilterState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    state: SpendlyUiState,
    onBack: () -> Unit,
    onUpdateFilter: ((TransactionsFilterState) -> TransactionsFilterState) -> Unit,
    onClearFilters: () -> Unit,
    onEditTransaction: (TransactionRecord) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onAddTransactionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filter = state.filterState
    val currency = state.settings.currency
    val spendlyColors = LocalSpendlyColors.current

    var showCategoryMenu by remember { mutableStateOf(false) }
    var showWalletMenu by remember { mutableStateOf(false) }
    var showPaymentMenu by remember { mutableStateOf(false) }
    var showMemberMenu by remember { mutableStateOf(false) }
    var showDateRangeDialog by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }

    val totalFilteredIncome = remember(state.filteredTransactions) {
        state.filteredTransactions.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
    }
    val totalFilteredExpense = remember(state.filteredTransactions) {
        state.filteredTransactions.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("transactions_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Text(
                        text = "Transaction History",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                val hasActiveFilters = filter != TransactionsFilterState()
                if (hasActiveFilters) {
                    TextButton(onClick = onClearFilters) {
                        Text("Reset")
                    }
                }
            }

            OutlinedTextField(
                value = filter.searchQuery,
                onValueChange = { q -> onUpdateFilter { it.copy(searchQuery = q) } },
                placeholder = { Text("Search notes, categories, members, payment...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onUpdateFilter { it.copy(searchQuery = "") } }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("transactions_search_input")
            )

            Spacer(Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filter.typeFilter == null,
                        onClick = { onUpdateFilter { it.copy(typeFilter = null) } },
                        label = { Text("All Types") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter.typeFilter == TransactionType.EXPENSE,
                        onClick = {
                            onUpdateFilter {
                                it.copy(typeFilter = if (it.typeFilter == TransactionType.EXPENSE) null else TransactionType.EXPENSE)
                            }
                        },
                        label = { Text("Expenses") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter.typeFilter == TransactionType.INCOME,
                        onClick = {
                            onUpdateFilter {
                                it.copy(typeFilter = if (it.typeFilter == TransactionType.INCOME) null else TransactionType.INCOME)
                            }
                        },
                        label = { Text("Income") }
                    )
                }

                item {
                    var showDateMenu by remember { mutableStateOf(false) }
                    Box {
                        FilterChip(
                            selected = filter.dateRangeFilter != DateRangeFilter.ALL,
                            onClick = { showDateMenu = true },
                            leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.height(16.dp)) },
                            label = { Text(filter.dateRangeFilter.label) }
                        )
                        DropdownMenu(expanded = showDateMenu, onDismissRequest = { showDateMenu = false }) {
                            DateRangeFilter.entries.forEach { range ->
                                DropdownMenuItem(
                                    text = { Text(range.label) },
                                    onClick = {
                                        showDateMenu = false
                                        if (range == DateRangeFilter.CUSTOM) {
                                            showDateRangeDialog = true
                                        } else {
                                            onUpdateFilter { it.copy(dateRangeFilter = range) }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    val selectedCatName = state.categories.firstOrNull { it.id == filter.categoryIdFilter }?.name
                    Box {
                        FilterChip(
                            selected = filter.categoryIdFilter != null,
                            onClick = { showCategoryMenu = true },
                            label = { Text(selectedCatName ?: "Category") }
                        )
                        DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("All Categories") },
                                onClick = {
                                    onUpdateFilter { it.copy(categoryIdFilter = null) }
                                    showCategoryMenu = false
                                }
                            )
                            state.categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text("${cat.name} (${cat.type.name.lowercase().replaceFirstChar(Char::uppercase)})") },
                                    onClick = {
                                        onUpdateFilter { it.copy(categoryIdFilter = cat.id) }
                                        showCategoryMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (state.wallets.isNotEmpty()) {
                    item {
                        val selectedWalletName = state.wallets.firstOrNull { it.id == filter.walletIdFilter }?.name
                        Box {
                            FilterChip(
                                selected = filter.walletIdFilter != null,
                                onClick = { showWalletMenu = true },
                                label = { Text(selectedWalletName ?: "Wallet") }
                            )
                            DropdownMenu(expanded = showWalletMenu, onDismissRequest = { showWalletMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("All Wallets") },
                                    onClick = {
                                        onUpdateFilter { it.copy(walletIdFilter = null) }
                                        showWalletMenu = false
                                    }
                                )
                                state.wallets.forEach { w ->
                                    DropdownMenuItem(
                                        text = { Text(w.name) },
                                        onClick = {
                                            onUpdateFilter { it.copy(walletIdFilter = w.id) }
                                            showWalletMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Box {
                        FilterChip(
                            selected = filter.paymentMethodFilter != null,
                            onClick = { showPaymentMenu = true },
                            label = { Text(filter.paymentMethodFilter?.displayName ?: "Payment") }
                        )
                        DropdownMenu(expanded = showPaymentMenu, onDismissRequest = { showPaymentMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("All Methods") },
                                onClick = {
                                    onUpdateFilter { it.copy(paymentMethodFilter = null) }
                                    showPaymentMenu = false
                                }
                            )
                            PaymentMethod.entries.forEach { pm ->
                                DropdownMenuItem(
                                    text = { Text(pm.displayName) },
                                    onClick = {
                                        onUpdateFilter { it.copy(paymentMethodFilter = pm) }
                                        showPaymentMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (state.members.size > 1) {
                    item {
                        val memberName = state.members.firstOrNull { it.id == filter.memberIdFilter }?.name
                        Box {
                            FilterChip(
                                selected = filter.memberIdFilter != null,
                                onClick = { showMemberMenu = true },
                                label = { Text(memberName ?: "Member") }
                            )
                            DropdownMenu(expanded = showMemberMenu, onDismissRequest = { showMemberMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("All Family") },
                                    onClick = {
                                        onUpdateFilter { it.copy(memberIdFilter = null) }
                                        showMemberMenu = false
                                    }
                                )
                                state.members.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m.name) },
                                        onClick = {
                                            onUpdateFilter { it.copy(memberIdFilter = m.id) }
                                            showMemberMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${state.filteredTransactions.size} entries",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "+${MoneyFormatter.format(totalFilteredIncome, currency)}",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = spendlyColors.income
                    )
                    Text(
                        text = "-${MoneyFormatter.format(totalFilteredExpense, currency)}",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = spendlyColors.expense
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            if (state.filteredTransactions.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No matching transactions",
                        subtitle = if (state.allTransactions.isEmpty()) {
                            "Start logging your income and expenses to see them here."
                        } else {
                            "Try clearing or adjusting your search and filters."
                        },
                        actionLabel = if (state.allTransactions.isEmpty()) "Add Transaction" else "Reset Filters",
                        onAction = {
                            if (state.allTransactions.isEmpty()) onAddTransactionClick() else onClearFilters()
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = state.filteredTransactions,
                        key = { it.transaction.id }
                    ) { item ->
                        SpendlyCard(contentPadding = PaddingValues(vertical = 2.dp)) {
                            TransactionRow(
                                item = item,
                                currency = currency,
                                showMemberBadge = state.members.size > 1,
                                onClick = { onEditTransaction(item.transaction) },
                                onDeleteClick = { pendingDeleteId = item.transaction.id }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDateRangeDialog) {
        val rangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = rangeState.selectedStartDateMillis?.let { DateUtils.epochMillisToEpochDay(it) }
                        val e = rangeState.selectedEndDateMillis?.let { DateUtils.epochMillisToEpochDay(it) }
                        if (s != null) {
                            onUpdateFilter {
                                it.copy(
                                    dateRangeFilter = DateRangeFilter.CUSTOM,
                                    customStartEpochDay = s,
                                    customEndEpochDay = e ?: s
                                )
                            }
                        }
                        showDateRangeDialog = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(420.dp))
        }
    }

    pendingDeleteId?.let { id ->
        ConfirmationDialog(
            title = "Delete Transaction?",
            message = "This will permanently delete this financial entry from your local database.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteTransaction(id)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
}
