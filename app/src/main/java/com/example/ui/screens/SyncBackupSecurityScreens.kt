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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.domain.model.AccountMode
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.CloudBackupRecord
import com.example.domain.model.FingerprintAvailability
import com.example.domain.model.SecurityCheckItem
import com.example.domain.model.SyncConflictRecord
import com.example.domain.model.SyncPhase
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.viewmodel.SpendlyAuthSyncUiState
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
fun SyncStatusScreen(
    authState: SpendlyAuthSyncUiState,
    onBack: () -> Unit,
    onSyncNow: () -> Unit,
    onContinueWithGoogle: () -> Unit,
    onResolveConflict: (conflictId: Long, keepCloud: Boolean) -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val sync = authState.syncStatus
    val isSyncing = sync.phase == SyncPhase.SYNCING

    val (phaseLabel, phaseColor, phaseIcon) = when (sync.phase) {
        SyncPhase.SYNCING -> Triple("Syncing with Cloud", spendlyColors.mintGreen, Icons.Rounded.CloudSync)
        SyncPhase.SUCCEEDED -> Triple("Up to Date", spendlyColors.primaryGreen, Icons.Rounded.CloudDone)
        SyncPhase.OFFLINE_QUEUED -> Triple("Offline — Queued", spendlyColors.warning, Icons.Rounded.CloudOff)
        SyncPhase.CONFLICT_DETECTED -> Triple("Conflict Needs Review", spendlyColors.warning, Icons.Rounded.Warning)
        SyncPhase.ERROR -> Triple("Sync Error", spendlyColors.expense, Icons.Rounded.ErrorOutline)
        SyncPhase.NOT_CONFIGURED -> Triple("Cloud Not Configured", MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.CloudOff)
        SyncPhase.IDLE -> Triple("Ready", spendlyColors.primaryGreen, Icons.Rounded.CloudDone)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sync_status_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Cloud Sync Status",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Hybrid Room + Supabase two-way synchronization",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SpendlyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = phaseColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, phaseColor.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = phaseIcon,
                            contentDescription = null,
                            tint = phaseColor,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(26.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = phaseColor
                        )
                        Text(
                            text = sync.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isSyncing) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = spendlyColors.primaryGreen,
                        trackColor = spendlyColors.cardBorder
                    )
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Last Verified Sync", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatEpochMillis(sync.lastSyncedAtMillis, "Never synced"),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Pending Queue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${sync.pendingUploadCount} change(s)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (sync.pendingUploadCount > 0) spendlyColors.warning else spendlyColors.primaryGreen
                        )
                    }
                }

                if (!sync.lastError.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = spendlyColors.expense.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, spendlyColors.expense.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = sync.lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = spendlyColors.expense,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                if (sync.isSignedInToCloud) {
                    SpendlyGradientButton(
                        text = if (isSyncing) "Syncing..." else "Sync Now",
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_status_manual_button")
                    )
                } else {
                    SpendlyGradientButton(
                        text = "Sign in with Google to Enable Cloud Sync",
                        onClick = onContinueWithGoogle,
                        enabled = !authState.isAuthBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_status_google_signin_button")
                    )
                }
            }
        }

        item {
            SpendlyCard {
                Text(
                    text = "Sync Architecture Guarantees",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "• Instant local writes in Room SQLite with automatic background & reconnect synchronization.\n" +
                        "• Stable per-record UUIDs prevent duplicate transactions across devices.\n" +
                        "• Soft-deletion tombstones propagate deletes reliably across reinstalls.\n" +
                        "• Sync status only reports success after verified HTTP 2xx cloud confirmation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (authState.conflicts.isNotEmpty()) {
            item {
                Text(
                    text = "Conflicts Requiring Review (${authState.conflicts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = spendlyColors.warning
                )
            }
            items(authState.conflicts, key = { it.id }) { conflict ->
                ConflictResolutionCard(
                    conflict = conflict,
                    onKeepLocal = { onResolveConflict(conflict.id, false) },
                    onKeepCloud = { onResolveConflict(conflict.id, true) }
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ConflictResolutionCard(
    conflict: SyncConflictRecord,
    onKeepLocal: () -> Unit,
    onKeepCloud: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    SpendlyCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Warning, contentDescription = null, tint = spendlyColors.warning)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${conflict.entityType.uppercase()} Conflict",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Detected ${formatEpochMillis(conflict.detectedAtMillis, "recently")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Local: ${conflict.localSummary}",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Cloud: ${conflict.cloudSummary}",
            style = MaterialTheme.typography.bodySmall,
            color = spendlyColors.mintGreen
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onKeepLocal,
                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                modifier = Modifier.weight(1f)
            ) {
                Text("Keep Local")
            }
            Button(
                onClick = onKeepCloud,
                modifier = Modifier.weight(1f)
            ) {
                Text("Keep Cloud")
            }
        }
    }
}

@Composable
fun BackupRestoreScreen(
    authState: SpendlyAuthSyncUiState,
    settings: AppSettings,
    onBack: () -> Unit,
    onToggleAutoCloudBackup: (Boolean) -> Unit,
    onRunManualCloudBackup: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onToggleAutoLocalBackup: (Boolean) -> Unit,
    onRunLocalSnapshotNow: () -> Unit,
    onExportLocalFileBackup: () -> Unit,
    onImportLocalFileBackup: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val isSignedIn = authState.accountMode == AccountMode.GOOGLE_SUPABASE && authState.profile != null
    var showRestoreCloudConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("backup_restore_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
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
                        text = "Verified encrypted cloud & local financial backups",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Encrypted Cloud Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Last cloud backup: ${formatEpochMillis(settings.lastCloudBackupAtMillis, "Not created yet")}",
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
                        Text("Automatic Daily Cloud Backup", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Uploads an integrity-checked snapshot daily when connected",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoCloudBackupEnabled,
                        onCheckedChange = onToggleAutoCloudBackup,
                        modifier = Modifier.testTag("backup_auto_cloud_switch")
                    )
                }

                if (!authState.lastBackupStatusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = authState.lastBackupStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = spendlyColors.mintGreen
                    )
                }

                if (authState.isBackupBusy) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Processing encrypted backup...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Spacer(Modifier.height(12.dp))
                SpendlyGradientButton(
                    text = "Back Up to Cloud Now",
                    onClick = onRunManualCloudBackup,
                    enabled = isSignedIn && !authState.isBackupBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_cloud_now_button")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showRestoreCloudConfirm = true },
                    enabled = isSignedIn && !authState.isBackupBusy,
                    border = BorderStroke(1.dp, spendlyColors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("restore_cloud_button")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Restore Latest Cloud Backup")
                }

                if (!isSignedIn) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Sign in with Google in Account Profile to unlock cross-device cloud backups. Local encrypted backups below work offline anytime.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Backup, contentDescription = null, tint = spendlyColors.goldAccent)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Local Encrypted Backups", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            text = "Retains last 5 local snapshots in private app storage",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoBackupEnabled,
                        onCheckedChange = onToggleAutoLocalBackup
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportLocalFileBackup,
                        border = BorderStroke(1.dp, spendlyColors.cardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export File")
                    }
                    OutlinedButton(
                        onClick = onImportLocalFileBackup,
                        border = BorderStroke(1.dp, spendlyColors.cardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore File")
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onRunLocalSnapshotNow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Private Device Snapshot Now")
                }
            }
        }

        if (authState.backupLogs.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Recent Cloud Backup History",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            items(authState.backupLogs.take(10), key = { it.backupId }) { log ->
                BackupLogRowCard(log = log)
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showRestoreCloudConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreCloudConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Restore Latest Cloud Backup?") },
            text = {
                Text(
                    "Spendly will download your latest verified cloud snapshot, validate its SHA-256 checksum and account ownership, and merge missing records safely."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreCloudConfirm = false
                        onRestoreFromCloud()
                    }
                ) { Text("Restore Now") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreCloudConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun BackupLogRowCard(log: CloudBackupRecord) {
    val spendlyColors = LocalSpendlyColors.current
    val ok = log.status.equals("SUCCESS", ignoreCase = true)
    SpendlyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (ok) spendlyColors.primaryGreen else spendlyColors.expense
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${if (log.isAutomatic) "Automatic" else "Manual"} Cloud Backup • ${log.status}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${formatEpochMillis(log.createdAtMillis, "")} • ${log.recordCount} records",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (log.payloadSha256.isNotBlank()) {
                    Text(
                        text = "SHA-256: ${log.payloadSha256.take(16)}…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecuritySettingsScreen(
    authState: SpendlyAuthSyncUiState,
    settings: AppSettings,
    onBack: () -> Unit,
    onChangePin: (currentPin: String, newPin: String, confirmPin: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onToggleFingerprint: (Boolean) -> Unit,
    onToggleAutoLockOnBackground: (Boolean) -> Unit,
    onSelectAutoLockTimeout: (AutoLockTimeout) -> Unit,
    onToggleSecureScreen: (Boolean) -> Unit,
    onLockNow: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var showChangePinDialog by remember { mutableStateOf(false) }

    val fpStatus = authState.fingerprintAvailability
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
                IconButton(onClick = onBack) {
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
                        text = "6-digit PIN, fingerprint-only unlock & Play Protect audit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Mandatory 6-Digit PIN & Fingerprint
        item {
            SpendlyCard {
                Text("Authentication Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Password, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mandatory 6-Digit PIN", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "PBKDF2-HMAC-SHA256 (120,000 iterations) wrapped with Android Keystore AES-256-GCM",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showChangePinDialog = true },
                        border = BorderStroke(1.dp, spendlyColors.cardBorder),
                        modifier = Modifier.testTag("security_change_pin_button")
                    ) {
                        Text("Change")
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

        // Auto-Lock Timeout & Privacy Screen
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LockClock, contentDescription = null, tint = spendlyColors.goldAccent)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic App Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Lock automatically when Spendly moves to background",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoLockOnBackground,
                        onCheckedChange = onToggleAutoLockOnBackground,
                        modifier = Modifier.testTag("security_autolock_switch")
                    )
                }

                if (settings.autoLockOnBackground) {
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

        // Security & Play Protect Audit Checklist
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = spendlyColors.primaryGreen)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Security & Play Protect Verification",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        items(authState.securityAuditItems) { check ->
            SecurityCheckRowCard(check = check)
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showChangePinDialog) {
        ChangeSixDigitPinDialog(
            onSubmit = { curr, newPin, confirm, cb ->
                onChangePin(curr, newPin, confirm, cb)
            },
            onDismiss = { showChangePinDialog = false }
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
