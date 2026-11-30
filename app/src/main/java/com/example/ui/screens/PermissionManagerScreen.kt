package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.security.PermissionAuditor
import com.example.domain.model.ManagedPermissionKey
import com.example.domain.model.PermissionAuditItem
import com.example.domain.model.PermissionGrantStatus
import com.example.ui.components.SpendlyCard
import com.example.ui.theme.LocalSpendlyColors

@Composable
fun PermissionManagerScreen(
    notificationAskedBefore: Boolean,
    onNotificationAsked: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context.findFragmentActivity()
    val lifecycleOwner = LocalLifecycleOwner.current
    val spendlyColors = LocalSpendlyColors.current

    var refreshTick by remember { mutableIntStateOf(0) }
    var askedLocally by remember(notificationAskedBefore) { mutableStateOf(notificationAskedBefore) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        askedLocally = true
        onNotificationAsked()
        refreshTick++
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val permissions = remember(refreshTick, askedLocally) {
        PermissionAuditor.auditPermissions(context, activity, askedLocally)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("permission_manager_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("permission_manager_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text("Permission Manager", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Live Android status • Zero invasive permissions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        items(permissions, key = { it.key.name }) { item ->
            PermissionStatusCard(
                item = item,
                onRequestRuntime = {
                    if (item.key == ManagedPermissionKey.NOTIFICATIONS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onOpenSettings = {
                    when (item.key) {
                        ManagedPermissionKey.NOTIFICATION_LISTENER -> PermissionAuditor.openNotificationListenerSettings(context)
                        ManagedPermissionKey.FINGERPRINT_HARDWARE -> PermissionAuditor.openBiometricEnrollSettings(context)
                        else -> PermissionAuditor.openAppSettings(context)
                    }
                }
            )
        }

        item {
            SpendlyCard {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = spendlyColors.primaryGreen, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("SMS, Camera & Storage Privacy Guarantee", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "SPENDLY ${com.example.BuildConfig.VERSION_NAME} does NOT request READ_SMS, RECEIVE_SMS, READ_EXTERNAL_STORAGE, CAMERA, or Face Recognition permissions. Receipt photos use the zero-permission Android Photo Picker, and Auto-Track uses opt-in Notification Access or manual paste.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusCard(
    item: PermissionAuditItem,
    onRequestRuntime: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val (badgeColor, badgeIcon) = when (item.status) {
        PermissionGrantStatus.GRANTED, PermissionGrantStatus.NOT_REQUIRED ->
            spendlyColors.primaryGreen to Icons.Rounded.CheckCircle
        PermissionGrantStatus.DENIED ->
            spendlyColors.warning to Icons.Rounded.Info
        PermissionGrantStatus.PERMANENTLY_DENIED, PermissionGrantStatus.UNAVAILABLE ->
            spendlyColors.expense to Icons.Rounded.ErrorOutline
    }

    val leadingIcon = when (item.key) {
        ManagedPermissionKey.INTERNET -> Icons.Rounded.Wifi
        ManagedPermissionKey.NOTIFICATIONS -> Icons.Rounded.NotificationsActive
        ManagedPermissionKey.NOTIFICATION_LISTENER -> Icons.Rounded.NotificationsActive
        ManagedPermissionKey.FINGERPRINT_HARDWARE -> Icons.Rounded.Fingerprint
    }

    val requirementLabel = when (item.key) {
        ManagedPermissionKey.INTERNET -> "Normal • Online Features Only"
        ManagedPermissionKey.NOTIFICATIONS,
        ManagedPermissionKey.NOTIFICATION_LISTENER,
        ManagedPermissionKey.FINGERPRINT_HARDWARE -> "Optional"
    }
    val requirementColor = if (item.key == ManagedPermissionKey.INTERNET) {
        spendlyColors.goldAccent
    } else {
        spendlyColors.mintGreen
    }

    SpendlyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = spendlyColors.primaryGreen,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = item.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = requirementColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, requirementColor.copy(alpha = 0.35f))
        ) {
            Text(
                text = requirementLabel,
                style = MaterialTheme.typography.labelSmall,
                color = requirementColor,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = item.purpose,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.policyNote,
            style = MaterialTheme.typography.labelSmall,
            color = spendlyColors.mintGreen
        )

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (item.isRuntimeRequestable &&
                item.status != PermissionGrantStatus.GRANTED &&
                item.status != PermissionGrantStatus.NOT_REQUIRED &&
                item.status != PermissionGrantStatus.UNAVAILABLE
            ) {
                Button(
                    onClick = onRequestRuntime,
                    modifier = Modifier.testTag("perm_request_${item.key.name.lowercase()}")
                ) {
                    Text("Allow Permission")
                }
            }
            OutlinedButton(
                onClick = onOpenSettings,
                border = BorderStroke(1.dp, spendlyColors.cardBorder),
                modifier = Modifier.testTag("perm_settings_${item.key.name.lowercase()}")
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Android Settings")
            }
        }
    }
}
