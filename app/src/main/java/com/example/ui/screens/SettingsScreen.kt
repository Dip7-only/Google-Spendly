package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.model.AccountMode
import com.example.domain.model.AiLanguage
import com.example.domain.model.AppLanguage
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FamilyMember
import com.example.domain.model.NotificationPreferences
import com.example.domain.model.ThemePreference
import com.example.domain.model.TransactionType
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyFullLogoCard
import com.example.ui.components.SpendlyHeaderBrandPill
import com.example.ui.components.SpendlySymbolBadge
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.viewmodel.SpendlyAuthSyncUiState
import com.example.ui.viewmodel.SpendlyUiState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: SpendlyUiState,
    authState: SpendlyAuthSyncUiState = SpendlyAuthSyncUiState(),
    onOpenAccountProfile: () -> Unit = {},
    onOpenSyncStatus: () -> Unit = {},
    onOpenBackupRestore: () -> Unit = {},
    onOpenSecuritySettings: () -> Unit = {},
    onOpenPermissionManager: () -> Unit = {},
    onOpenAppUpdates: () -> Unit = {},
    appUpdateSubtitle: String = "v4.0.0 • Check official GitHub Releases",
    onSetCurrency: (CurrencyOption) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit = {},
    onSetDefaultMonthlyBudget: (Long) -> Unit,
    onSetBudgetAlertThreshold: (Int) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetNotificationPreferences: (NotificationPreferences) -> Unit = {},
    onSetAiEnabled: (Boolean) -> Unit = {},
    onSetAiConsentGranted: (Boolean) -> Unit = {},
    onSetAiLanguage: (AiLanguage) -> Unit = {},
    onClearAiCache: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenAutoTrack: () -> Unit = {},
    onAddMember: (String, String, Long) -> Unit,
    onUpdateMember: (FamilyMember) -> Unit,
    onDeleteMember: (FamilyMember) -> Unit,
    onAddCategory: (String, TransactionType, String, Long) -> Unit,
    onDeleteCategory: (Category) -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onSetBiometricEnabled: (Boolean) -> Unit,
    onSetAutoLockOnBackground: (Boolean) -> Unit = {},
    onSetSecureScreenEnabled: (Boolean) -> Unit = {},
    onLockNow: () -> Unit,
    onSetAutoBackupEnabled: (Boolean) -> Unit = {},
    onTriggerAutoBackupNow: () -> Unit = {},
    onCreateBackupContent: suspend (String) -> Result<String>,
    onRestoreBackupContent: (String, String, Boolean) -> Unit,
    onStartCsvImport: (String) -> Unit,
    onConfirmCsvImport: (Long) -> Unit,
    onToggleCsvRow: (Int) -> Unit,
    onToggleCsvType: (Int) -> Unit,
    onDismissCsvImport: () -> Unit,
    onBuildAllCsv: () -> String,
    onClearAllData: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = state.settings
    val spendlyColors = LocalSpendlyColors.current
    val primaryMember = state.members.firstOrNull { it.isDefault } ?: state.members.firstOrNull()

    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAppLanguageDialog by remember { mutableStateOf(false) }
    var showNotificationPrefsDialog by remember { mutableStateOf(false) }
    var showAiLanguageDialog by remember { mutableStateOf(false) }
    var showBudgetSettingDialog by remember { mutableStateOf(false) }
    var showFamilyDialog by remember { mutableStateOf(false) }
    var showCategoriesDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showDisablePinConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var clearDataStep by remember { mutableIntStateOf(0) }

    var pendingBackupPassphrase by remember { mutableStateOf<String?>(null) }
    var showBackupPassphraseDialog by remember { mutableStateOf(false) }
    var pendingRestoreText by remember { mutableStateOf<String?>(null) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetNotificationsEnabled(granted)
        if (!granted) {
            onMessage("Notification permission denied. In-app budget alerts remain active.")
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pass = pendingBackupPassphrase ?: ""
        pendingBackupPassphrase = null
        if (uri != null) {
            scope.launch {
                val res = onCreateBackupContent(pass)
                res.onSuccess { text ->
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(text.toByteArray(Charsets.UTF_8))
                        }
                    }.onSuccess {
                        onMessage("Backup saved successfully")
                    }.onFailure {
                        onMessage("Failed to write backup file")
                    }
                }.onFailure {
                    onMessage("Backup failed: ${it.localizedMessage}")
                }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { content ->
                if (!content.isNullOrBlank()) {
                    pendingRestoreText = content
                } else {
                    onMessage("Backup file is empty")
                }
            }.onFailure {
                onMessage("Could not read backup file")
            }
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    onStartCsvImport(text)
                } else {
                    onMessage("Selected CSV file is empty")
                }
            }.onFailure {
                onMessage("Could not open CSV file")
            }
        }
    }

    val exportAllCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onBuildAllCsv().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onMessage("All transactions exported to CSV")
            }.onFailure {
                onMessage("Failed to export CSV")
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Profile & Settings",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        SpendlyHeaderBrandPill(symbolSize = 22.dp, wordmarkHeight = 12.dp)
                    }
                    Text(
                        text = "Manage user profile, currency, security & offline backups",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // User Profile Header Card
            item {
                val isGoogleSignedIn = authState.accountMode == AccountMode.GOOGLE_SUPABASE && authState.profile != null
                SpendlyCard(
                    onClick = onOpenAccountProfile,
                    modifier = Modifier.testTag("settings_account_header_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (primaryMember != null) {
                            MemberAvatar(member = primaryMember, size = 54.dp)
                        } else {
                            SpendlySymbolBadge(
                                containerSize = 54.dp,
                                symbolPadding = 9.dp,
                                cornerRadius = 16.dp
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = authState.profile?.fullName ?: primaryMember?.name ?: "Spendly User",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = authState.profile?.email
                                    ?: "${primaryMember?.relationship ?: "Primary"} • ${state.members.size} profile(s) • ${state.allTransactions.size} entries",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = spendlyColors.secondarySurface,
                                    border = BorderStroke(1.dp, spendlyColors.cardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SpendlySymbolBadge(
                                            containerSize = 18.dp,
                                            showContainer = false
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (isGoogleSignedIn) "Google Cloud Sync Active" else "Local Offline Vault",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = spendlyColors.mintGreen
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenAccountProfile,
                            border = BorderStroke(1.dp, spendlyColors.cardBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Account")
                        }
                    }
                }
            }

            // SPENDLY 4.0 Account, Cloud Sync, Security & Permissions Hub
            item {
                val pendingSync = authState.syncStatus.pendingUploadCount
                val conflictsCount = authState.conflicts.size
                SettingsSectionCard(title = "Account, Cloud & Security Center") {
                    SettingsActionRow(
                        icon = Icons.Rounded.AccountCircle,
                        title = "Account Profile",
                        subtitle = if (authState.profile != null) {
                            "${authState.profile.email} • Switch account, logout & account control"
                        } else {
                            "Sign in with Google for cross-device Supabase sync & cloud backup"
                        },
                        onClick = onOpenAccountProfile,
                        testTag = "setting_account_profile"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.CloudSync,
                        title = "Cloud Sync Status",
                        subtitle = when {
                            conflictsCount > 0 -> "$conflictsCount sync conflict(s) awaiting review"
                            pendingSync > 0 -> "$pendingSync change(s) queued • ${authState.syncStatus.statusMessage}"
                            else -> authState.syncStatus.statusMessage
                        },
                        onClick = onOpenSyncStatus,
                        testTag = "setting_sync_status"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Backup,
                        title = "Cloud & Local Backup Center",
                        subtitle = "Encrypted cloud snapshots, restore after reinstall & history",
                        onClick = onOpenBackupRestore,
                        testTag = "setting_backup_center"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Security,
                        title = "Security Settings (6-Digit PIN & Fingerprint)",
                        subtitle = "Auto-lock timeout (${settings.autoLockTimeout.label}), fingerprint-only unlock & Play Protect audit",
                        onClick = onOpenSecuritySettings,
                        testTag = "setting_security_center"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.AdminPanelSettings,
                        title = "Permission Manager",
                        subtitle = "Inspect real Android permission statuses & privacy guarantees",
                        onClick = onOpenPermissionManager,
                        testTag = "setting_permission_manager"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.SystemUpdate,
                        title = "App Updates",
                        subtitle = appUpdateSubtitle,
                        onClick = onOpenAppUpdates,
                        testTag = "setting_app_updates"
                    )
                }
            }

            // Preferences
            item {
                SettingsSectionCard(title = "Preferences") {
                    SettingsActionRow(
                        icon = Icons.Rounded.CurrencyRupee,
                        title = "Currency",
                        subtitle = settings.currency.label,
                        onClick = { showCurrencyDialog = true },
                        testTag = "setting_currency"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Palette,
                        title = "Theme Settings",
                        subtitle = settings.theme.label,
                        onClick = { showThemeDialog = true },
                        testTag = "setting_theme"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Translate,
                        title = "App Language",
                        subtitle = settings.appLanguage.label,
                        onClick = { showAppLanguageDialog = true },
                        testTag = "setting_app_language"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Automatic Expense Tracking",
                        subtitle = if (settings.autoTrackingEnabled) {
                            "Active • ${state.pendingAutoTransactions.size} pending review"
                        } else {
                            "Opt-in payment alert listener & SMS parser"
                        },
                        onClick = onOpenAutoTrack,
                        testTag = "setting_auto_track"
                    )
                }
            }

            // Family & Categories
            item {
                SettingsSectionCard(title = "Personal & Family Setup") {
                    SettingsActionRow(
                        icon = Icons.Rounded.Group,
                        title = "Family Members",
                        subtitle = "${state.members.size} profile(s) configured locally",
                        onClick = { showFamilyDialog = true },
                        testTag = "setting_family_members"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Category,
                        title = "Categories",
                        subtitle = "${state.categories.size} expense & income categories",
                        onClick = { showCategoriesDialog = true },
                        testTag = "setting_categories"
                    )
                }
            }

            // Budgets & Alerts
            item {
                SettingsSectionCard(title = "Budgets & Alerts") {
                    SettingsActionRow(
                        icon = Icons.Rounded.Savings,
                        title = "Default Monthly Budget",
                        subtitle = if (settings.defaultMonthlyBudgetMinor > 0L) {
                            "${MoneyFormatter.format(settings.defaultMonthlyBudgetMinor, settings.currency)} • Alert at ${settings.budgetAlertThresholdPercent}%"
                        } else {
                            "Not set • Alert at ${settings.budgetAlertThresholdPercent}%"
                        },
                        onClick = { showBudgetSettingDialog = true }
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = spendlyColors.primaryGreen
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Budget Limit Notifications", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Warn when approaching or exceeding budgets",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.notificationsEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@Switch
                                    }
                                }
                                onSetNotificationsEnabled(enabled)
                            }
                        )
                    }
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Alert Categories (8 Controls)",
                        subtitle = "Budget 50/80/100%, EMI, Subscriptions, Bills, Low Balance & Insights",
                        onClick = { showNotificationPrefsDialog = true },
                        testTag = "setting_notification_prefs"
                    )
                }
            }

            // Security & Privacy
            item {
                SettingsSectionCard(title = "Security & Privacy") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSecuritySettings() }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = spendlyColors.primaryGreen)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mandatory 6-Digit PIN Lock", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (settings.pinLockEnabled) "Active (PBKDF2 120k + Keystore + brute-force lockout)" else "Required — tap to set your 6-digit PIN",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (settings.pinLockEnabled) {
                        HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                        SettingsActionRow(
                            icon = Icons.Rounded.Lock,
                            title = "Change 6-Digit PIN & Auto-Lock Timeout",
                            subtitle = "Timeout: ${settings.autoLockTimeout.label}",
                            onClick = onOpenSecuritySettings,
                            testTag = "setting_change_pin"
                        )
                        HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                        SettingsActionRow(
                            icon = Icons.Rounded.Shield,
                            title = "Lock Spendly Now",
                            subtitle = "Immediately return to 6-Digit PIN / Fingerprint lock screen",
                            onClick = onLockNow,
                            testTag = "setting_lock_now"
                        )
                        HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = spendlyColors.primaryGreen)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Fingerprint Unlock (Fingerprint-Only)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Hardware fingerprint sensor only (Face Unlock strictly excluded)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.biometricEnabled,
                                onCheckedChange = onSetBiometricEnabled
                            )
                        }
                        HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = spendlyColors.goldAccent)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Lock on Background", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Lock automatically whenever you leave Spendly",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.autoLockOnBackground,
                                onCheckedChange = onSetAutoLockOnBackground
                            )
                        }
                    }

                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = spendlyColors.goldAccent)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Privacy Screen (Block Screenshots)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Hides balances in app switcher and blocks screen capture",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.secureScreenEnabled,
                            onCheckedChange = onSetSecureScreenEnabled,
                            modifier = Modifier.testTag("setting_secure_screen_switch")
                        )
                    }
                }
            }

            // Spendly AI & Privacy Controls
            item {
                SettingsSectionCard(title = "Spendly AI & Privacy Controls") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = spendlyColors.mintGreen
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Spendly AI Assistant", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (settings.aiEnabled) {
                                    "AI chat, insights, planner & smart entry active"
                                } else {
                                    "Paused — all offline expense tracking still works"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.aiEnabled,
                            onCheckedChange = onSetAiEnabled,
                            modifier = Modifier.testTag("setting_ai_enabled_switch")
                        )
                    }

                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = spendlyColors.primaryGreen
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AI Financial Summary Consent", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Send anonymized monthly totals & categories only (never PINs or bank passwords)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.aiConsentGranted,
                            onCheckedChange = onSetAiConsentGranted,
                            modifier = Modifier.testTag("setting_ai_consent_switch")
                        )
                    }

                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Translate,
                        title = "AI Response Language",
                        subtitle = settings.aiLanguage.label,
                        onClick = { showAiLanguageDialog = true },
                        testTag = "setting_ai_language"
                    )

                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Open Spendly AI Hub",
                        subtitle = "Chat, Insights, Budget Plan & Savings Coach",
                        onClick = onOpenAiAssistant,
                        testTag = "setting_open_ai_hub"
                    )

                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.CleaningServices,
                        title = "Clear AI Session & Cache",
                        subtitle = "Erase in-memory AI chat messages and cached summaries",
                        onClick = {
                            onClearAiCache()
                            onMessage("AI session history cleared")
                        },
                        testTag = "setting_clear_ai_cache"
                    )
                }
            }

            // Backup, Restore & CSV
            item {
                val backupStatus = if (settings.lastBackupAtMillis > 0L) {
                    val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                    "Last backup: ${fmt.format(Date(settings.lastBackupAtMillis))}"
                } else {
                    "No backup created yet"
                }

                SettingsSectionCard(title = "Data Backup & Restore") {
                    SettingsActionRow(
                        icon = Icons.Rounded.Backup,
                        title = "Create Database Backup",
                        subtitle = backupStatus,
                        onClick = { showBackupPassphraseDialog = true },
                        testTag = "setting_create_backup"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Restore,
                        title = "Restore Backup",
                        subtitle = "Restore from a .spendly or JSON backup file",
                        onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                        testTag = "setting_restore_backup"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.FileUpload,
                        title = "Import CSV Statement",
                        subtitle = "Import Google Pay / PhonePe / Paytm / Bank CSV with duplicate prevention",
                        onClick = { importCsvLauncher.launch(arrayOf("text/*", "application/csv", "*/*")) },
                        testTag = "setting_import_csv"
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.TableChart,
                        title = "Export All Data to CSV",
                        subtitle = "${state.allTransactions.size} transactions ready to export",
                        onClick = {
                            exportAllCsvLauncher.launch("SPENDLY_All_Transactions.csv")
                        }
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, tint = spendlyColors.goldAccent)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Automatic Local Backup", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Keeps last 5 daily local snapshots in private app storage",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoBackupEnabled,
                            onCheckedChange = onSetAutoBackupEnabled
                        )
                    }
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Backup,
                        title = "Run Local Snapshot Now",
                        subtitle = "Save an instant v3 backup copy inside device storage",
                        onClick = onTriggerAutoBackupNow
                    )
                }
            }

            // App Information & Clear Data
            item {
                SettingsSectionCard(title = "App Information & Data Control") {
                    SpendlyFullLogoCard(
                        horizontalPadding = 16.dp,
                        verticalPadding = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Info,
                        title = "About Spendly",
                        subtitle = "v4.0.0 • Track • Plan • Save • Cloud-Synced Finance Ecosystem",
                        onClick = { showAboutDialog = true }
                    )
                    HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                    SettingsActionRow(
                        icon = Icons.Rounded.DeleteForever,
                        title = "Clear All Data",
                        subtitle = "Permanently erase all transactions, budgets, and custom profiles",
                        isDestructive = true,
                        onClick = { clearDataStep = 1 }
                    )
                }
            }
        }
    }

    if (showCurrencyDialog) {
        AlertDialog(
            onDismissRequest = { showCurrencyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Select Currency") },
            text = {
                Column {
                    CurrencyOption.entries.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetCurrency(opt)
                                    showCurrencyDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = opt == settings.currency, onClick = {
                                onSetCurrency(opt)
                                showCurrencyDialog = false
                            })
                            Spacer(Modifier.width(8.dp))
                            Text(opt.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCurrencyDialog = false }) { Text("Close") } }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Theme Settings") },
            text = {
                Column {
                    ThemePreference.entries.forEach { pref ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetTheme(pref)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = pref == settings.theme, onClick = {
                                onSetTheme(pref)
                                showThemeDialog = false
                            })
                            Spacer(Modifier.width(8.dp))
                            Text(pref.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Close") } }
        )
    }

    if (showAppLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showAppLanguageDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("App Language") },
            text = {
                Column {
                    AppLanguage.entries.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetAppLanguage(lang)
                                    showAppLanguageDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = lang == settings.appLanguage, onClick = {
                                onSetAppLanguage(lang)
                                showAppLanguageDialog = false
                            })
                            Spacer(Modifier.width(8.dp))
                            Text(lang.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAppLanguageDialog = false }) { Text("Close") } }
        )
    }

    if (showNotificationPrefsDialog) {
        NotificationPreferencesDialog(
            prefs = settings.notificationPreferences,
            onSave = { updated ->
                onSetNotificationPreferences(updated)
                showNotificationPrefsDialog = false
            },
            onDismiss = { showNotificationPrefsDialog = false }
        )
    }

    if (showAiLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showAiLanguageDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Spendly AI Language") },
            text = {
                Column {
                    AiLanguage.entries.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetAiLanguage(lang)
                                    showAiLanguageDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = lang == settings.aiLanguage, onClick = {
                                onSetAiLanguage(lang)
                                showAiLanguageDialog = false
                            })
                            Spacer(Modifier.width(8.dp))
                            Text(lang.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAiLanguageDialog = false }) { Text("Close") } }
        )
    }

    if (showBudgetSettingDialog) {
        var budgetText by remember {
            mutableStateOf(
                if (settings.defaultMonthlyBudgetMinor > 0L) {
                    MoneyFormatter.formatEditableAmount(settings.defaultMonthlyBudgetMinor)
                } else ""
            )
        }
        var threshold by remember { mutableIntStateOf(settings.budgetAlertThresholdPercent) }
        AlertDialog(
            onDismissRequest = { showBudgetSettingDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Default Monthly Budget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { s ->
                            val clean = s.filter { it.isDigit() || it == '.' }
                            if (clean.count { it == '.' } <= 1) budgetText = clean
                        },
                        label = { Text("Default Cap (${settings.currency.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Text("Alert Threshold: $threshold%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = threshold.toFloat(),
                        onValueChange = { threshold = it.roundToInt() },
                        valueRange = 60f..95f
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val minor = if (budgetText.isBlank()) 0L else (MoneyFormatter.parseToMinorUnits(budgetText) ?: 0L)
                        onSetDefaultMonthlyBudget(minor)
                        onSetBudgetAlertThreshold(threshold)
                        showBudgetSettingDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showBudgetSettingDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showFamilyDialog) {
        FamilyMembersDialog(
            members = state.members,
            onAddMember = onAddMember,
            onUpdateMember = onUpdateMember,
            onDeleteMember = onDeleteMember,
            onDismiss = { showFamilyDialog = false }
        )
    }

    if (showCategoriesDialog) {
        CategoriesManagerDialog(
            categories = state.categories,
            onAddCategory = onAddCategory,
            onDeleteCategory = onDeleteCategory,
            onDismiss = { showCategoriesDialog = false }
        )
    }

    if (showSetPinDialog) {
        SetPinDialog(
            onSavePin = { pin ->
                onSetPin(pin)
                showSetPinDialog = false
            },
            onDismiss = { showSetPinDialog = false }
        )
    }

    if (showDisablePinConfirm) {
        ConfirmationDialog(
            title = "Disable App PIN?",
            message = "Anyone with access to this phone will be able to open Spendly without a PIN.",
            confirmLabel = "Disable PIN",
            onConfirm = {
                onDisablePin()
                showDisablePinConfirm = false
            },
            onDismiss = { showDisablePinConfirm = false }
        )
    }

    if (showBackupPassphraseDialog) {
        BackupPassphraseDialog(
            title = "Create Database Backup",
            subtitle = "Enter a passphrase to encrypt your backup with AES-256-GCM, or leave blank for plain JSON.",
            showReplaceOption = false,
            onConfirm = { pass, _ ->
                showBackupPassphraseDialog = false
                pendingBackupPassphrase = pass
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                createBackupLauncher.launch("SPENDLY_Backup_$stamp.spendly")
            },
            onDismiss = { showBackupPassphraseDialog = false }
        )
    }

    pendingRestoreText?.let { rawContent ->
        BackupPassphraseDialog(
            title = "Restore Backup",
            subtitle = "Enter the backup passphrase if encrypted. Choose whether to merge or replace existing records.",
            showReplaceOption = true,
            onConfirm = { pass, replace ->
                pendingRestoreText = null
                onRestoreBackupContent(rawContent, pass, replace)
            },
            onDismiss = { pendingRestoreText = null }
        )
    }

    if (state.csvImportState.isVisible) {
        CsvImportPreviewDialog(
            rows = state.csvImportState.rows,
            members = state.members,
            currency = settings.currency,
            onToggleSelect = onToggleCsvRow,
            onToggleType = onToggleCsvType,
            onConfirmImport = onConfirmCsvImport,
            onDismiss = onDismissCsvImport
        )
    }

    if (showAboutDialog) {
        AboutSpendlyDialog(onDismiss = { showAboutDialog = false })
    }

    if (clearDataStep == 1) {
        ConfirmationDialog(
            title = "Clear All Data?",
            message = "This will erase all transactions, budgets, custom categories, and family profiles on this device.",
            confirmLabel = "Continue",
            onConfirm = { clearDataStep = 2 },
            onDismiss = { clearDataStep = 0 }
        )
    } else if (clearDataStep == 2) {
        ConfirmationDialog(
            title = "Final Confirmation",
            message = "Are you absolutely sure? Unless you saved a backup file, deleted records cannot be recovered.",
            confirmLabel = "Erase Everything",
            onConfirm = {
                clearDataStep = 0
                onClearAllData()
            },
            onDismiss = { clearDataStep = 0 }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val spendlyColors = LocalSpendlyColors.current
    val tint = if (isDestructive) spendlyColors.expense else spendlyColors.primaryGreen
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDestructive) spendlyColors.expense else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
