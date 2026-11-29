package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppSettings
import com.example.data.security.FingerprintAuthManager
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.FingerprintAvailability
import com.example.domain.model.SecurityCheckItem
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.viewmodel.SpendlySecurityUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun formatEpochMillis(millis: Long, emptyText: String): String {
    if (millis <= 0L) return emptyText
    return DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(millis))
}

@Composable
fun LocalBackupRestoreScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onToggleAutoLocalBackup: (Boolean) -> Unit,
    onRunLocalSnapshotNow: () -> Unit,
    onExportLocalFileBackup: () -> Unit,
    onImportLocalFileBackup: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("backup_restore_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("backup_restore_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Local Backup & Restore",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "AES-256-GCM encrypted offline backups — zero account required",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Backup, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Encrypted Device Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Last local backup: ${formatEpochMillis(settings.lastBackupAtMillis, "None yet")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic Local Snapshots", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Retains last 5 encrypted snapshots inside private app storage",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoBackupEnabled,
                        onCheckedChange = onToggleAutoLocalBackup,
                        modifier = Modifier.testTag("backup_auto_local_switch")
                    )
                }
                Spacer(Modifier.height(14.dp))
                SpendlyGradientButton(
                    text = "Export Encrypted Backup File",
                    onClick = onExportLocalFileBackup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_export_file_button")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onImportLocalFileBackup,
                    border = BorderStroke(1.dp, spendlyColors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_import_file_button")
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Restore From Backup File")
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onRunLocalSnapshotNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_snapshot_now_button")
                ) {
                    Text("Save Private Device Snapshot Now")
                }
            }
        }

        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = spendlyColors.mintGreen, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("100% Local-First Data Ownership", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "All transactions, wallets, EMIs, subscriptions, savings goals, budgets, and family profiles stay privately on your Android device in Room SQLite. Export a passphrase-encrypted .spendly file anytime to move data to a new phone without creating an account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecuritySettingsScreen(
    securityState: SpendlySecurityUiState,
    settings: AppSettings,
    onBack: () -> Unit,
    onEnablePin: (pin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onChangePin: (currentPin: String, newPin: String, confirmPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onDisablePin: (currentPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onToggleFingerprint: (Boolean) -> Unit,
    onToggleAutoLockOnBackground: (Boolean) -> Unit,
    onSelectAutoLockTimeout: (AutoLockTimeout) -> Unit,
    onToggleSecureScreen: (Boolean) -> Unit,
    onLockNow: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var showEnablePinDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showDisablePinDialog by remember { mutableStateOf(false) }

    val fpStatus = securityState.fingerprintAvailability
    val fpReady = fpStatus == FingerprintAvailability.READY

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("security_settings_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("security_settings_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Security Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Optional App Lock, 6-digit PIN & Fingerprint-only unlock (OFF by default)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Optional App Lock (6-Digit PIN & Fingerprint-Only)
        item {
            SpendlyCard {
                Text("Optional App Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Password, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("6-Digit PIN Lock", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (settings.pinLockEnabled) {
                                "Active • PBKDF2-HMAC-SHA256 (120k) + Android Keystore"
                            } else {
                                "OFF by default • Spendly opens directly to your Dashboard"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.pinLockEnabled,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable) showEnablePinDialog = true else showDisablePinDialog = true
                        },
                        modifier = Modifier.testTag("security_pin_toggle")
                    )
                }

                if (settings.pinLockEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showChangePinDialog = true },
                            border = BorderStroke(1.dp, spendlyColors.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("security_change_pin_button")
                        ) {
                            Text("Change PIN")
                        }
                        OutlinedButton(
                            onClick = { showDisablePinDialog = true },
                            border = BorderStroke(1.dp, spendlyColors.expense.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("security_disable_pin_button")
                        ) {
                            Text("Turn Off PIN", color = spendlyColors.expense)
                        }
                    }

                    HorizontalDivider(
                        color = spendlyColors.cardBorder.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = spendlyColors.mintGreen)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fingerprint Unlock (Fingerprint-Only)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = FingerprintAuthManager.statusDescription(fpStatus) + " Face Unlock is strictly disabled.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.biometricEnabled && fpReady,
                            enabled = fpReady,
                            onCheckedChange = onToggleFingerprint,
                            modifier = Modifier.testTag("security_fingerprint_switch")
                        )
                    }
                }
            }
        }

        // Auto-Lock Timeout & Privacy Screen
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LockClock, contentDescription = null, tint = spendlyColors.goldAccent)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic App Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (settings.pinLockEnabled) {
                                "Lock automatically when Spendly moves to background"
                            } else {
                                "Enable 6-Digit PIN Lock above to configure background auto-lock"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.pinLockEnabled && settings.autoLockOnBackground,
                        enabled = settings.pinLockEnabled,
                        onCheckedChange = onToggleAutoLockOnBackground,
                        modifier = Modifier.testTag("security_autolock_switch")
                    )
                }

                if (settings.pinLockEnabled && settings.autoLockOnBackground) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Auto-Lock Timeout",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AutoLockTimeout.entries.forEach { option ->
                            val selected = settings.autoLockTimeout == option
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectAutoLockTimeout(option) },
                                label = { Text(option.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = spendlyColors.primaryGreen.copy(alpha = 0.2f),
                                    selectedLabelColor = spendlyColors.mintGreen
                                ),
                                modifier = Modifier.testTag("autolock_timeout_${option.name.lowercase()}")
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = spendlyColors.cardBorder.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Privacy Screen (FLAG_SECURE)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Hides financial data in Recent Apps switcher and blocks screenshots",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.secureScreenEnabled,
                        onCheckedChange = onToggleSecureScreen,
                        modifier = Modifier.testTag("security_flag_secure_switch")
                    )
                }

                if (settings.pinLockEnabled) {
                    Spacer(Modifier.height(12.dp))
                    SpendlyGradientButton(
                        text = "Lock Spendly Now",
                        onClick = onLockNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_lock_now_button")
                    )
                }
            }
        }

        // Security & Play Protect Audit Checklist
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = spendlyColors.primaryGreen)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Security & Privacy Verification",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        items(securityState.securityAuditItems) { check ->
            SecurityCheckRowCard(check = check)
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showEnablePinDialog) {
        SetPinDialog(
            onSavePin = { newPin ->
                onEnablePin(newPin) { ok, _ ->
                    if (ok) showEnablePinDialog = false
                }
            },
            onDismiss = { showEnablePinDialog = false }
        )
    }

    if (showChangePinDialog) {
        ChangeSixDigitPinDialog(
            onSubmit = { curr, newPin, confirm, cb ->
                onChangePin(curr, newPin, confirm, cb)
            },
            onDismiss = { showChangePinDialog = false }
        )
    }

    if (showDisablePinDialog) {
        DisablePinConfirmDialog(
            onConfirmDisable = { currPin, cb ->
                onDisablePin(currPin, cb)
            },
            onDismiss = { showDisablePinDialog = false }
        )
    }
}

