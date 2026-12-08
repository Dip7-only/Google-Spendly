package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.legal.LegalDocumentType
import com.example.data.legal.SpendlyLegalContent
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
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyCompactTopBar
import com.example.ui.components.SpendlyFullLogoCard
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.viewmodel.SpendlyUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class SettingsCategory(
    val title: String,
    val shortSubtitle: String,
    val icon: ImageVector,
    val testTag: String
) {
    PREFERENCES(
        title = "Preferences",
        shortSubtitle = "Currency, language & theme",
        icon = Icons.Rounded.Tune,
        testTag = "settings_cat_preferences"
    ),
    FINANCE_HOUSEHOLD(
        title = "Finance & Household",
        shortSubtitle = "Members, categories, budget & alerts",
        icon = Icons.Rounded.Savings,
        testTag = "settings_cat_finance"
    ),
    NOTIFICATIONS_AUTOMATION(
        title = "Notifications & Automation",
        shortSubtitle = "Alerts, auto-track & Spendly AI",
        icon = Icons.Rounded.NotificationsActive,
        testTag = "settings_cat_notifications"
    ),
    SECURITY_PERMISSIONS(
        title = "Security & Permissions",
        shortSubtitle = "PIN lock, fingerprint & permissions",
        icon = Icons.Rounded.Security,
        testTag = "settings_cat_security"
    ),
    DATA_MANAGEMENT(
        title = "Data Management",
        shortSubtitle = "Export reports, backup & reset",
        icon = Icons.Rounded.Storage,
        testTag = "settings_cat_data"
    ),
    PRIVACY_LEGAL(
        title = "Privacy & Legal",
        shortSubtitle = "Consent hub, policy, terms & licences",
        icon = Icons.Rounded.Policy,
        testTag = "settings_cat_privacy"
    ),
    SUPPORT_ABOUT(
        title = "Support & About",
        shortSubtitle = "FAQ, contact, updates & about",
        icon = Icons.Rounded.Info,
        testTag = "settings_cat_support"
    )
}

