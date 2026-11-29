package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.auth.SupabaseConfig
import com.example.data.security.FingerprintAuthManager
import com.example.data.security.PermissionAuditor
import com.example.domain.model.FingerprintAvailability
import com.example.domain.model.ManagedPermissionKey
import com.example.domain.model.OnboardingStage
import com.example.domain.model.PermissionGrantStatus
import com.example.ui.components.PinPadView
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.components.SpendlySymbolBadge
import com.example.ui.components.SpendlyWordmark
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.SpendlyBackground

@Composable
fun SpendlyOnboardingHost(
    stage: OnboardingStage,
    notificationAskedBefore: Boolean,
    isAuthBusy: Boolean,
    authError: String?,
    onboardingPinError: String?,
    fingerprintAvailability: FingerprintAvailability,
    onWelcomeNext: () -> Unit,
    onNotificationAsked: () -> Unit,
    onPermissionsNext: () -> Unit,
    onContinueWithGoogle: () -> Unit,
    onContinueOffline: () -> Unit,
    onSubmitPinCreate: (String) -> Unit,
    onBackToPinCreate: () -> Unit,
    onSubmitPinConfirm: (String) -> Unit,
    onCompleteFingerprint: (Boolean) -> Unit
) {
    when (stage) {
        OnboardingStage.WELCOME -> FirstLaunchWelcomeScreen(onContinue = onWelcomeNext)
        OnboardingStage.PERMISSIONS -> PermissionSetupWizardScreen(
            notificationAskedBefore = notificationAskedBefore,
            onNotificationAsked = onNotificationAsked,
            onContinue = onPermissionsNext
        )
        OnboardingStage.GOOGLE_LOGIN -> GoogleLoginScreen(
            isBusy = isAuthBusy,
            errorMessage = authError,
            onContinueWithGoogle = onContinueWithGoogle,
            onContinueOffline = onContinueOffline
        )
        OnboardingStage.PIN_CREATE -> PinCreationStepScreen(
            isConfirmStep = false,
            errorMessage = onboardingPinError,
            onBack = null,
            onSubmitPin = onSubmitPinCreate
        )
        OnboardingStage.PIN_CONFIRM -> PinCreationStepScreen(
            isConfirmStep = true,
            errorMessage = onboardingPinError,
            onBack = onBackToPinCreate,
            onSubmitPin = onSubmitPinConfirm
        )
        OnboardingStage.FINGERPRINT_SETUP -> FingerprintSetupScreen(
            availability = fingerprintAvailability,
            onEnableConfirmed = { onCompleteFingerprint(true) },
            onSkip = { onCompleteFingerprint(false) }
        )
        OnboardingStage.COMPLETE -> Unit
    }
}

