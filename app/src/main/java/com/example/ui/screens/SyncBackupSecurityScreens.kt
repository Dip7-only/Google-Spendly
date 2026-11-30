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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.History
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.viewmodel.SpendlySecurityUiState
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun formatEpochMillis(millis: Long, emptyText: String): String {
    if (millis <= 0L) return emptyText
    return DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(millis))
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}

@Composable
fun LocalBackupRestoreScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onToggleAutoLocalBackup: (Boolean) -> Unit,
    onRunLocalSnapshotNow: () -> Unit,
    onExportLocalFileBackup: () -> Unit,
    onImportLocalFileBackup: () -> Unit,
    onListLocalSnapshots: suspend () -> List<File> = { emptyList() },
    onRestoreLocalSnapshot: (File, Boolean) -> Unit = { _, _ -> }
) {
    val spendlyColors = LocalSpendlyColors.current
    var snapshots by remember { mutableStateOf<List<File>>(emptyList()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var pendingRestoreSnapshot by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(refreshTick, settings.lastBackupAtMillis) {
        snapshots = onListLocalSnapshots()
    }

    val statusColor = when (settings.lastBackupStatus.uppercase(Locale.US)) {
        "SUCCESS" -> spendlyColors.primaryGreen
        "FAILED" -> spendlyColors.expense
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when (settings.lastBackupStatus.uppercase(Locale.US)) {
        "SUCCESS" -> "Last Backup: Success"
        "FAILED" -> "Last Backup: Failed"
        else -> "Not Created Yet"
    }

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
                        text = "Backup & Restore",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Manual encrypted backups, local snapshots & safe-merge restore",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Backup Status & Actions Card
        item {
            SpendlyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Backup, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Backup Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Last backup: ${formatEpochMillis(settings.lastBackupAtMillis, "None yet")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (settings.lastBackupStatus.equals("FAILED", ignoreCase = true)) {
                                    Icons.Rounded.ErrorOutline
                                } else {
                                    Icons.Rounded.CheckCircle
                                },
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                if (settings.lastBackupMessage.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = settings.lastBackupMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (settings.lastBackupStatus.equals("FAILED", ignoreCase = true)) {
                            spendlyColors.expense
                        } else {
                            spendlyColors.mintGreen
                        }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic Local Snapshots", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Retains the last 5 JSON snapshots inside private app storage (not synced to cloud)",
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
                    text = "Export Encrypted Backup (.spendly)",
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
                    onClick = {
                        onRunLocalSnapshotNow()
                        refreshTick++
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_snapshot_now_button")
                ) {
                    Text("Save Private Device Snapshot Now")
                }
            }
        }

        // Saved Device Snapshots Card
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = spendlyColors.goldAccent)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Saved Device Snapshots", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${snapshots.size} local snapshot(s) in private app storage",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (snapshots.isEmpty()) {
                    Text(
                        text = "No private snapshots saved yet. Tap \"Save Private Device Snapshot Now\" above to create a quick restore point on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    snapshots.forEachIndexed { idx, file ->
                        if (idx > 0) {
                            HorizontalDivider(
                                color = spendlyColors.cardBorder.copy(alpha = 0.5f),
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = formatEpochMillis(file.lastModified(), file.name),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${file.name} • ${formatFileSize(file.length())}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { pendingRestoreSnapshot = file },
                                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("backup_restore_snapshot_$idx")
                            ) {
                                Text("Merge")
                            }
                        }
                    }
                }
            }
        }

        // Safe Merge & Ownership Info
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = spendlyColors.mintGreen, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Safe-Merge Restore & Encryption", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Restoring a backup defaults to Safe Merge mode: existing records are preserved and duplicate transactions, wallets, transfers, budgets, goals, EMIs, subscriptions, bills, and debts are skipped automatically. Passphrase-protected .spendly files use AES-256-GCM with PBKDF2-HMAC-SHA256 (100,000 iterations). Blank-passphrase exports and private device snapshots are stored as plain JSON.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    pendingRestoreSnapshot?.let { snapshotFile ->
        ConfirmationDialog(
            title = "Restore Snapshot (Safe Merge)?",
            message = "This will merge records from ${formatEpochMillis(snapshotFile.lastModified(), snapshotFile.name)} into your current database while skipping duplicates and preserving your existing data.",
            confirmLabel = "Safe Merge",
            onConfirm = {
                val target = snapshotFile
                pendingRestoreSnapshot = null
                onRestoreLocalSnapshot(target, false)
            },
            onDismiss = { pendingRestoreSnapshot = null }
        )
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
    onLockNow: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var showEnablePinDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showDisablePinDialog by remember { mutableStateOf(false) }

    val fpStatus = securityState.fingerprintAvailability
    val fpReady = fpStatus == FingerprintAvailability.READY
    val passedAuditCount = securityState.securityAuditItems.count { it.passed }
    val totalAuditCount = securityState.securityAuditItems.size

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
                        text = "Security Center",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "6-digit PIN Lock, Fingerprint-only unlock, Auto-Lock & Keystore protection",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Live Security Protection Status Banner
        item {
            val shieldColor = if (settings.pinLockEnabled) spendlyColors.primaryGreen else spendlyColors.goldAccent
            SpendlyCard(modifier = Modifier.testTag("security_status_banner")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = shieldColor,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (settings.pinLockEnabled) "App Lock Protection Active" else "Standard Direct Access",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (settings.pinLockEnabled) {
                                "6-Digit PIN ON • Fingerprint ${if (settings.biometricEnabled && fpReady) "ON" else "OFF"} • Auto-Lock ${if (settings.autoLockOnBackground) settings.autoLockTimeout.label else "OFF"}"
                            } else {
                                "App Lock is OFF by default so SPENDLY opens directly to your Dashboard. Enable 6-Digit PIN below if you share this device."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = spendlyColors.primaryGreen.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Keystore AES-256-GCM",
                            style = MaterialTheme.typography.labelSmall,
                            color = spendlyColors.mintGreen,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = shieldColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, shieldColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "$passedAuditCount/$totalAuditCount Checks Passed",
                            style = MaterialTheme.typography.labelSmall,
                            color = shieldColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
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

                if (settings.pinLockEnabled) {
                    Spacer(Modifier.height(14.dp))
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
