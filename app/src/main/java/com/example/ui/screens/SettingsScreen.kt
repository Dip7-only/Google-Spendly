package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.legal.LegalDocumentType
import com.example.domain.model.FamilyMember
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGlassPill
import com.example.ui.components.SpendlyHeaderBrandPill
import com.example.ui.components.SpendlySymbolBadge
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.viewmodel.SpendlyUiState

private data class SettingsSearchEntry(
    val title: String,
    val categoryLabel: String,
    val keywords: String,
    val icon: ImageVector,
    val onOpen: () -> Unit
)

@Composable
fun SettingsScreen(
    state: SpendlyUiState,
    appUpdateSubtitle: String = "v${BuildConfig.VERSION_NAME}",
    onOpenCategory: (SettingsCategory) -> Unit,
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
    onOpenAutoTrack: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onAddMember: (String, String, Long) -> Unit,
    onUpdateMember: (FamilyMember) -> Unit,
    onDeleteMember: (FamilyMember) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = state.settings
    val spendlyColors = LocalSpendlyColors.current
    val primaryMember = state.members.firstOrNull { it.isDefault } ?: state.members.firstOrNull()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showFamilyDialog by remember { mutableStateOf(false) }

    val categorySummaries = remember(state, appUpdateSubtitle) {
        mapOf(
            SettingsCategory.PREFERENCES to "${settings.currency.code} (${settings.currency.symbol}) • ${settings.theme.label} • ${settings.appLanguage.label}",
            SettingsCategory.FINANCE_HOUSEHOLD to "${state.members.size} member(s) • ${state.categories.size} categories • Budgets",
            SettingsCategory.NOTIFICATIONS_AUTOMATION to "Alerts ${if (settings.notificationsEnabled) "ON" else "OFF"} • AI ${if (settings.aiEnabled) "ON" else "OFF"}",
            SettingsCategory.SECURITY_PERMISSIONS to if (settings.pinLockEnabled) "6-Digit PIN Active • Fingerprint & Permissions" else "App Lock OFF • PIN, Fingerprint & Permissions",
            SettingsCategory.DATA_MANAGEMENT to "PDF / Excel / CSV Export • Backup & Restore",
            SettingsCategory.PRIVACY_LEGAL to "Consent Hub • Privacy Policy, Terms & Licences",
            SettingsCategory.SUPPORT_ABOUT to "v${BuildConfig.VERSION_NAME} • FAQ, Support & Updates"
        )
    }

    val categoryAccent: (SettingsCategory) -> Color = { cat ->
        when (cat) {
            SettingsCategory.PREFERENCES -> spendlyColors.primaryGreen
            SettingsCategory.FINANCE_HOUSEHOLD -> spendlyColors.mintGreen
            SettingsCategory.NOTIFICATIONS_AUTOMATION -> spendlyColors.gold
            SettingsCategory.SECURITY_PERMISSIONS -> spendlyColors.primaryGreen
            SettingsCategory.DATA_MANAGEMENT -> spendlyColors.gold
            SettingsCategory.PRIVACY_LEGAL -> spendlyColors.primaryGreen
            SettingsCategory.SUPPORT_ABOUT -> spendlyColors.mintGreen
        }
    }

    val searchIndex = remember(onOpenCategory, onOpenExportData, onOpenBackupRestore, onOpenManageData, onOpenSecuritySettings, onOpenPermissionManager, onOpenPrivacyLegalHub, onOpenLegalDocument, onOpenHelpFaq, onOpenContactSupport, onOpenReportProblem, onOpenAppUpdates, onOpenAboutSpendly, onOpenAutoTrack, onOpenAiAssistant) {
        listOf(
            SettingsSearchEntry("Currency", "Preferences", "inr usd eur gbp money symbol", Icons.Rounded.CurrencyRupee) { onOpenCategory(SettingsCategory.PREFERENCES) },
            SettingsSearchEntry("App Language", "Preferences", "english hindi bengali translate locale", Icons.Rounded.Translate) { onOpenCategory(SettingsCategory.PREFERENCES) },
            SettingsSearchEntry("Appearance & Theme", "Preferences", "dark light system mode glass theme", Icons.Rounded.Palette) { onOpenCategory(SettingsCategory.PREFERENCES) },
            SettingsSearchEntry("Family Members", "Finance & Household", "household profiles people member", Icons.Rounded.Group) { onOpenCategory(SettingsCategory.FINANCE_HOUSEHOLD) },
            SettingsSearchEntry("Categories", "Finance & Household", "expense income custom tags", Icons.Rounded.Category) { onOpenCategory(SettingsCategory.FINANCE_HOUSEHOLD) },
            SettingsSearchEntry("Default Monthly Budget", "Finance & Household", "cap limit threshold spending", Icons.Rounded.Savings) { onOpenCategory(SettingsCategory.FINANCE_HOUSEHOLD) },
            SettingsSearchEntry("Alert Categories", "Finance & Household", "budget emi bill reminders low balance", Icons.Rounded.NotificationsActive) { onOpenCategory(SettingsCategory.FINANCE_HOUSEHOLD) },
            SettingsSearchEntry("Notifications", "Notifications & Automation", "alerts push notifications", Icons.Rounded.NotificationsActive) { onOpenCategory(SettingsCategory.NOTIFICATIONS_AUTOMATION) },
            SettingsSearchEntry("Automatic Expense Tracking", "Notifications & Automation", "sms payment listener auto track inbox", Icons.Rounded.NotificationsActive, onOpenAutoTrack),
            SettingsSearchEntry("Spendly AI Assistant", "Notifications & Automation", "ai chat insights coach consent language", Icons.Rounded.AutoAwesome) { onOpenCategory(SettingsCategory.NOTIFICATIONS_AUTOMATION) },
            SettingsSearchEntry("Open Spendly AI Hub", "Notifications & Automation", "gemini coach chat", Icons.Rounded.AutoAwesome, onOpenAiAssistant),
            SettingsSearchEntry("Security Center", "Security & Permissions", "audit keystore lock timeout", Icons.Rounded.Security, onOpenSecuritySettings),
            SettingsSearchEntry("App Lock (6-Digit PIN)", "Security & Permissions", "pin password lock security", Icons.Rounded.Lock) { onOpenCategory(SettingsCategory.SECURITY_PERMISSIONS) },
            SettingsSearchEntry("Fingerprint Authentication", "Security & Permissions", "biometric fingerprint unlock", Icons.Rounded.Fingerprint) { onOpenCategory(SettingsCategory.SECURITY_PERMISSIONS) },
            SettingsSearchEntry("Permission Manager", "Security & Permissions", "android permissions camera notification", Icons.Rounded.AdminPanelSettings, onOpenPermissionManager),
            SettingsSearchEntry("Export Data & Reports", "Data Management", "pdf excel xlsx csv download share report", Icons.Rounded.Download, onOpenExportData),
            SettingsSearchEntry("Backup & Restore", "Data Management", "encrypted aes backup restore snapshot spendly", Icons.Rounded.Backup, onOpenBackupRestore),
            SettingsSearchEntry("Manage Financial Data", "Data Management", "delete clear cache reset erase", Icons.Rounded.DeleteSweep, onOpenManageData),
            SettingsSearchEntry("Privacy Controls & Consent Hub", "Privacy & Legal", "consent dpdp privacy withdraw", Icons.Rounded.PrivacyTip, onOpenPrivacyLegalHub),
            SettingsSearchEntry("Privacy Policy", "Privacy & Legal", "policy data protection dpdp", Icons.Rounded.Policy) { onOpenLegalDocument(LegalDocumentType.PRIVACY_POLICY) },
            SettingsSearchEntry("Terms & Conditions", "Privacy & Legal", "terms legal agreement", Icons.Rounded.Gavel) { onOpenLegalDocument(LegalDocumentType.TERMS_CONDITIONS) },
            SettingsSearchEntry("Financial Disclaimer", "Privacy & Legal", "advice tax investment disclaimer", Icons.Rounded.WarningAmber) { onOpenLegalDocument(LegalDocumentType.FINANCIAL_DISCLAIMER) },
            SettingsSearchEntry("Data Collection & Usage", "Privacy & Legal", "storage local offline matrix", Icons.Rounded.Storage) { onOpenLegalDocument(LegalDocumentType.DATA_COLLECTION_USAGE) },
            SettingsSearchEntry("Third-Party Services", "Privacy & Legal", "firebase github disclosure", Icons.Rounded.CloudOff) { onOpenLegalDocument(LegalDocumentType.THIRD_PARTY_SERVICES) },
            SettingsSearchEntry("Open-Source Licences", "Privacy & Legal", "licenses apache mit libraries", Icons.Rounded.Code) { onOpenLegalDocument(LegalDocumentType.OPEN_SOURCE_LICENCES) },
            SettingsSearchEntry("Help & FAQ", "Support & About", "help questions answers guide", Icons.AutoMirrored.Rounded.HelpOutline, onOpenHelpFaq),
            SettingsSearchEntry("Contact Support", "Support & About", "support email feedback", Icons.Rounded.SupportAgent, onOpenContactSupport),
            SettingsSearchEntry("Report a Problem", "Support & About", "bug report issue diagnostics", Icons.Rounded.BugReport, onOpenReportProblem),
            SettingsSearchEntry("App Updates", "Support & About", "version release github update", Icons.Rounded.SystemUpdate, onOpenAppUpdates),
            SettingsSearchEntry("About SPENDLY", "Support & About", "version build info credits", Icons.Rounded.Info, onOpenAboutSpendly)
        )
    }

    val trimmedQuery = searchQuery.trim().lowercase()
    val filteredEntries = remember(trimmedQuery, searchIndex) {
        if (trimmedQuery.isEmpty()) emptyList()
        else searchIndex.filter {
            it.title.lowercase().contains(trimmedQuery) ||
                it.categoryLabel.lowercase().contains(trimmedQuery) ||
                it.keywords.contains(trimmedQuery)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("settings_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Minimal Header
            item(key = "settings_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    SpendlyHeaderBrandPill(symbolSize = 20.dp, wordmarkHeight = 11.dp)
                }
            }

            // Compact Profile Card
            item(key = "profile_card") {
                SpendlyCard(
                    onClick = { showFamilyDialog = true },
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.testTag("settings_profile_header_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (primaryMember != null) {
                            MemberAvatar(member = primaryMember, size = 46.dp)
                        } else {
                            SpendlySymbolBadge(containerSize = 46.dp, symbolPadding = 8.dp, cornerRadius = 14.dp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = primaryMember?.name ?: "Spendly User",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.members.size} profile(s) • ${state.allTransactions.size} entries",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SpendlyGlassPill(
                            text = "v${BuildConfig.VERSION_NAME}",
                            tint = spendlyColors.primaryGreen,
                            onClick = onOpenAboutSpendly
                        )
                        Spacer(Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = { showFamilyDialog = true },
                            border = BorderStroke(1.dp, spendlyColors.cardBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Edit", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Live Settings Search Bar
            item(key = "settings_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search settings, export, PIN, theme...", style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = spendlyColors.glassSurface,
                        unfocusedContainerColor = spendlyColors.glassSurface,
                        focusedBorderColor = spendlyColors.primaryGreen,
                        unfocusedBorderColor = spendlyColors.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_input")
                )
            }

            if (trimmedQuery.isNotEmpty()) {
                if (filteredEntries.isEmpty()) {
                    item(key = "search_empty") {
                        SpendlyCard(contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = "No matching settings for \"$searchQuery\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    item(key = "search_results_card") {
                        SpendlyCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            filteredEntries.forEachIndexed { idx, entry ->
                                CompactSettingRow(
                                    icon = entry.icon,
                                    title = entry.title,
                                    subtitle = entry.categoryLabel,
                                    onClick = entry.onOpen
                                )
                                if (idx < filteredEntries.lastIndex) {
                                    SettingDivider()
                                }
                            }
                        }
                    }
                }
            } else {
                // Compact 7-Category Bento Navigation List
                items(SettingsCategory.entries, key = { it.name }) { category ->
                    val accent = categoryAccent(category)
                    SpendlyCard(
                        onClick = { onOpenCategory(category) },
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 12.dp),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag(category.testTag)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = category.title,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = category.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = categorySummaries[category] ?: category.shortSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Open ${category.title}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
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
}