@Composable
fun FirstLaunchWelcomeScreen(
    onContinue: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 440.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SpendlySymbolBadge(containerSize = 96.dp, symbolPadding = 16.dp, cornerRadius = 26.dp)
            Spacer(Modifier.height(18.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SpendlyBackground,
                border = BorderStroke(1.dp, spendlyColors.cardBorder)
            ) {
                SpendlyWordmark(height = 24.dp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "SPENDLY 4.0 • Track • Plan • Save",
                style = MaterialTheme.typography.labelLarge,
                color = spendlyColors.primaryGreen,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Personal & family finance with offline-first speed, encrypted cloud sync, and bank-grade PIN & fingerprint protection.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            SpendlyCard {
                WelcomePillarRow(Icons.Rounded.CloudSync, "Hybrid Local + Supabase Cloud Sync", "Work offline anytime; automatically synchronize across devices with conflict safety.")
                Spacer(Modifier.height(12.dp))
                WelcomePillarRow(Icons.Rounded.Lock, "Mandatory 6-Digit PIN & Fingerprint", "Salted PBKDF2 + Android Keystore protection with strict fingerprint-only unlock.")
                Spacer(Modifier.height(12.dp))
                WelcomePillarRow(Icons.Rounded.Shield, "Zero Invasive Permissions", "No SMS inbox scraping, no storage spying, and strict HTTPS security.")
            }
            Spacer(Modifier.height(28.dp))
            SpendlyGradientButton(
                text = "Get Started",
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_welcome_continue")
            )
        }
    }
}

@Composable
private fun WelcomePillarRow(icon: ImageVector, title: String, subtitle: String) {
    val spendlyColors = LocalSpendlyColors.current
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(spendlyColors.primaryGreen.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = spendlyColors.primaryGreen, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PermissionSetupWizardScreen(
    notificationAskedBefore: Boolean,
    onNotificationAsked: () -> Unit,
    onContinue: () -> Unit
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

    val items = remember(refreshTick, askedLocally) {
        PermissionAuditor.auditPermissions(context, activity, askedLocally)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Step 1 of 3 • Permissions", style = MaterialTheme.typography.labelLarge, color = spendlyColors.primaryGreen)
                Spacer(Modifier.height(4.dp))
                Text("Transparent Permission Setup", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Spendly requests only permissions genuinely used by active features. Optional permissions can be skipped or changed anytime in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(items, key = { it.key.name }) { item ->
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
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, spendlyColors.cardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SpendlyGradientButton(
                    text = "Continue to Sign In",
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_permissions_continue")
                )
            }
        }
    }
}

@Composable
fun PermissionStatusCard(
    item: com.example.domain.model.PermissionAuditItem,
    onRequestRuntime: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val badgeColor = when (item.status) {
        PermissionGrantStatus.GRANTED, PermissionGrantStatus.NOT_REQUIRED -> spendlyColors.primaryGreen
        PermissionGrantStatus.DENIED -> spendlyColors.warning
        PermissionGrantStatus.PERMANENTLY_DENIED -> spendlyColors.expense
        PermissionGrantStatus.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    SpendlyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = item.status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(item.purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(item.policyNote, style = MaterialTheme.typography.labelSmall, color = spendlyColors.goldAccent)

        if (item.isRuntimeRequestable || item.status == PermissionGrantStatus.PERMANENTLY_DENIED ||
            (item.key == ManagedPermissionKey.NOTIFICATION_LISTENER && item.status != PermissionGrantStatus.GRANTED) ||
            (item.key == ManagedPermissionKey.FINGERPRINT_HARDWARE && item.status == PermissionGrantStatus.DENIED)
        ) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.isRuntimeRequestable) {
                    Button(
                        onClick = onRequestRuntime,
                        colors = ButtonDefaults.buttonColors(containerColor = spendlyColors.primaryGreen),
                        modifier = Modifier.testTag("request_perm_${item.key.name.lowercase()}")
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Allow")
                    }
                }
                if (item.status == PermissionGrantStatus.PERMANENTLY_DENIED ||
                    item.key == ManagedPermissionKey.NOTIFICATION_LISTENER ||
                    (item.key == ManagedPermissionKey.FINGERPRINT_HARDWARE && item.status == PermissionGrantStatus.DENIED)
                ) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_perm_${item.key.name.lowercase()}")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Settings")
                    }
                }
            }
        }
    }
}

