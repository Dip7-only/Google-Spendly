package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.BuildConfig
import com.example.data.legal.FaqItem
import com.example.data.legal.LegalDocumentType
import com.example.data.legal.SpendlyLegalContent
import com.example.data.legal.SpendlySupportConfig
import com.example.data.legal.SupportInquiryType
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyFullLogoCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.theme.LocalSpendlyColors

@Composable
fun AboutSpendlyScreen(
    onBack: () -> Unit,
    onOpenLegalDocument: (LegalDocumentType) -> Unit,
    onOpenSupport: (SupportInquiryType) -> Unit,
    onOpenAppUpdates: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val supportConfig = remember { SpendlySupportConfig.current() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("about_spendly_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("about_spendly_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text("About SPENDLY", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall,
                        color = spendlyColors.mintGreen
                    )
                }
            }
        }

        item {
            SpendlyCard {
                SpendlyFullLogoCard(
                    horizontalPadding = 16.dp,
                    verticalPadding = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "SPENDLY — Personal & Family Finance Ecosystem",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Offline-first personal and household finance manager built for Android. Track income, expenses, multi-wallets, budgets, savings goals, EMIs, subscriptions, recurring bills, and debt splits privately on your device with optional Spendly AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Release & Developer Info
        item {
            SpendlyCard {
                Text("Release & Developer Information", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = spendlyColors.mintGreen)
                Spacer(Modifier.height(8.dp))
                AboutKeyValueRow("App Name", "SPENDLY")
                AboutKeyValueRow("Version", BuildConfig.VERSION_NAME)
                AboutKeyValueRow("Version Code", BuildConfig.VERSION_CODE.toString())
                AboutKeyValueRow("Application ID", BuildConfig.APPLICATION_ID)
                AboutKeyValueRow("Release Date", SpendlyLegalContent.LAST_UPDATED_DISPLAY)
                AboutKeyValueRow(
                    "Developer",
                    supportConfig.developerName ?: "Independent Release (configure DEVELOPER_NAME before store publishing)"
                )
                AboutKeyValueRow(
                    "Storage Model",
                    "Local-First Room SQLite (v5) • No Login Required"
                )
            }
        }

        // What's New in 5.0.0
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NewReleases, contentDescription = null, tint = spendlyColors.goldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("What's New in Version 5.0.0", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                val highlights = listOf(
                    "Privacy & Legal Center with Privacy Policy (DPDP Act 2023 & Rules 2025 disclosures), Terms & Conditions, Financial Disclaimer, Data Collection & Usage, Third-Party Services, and Open-Source Licences.",
                    "Privacy Controls with policy version tracking and one-tap optional consent management.",
                    "Data Management Center with targeted CSV exports (All, Income, Expenses, Categories, Budgets), PDF reports, cache clearing, selective transaction deletion, and full duplicate-safe backup merge.",
                    "Upgraded Security Center (6-digit PIN + Fingerprint-only unlock, Auto-Lock & live protection status) and transparent Permission Manager.",
                    "Dedicated Support Center with Help & FAQ, Bug/Feedback reporting, and privacy-safe diagnostics."
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    highlights.forEach { bullet ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text("•", color = spendlyColors.primaryGreen, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
                            Text(bullet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Quick Action Links
        item {
            SpendlyCard {
                AboutLinkRow(
                    icon = Icons.Rounded.Policy,
                    title = "Privacy Policy",
                    subtitle = "View v${SpendlyLegalContent.POLICY_VERSION} disclosures & consent controls",
                    testTag = "about_link_privacy",
                    onClick = { onOpenLegalDocument(LegalDocumentType.PRIVACY_POLICY) }
                )
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                AboutLinkRow(
                    icon = Icons.Rounded.Gavel,
                    title = "Terms & Conditions",
                    subtitle = "Usage rules, user responsibilities & disclaimer",
                    testTag = "about_link_terms",
                    onClick = { onOpenLegalDocument(LegalDocumentType.TERMS_CONDITIONS) }
                )
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                AboutLinkRow(
                    icon = Icons.Rounded.Code,
                    title = "Open-Source Licences",
                    subtitle = "Kotlin, Jetpack Compose, Room, OkHttp & Firebase SDK notices",
                    testTag = "about_link_licences",
                    onClick = { onOpenLegalDocument(LegalDocumentType.OPEN_SOURCE_LICENCES) }
                )
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                AboutLinkRow(
                    icon = Icons.Rounded.SupportAgent,
                    title = "Contact Support & Help",
                    subtitle = "FAQ, bug reports, feedback & privacy queries",
                    testTag = "about_link_support",
                    onClick = { onOpenSupport(SupportInquiryType.GENERAL_SUPPORT) }
                )
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                AboutLinkRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "Check for App Updates",
                    subtitle = "Inspect official GitHub Releases metadata",
                    testTag = "about_link_updates",
                    onClick = onOpenAppUpdates
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun AboutKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = spendlyColors.primaryGreen, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = title, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupportCenterScreen(
    initialInquiryType: SupportInquiryType = SupportInquiryType.GENERAL_SUPPORT,
    focusFaqFirst: Boolean = false,
    isOnline: Boolean = true,
    onBack: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val spendlyColors = LocalSpendlyColors.current
    val supportConfig = remember { SpendlySupportConfig.current() }

    var selectedType by remember(initialInquiryType) { mutableStateOf(initialInquiryType) }
    var messageInput by remember { mutableStateOf("") }
    var includeDiagnostics by remember { mutableStateOf(true) }
    var expandedFaqId by remember { mutableStateOf<String?>(if (focusFaqFirst) SpendlyLegalContent.faqItems.firstOrNull()?.id else null) }

    val targetEmail = supportConfig.effectiveEmailFor(selectedType)
    val githubIssuesUrl = supportConfig.githubIssuesUrl

    fun buildPreparedBody(): String = SpendlySupportConfig.buildSupportMessageBody(
        inquiryType = selectedType,
        userMessage = messageInput,
        includeDiagnostics = includeDiagnostics,
        isOnline = isOnline
    )

    fun copyPreparedMessage() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("SPENDLY Support Report", buildPreparedBody()))
        onMessage("Support message & diagnostics copied to clipboard")
    }

    fun sharePreparedMessage() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${selectedType.subjectPrefix} v${BuildConfig.VERSION_NAME}")
            putExtra(Intent.EXTRA_TEXT, buildPreparedBody())
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Send ${selectedType.label}"))
        }.onFailure {
            onMessage("No share app available on this device")
        }
    }

    fun sendViaEmail(email: String) {
        val subject = "${selectedType.subjectPrefix} v${BuildConfig.VERSION_NAME}"
        val body = buildPreparedBody()
        val mailUri = Uri.Builder()
            .scheme("mailto")
            .opaquePart(email)
            .build()
        val intent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            onMessage("No email app found — use Share or Copy Report below")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("support_center_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("support_center_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = if (focusFaqFirst) "Help & FAQ" else "Support Center",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "FAQ, contact channels, bug reporting & privacy queries",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // If user opened Help & FAQ first, render FAQs right at top
        if (focusFaqFirst) {
            item {
                Text(
                    text = "Frequently Asked Questions",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = spendlyColors.mintGreen,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(SpendlyLegalContent.faqItems, key = { it.id }) { faq ->
                FaqExpandableCard(
                    faq = faq,
                    expanded = expandedFaqId == faq.id,
                    onToggle = { expandedFaqId = if (expandedFaqId == faq.id) null else faq.id }
                )
            }
        }

        // Configured Channels Status Card (honest — never fabricates email or URL)
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Official Support Channels", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (supportConfig.hasAnyDirectChannel) {
                                "Configured directly from this build's verified publisher settings."
                            } else {
                                "No publisher email or GitHub repo is configured in this local build yet. You can still prepare, copy, or share a privacy-safe support report below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (supportConfig.supportEmail != null || supportConfig.privacyContactEmail != null || githubIssuesUrl != null) {
                    Spacer(Modifier.height(8.dp))
                    supportConfig.supportEmail?.let {
                        Text("Support Email: $it", style = MaterialTheme.typography.labelSmall, color = spendlyColors.mintGreen)
                    }
                    supportConfig.privacyContactEmail?.let {
                        Text("Privacy / DPDP Contact: $it", style = MaterialTheme.typography.labelSmall, color = spendlyColors.mintGreen)
                    }
                    supportConfig.githubRepoSlug?.let {
                        Text("GitHub Issue Tracker: github.com/$it", style = MaterialTheme.typography.labelSmall, color = spendlyColors.mintGreen)
                    }
                }
            }
        }

        // Interactive Contact / Bug / Feedback / Privacy Query Composer
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = spendlyColors.goldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Contact Support / Report an Issue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SupportInquiryType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = spendlyColors.primaryGreen.copy(alpha = 0.2f),
                                selectedLabelColor = spendlyColors.mintGreen
                            ),
                            modifier = Modifier.testTag("support_type_${type.name.lowercase()}")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    label = { Text("Describe your issue, feedback, or privacy query") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_message_input")
                )

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includeDiagnostics = !includeDiagnostics },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = includeDiagnostics,
                        onCheckedChange = { includeDiagnostics = it }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Include non-sensitive app diagnostics", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text(
                            text = "App v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}), Android version & device model only. Zero financial data included.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (targetEmail != null) {
                    SpendlyGradientButton(
                        text = "Email ${selectedType.label} ($targetEmail)",
                        onClick = { sendViaEmail(targetEmail) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_send_email_button")
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (githubIssuesUrl != null && (selectedType == SupportInquiryType.BUG_REPORT || selectedType == SupportInquiryType.FEEDBACK)) {
                    OutlinedButton(
                        onClick = {
                            if (!isOnline) {
                                onMessage("You're offline. Copy the report below and submit once reconnected.")
                                return@OutlinedButton
                            }
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(githubIssuesUrl)))
                            }.onFailure {
                                onMessage("Could not open browser for GitHub Issues")
                            }
                        },
                        border = BorderStroke(1.dp, spendlyColors.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_open_github_issues")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open GitHub Issue Tracker")
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { sharePreparedMessage() },
                        border = BorderStroke(1.dp, spendlyColors.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("support_share_report_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Report")
                    }
                    OutlinedButton(
                        onClick = { copyPreparedMessage() },
                        border = BorderStroke(1.dp, spendlyColors.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("support_copy_report_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Text")
                    }
                }

                if (selectedType == SupportInquiryType.PRIVACY_QUERY) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenPrivacyPolicy,
                        border = BorderStroke(1.dp, spendlyColors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Policy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Read Privacy Policy & DPDP Rights")
                    }
                }
            }
        }

        if (!focusFaqFirst) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = spendlyColors.mintGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Frequently Asked Questions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = spendlyColors.mintGreen
                    )
                }
            }
            items(SpendlyLegalContent.faqItems, key = { it.id }) { faq ->
                FaqExpandableCard(
                    faq = faq,
                    expanded = expandedFaqId == faq.id,
                    onToggle = { expandedFaqId = if (expandedFaqId == faq.id) null else faq.id }
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun FaqExpandableCard(
    faq: FaqItem,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    SpendlyCard(
        onClick = onToggle,
        modifier = Modifier.testTag("faq_item_${faq.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = faq.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = spendlyColors.mintGreen
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = faq.question,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse answer" else "Expand answer",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.5f))
                Spacer(Modifier.height(8.dp))
                Text(
                    text = faq.answer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
