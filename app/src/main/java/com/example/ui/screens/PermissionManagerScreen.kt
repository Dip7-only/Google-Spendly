package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
                            "SPENDLY 4.0 does NOT request READ_SMS, RECEIVE_SMS, READ_EXTERNAL_STORAGE, CAMERA, or Face Recognition permissions. Receipt photos use the zero-permission Android Photo Picker, and Auto-Track uses opt-in Notification Access or manual paste.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
