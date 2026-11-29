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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.preferences.AppSettings
import com.example.data.security.FingerprintAuthManager
import com.example.domain.model.AccountMode
import com.example.domain.model.FingerprintAvailability
import com.example.domain.model.SyncPhase
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.viewmodel.SpendlyAuthSyncUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AccountProfileScreen(
    authState: SpendlyAuthSyncUiState,
    settings: AppSettings,
    onBack: () -> Unit,
    onContinueWithGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenChangePin: () -> Unit,
    onToggleFingerprint: (Boolean) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: ((Boolean, String) -> Unit) -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteConfirmText by remember { mutableStateOf("") }
    var deleteError by remember { mutableStateOf<String?>(null) }

    val profile = authState.profile
    val isCloudSignedIn = authState.accountMode == AccountMode.GOOGLE_SUPABASE && profile != null
    val formattedLastSync = remember(authState.syncStatus.lastSyncedAtMillis) {
        if (authState.syncStatus.lastSyncedAtMillis <= 0L) "Never synced yet"
        else DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(authState.syncStatus.lastSyncedAtMillis))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("account_profile_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("account_profile_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text("Account Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Google OAuth • Supabase Cloud Identity", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Identity Card
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isCloudSignedIn && profile!!.avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = profile.avatarUrl,
                            contentDescription = "Google profile picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(spendlyColors.secondarySurface)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(spendlyColors.primaryGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.AccountCircle,
                                contentDescription = "Profile avatar",
                                tint = spendlyColors.primaryGreen,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = profile?.fullName ?: "Local Offline Vault",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (profile?.emailVerified == true) {
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.Verified, contentDescription = "Verified email", tint = spendlyColors.primaryGreen, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            text = profile?.email ?: "Not linked to Google / Supabase",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!profile?.createdAtIso.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Joined: ${profile!!.createdAtIso.take(10)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = spendlyColors.goldAccent
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = spendlyColors.cardBorder)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isCloudSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (isCloudSignedIn) spendlyColors.primaryGreen else spendlyColors.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Sync Status: ${authState.syncStatus.phase.name.replace('_', ' ')}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text("Last sync: $formattedLastSync", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (authState.syncStatus.pendingUploadCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = spendlyColors.warning.copy(alpha = 0.16f)
                        ) {
                            Text(
                                "${authState.syncStatus.pendingUploadCount} pending",
                                style = MaterialTheme.typography.labelSmall,
                                color = spendlyColors.warning,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                if (isCloudSignedIn) {
                    SpendlyGradientButton(
                        text = if (authState.syncStatus.phase == SyncPhase.SYNCING) "Syncing..." else "Sync Now",
                        onClick = onSyncNow,
                        enabled = authState.syncStatus.phase != SyncPhase.SYNCING,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_sync_now_button")
                    )
                } else {
                    SpendlyGradientButton(
                        text = "Sign in with Google to Enable Cloud Sync",
                        onClick = onContinueWithGoogle,
                        enabled = !authState.isAuthBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_link_google_button")
                    )
                }
            }
        }

        // Security Quick Controls
        item {
            SpendlyCard {
                Text("Account Security", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onOpenChangePin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_change_pin_button")
                ) {
                    Icon(Icons.Rounded.Password, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Change 6-Digit PIN")
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = spendlyColors.primaryGreen)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Fingerprint Unlock", style = MaterialTheme.typography.titleSmall)
                            Text(
                                FingerprintAuthManager.statusDescription(authState.fingerprintAvailability),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = settings.biometricEnabled,
                        onCheckedChange = onToggleFingerprint,
                        enabled = authState.fingerprintAvailability == FingerprintAvailability.READY || settings.biometricEnabled
                    )
                }
            }
        }

        // Account Actions (Switch / Logout / Delete)
        item {
            SpendlyCard {
                Text("Account Management", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onContinueWithGoogle,
                    enabled = !authState.isAuthBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_switch_account_button")
                ) {
                    Icon(Icons.Rounded.SwitchAccount, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Switch Google Account")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showLogoutDialog = true },
                    enabled = !authState.isAuthBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Logout (Keeps Cloud Data Safe)")
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        deleteConfirmText = ""
                        deleteError = null
                        showDeleteDialog = true
                    },
                    enabled = !authState.isAuthBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = spendlyColors.expense),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_delete_account_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete Account Permanently")
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Logout of Spendly?") },
            text = { Text("Your cloud records remain safely stored in Supabase. Local records for this account stay encrypted in your isolated account vault. Your 6-digit PIN security remains active.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    }
                ) { Text("Logout") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Permanently Delete Account?") },
            text = {
                Column {
                    Text(
                        "This permanently deletes your Supabase cloud profile, synced financial tables, cloud backups, and local device records. This cannot be undone.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = deleteConfirmText,
                        onValueChange = { deleteConfirmText = it },
                        label = { Text("Type DELETE to confirm") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (deleteError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(deleteError!!, style = MaterialTheme.typography.labelSmall, color = spendlyColors.expense)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAccount { ok, msg ->
                            if (ok) showDeleteDialog = false else deleteError = msg
                        }
                    },
                    enabled = deleteConfirmText.trim().equals("DELETE", ignoreCase = false) && !authState.isAuthBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = spendlyColors.expense)
                ) {
                    if (authState.isAuthBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Delete Forever")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}