@Composable
fun GoogleLoginScreen(
    isBusy: Boolean,
    errorMessage: String?,
    onContinueWithGoogle: () -> Unit,
    onContinueOffline: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val cloudReady = remember { SupabaseConfig.isCloudAuthReady() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SpendlySymbolBadge(containerSize = 84.dp, symbolPadding = 14.dp, cornerRadius = 22.dp)
            Spacer(Modifier.height(14.dp))
            Text("Step 2 of 3 • Account", style = MaterialTheme.typography.labelLarge, color = spendlyColors.primaryGreen)
            Spacer(Modifier.height(4.dp))
            Text("Sign in to Spendly Cloud", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Sign in with Google via Supabase OAuth to enable encrypted two-way sync, cross-device restore, and account-isolated storage.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))

            if (!cloudReady) {
                SpendlyCard {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = spendlyColors.warning, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Supabase Credentials Required for Cloud Login", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = spendlyColors.warning)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                SupabaseConfig.missingConfigSummary(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            if (errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = spendlyColors.expense.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, spendlyColors.expense.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = spendlyColors.expense, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = spendlyColors.expense)
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            Button(
                onClick = onContinueWithGoogle,
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = spendlyColors.primaryGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("continue_with_google_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(10.dp))
                    Text("Connecting to Google & Supabase...")
                } else {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Continue with Google", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onContinueOffline,
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("continue_offline_local_button")
            ) {
                Text("Continue in Local Offline Mode")
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "No OAuth client secrets or service-role keys are stored in this APK. You can connect Google Cloud Sync anytime from Account Profile.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PinCreationStepScreen(
    isConfirmStep: Boolean,
    errorMessage: String?,
    onBack: (() -> Unit)?,
    onSubmitPin: (String) -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    var pinInput by remember(isConfirmStep) { mutableStateOf("") }

    LaunchedEffect(errorMessage) {
        if (errorMessage != null) pinInput = ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(spendlyColors.primaryGreen.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = spendlyColors.primaryGreen, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (isConfirmStep) "Step 3 of 3 • Confirm 6-Digit PIN" else "Step 3 of 3 • Create 6-Digit PIN",
                style = MaterialTheme.typography.labelLarge,
                color = spendlyColors.primaryGreen
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isConfirmStep) "Re-enter your 6-digit PIN" else "Set Your Mandatory 6-Digit PIN",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isConfirmStep) {
                    "Confirm your 6-digit PIN to encrypt and protect your Spendly vault."
                } else {
                    "Stored with PBKDF2-HMAC-SHA256 (120,000 rounds) and Android Keystore AES-256-GCM."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (errorMessage != null) {
                Spacer(Modifier.height(10.dp))
                Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = spendlyColors.expense, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(22.dp))

            PinPadView(
                pinLength = pinInput.length,
                maxLength = 6,
                showBiometric = false,
                onDigit = { digit ->
                    if (pinInput.length < 6) {
                        val next = pinInput + digit
                        pinInput = next
                        if (next.length == 6) {
                            onSubmitPin(next)
                        }
                    }
                },
                onBackspace = {
                    if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                },
                onBiometricClick = {}
            )

            Spacer(Modifier.height(18.dp))

            SpendlyGradientButton(
                text = if (isConfirmStep) "Confirm 6-Digit PIN" else "Next: Confirm PIN",
                onClick = { onSubmitPin(pinInput) },
                enabled = pinInput.length == 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (isConfirmStep) "confirm_pin_submit" else "create_pin_submit")
            )

            if (onBack != null) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onBack) {
                    Text("Change Entered PIN")
                }
            }
        }
    }
}

@Composable
fun FingerprintSetupScreen(
    availability: FingerprintAvailability,
    onEnableConfirmed: () -> Unit,
    onSkip: () -> Unit
) {
    val context = LocalContext.current
    val spendlyColors = LocalSpendlyColors.current
    var promptError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 400.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(spendlyColors.primaryGreen.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = "Fingerprint sensor", tint = spendlyColors.primaryGreen, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text("Enable Fingerprint Unlock", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Unlock Spendly instantly with your enrolled fingerprint sensor. Your 6-digit PIN always remains available as fallback.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            SpendlyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = spendlyColors.primaryGreen, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = FingerprintAuthManager.statusDescription(availability),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (promptError != null) {
                Spacer(Modifier.height(10.dp))
                Text(promptError!!, style = MaterialTheme.typography.bodySmall, color = spendlyColors.expense, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(24.dp))

            if (availability == FingerprintAvailability.READY) {
                SpendlyGradientButton(
                    text = "Verify & Enable Fingerprint",
                    onClick = {
                        val activity = context.findFragmentActivity()
                        if (activity != null) {
                            FingerprintAuthManager.authenticate(
                                activity = activity,
                                title = "Enable Spendly Fingerprint",
                                subtitle = "Touch the fingerprint sensor to confirm",
                                onSuccess = onEnableConfirmed,
                                onError = { err -> promptError = err }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("enable_fingerprint_onboarding")
                )
                Spacer(Modifier.height(10.dp))
            }

            OutlinedButton(
                onClick = onSkip,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("skip_fingerprint_onboarding")
            ) {
                Text("Use 6-Digit PIN Only")
            }
        }
    }
}
