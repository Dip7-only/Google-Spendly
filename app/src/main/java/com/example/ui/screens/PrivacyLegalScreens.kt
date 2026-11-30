package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.legal.DataUsageItem
import com.example.data.legal.LegalDocumentType
import com.example.data.legal.LegalSection
import com.example.data.legal.OpenSourceLibraryNotice
import com.example.data.legal.SpendlyLegalContent
import com.example.data.legal.SpendlySupportConfig
import com.example.data.preferences.AppSettings
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun formatPolicyTimestamp(millis: Long): String {
    if (millis <= 0L) return "Not yet acknowledged"
    return DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(millis))
}

@Composable
fun PrivacyLegalHubScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenDocument: (LegalDocumentType) -> Unit,
    onAcceptPrivacyPolicy: (String) -> Unit,
    onSetAiConsentGranted: (Boolean) -> Unit,
    onSetAutoTrackingEnabled: (Boolean) -> Unit,
    onWithdrawOptionalConsents: () -> Unit,
    onOpenExportData: () -> Unit,
    onOpenManageData: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var showWithdrawConfirm by remember { mutableStateOf(false) }

    val policyAcceptedCurrent = settings.privacyPolicyAcceptedVersion == SpendlyLegalContent.POLICY_VERSION
    val hasAnyOptionalConsent = settings.aiConsentGranted || settings.autoTrackingEnabled

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("privacy_legal_hub_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("privacy_hub_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Privacy & Legal Center",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Policy v${SpendlyLegalContent.POLICY_VERSION} • Consent controls & DPDP disclosures",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Privacy Controls & Policy Acceptance Card
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (policyAcceptedCurrent) Icons.Rounded.VerifiedUser else Icons.Rounded.PrivacyTip,
                        contentDescription = null,
                        tint = if (policyAcceptedCurrent) spendlyColors.primaryGreen else spendlyColors.goldAccent
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Privacy Controls & Consent",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (policyAcceptedCurrent) {
                                "Privacy Policy v${settings.privacyPolicyAcceptedVersion} acknowledged on ${formatPolicyTimestamp(settings.privacyPolicyAcceptedAtMillis)}"
                            } else {
                                "Policy v${SpendlyLegalContent.POLICY_VERSION} (${SpendlyLegalContent.LAST_UPDATED_DISPLAY}) — review & acknowledge anytime"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!policyAcceptedCurrent) {
                    Spacer(Modifier.height(10.dp))
                    SpendlyGradientButton(
                        text = "Acknowledge Privacy Policy v${SpendlyLegalContent.POLICY_VERSION}",
                        onClick = { onAcceptPrivacyPolicy(SpendlyLegalContent.POLICY_VERSION) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_accept_policy_button")
                    )
                }

                HorizontalDivider(
                    color = spendlyColors.cardBorder.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                // Optional AI Consent
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = spendlyColors.mintGreen)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Optional Spendly AI Consent", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Allow sanitized monthly summaries or selected receipt photos to be processed by Firebase AI Logic.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.aiConsentGranted,
                        onCheckedChange = onSetAiConsentGranted,
                        modifier = Modifier.testTag("privacy_ai_consent_switch")
                    )
                }

                HorizontalDivider(
                    color = spendlyColors.cardBorder.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 10.dp)
                )

                // Optional Auto-Track Consent
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Optional Payment Notification Auto-Track", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "On-device parsing of allowlisted bank/UPI notifications only (never OTPs/PINs).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoTrackingEnabled,
                        onCheckedChange = onSetAutoTrackingEnabled,
                        modifier = Modifier.testTag("privacy_autotrack_consent_switch")
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenExportData,
                        border = BorderStroke(1.dp, spendlyColors.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("privacy_quick_export")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export Data")
                    }
                    OutlinedButton(
                        onClick = onOpenManageData,
                        border = BorderStroke(1.dp, spendlyColors.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("privacy_quick_delete")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Data")
                    }
                }

                if (hasAnyOptionalConsent) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showWithdrawConfirm = true },
                        border = BorderStroke(1.dp, spendlyColors.expense.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_withdraw_optional_button")
                    ) {
                        Text("Withdraw All Optional Consents", color = spendlyColors.expense)
                    }
                }
            }
        }

        // Legal Documents Section
        item {
            Text(
                text = "Legal & Compliance Documents",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = spendlyColors.mintGreen,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        items(LegalDocumentType.entries, key = { it.name }) { docType ->
            LegalDocumentNavCard(
                docType = docType,
                onClick = { onOpenDocument(docType) }
            )
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showWithdrawConfirm) {
        ConfirmationDialog(
            title = "Withdraw Optional Consents?",
            message = "This will immediately revoke AI Financial Summary Consent, pause Payment Notification Auto-Track, and clear in-memory AI session history. Your saved local transactions, wallets, and budgets remain untouched.",
            confirmLabel = "Withdraw Consents",
            isDestructive = true,
            onConfirm = {
                showWithdrawConfirm = false
                onWithdrawOptionalConsents()
            },
            onDismiss = { showWithdrawConfirm = false }
        )
    }
}

@Composable
private fun LegalDocumentNavCard(
    docType: LegalDocumentType,
    onClick: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val icon: ImageVector = when (docType) {
        LegalDocumentType.PRIVACY_POLICY -> Icons.Rounded.Policy
        LegalDocumentType.TERMS_CONDITIONS -> Icons.Rounded.Gavel
        LegalDocumentType.FINANCIAL_DISCLAIMER -> Icons.Rounded.WarningAmber
        LegalDocumentType.DATA_COLLECTION_USAGE -> Icons.Rounded.Storage
        LegalDocumentType.THIRD_PARTY_SERVICES -> Icons.Rounded.CloudOff
        LegalDocumentType.OPEN_SOURCE_LICENCES -> Icons.Rounded.Code
    }

    SpendlyCard(
        onClick = onClick,
        modifier = Modifier.testTag("legal_nav_${docType.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (docType == LegalDocumentType.FINANCIAL_DISCLAIMER) spendlyColors.goldAccent else spendlyColors.primaryGreen,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = docType.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = docType.shortSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open ${docType.title}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun LegalDocumentScreen(
    docType: LegalDocumentType,
    settings: AppSettings,
    onBack: () -> Unit,
    onAcceptPrivacyPolicy: (String) -> Unit,
    onSetAiConsentGranted: (Boolean) -> Unit,
    onSetAutoTrackingEnabled: (Boolean) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val spendlyColors = LocalSpendlyColors.current
    val supportConfig = remember { SpendlySupportConfig.current() }
    val sections = remember(docType, supportConfig) {
        SpendlyLegalContent.sectionsFor(docType, supportConfig)
    }
    val policyAcceptedCurrent = settings.privacyPolicyAcceptedVersion == SpendlyLegalContent.POLICY_VERSION

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("legal_doc_screen_${docType.name.lowercase()}"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("legal_doc_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = docType.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Last updated: ${SpendlyLegalContent.LAST_UPDATED_DISPLAY} • ${docType.badgeLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = spendlyColors.mintGreen
                    )
                }
            }
        }

        if (docType == LegalDocumentType.PRIVACY_POLICY) {
            item {
                SpendlyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (policyAcceptedCurrent) Icons.Rounded.CheckCircle else Icons.Rounded.Description,
                            contentDescription = null,
                            tint = if (policyAcceptedCurrent) spendlyColors.primaryGreen else spendlyColors.goldAccent
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (policyAcceptedCurrent) "Acknowledged (v${settings.privacyPolicyAcceptedVersion})" else "Policy Version ${SpendlyLegalContent.POLICY_VERSION}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (policyAcceptedCurrent) {
                                    "Recorded on ${formatPolicyTimestamp(settings.privacyPolicyAcceptedAtMillis)}"
                                } else {
                                    "Designed with reference to India's DPDP Act, 2023 & DPDP Rules, 2025."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!policyAcceptedCurrent) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { onAcceptPrivacyPolicy(SpendlyLegalContent.POLICY_VERSION) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("privacy_doc_accept_button")
                        ) {
                            Text("Acknowledge Privacy Policy v${SpendlyLegalContent.POLICY_VERSION}")
                        }
                    }
                    supportConfig.privacyPolicyUrl?.let { url ->
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }.onFailure {
                                    onMessage("Unable to open browser for privacy policy URL")
                                }
                            },
                            border = BorderStroke(1.dp, spendlyColors.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("privacy_open_web_url")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Hosted Privacy Policy Webpage")
                        }
                    }
                }
            }
        }

        items(sections) { section ->
            LegalSectionCard(section = section)
        }

        if (docType == LegalDocumentType.DATA_COLLECTION_USAGE) {
            items(SpendlyLegalContent.dataUsageMatrix) { item ->
                DataUsageCard(item = item)
            }
            item {
                SpendlyCard {
                    Text(
                        text = "Manage Optional Consent Directly",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Spendly AI Financial Summary Consent", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (settings.aiConsentGranted) "Granted — withdraw anytime" else "OFF (default)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.aiConsentGranted,
                            onCheckedChange = onSetAiConsentGranted
                        )
                    }
                    HorizontalDivider(
                        color = spendlyColors.cardBorder.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notification Auto-Track Parsing", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (settings.autoTrackingEnabled) "Active on-device" else "OFF (default)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoTrackingEnabled,
                            onCheckedChange = onSetAutoTrackingEnabled
                        )
                    }
                }
            }
        }

        if (docType == LegalDocumentType.OPEN_SOURCE_LICENCES) {
            items(SpendlyLegalContent.openSourceLibraries) { lib ->
                OpenSourceLibraryCard(lib = lib)
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun LegalSectionCard(section: LegalSection) {
    val spendlyColors = LocalSpendlyColors.current
    SpendlyCard {
        Text(
            text = section.heading,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = spendlyColors.mintGreen
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = section.body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (section.bullets.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                section.bullets.forEach { bullet ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = spendlyColors.primaryGreen,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DataUsageCard(item: DataUsageItem) {
    val spendlyColors = LocalSpendlyColors.current
    val badgeColor = if (item.isOptional) spendlyColors.goldAccent else spendlyColors.primaryGreen
    SpendlyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.category,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = if (item.isOptional) "Optional" else "Core Local",
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Data: ${item.dataPoints}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(4.dp))
        Text("Storage: ${item.storageLocation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text("Your Control: ${item.controlHow}", style = MaterialTheme.typography.labelSmall, color = spendlyColors.mintGreen)
    }
}

@Composable
private fun OpenSourceLibraryCard(lib: OpenSourceLibraryNotice) {
    val spendlyColors = LocalSpendlyColors.current
    SpendlyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = lib.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = spendlyColors.primaryGreen.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.4f))
            ) {
                Text(
                    text = lib.licence,
                    style = MaterialTheme.typography.labelSmall,
                    color = spendlyColors.mintGreen,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(text = lib.author, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(text = lib.purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