@Composable
private fun SecurityCheckRowCard(check: SecurityCheckItem) {
    val spendlyColors = LocalSpendlyColors.current
    SpendlyCard {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = if (check.passed) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (check.passed) spendlyColors.primaryGreen else spendlyColors.warning,
                modifier = Modifier.padding(top = 2.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = check.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = check.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ChangeSixDigitPinDialog(
    onSubmit: (currentPin: String, newPin: String, confirmNewPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = spendlyColors.primaryGreen)
                Spacer(Modifier.width(8.dp))
                Text("Change 6-Digit PIN")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Verify your current PIN and choose a new 6-digit numeric PIN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { currentPin = it; errorMessage = null } },
                    label = { Text("Current PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { newPin = it; errorMessage = null } },
                    label = { Text("New 6-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { confirmPin = it; errorMessage = null } },
                    label = { Text("Confirm New 6-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPin.length != 6) {
                        errorMessage = "New PIN must be exactly 6 digits."
                        return@Button
                    }
                    if (newPin != confirmPin) {
                        errorMessage = "New PIN confirmation does not match."
                        return@Button
                    }
                    onSubmit(currentPin, newPin, confirmPin) { ok, msg ->
                        if (ok) onDismiss() else errorMessage = msg
                    }
                }
            ) {
                Text("Update PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DisablePinConfirmDialog(
    onConfirmDisable: (currentPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var currentPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = spendlyColors.expense)
                Spacer(Modifier.width(8.dp))
                Text("Turn Off App Lock?")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter your current PIN to turn off App Lock & Fingerprint unlock. Spendly will open directly to your Dashboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { currentPin = it; errorMessage = null } },
                    label = { Text("Current PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (currentPin.length < 4) {
                        errorMessage = "Enter your current PIN."
                        return@Button
                    }
                    onConfirmDisable(currentPin) { ok, msg ->
                        if (ok) onDismiss() else errorMessage = msg
                    }
                }
            ) {
                Text("Turn Off")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
