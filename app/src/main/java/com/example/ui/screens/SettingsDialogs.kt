package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FamilyMember
import com.example.domain.model.NotificationPreferences
import com.example.domain.model.ParsedCsvRow
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CategoryIconRegistry
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SpendlyFullLogoCard
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.TabularNumberStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamilyMembersDialog(
    members: List<FamilyMember>,
    onAddMember: (name: String, relationship: String, colorHex: Long) -> Unit,
    onUpdateMember: (FamilyMember) -> Unit,
    onDeleteMember: (FamilyMember) -> Unit,
    onDismiss: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var editingMember by remember { mutableStateOf<FamilyMember?>(null) }
    var showAddForm by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<FamilyMember?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Family Members") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Manage private household profiles stored strictly on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(members, key = { it.id }) { member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MemberAvatar(member = member)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (member.isDefault) "${member.relationship} • Primary" else member.relationship,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingMember = member }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit member")
                            }
                            if (!member.isDefault) {
                                IconButton(onClick = { pendingDelete = member }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove member")
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showAddForm = true },
                    border = BorderStroke(1.dp, spendlyColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Family Member")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )

    if (showAddForm || editingMember != null) {
        val target = editingMember
        var name by remember(target) { mutableStateOf(target?.name.orEmpty()) }
        var relation by remember(target) { mutableStateOf(target?.relationship ?: "Partner") }
        var colorHex by remember(target) {
            mutableLongStateOf(target?.avatarColorHex ?: CategoryIconRegistry.selectableColors[1])
        }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = {
                showAddForm = false
                editingMember = null
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (target == null) "Add Family Member" else "Edit Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; error = null },
                        label = { Text("Name") },
                        singleLine = true,
                        isError = error != null,
                        supportingText = error?.let { { Text(it) } }
                    )
                    OutlinedTextField(
                        value = relation,
                        onValueChange = { relation = it },
                        label = { Text("Relationship (e.g. Spouse, Parent, Child)") },
                        singleLine = true
                    )
                    Text("Profile Color", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryIconRegistry.selectableColors.forEach { hex ->
                            Surface(
                                onClick = { colorHex = hex },
                                shape = CircleShape,
                                color = Color(hex),
                                border = if (hex == colorHex) BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface) else null,
                                modifier = Modifier.size(28.dp)
                            ) {}
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.trim().isEmpty()) {
                            error = "Enter a name"
                        } else if (target == null) {
                            onAddMember(name.trim(), relation.trim(), colorHex)
                            showAddForm = false
                        } else {
                            onUpdateMember(
                                target.copy(
                                    name = name.trim(),
                                    relationship = relation.trim().ifBlank { "Family" },
                                    avatarColorHex = colorHex
                                )
                            )
                            editingMember = null
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddForm = false
                        editingMember = null
                    }
                ) { Text("Cancel") }
            }
        )
    }

    pendingDelete?.let { member ->
        ConfirmationDialog(
            title = "Remove ${member.name}?",
            message = "Existing transactions for ${member.name} will be safely reassigned to your primary profile.",
            confirmLabel = "Remove",
            onConfirm = {
                onDeleteMember(member)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
fun CategoriesManagerDialog(
    categories: List<Category>,
    onAddCategory: (name: String, type: TransactionType, iconKey: String, colorHex: Long) -> Unit,
    onDeleteCategory: (Category) -> Unit,
    onDismiss: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var showCreate by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Category?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Manage Categories") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryIconBadge(category = cat, size = 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    text = cat.type.name.lowercase().replaceFirstChar(Char::uppercase) +
                                        if (cat.isDefault) " • Default" else " • Custom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!cat.isDefault) {
                                IconButton(onClick = { pendingDelete = cat }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete custom category")
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showCreate = true },
                    border = BorderStroke(1.dp, spendlyColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Create Custom Category")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )

    if (showCreate) {
        CreateCategoryDialog(
            initialType = TransactionType.EXPENSE,
            onCreate = { n, t, icon, col ->
                onAddCategory(n, t, icon, col)
                showCreate = false
            },
            onDismiss = { showCreate = false }
        )
    }

    pendingDelete?.let { cat ->
        ConfirmationDialog(
            title = "Delete \"${cat.name}\"?",
            message = "Transactions in this category will be safely moved to Other.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteCategory(cat)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
fun SetPinDialog(
    onSavePin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Set 6-Digit App PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose an exact 6-digit PIN stored with PBKDF2-HMAC-SHA256 (120,000 iterations) + Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin1 = it; error = null } },
                    label = { Text("Enter 6-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin2 = it; error = null } },
                    label = { Text("Confirm 6-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin1.length != 6 -> error = "PIN must be exactly 6 numeric digits"
                        pin1.toSet().size == 1 -> error = "Avoid repeating the same digit 6 times"
                        pin1 != pin2 -> error = "PINs do not match"
                        else -> onSavePin(pin1)
                    }
                }
            ) { Text("Save 6-Digit PIN") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun BackupPassphraseDialog(
    title: String,
    subtitle: String,
    showReplaceOption: Boolean,
    onConfirm: (passphrase: String, replaceExisting: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var passphrase by remember { mutableStateOf("") }
    var replaceExisting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Passphrase (optional for plain JSON)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                if (showReplaceOption) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Overwrite existing data",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (replaceExisting) spendlyColors.expense else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "OFF (Recommended): Safe Merge — preserves existing records and skips duplicates",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = replaceExisting, onCheckedChange = { replaceExisting = it })
                    }
                    if (replaceExisting) {
                        Text(
                            text = "Warning: Overwrite mode permanently replaces all current device transactions, wallets, budgets, goals, EMIs, and bills with the contents of this backup file.",
                            style = MaterialTheme.typography.labelSmall,
                            color = spendlyColors.expense
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(passphrase, replaceExisting) }) {
                Text(
                    when {
                        !showReplaceOption -> "Continue"
                        replaceExisting -> "Overwrite & Restore"
                        else -> "Safe Merge Restore"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CsvImportPreviewDialog(
    rows: List<ParsedCsvRow>,
    members: List<FamilyMember>,
    currency: CurrencyOption,
    onToggleSelect: (Int) -> Unit,
    onToggleType: (Int) -> Unit,
    onConfirmImport: (targetMemberId: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var targetMemberId by remember(members) {
        mutableLongStateOf(members.firstOrNull()?.id ?: 1L)
    }
    val selectedCount = rows.count { it.selected && !it.isDuplicate }
    val duplicateCount = rows.count { it.isDuplicate }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Review CSV Import") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Found ${rows.size} rows ($duplicateCount duplicate entries automatically skipped). Tap a row to toggle selection or tap amount to switch type.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (members.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        members.take(3).forEach { m ->
                            FilterChip(
                                selected = m.id == targetMemberId,
                                onClick = { targetMemberId = m.id },
                                label = { Text(m.name) }
                            )
                        }
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(rows, key = { it.rowIndex }) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = row.selected && !row.isDuplicate,
                                enabled = !row.isDuplicate,
                                onCheckedChange = { onToggleSelect(row.rowIndex) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${DateUtils.formatCompactDate(row.dateEpochDay)} • ${row.paymentMethod.displayName}" +
                                        if (row.isDuplicate) " • Duplicate" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (row.isDuplicate) spendlyColors.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { if (!row.isDuplicate) onToggleType(row.rowIndex) }
                            ) {
                                Text(
                                    text = (if (row.type == TransactionType.INCOME) "+" else "-") +
                                        MoneyFormatter.format(row.amountMinor, currency),
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                    color = if (row.type == TransactionType.INCOME) spendlyColors.income else spendlyColors.expense
                                )
                            }
                        }
                        HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.5f))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmImport(targetMemberId) },
                enabled = selectedCount > 0
            ) {
                Text("Import $selectedCount")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun NotificationPreferencesDialog(
    prefs: NotificationPreferences,
    onSave: (NotificationPreferences) -> Unit,
    onDismiss: () -> Unit
) {
    var current by remember(prefs) { mutableStateOf(prefs) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Smart Alert Controls") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NotificationToggleRow("Budget Milestones (50 / 80 / 100%)", current.budgetMilestonesEnabled) {
                    current = current.copy(budgetMilestonesEnabled = it)
                }
                NotificationToggleRow("EMI Due Reminders", current.emiDueEnabled) {
                    current = current.copy(emiDueEnabled = it)
                }
                NotificationToggleRow("Subscription Renewal Alerts", current.subscriptionRenewalEnabled) {
                    current = current.copy(subscriptionRenewalEnabled = it)
                }
                NotificationToggleRow("Upcoming Bill Reminders", current.upcomingBillsEnabled) {
                    current = current.copy(upcomingBillsEnabled = it)
                }
                NotificationToggleRow("Low Wallet Balance Alerts", current.lowBalanceEnabled) {
                    current = current.copy(lowBalanceEnabled = it)
                }
                NotificationToggleRow("Daily Spending Summary", current.dailySummaryEnabled) {
                    current = current.copy(dailySummaryEnabled = it)
                }
                NotificationToggleRow("Unusual Transaction Alerts", current.unusualTransactionEnabled) {
                    current = current.copy(unusualTransactionEnabled = it)
                }
                NotificationToggleRow("Savings Goal Milestones", current.savingsMilestoneEnabled) {
                    current = current.copy(savingsMilestoneEnabled = it)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(current) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun NotificationToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun AboutSpendlyDialog(onDismiss: () -> Unit) {
    val spendlyColors = LocalSpendlyColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            SpendlyFullLogoCard(
                horizontalPadding = 14.dp,
                verticalPadding = 12.dp,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Version ${com.example.BuildConfig.VERSION_NAME} — Private, Direct-Access Personal & Family Finance Ecosystem",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = spendlyColors.mintGreen
                )
                Text(
                    text = "• Direct Access & Local-First Vault: Opens straight to your Dashboard with zero login, zero registration, and instant Room SQLite storage for wallets, EMIs, subscriptions, budgets, savings goals, and family profiles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "• Spendly AI & Receipt Scanner: Powered by Firebase AI Logic with App Check attestation. Supports bilingual (English / বাংলা) Q&A, smart entry, receipt photo scanning via Android Photo Picker, and Monthly Recaps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "• Optional On-Device Security: Optional 6-digit PIN (PBKDF2 120k + Android Keystore AES-256-GCM), strict Fingerprint-only BiometricPrompt (Face Unlock excluded), and configurable auto-lock timeout — all OFF by default unless you enable them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "• Play Protect Compliant: Zero SMS permissions, zero broad storage permissions, AES-256-GCM encrypted offline backups, HTTPS-only network policy, and zero ad SDKs or trackers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        }
    )
}
