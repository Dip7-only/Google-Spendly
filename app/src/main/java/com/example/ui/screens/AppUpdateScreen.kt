package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.update.UpdateCheckState
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.components.SpendlySymbolBadge
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.viewmodel.AppUpdateUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun formatCheckedTime(millis: Long): String {
    if (millis <= 0L) return ""
    return DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(millis))
}

private fun formatFileSizeMb(bytes: Long): String {
    if (bytes <= 0L) return "Unknown size"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format("%.1f MB", mb)
}

@Composable
fun AppUpdateScreen(
    uiState: AppUpdateUiState,
    onBack: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenOfficialDownload: (url: String, repoSlug: String) -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val isChecking = uiState.checkState is UpdateCheckState.Checking

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_update_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("app_update_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = "App Updates",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Official GitHub Releases metadata & compatibility check",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Installed Build Card
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SpendlySymbolBadge(containerSize = 48.dp, symbolPadding = 8.dp, cornerRadius = 14.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SPENDLY v${uiState.installedVersionName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Build ${uiState.installedVersionCode} • Android API ${uiState.deviceSdkInt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = spendlyColors.mintGreen
                        )
                        Text(
                            text = "Package: ${uiState.installedApplicationId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!uiState.installedCertShortFingerprint.isNullOrBlank()) {
                            Text(
                                text = "Installed Signature SHA-256: ${uiState.installedCertShortFingerprint}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                Spacer(Modifier.height(10.dp))

                Text(
                    text = if (uiState.isRepoConfigured) {
                        "Official Update Source: github.com/${uiState.configuredRepoSlug}/releases"
                    } else {
                        "Official Update Source: Not configured yet"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))
                SpendlyGradientButton(
                    text = if (isChecking) "Checking GitHub Releases..." else "Check for Updates",
                    onClick = onCheckForUpdates,
                    enabled = !isChecking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("check_updates_button")
                )
            }
        }

        // Dynamic State Card
        item {
            when (val state = uiState.checkState) {
                is UpdateCheckState.Idle -> {
                    SpendlyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = spendlyColors.primaryGreen)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Ready to Verify Latest Release", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Tap Check for Updates to fetch official release metadata over HTTPS and verify APK compatibility.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is UpdateCheckState.Checking -> {
                    SpendlyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = spendlyColors.primaryGreen
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Verifying GitHub Release Metadata...", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Checking latest version, package ID, minSdk, and signing fingerprint.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is UpdateCheckState.NotConfigured -> {
                    SpendlyCard {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = spendlyColors.warning)
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "GitHub Release Repository Not Linked Yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = spendlyColors.warning
                                )
                                Text(
                                    text = state.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "When built via GitHub Actions (.github/workflows/release-android.yml), GITHUB_RELEASE_REPO is injected automatically from your repository.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is UpdateCheckState.UpToDate -> {
                    SpendlyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = spendlyColors.primaryGreen, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "You're Up to Date",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = spendlyColors.primaryGreen
                                )
                                Text(
                                    text = "Latest official release: ${state.latestTagName} (v${state.latestVersionName})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Verified ${formatCheckedTime(state.checkedAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is UpdateCheckState.UpdateAvailable -> {
                    val rel = state.release
                    SpendlyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NewReleases, contentDescription = null, tint = spendlyColors.mintGreen, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SPENDLY v${rel.versionName} Available",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = spendlyColors.mintGreen
                                )
                                val buildStr = rel.versionCode?.let { "Build $it • " } ?: ""
                                Text(
                                    text = "${rel.tagName} • $buildStr${formatFileSizeMb(rel.apkSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!state.signatureWarning.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = spendlyColors.warning.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, spendlyColors.warning.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = spendlyColors.warning, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = state.signatureWarning,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = spendlyColors.warning
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Compatibility Verification",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = spendlyColors.primaryGreen
                        )
                        Spacer(Modifier.height(6.dp))
                        state.checksPassed.forEach { check ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 2.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = spendlyColors.primaryGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = check,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = spendlyColors.cardBorder.copy(alpha = 0.6f))
                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = "Release Notes",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = rel.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!rel.apkSha256.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "APK SHA-256: ${rel.apkSha256}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        val downloadUrl = rel.apkDownloadUrl ?: rel.htmlReleaseUrl
                        SpendlyGradientButton(
                            text = "Update Now (Download Official APK)",
                            onClick = { onOpenOfficialDownload(downloadUrl, rel.repositorySlug) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_now_button")
                        )

                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onOpenOfficialDownload(rel.htmlReleaseUrl, rel.repositorySlug) },
                            border = BorderStroke(1.dp, spendlyColors.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("view_github_release_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("View Release Page on GitHub")
                        }
                    }
                }

                is UpdateCheckState.IncompatibleRelease -> {
                    SpendlyCard {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.Block, contentDescription = null, tint = spendlyColors.expense, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Update Blocked — Incompatible APK",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = spendlyColors.expense
                                )
                                Text(
                                    text = "Release ${state.release.tagName} cannot be offered on this device:",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = state.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is UpdateCheckState.Error -> {
                    SpendlyCard {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = spendlyColors.expense)
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Update Check Failed",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = spendlyColors.expense
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Security & Data Preservation Guarantee Card
        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = spendlyColors.primaryGreen)
                    Spacer(Modifier.width(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Safe Upgrade & User Consent Policy",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "• Updates are never installed silently and never bypass Android's official installation prompt.\n" +
                                "• Only HTTPS URLs hosted on GitHub Releases are trusted.\n" +
                                "• Your existing transactions, wallets, budgets, 6-digit PIN, and cloud sync settings are preserved across upgrades via non-destructive Room migrations.",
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