@Composable
fun SettingsCategoryDetailScreen(
    category: SettingsCategory,
    state: SpendlyUiState,
    appUpdateSubtitle: String,
    onBack: () -> Unit,
    onOpenExportData: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenManageData: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onOpenPermissionManager: () -> Unit,
    onOpenPrivacyLegalHub: () -> Unit,
    onOpenLegalDocument: (LegalDocumentType) -> Unit,
    onOpenHelpFaq: () -> Unit,
    onOpenContactSupport: () -> Unit,
    onOpenReportProblem: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    onOpenAboutSpendly: () -> Unit,
    onSetCurrency: (CurrencyOption) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit,
    onSetDefaultMonthlyBudget: (Long) -> Unit,
    onSetBudgetAlertThreshold: (Int) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetNotificationPreferences: (NotificationPreferences) -> Unit,
    onSetAiEnabled: (Boolean) -> Unit,
    onSetAiConsentGranted: (Boolean) -> Unit,
    onSetAiLanguage: (AiLanguage) -> Unit,
    onClearAiCache: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenAutoTrack: () -> Unit,
    onAddMember: (String, String, Long) -> Unit,
    onUpdateMember: (FamilyMember) -> Unit,
    onDeleteMember: (FamilyMember) -> Unit,
    onAddCategory: (String, TransactionType, String, Long) -> Unit,
    onDeleteCategory: (Category) -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onSetBiometricEnabled: (Boolean) -> Unit,
    onSetAutoLockOnBackground: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = state.settings
    val spendlyColors = LocalSpendlyColors.current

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

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetNotificationsEnabled(granted)
        if (!granted) {
            onMessage("Notification permission denied. In-app budget alerts remain active.")
        }
    }

    val backupStatusSubtitle = remember(settings.lastBackupAtMillis, settings.lastBackupStatus) {
        if (settings.lastBackupAtMillis > 0L) {
            val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            "Last backup: ${fmt.format(Date(settings.lastBackupAtMillis))}"
        } else {
            "Encrypted .spendly backups & safe-merge restore"
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("settings_detail_${category.name.lowercase()}"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "detail_top_bar") {
                SpendlyCompactTopBar(
                    title = category.title,
                    subtitle = category.shortSubtitle,
                    onBack = onBack
                )
            }

            when (category) {
                SettingsCategory.PREFERENCES -> {
                    item(key = "pref_card") {
                        SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            CompactSettingRow(
                                icon = Icons.Rounded.CurrencyRupee,
                                title = "Currency",
                                subtitle = settings.currency.label,
                                onClick = { showCurrencyDialog = true },
                                testTag = "setting_currency"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.Translate,
                                title = "App Language",
                                subtitle = settings.appLanguage.label,
                                onClick = { showAppLanguageDialog = true },
                                testTag = "setting_app_language"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.Palette,
                                title = "Appearance & Theme",
                                subtitle = settings.theme.label,
                                onClick = { showThemeDialog = true },
                                testTag = "setting_theme"
                            )
                        }
                    }
                }

                SettingsCategory.FINANCE_HOUSEHOLD -> {
                    item(key = "fin_card") {
                        SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            CompactSettingRow(
                                icon = Icons.Rounded.Group,
                                title = "Family Members",
                                subtitle = "${state.members.size} household profile(s)",
                                onClick = { showFamilyDialog = true },
                                testTag = "setting_family_members"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.Category,
                                title = "Categories",
                                subtitle = "${state.categories.size} income & expense categories",
                                onClick = { showCategoriesDialog = true },
                                testTag = "setting_categories"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.Savings,
                                title = "Default Monthly Budget",
                                subtitle = if (settings.defaultMonthlyBudgetMinor > 0L) {
                                    "${MoneyFormatter.format(settings.defaultMonthlyBudgetMinor, settings.currency)} • Alert at ${settings.budgetAlertThresholdPercent}%"
                                } else {
                                    "Not set • Alert at ${settings.budgetAlertThresholdPercent}%"
                                },
                                onClick = { showBudgetSettingDialog = true },
                                testTag = "setting_default_budget"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.NotificationsActive,
                                title = "Alert Categories",
                                subtitle = "Budget thresholds, EMI, bills & low balance",
                                onClick = { showNotificationPrefsDialog = true },
                                testTag = "setting_notification_prefs"
                            )
                        }
                    }
                }

                SettingsCategory.NOTIFICATIONS_AUTOMATION -> {
                    item(key = "notif_card") {
                        SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            CompactSettingSwitchRow(
                                icon = Icons.Rounded.NotificationsActive,
                                title = "Notifications",
                                subtitle = "Budget alerts, EMI & bill reminders",
                                checked = settings.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!granted) {
                                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            return@CompactSettingSwitchRow
                                        }
                                    }
                                    onSetNotificationsEnabled(enabled)
                                },
                                testTag = "setting_notifications_switch"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.NotificationsActive,
                                title = "Automatic Expense Tracking",
                                subtitle = if (settings.autoTrackingEnabled) {
                                    "Active • ${state.pendingAutoTransactions.size} pending review"
                                } else {
                                    "Optional payment listener & message parser"
                                },
                                onClick = onOpenAutoTrack,
                                testTag = "setting_auto_track"
                            )
                        }
                    }

                    item(key = "ai_card") {
                        SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            CompactSettingSwitchRow(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Spendly AI Assistant",
                                subtitle = if (settings.aiEnabled) "AI chat, insights & smart entry active" else "Paused — offline tracking active",
                                checked = settings.aiEnabled,
                                onCheckedChange = onSetAiEnabled,
                                iconTint = spendlyColors.mintGreen,
                                testTag = "setting_ai_enabled_switch"
                            )
                            if (settings.aiEnabled) {
                                SettingDivider()
                                CompactSettingSwitchRow(
                                    icon = Icons.Rounded.Shield,
                                    title = "AI Summary Consent",
                                    subtitle = "Send summarized totals only (never PINs)",
                                    checked = settings.aiConsentGranted,
                                    onCheckedChange = onSetAiConsentGranted,
                                    testTag = "setting_ai_consent_switch"
                                )
                                SettingDivider()
                                CompactSettingRow(
                                    icon = Icons.Rounded.Translate,
                                    title = "AI Response Language",
                                    subtitle = settings.aiLanguage.label,
                                    onClick = { showAiLanguageDialog = true },
                                    testTag = "setting_ai_language"
                                )
                                SettingDivider()
                                CompactSettingRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Open Spendly AI Hub",
                                    subtitle = "Chat, Insights, Budget Plan & Coach",
                                    onClick = onOpenAiAssistant,
                                    testTag = "setting_open_ai_hub"
                                )
                                SettingDivider()
                                CompactSettingRow(
                                    icon = Icons.Rounded.CleaningServices,
                                    title = "Clear AI Session & Cache",
                                    subtitle = "Erase in-memory AI chat messages",
                                    onClick = {
                                        onClearAiCache()
                                        onMessage("AI session history cleared")
                                    },
                                    testTag = "setting_clear_ai_cache"
                                )
                            }
                        }
                    }
                }

                SettingsCategory.SECURITY_PERMISSIONS -> {
                    item(key = "sec_card") {
                        SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            CompactSettingRow(
                                icon = Icons.Rounded.Security,
                                title = "Security Center",
                                subtitle = if (settings.pinLockEnabled) "6-Digit PIN active • Manage timeouts & audit" else "App Lock OFF • Configure PIN & audit",
                                onClick = onOpenSecuritySettings,
                                testTag = "setting_security_center"
                            )
                            SettingDivider()
                            CompactSettingSwitchRow(
                                icon = Icons.Rounded.Lock,
                                title = "Optional App Lock (6-Digit PIN)",
                                subtitle = if (settings.pinLockEnabled) "PBKDF2-HMAC-SHA256 + Keystore" else "OFF by default — tap to enable",
                                checked = settings.pinLockEnabled,
                                onCheckedChange = { enable ->
                                    if (enable) showSetPinDialog = true else showDisablePinConfirm = true
                                },
                                testTag = "setting_pin_lock_switch"
                            )
                            if (settings.pinLockEnabled) {
                                SettingDivider()
                                CompactSettingSwitchRow(
                                    icon = Icons.Rounded.Fingerprint,
                                    title = "Fingerprint Authentication",
                                    subtitle = "Hardware fingerprint sensor only",
                                    checked = settings.biometricEnabled,
                                    onCheckedChange = onSetBiometricEnabled,
                                    testTag = "setting_fingerprint_switch"
                                )
                                SettingDivider()
                                CompactSettingSwitchRow(
                                    icon = Icons.Rounded.Lock,
                                    title = "Auto-Lock on Background",
                                    subtitle = "Timeout: ${settings.autoLockTimeout.label}",
                                    checked = settings.autoLockOnBackground,
                                    onCheckedChange = onSetAutoLockOnBackground,
                                    iconTint = spendlyColors.gold,
                                    testTag = "setting_autolock_switch"
                                )
                                SettingDivider()
                                CompactSettingRow(
                                    icon = Icons.Rounded.Shield,
                                    title = "Lock Spendly Now",
                                    subtitle = "Return to PIN / Fingerprint screen",
                                    onClick = onLockNow,
                                    testTag = "setting_lock_now"
                                )
                            }
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.AdminPanelSettings,
                                title = "Permission Manager",
                                subtitle = "Live Android status & OS settings",
                                onClick = onOpenPermissionManager,
                                testTag = "setting_permission_manager"
                            )
                        }
                    }
                }

                SettingsCategory.DATA_MANAGEMENT -> {
                    item(key = "data_card") {
                        SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            CompactSettingRow(
                                icon = Icons.Rounded.Download,
                                title = "Export Data & Reports",
                                subtitle = "Real PDF, Excel (.xlsx), CSV & filters",
                                onClick = onOpenExportData,
                                testTag = "setting_export_data"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.Backup,
                                title = "Backup & Restore",
                                subtitle = backupStatusSubtitle,
                                onClick = onOpenBackupRestore,
                                testTag = "setting_backup_center"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.DeleteSweep,
                                title = "Manage Financial Data",
                                subtitle = "Clear cache, delete entries or reset vault",
                                onClick = onOpenManageData,
                                testTag = "setting_manage_data"
                            )
                        }
                    }
                }

                SettingsCategory.PRIVACY_LEGAL -> {
                    item(key = "legal_card") {
                        SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            CompactSettingRow(
                                icon = Icons.Rounded.PrivacyTip,
                                title = "Privacy Controls & Consent Hub",
                                subtitle = "Policy v${SpendlyLegalContent.POLICY_VERSION} • Manage consents",
                                onClick = onOpenPrivacyLegalHub,
                                testTag = "setting_privacy_legal_hub"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.Policy,
                                title = "Privacy Policy",
                                subtitle = "Updated ${SpendlyLegalContent.LAST_UPDATED_DISPLAY} • DPDP Act 2023",
                                onClick = { onOpenLegalDocument(LegalDocumentType.PRIVACY_POLICY) },
                                testTag = "setting_privacy_policy"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.Gavel,
                                title = "Terms & Conditions",
                                subtitle = "Usage terms, rights & liability",
                                onClick = { onOpenLegalDocument(LegalDocumentType.TERMS_CONDITIONS) },
                                testTag = "setting_terms_conditions"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.WarningAmber,
                                title = "Financial Disclaimer",
                                subtitle = "Personal tracking tool — not financial advice",
                                onClick = { onOpenLegalDocument(LegalDocumentType.FINANCIAL_DISCLAIMER) },
                                testTag = "setting_financial_disclaimer"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.Storage,
                                title = "Data Collection & Usage",
                                subtitle = "On-device ledger vs optional requests",
                                onClick = { onOpenLegalDocument(LegalDocumentType.DATA_COLLECTION_USAGE) },
                                testTag = "setting_data_collection_usage"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.CloudOff,
                                title = "Third-Party Services",
                                subtitle = "Firebase AI Logic (opt-in) & GitHub Releases",
                                onClick = { onOpenLegalDocument(LegalDocumentType.THIRD_PARTY_SERVICES) },
                                testTag = "setting_third_party_services"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.Code,
                                title = "Open-Source Licences",
                                subtitle = "${SpendlyLegalContent.openSourceLibraries.size} verified libraries",
                                onClick = { onOpenLegalDocument(LegalDocumentType.OPEN_SOURCE_LICENCES) },
                                testTag = "setting_open_source_licences"
                            )
                        }
                    }
                }

                SettingsCategory.SUPPORT_ABOUT -> {
                    item(key = "brand_banner") {
                        SpendlyFullLogoCard(
                            horizontalPadding = 16.dp,
                            verticalPadding = 12.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item(key = "support_card") {
                        SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            CompactSettingRow(
                                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                                title = "Help & FAQ",
                                subtitle = "Offline vault, backups, PIN & AI privacy",
                                onClick = onOpenHelpFaq,
                                testTag = "setting_help_faq"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.SupportAgent,
                                title = "Contact Support",
                                subtitle = "Questions, feedback & privacy queries",
                                onClick = onOpenContactSupport,
                                testTag = "setting_contact_support"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.BugReport,
                                title = "Report a Problem",
                                subtitle = "Privacy-safe diagnostics report",
                                onClick = onOpenReportProblem,
                                testTag = "setting_report_problem"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.SystemUpdate,
                                title = "App Updates",
                                subtitle = appUpdateSubtitle,
                                onClick = onOpenAppUpdates,
                                testTag = "setting_app_updates"
                            )
                            SettingDivider()
                            CompactSettingRow(
                                icon = Icons.Rounded.Info,
                                title = "About SPENDLY",
                                subtitle = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                onClick = onOpenAboutSpendly,
                                testTag = "setting_about_spendly"
                            )
                        }
                    }
                }
            }
        }
    }

    // Shared Interactive Dialogs
    if (showCurrencyDialog) {
        SettingsRadioDialog(
            title = "Select Currency",
            options = CurrencyOption.entries.map { it to it.label },
            selected = settings.currency,
            onSelect = { onSetCurrency(it); showCurrencyDialog = false },
            onDismiss = { showCurrencyDialog = false }
        )
    }

    if (showThemeDialog) {
        SettingsRadioDialog(
            title = "Appearance & Theme",
            options = ThemePreference.entries.map { it to it.label },
            selected = settings.theme,
            onSelect = { onSetTheme(it); showThemeDialog = false },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showAppLanguageDialog) {
        SettingsRadioDialog(
            title = "App Language",
            options = AppLanguage.entries.map { it to it.label },
            selected = settings.appLanguage,
            onSelect = { onSetAppLanguage(it); showAppLanguageDialog = false },
            onDismiss = { showAppLanguageDialog = false }
        )
    }

    if (showAiLanguageDialog) {
        SettingsRadioDialog(
            title = "AI Response Language",
            options = AiLanguage.entries.map { it to it.label },
            selected = settings.aiLanguage,
            onSelect = { onSetAiLanguage(it); showAiLanguageDialog = false },
            onDismiss = { showAiLanguageDialog = false }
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

    if (showBudgetSettingDialog) {
        DefaultBudgetDialog(
            currentBudgetMinor = settings.defaultMonthlyBudgetMinor,
            currentThreshold = settings.budgetAlertThresholdPercent,
            currencySymbol = settings.currency.symbol,
            onSave = { minor, threshold ->
                onSetDefaultMonthlyBudget(minor)
                onSetBudgetAlertThreshold(threshold)
                showBudgetSettingDialog = false
            },
            onDismiss = { showBudgetSettingDialog = false }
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
            message = "Anyone with access to this phone will be able to open SPENDLY without a PIN.",
            confirmLabel = "Disable PIN",
            onConfirm = {
                onDisablePin()
                showDisablePinConfirm = false
            },
            onDismiss = { showDisablePinConfirm = false }
        )
    }
}

@Composable
internal fun CompactSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    iconTint: Color = LocalSpendlyColors.current.primaryGreen,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun CompactSettingSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    iconTint: Color = LocalSpendlyColors.current.primaryGreen,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
internal fun SettingDivider() {
    val spendlyColors = LocalSpendlyColors.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 12.dp),
        color = spendlyColors.cardBorder.copy(alpha = 0.45f)
    )
}

@Composable
internal fun <T> SettingsRadioDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value) })
                        Spacer(Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
internal fun DefaultBudgetDialog(
    currentBudgetMinor: Long,
    currentThreshold: Int,
    currencySymbol: String,
    onSave: (Long, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var budgetText by remember {
        mutableStateOf(
            if (currentBudgetMinor > 0L) MoneyFormatter.formatEditableAmount(currentBudgetMinor) else ""
        )
    }
    var threshold by remember { mutableIntStateOf(currentThreshold) }
    AlertDialog(
        onDismissRequest = onDismiss,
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
                    label = { Text("Default Cap ($currencySymbol)") },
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
                    onSave(minor, threshold)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
