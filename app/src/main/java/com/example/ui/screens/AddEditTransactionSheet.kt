package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ai.FinancialContextBuilder
import com.example.domain.model.AiTransactionDraft
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FamilyMember
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ReceiptScanResult
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.model.Wallet
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.CategoryIconRegistry
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.AiLoadState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionSheet(
    editing: TransactionRecord?,
    initialType: TransactionType = TransactionType.EXPENSE,
    initialEpochDay: Long? = null,
    categories: List<Category>,
    members: List<FamilyMember>,
    wallets: List<Wallet> = emptyList(),
    currency: CurrencyOption,
    defaultMemberId: Long?,
    aiEnabled: Boolean = false,
    aiConsentGranted: Boolean = false,
    txDraftState: AiLoadState<AiTransactionDraft> = AiLoadState.Idle,
    receiptScanState: AiLoadState<ReceiptScanResult> = AiLoadState.Idle,
    existingTransactions: List<TransactionWithDetails> = emptyList(),
    onParseNaturalInput: (String) -> Unit = {},
    onClearAiDraft: () -> Unit = {},
    onScanReceiptBitmap: (Bitmap) -> Unit = {},
    onClearReceiptScan: () -> Unit = {},
    onSuggestCategoryLocally: (String, TransactionType) -> Category? = { _, _ -> null },
    onGrantAiConsent: () -> Unit = {},
    onSave: (TransactionRecord) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
    onAddCustomCategory: (name: String, type: TransactionType, iconKey: String, colorHex: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val spendlyColors = LocalSpendlyColors.current

    var txType by remember(editing, initialType) {
        mutableStateOf(editing?.type ?: initialType)
    }
    var amountText by remember(editing) {
        mutableStateOf(editing?.let { MoneyFormatter.formatEditableAmount(it.amountMinor) }.orEmpty())
    }
    var selectedCategoryId by remember(editing, categories, txType) {
        val initial = editing?.categoryId
            ?: categories.firstOrNull { it.type == txType }?.id
            ?: 0L
        mutableLongStateOf(initial)
    }
    var selectedMemberId by remember(editing, members) {
        val initial = editing?.memberId
            ?: defaultMemberId
            ?: members.firstOrNull()?.id
            ?: 1L
        mutableLongStateOf(initial)
    }
    var selectedWalletId by remember(editing, wallets) {
        val initial = editing?.walletId
            ?: wallets.firstOrNull { it.isDefault }?.id
            ?: wallets.firstOrNull()?.id
        mutableStateOf(initial)
    }
    var selectedPaymentMethod by remember(editing) {
        mutableStateOf(editing?.paymentMethod ?: PaymentMethod.GOOGLE_PAY)
    }
    var selectedEpochDay by remember(editing, initialEpochDay) {
        mutableLongStateOf(editing?.dateEpochDay ?: initialEpochDay ?: DateUtils.todayEpochDay())
    }
    var noteText by remember(editing) {
        mutableStateOf(editing?.note.orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var naturalInput by remember { mutableStateOf("") }
    var askAiConsentInline by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for AI Receipt Scanning (Play Policy compliant)
    val receiptPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bitmap = decodeScaledBitmap(context, uri, maxDimension = 1400)
            if (bitmap != null) {
                onScanReceiptBitmap(bitmap)
            } else {
                validationError = "Could not load selected receipt image"
            }
        }
    }

    LaunchedEffect(txDraftState) {
        val draft = (txDraftState as? AiLoadState.Success)?.data ?: return@LaunchedEffect
        txType = draft.type
        if (draft.amountMinor > 0L) {
            amountText = MoneyFormatter.formatEditableAmount(draft.amountMinor)
        }
        selectedCategoryId = draft.suggestedCategoryId
        selectedPaymentMethod = draft.suggestedPaymentMethod
        selectedEpochDay = draft.suggestedEpochDay
        if (draft.suggestedNote.isNotBlank()) {
            noteText = draft.suggestedNote
        }
        validationError = null
    }

    LaunchedEffect(receiptScanState) {
        val scan = (receiptScanState as? AiLoadState.Success)?.data ?: return@LaunchedEffect
        txType = TransactionType.EXPENSE
        if (scan.totalAmountMinor > 0L) {
            amountText = MoneyFormatter.formatEditableAmount(scan.totalAmountMinor)
        }
        selectedCategoryId = scan.suggestedCategoryId
        selectedPaymentMethod = scan.suggestedPaymentMethod
        selectedEpochDay = scan.dateEpochDay
        val combinedNote = buildString {
            if (scan.merchant.isNotBlank()) append(scan.merchant)
            if (scan.itemsSummary.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(scan.itemsSummary)
            }
        }.take(200)
        if (combinedNote.isNotBlank()) {
            noteText = combinedNote
        }
        validationError = null
    }

    val parsedAmountMinor = remember(amountText) {
        MoneyFormatter.parseToMinorUnits(amountText) ?: 0L
    }
    val liveDuplicateWarning = remember(
        editing,
        parsedAmountMinor,
        txType,
        selectedCategoryId,
        selectedEpochDay,
        existingTransactions
    ) {
        if (editing == null && parsedAmountMinor > 0L) {
            FinancialContextBuilder.checkDuplicateCandidate(
                amountMinor = parsedAmountMinor,
                type = txType,
                categoryId = selectedCategoryId,
                epochDay = selectedEpochDay,
                existingTransactions = existingTransactions
            )
        } else null
    }

    val filteredCategories = remember(categories, txType) {
        categories.filter { it.type == txType }
    }

    if (filteredCategories.isNotEmpty() && filteredCategories.none { it.id == selectedCategoryId }) {
        selectedCategoryId = filteredCategories.first().id
    }

    val localCatSuggestion = remember(noteText, txType, categories) {
        if (noteText.trim().length >= 3) onSuggestCategoryLocally(noteText, txType) else null
    }

    ModalBottomSheet(
        onDismissRequest = {
            onClearAiDraft()
            onClearReceiptScan()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        editing != null -> "Edit Transaction"
                        txType == TransactionType.INCOME -> "Add Income"
                        else -> "Add Expense"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (editing != null && onDelete != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete transaction",
                            tint = spendlyColors.expense
                        )
                    }
                }
            }

            // Expense / Income Toggle
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = txType == TransactionType.EXPENSE,
                    onClick = { txType = TransactionType.EXPENSE },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = spendlyColors.expense.copy(alpha = 0.2f),
                        activeContentColor = spendlyColors.expense
                    ),
                    modifier = Modifier.testTag("tx_type_expense")
                ) {
                    Text("Expense", fontWeight = FontWeight.SemiBold)
                }
                SegmentedButton(
                    selected = txType == TransactionType.INCOME,
                    onClick = { txType = TransactionType.INCOME },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = spendlyColors.income.copy(alpha = 0.2f),
                        activeContentColor = spendlyColors.income
                    ),
                    modifier = Modifier.testTag("tx_type_income")
                ) {
                    Text("Income", fontWeight = FontWeight.SemiBold)
                }
            }

            // Smart AI Natural-Language Entry (only when adding a new entry)
            if (editing == null && aiEnabled) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = spendlyColors.secondarySurface,
                    border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = spendlyColors.mintGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Smart AI Entry (English / বাংলা)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = spendlyColors.mintGreen
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = naturalInput,
                                onValueChange = { naturalInput = it },
                                placeholder = {
                                    Text(
                                        text = "e.g. Bought groceries ₹450 via GPay",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tx_smart_ai_input")
                            )
                            Button(
                                onClick = {
                                    if (!aiConsentGranted) {
                                        askAiConsentInline = true
                                    } else {
                                        askAiConsentInline = false
                                        onParseNaturalInput(naturalInput)
                                    }
                                },
                                enabled = naturalInput.trim().isNotEmpty() && txDraftState !is AiLoadState.Loading,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("tx_smart_ai_autofill")
                            ) {
                                if (txDraftState is AiLoadState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Auto-Fill")
                                }
                            }
                        }
                        if (askAiConsentInline && !aiConsentGranted) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Allow Spendly AI to parse this text?",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        onGrantAiConsent()
                                        askAiConsentInline = false
                                        if (naturalInput.isNotBlank()) onParseNaturalInput(naturalInput)
                                    }
                                ) {
                                    Text("Enable & Fill")
                                }
                            }
                        }
                        when (txDraftState) {
                            is AiLoadState.Success -> {
                                val draft = txDraftState.data
                                Text(
                                    text = "Auto-filled (${draft.confidenceNote.ifBlank { draft.suggestedCategoryName }}). Review fields and tap Save Transaction.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = spendlyColors.mintGreen
                                )
                                draft.recurringHint?.let { hint ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Repeat,
                                            contentDescription = null,
                                            tint = spendlyColors.primaryGreen,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = hint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            is AiLoadState.Error -> {
                                Text(
                                    text = txDraftState.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = spendlyColors.expense
                                )
                            }
                            else -> Unit
                        }

                        // Zero-permission AI Receipt Scanner Button
                        OutlinedButton(
                            onClick = {
                                if (!aiConsentGranted) {
                                    askAiConsentInline = true
                                } else {
                                    receiptPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            },
                            enabled = receiptScanState !is AiLoadState.Loading,
                            border = BorderStroke(1.dp, spendlyColors.goldAccent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tx_scan_receipt_button")
                        ) {
                            if (receiptScanState is AiLoadState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Scanning receipt with Spendly AI...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.DocumentScanner,
                                    contentDescription = "Scan receipt photo",
                                    tint = spendlyColors.goldAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Scan Receipt Photo (AI)", color = spendlyColors.goldAccent)
                            }
                        }
                        when (receiptScanState) {
                            is AiLoadState.Success -> {
                                Text(
                                    text = "Receipt extracted: ${receiptScanState.data.merchant} (${receiptScanState.data.confidenceNote}). Review before saving.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = spendlyColors.goldAccent
                                )
                            }
                            is AiLoadState.Error -> {
                                Text(
                                    text = receiptScanState.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = spendlyColors.expense
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }

            // Large Readable Amount Input
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1) {
                        amountText = filtered
                        validationError = null
                    }
                },
                label = { Text("Amount (${currency.symbol})") },
                prefix = {
                    Text(
                        text = currency.symbol,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (txType == TransactionType.INCOME) spendlyColors.income else spendlyColors.expense
                    )
                },
                textStyle = MaterialTheme.typography.headlineMedium.merge(TabularNumberStyle),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                isError = validationError != null,
                supportingText = validationError?.let { msg -> { Text(msg) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input")
            )

            // Category Selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = { showNewCategoryDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Custom")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filteredCategories.forEach { cat ->
                        val isSelected = cat.id == selectedCategoryId
                        val catColor = Color(cat.colorHex)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategoryId = cat.id },
                            leadingIcon = {
                                Icon(
                                    imageVector = CategoryIconRegistry.iconForKey(cat.iconKey),
                                    contentDescription = null,
                                    tint = if (isSelected) spendlyColors.primaryGreen else catColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(cat.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            // Family Member Selection
            if (members.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Family Member",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(members, key = { it.id }) { member ->
                            FilterChip(
                                selected = member.id == selectedMemberId,
                                onClick = { selectedMemberId = member.id },
                                label = { Text(member.name) }
                            )
                        }
                    }
                }
            }

            // Wallet / Account Selection
            if (wallets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Account / Wallet",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(wallets, key = { it.id }) { wallet ->
                            FilterChip(
                                selected = wallet.id == selectedWalletId,
                                onClick = { selectedWalletId = wallet.id },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = Color(wallet.colorHex),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(wallet.name) }
                            )
                        }
                    }
                }
            }

            // Payment Method Selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Payment Method",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = method == selectedPaymentMethod,
                            onClick = { selectedPaymentMethod = method },
                            label = { Text(method.displayName) }
                        )
                    }
                }
            }

            // Date Picker Button
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, spendlyColors.cardBorder)
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = spendlyColors.primaryGreen)
                Spacer(Modifier.width(8.dp))
                Text("Date: ${DateUtils.formatFullDate(selectedEpochDay)}")
            }

            // Optional Encrypted Note + Local Category Suggestion Chip
            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= 200) noteText = it },
                label = { Text("Note (optional, encrypted locally)") },
                maxLines = 2,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_note_input")
            )

            if (localCatSuggestion != null && localCatSuggestion.id != selectedCategoryId) {
                AssistChip(
                    onClick = { selectedCategoryId = localCatSuggestion.id },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = spendlyColors.mintGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Suggest category: ${localCatSuggestion.name}") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = spendlyColors.secondarySurface,
                        labelColor = spendlyColors.mintGreen
                    ),
                    border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.45f))
                )
            }

            // Duplicate / Recurring Warning Banner
            val dupMsg = liveDuplicateWarning ?: (txDraftState as? AiLoadState.Success)?.data?.possibleDuplicateWarning
            if (!dupMsg.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = spendlyColors.warning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, spendlyColors.warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Possible duplicate warning",
                            tint = spendlyColors.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = dupMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = spendlyColors.warning
                        )
                    }
                }
            }

            // Gradient Save Button
            SpendlyGradientButton(
                text = if (editing == null) "Save Transaction" else "Update Transaction",
                icon = Icons.Rounded.Check,
                onClick = {
                    val minor = MoneyFormatter.parseToMinorUnits(amountText)
                    if (minor == null || minor <= 0L) {
                        validationError = "Enter a valid amount greater than 0"
                        return@SpendlyGradientButton
                    }
                    if (selectedCategoryId == 0L) {
                        validationError = "Select a category"
                        return@SpendlyGradientButton
                    }
                    onClearAiDraft()
                    onClearReceiptScan()
                    onSave(
                        TransactionRecord(
                            id = editing?.id ?: 0L,
                            type = txType,
                            amountMinor = minor,
                            categoryId = selectedCategoryId,
                            memberId = selectedMemberId,
                            paymentMethod = selectedPaymentMethod,
                            note = noteText.trim(),
                            dateEpochDay = selectedEpochDay,
                            createdAt = editing?.createdAt ?: System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis(),
                            importHash = null,
                            walletId = selectedWalletId
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_save_button")
            )
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToMillis(selectedEpochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            selectedEpochDay = DateUtils.epochMillisToEpochDay(it)
                        }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showNewCategoryDialog) {
        CreateCategoryDialog(
            initialType = txType,
            onCreate = { name, type, iconKey, colorHex ->
                onAddCustomCategory(name, type, iconKey, colorHex)
                showNewCategoryDialog = false
            },
            onDismiss = { showNewCategoryDialog = false }
        )
    }

    if (showDeleteConfirm && editing != null && onDelete != null) {
        ConfirmationDialog(
            title = "Delete Transaction?",
            message = "This will permanently remove this financial entry from your local database.",
            confirmLabel = "Delete",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(editing.id)
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

private fun decodeScaledBitmap(context: android.content.Context, uri: Uri, maxDimension: Int): Bitmap? {
    return runCatching {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val largest = maxOf(w, h)
                if (largest > maxDimension) {
                    val scale = maxDimension.toFloat() / largest.toFloat()
                    decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } ?: return null
        val largest = maxOf(raw.width, raw.height)
        if (largest > maxDimension) {
            val scale = maxDimension.toFloat() / largest.toFloat()
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            raw
        }
    }.getOrNull()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateCategoryDialog(
    initialType: TransactionType,
    onCreate: (name: String, type: TransactionType, iconKey: String, colorHex: Long) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(initialType) }
    var selectedIconKey by remember { mutableStateOf("category") }
    var selectedColorHex by remember { mutableLongStateOf(CategoryIconRegistry.selectableColors[1]) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Create Custom Category") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("Category Name") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = type == TransactionType.EXPENSE,
                        onClick = { type = TransactionType.EXPENSE },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Expense") }
                    SegmentedButton(
                        selected = type == TransactionType.INCOME,
                        onClick = { type = TransactionType.INCOME },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Income") }
                }

                Text("Color", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconRegistry.selectableColors.forEach { hex ->
                        val isChosen = hex == selectedColorHex
                        Surface(
                            onClick = { selectedColorHex = hex },
                            shape = CircleShape,
                            color = Color(hex),
                            border = if (isChosen) BorderStroke(2.5.dp, Color.White) else null,
                            modifier = Modifier.size(30.dp)
                        ) {}
                    }
                }

                Text("Icon", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconRegistry.selectableIcons.take(15).forEach { (key, icon) ->
                        val isChosen = key == selectedIconKey
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isChosen) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { selectedIconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = key,
                                tint = if (isChosen) Color(selectedColorHex) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().length < 2) {
                        error = "Enter at least 2 characters"
                    } else {
                        onCreate(name.trim(), type, selectedIconKey, selectedColorHex)
                    }
                }
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
