package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.automation.SpendlyNotificationListenerService
import com.example.domain.model.PendingAutoTransaction
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.viewmodel.SpendlyUiState

@Composable
fun AutoTrackInboxScreen(
    state: SpendlyUiState,
    onBack: () -> Unit,
    onSetAutoTrackingEnabled: (Boolean) -> Unit,
    onSetAutoApproveHighConfidence: (Boolean) -> Unit,
    onParseManualMessage: (sender: String, rawText: String) -> Unit,
    onApprovePending: (PendingAutoTransaction, categoryId: Long, walletId: Long?, memberId: Long, editedNote: String) -> Unit,
    onDismissPending: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val spendlyColors = LocalSpendlyColors.current
    val currency = state.settings.currency

    var listenerGranted by remember {
        mutableStateOf(SpendlyNotificationListenerService.isNotificationAccessEnabled(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerGranted = SpendlyNotificationListenerService.isNotificationAccessEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var senderInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("autotrack_inbox_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("autotrack_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Automatic Expense Tracking", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Privacy-first Bank/UPI notification & SMS alert parser",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Security Assurance Banner
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Text(
                        text = "100% On-Device Privacy: SPENDLY strictly blocks OTPs, UPI PINs, MPINs, CVVs, and banking passwords. Account digits are automatically redacted, and zero SMS/notification content ever leaves your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Live Notification Auto-Tracking Card
        item {
            SpendlyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Payment Alert Listener", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (listenerGranted) "Notification Access Granted" else "Opt-in via Android Notification Access",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (listenerGranted) spendlyColors.income else spendlyColors.warning
                        )
                    }
                    Switch(
                        checked = state.settings.autoTrackingEnabled,
                        onCheckedChange = onSetAutoTrackingEnabled,
                        modifier = Modifier.testTag("autotrack_enable_switch")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Save High Confidence Alerts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            "Uncertain messages always ask for your confirmation below",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.settings.autoApproveHighConfidence,
                        onCheckedChange = onSetAutoApproveHighConfidence,
                        enabled = state.settings.autoTrackingEnabled
                    )
                }
                if (!listenerGranted) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { SpendlyNotificationListenerService.openNotificationAccessSettings(context) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_notification_access_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Grant Notification Access in Android Settings")
                    }
                }
            }
        }

        // Paste Bank SMS / UPI Alert Parser (Works without any permission!)
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, tint = spendlyColors.gold)
                    Text("Paste Bank SMS / UPI Alert", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = senderInput,
                    onValueChange = { senderInput = it },
                    label = { Text("Sender / Bank (optional)") },
                    placeholder = { Text("e.g., HDFCBK, GPay, bKash") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    label = { Text("Paste transaction SMS or alert text") },
                    placeholder = { Text("e.g., Rs 450.00 debited from A/c XX1234 to Zomato via UPI") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sms_paste_input")
                )
                Spacer(Modifier.height(10.dp))
                SpendlyGradientButton(
                    text = "Parse & Detect Transaction",
                    enabled = messageInput.isNotBlank(),
                    onClick = {
                        onParseManualMessage(senderInput.trim(), messageInput.trim())
                        messageInput = ""
                    },
                    modifier = Modifier.testTag("parse_sms_button")
                )
            }
        }

        // Pending Confirmation Queue
        item {
            Text(
                text = "Pending Confirmations (${state.pendingAutoTransactions.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (state.pendingAutoTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Inbox Clear",
                    subtitle = "Detected bank & UPI transactions awaiting confirmation will appear here with merchant, category, and duplicate checks."
                )
            }
        } else {
            items(state.pendingAutoTransactions, key = { it.id }) { pending ->
                PendingConfirmationCard(
                    pending = pending,
                    state = state,
                    onApprove = { catId, walletId, memberId, note ->
                        onApprovePending(pending, catId, walletId, memberId, note)
                    },
                    onDismiss = { onDismissPending(pending.id) }
                )
            }
        }
    }
}

@Composable
private fun PendingConfirmationCard(
    pending: PendingAutoTransaction,
    state: SpendlyUiState,
    onApprove: (Long, Long?, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val currency = state.settings.currency
    val typedCategories = state.categories.filter { it.type == pending.detectedType }
    var selectedCategoryId by remember(pending.id) {
        mutableStateOf(
            pending.suggestedCategoryId?.takeIf { id -> typedCategories.any { it.id == id } }
                ?: typedCategories.firstOrNull()?.id ?: 1L
        )
    }
    var selectedWalletId by remember(pending.id) {
        mutableStateOf(pending.suggestedWalletId ?: state.wallets.firstOrNull { it.isDefault }?.id)
    }
    var noteText by remember(pending.id) { mutableStateOf(pending.merchantName) }
    val defaultMemberId = state.members.firstOrNull { it.isDefault }?.id ?: state.members.firstOrNull()?.id ?: 1L

    SpendlyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${pending.source.label} • ${(pending.confidenceScore * 100).toInt()}% match",
                    style = MaterialTheme.typography.labelSmall,
                    color = spendlyColors.gold
                )
                Text(
                    text = pending.merchantName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = (if (pending.detectedType == TransactionType.INCOME) "+" else "-") +
                    MoneyFormatter.format(pending.amountMinor, currency),
                style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                fontWeight = FontWeight.Bold,
                color = if (pending.detectedType == TransactionType.INCOME) spendlyColors.income else spendlyColors.expense
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = pending.rawTextRedacted,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2
        )
        Text(
            text = "${DateUtils.formatEpochDay(pending.dateEpochDay)} • ${pending.suggestedPaymentMethod.displayName}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = { Text("Merchant / Note") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(typedCategories, key = { it.id }) { cat ->
                FilterChip(
                    selected = selectedCategoryId == cat.id,
                    onClick = { selectedCategoryId = cat.id },
                    label = { Text(cat.name) }
                )
            }
        }
        if (state.wallets.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.wallets, key = { it.id }) { w ->
                    FilterChip(
                        selected = selectedWalletId == w.id,
                        onClick = { selectedWalletId = w.id },
                        label = { Text(w.name) }
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onApprove(selectedCategoryId, selectedWalletId, defaultMemberId, noteText) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Confirm & Save")
            }
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Dismiss")
            }
        }
    }
}
