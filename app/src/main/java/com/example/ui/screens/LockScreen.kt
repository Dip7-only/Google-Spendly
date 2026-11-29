package com.example.ui.screens

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.data.security.FingerprintAuthManager
import com.example.domain.model.AccountMode
import com.example.domain.model.FingerprintAvailability
import com.example.ui.components.PinPadView
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.components.SpendlySymbolBadge
import com.example.ui.components.SpendlyWordmark
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.SpendlyBackground
import kotlinx.coroutines.delay

@Composable
fun LockScreen(
    biometricEnabled: Boolean,
    errorMessage: String?,
    lockoutUntilMillis: Long = 0L,
    accountMode: AccountMode = AccountMode.LOCAL_OFFLINE,
    onSubmitPin: (String) -> Unit,
    onBiometricSuccess: () -> Unit,
    onFingerprintEnrollmentInvalidated: () -> Unit = {},
    onForgotPinRecoverViaGoogle: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val spendlyColors = LocalSpendlyColors.current
    var pinInput by remember { mutableStateOf("") }
    var fpStatusMessage by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }

    var remainingLockoutSeconds by remember(lockoutUntilMillis) {
        mutableLongStateOf(((lockoutUntilMillis - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L))
    }

    LaunchedEffect(lockoutUntilMillis) {
        while (true) {
            val left = ((lockoutUntilMillis - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
            remainingLockoutSeconds = left
            if (left <= 0L) break
            delay(500L)
        }
    }
    val isLockedOut = remainingLockoutSeconds > 0L

    val fpAvailability = remember(context, biometricEnabled) {
        if (!biometricEnabled) FingerprintAvailability.NO_HARDWARE
        else FingerprintAuthManager.checkAvailability(context)
    }
    val canUseFingerprint = biometricEnabled && fpAvailability == FingerprintAvailability.READY

    fun launchFingerprintPrompt() {
        val activity = context.findFragmentActivity() ?: return
        FingerprintAuthManager.authenticate(
            activity = activity,
            title = "Unlock Spendly",
            subtitle = "Use your fingerprint sensor or switch to your 6-digit PIN",
            onSuccess = onBiometricSuccess,
            onError = { err -> fpStatusMessage = err },
            onEnrollmentInvalidated = onFingerprintEnrollmentInvalidated
        )
    }

    LaunchedEffect(canUseFingerprint, isLockedOut) {
        if (canUseFingerprint && !isLockedOut) {
            launchFingerprintPrompt()
        }
    }

    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            pinInput = ""
        }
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.widthIn(max = 360.dp)
        ) {
            SpendlySymbolBadge(
                containerSize = 84.dp,
                symbolPadding = 14.dp,
                cornerRadius = 22.dp
            )
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SpendlyBackground,
                border = BorderStroke(1.dp, spendlyColors.cardBorder)
            ) {
                SpendlyWordmark(
                    height = 20.dp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isLockedOut) "PIN temporarily locked (${remainingLockoutSeconds}s)" else "Enter your 6-digit PIN to unlock",
                style = MaterialTheme.typography.bodyMedium,
                color = if (isLockedOut) spendlyColors.expense else MaterialTheme.colorScheme.onSurfaceVariant
            )

            val visibleError = errorMessage ?: fpStatusMessage
            if (visibleError != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = visibleError,
                    style = MaterialTheme.typography.bodySmall,
                    color = spendlyColors.expense,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(24.dp))

            PinPadView(
                pinLength = pinInput.length,
                maxLength = 6,
                showBiometric = canUseFingerprint && !isLockedOut,
                onDigit = { d ->
                    if (!isLockedOut && pinInput.length < 6) {
                        val next = pinInput + d
                        pinInput = next
                        if (next.length == 6) {
                            onSubmitPin(next)
                        }
                    }
                },
                onBackspace = {
                    if (!isLockedOut && pinInput.isNotEmpty()) {
                        pinInput = pinInput.dropLast(1)
                    }
                },
                onBiometricClick = { launchFingerprintPrompt() }
            )

            Spacer(Modifier.height(22.dp))

            SpendlyGradientButton(
                text = if (isLockedOut) "Wait ${remainingLockoutSeconds}s" else "Unlock Spendly",
                onClick = { onSubmitPin(pinInput) },
                enabled = !isLockedOut && pinInput.length >= 4,
                modifier = Modifier
                    .widthIn(min = 210.dp)
                    .testTag("unlock_pin_button")
            )

            Spacer(Modifier.height(10.dp))

            TextButton(
                onClick = { showForgotDialog = true },
                modifier = Modifier.testTag("forgot_pin_button")
            ) {
                Text("Forgot 6-Digit PIN?")
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text("Forgot 6-Digit PIN") },
            text = {
                Text(
                    if (accountMode == AccountMode.GOOGLE_SUPABASE && onForgotPinRecoverViaGoogle != null) {
                        "To protect your financial data, Spendly requires fresh Google OAuth identity verification before letting you reset your 6-digit PIN."
                    } else {
                        "You are currently in Local Offline Mode without a linked Google account. For security, PIN cannot be bypassed locally without re-verifying a linked Google account."
                    }
                )
            },
            confirmButton = {
                if (accountMode == AccountMode.GOOGLE_SUPABASE && onForgotPinRecoverViaGoogle != null) {
                    TextButton(
                        onClick = {
                            showForgotDialog = false
                            onForgotPinRecoverViaGoogle()
                        }
                    ) {
                        Text("Verify with Google")
                    }
                } else {
                    TextButton(onClick = { showForgotDialog = false }) {
                        Text("Understood")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

fun Context.findFragmentActivity(): FragmentActivity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is FragmentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
