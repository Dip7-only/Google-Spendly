package com.example.data.security

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.automation.SpendlyNotificationListenerService
import com.example.domain.model.FingerprintAvailability
import com.example.domain.model.ManagedPermissionKey
import com.example.domain.model.PermissionAuditItem
import com.example.domain.model.PermissionGrantStatus

/**
 * Inspects real Android permission & hardware states without ever faking approval.
 * Only inspects permissions genuinely used by SPENDLY 4.0 features (Play Policy compliant).
 */
object PermissionAuditor {

    fun auditPermissions(
        context: Context,
        activity: Activity? = null,
        notificationAskedBefore: Boolean = false
    ): List<PermissionAuditItem> {
        val notifStatus = resolveNotificationStatus(context, activity, notificationAskedBefore)
        val listenerEnabled = isNotificationListenerEnabled(context)
        val fpStatus = FingerprintAuthManager.checkAvailability(context)

        return listOf(
            PermissionAuditItem(
                key = ManagedPermissionKey.INTERNET,
                title = "Internet & Network State",
                purpose = "Used for optional Spendly AI insights and checking official GitHub Release updates. All core finance tracking works 100% offline with zero account required.",
                status = PermissionGrantStatus.NOT_REQUIRED,
                isRuntimeRequestable = false,
                isOptional = false,
                policyNote = "Normal install-time permission (no runtime popup required). Cleartext HTTP is blocked."
            ),
            PermissionAuditItem(
                key = ManagedPermissionKey.NOTIFICATIONS,
                title = "Notifications (Android 13+)",
                purpose = "Delivers 50%/80%/100% budget milestone alerts, EMI & bill reminders, and low wallet balance alerts.",
                status = notifStatus,
                isRuntimeRequestable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    notifStatus != PermissionGrantStatus.GRANTED &&
                    notifStatus != PermissionGrantStatus.PERMANENTLY_DENIED,
                isOptional = true,
                policyNote = "Optional runtime permission. Denying this never blocks expense tracking."
            ),
            PermissionAuditItem(
                key = ManagedPermissionKey.NOTIFICATION_LISTENER,
                title = "Payment Notification Access (Auto-Track)",
                purpose = "Opt-in Play-compliant alternative to SMS inbox access. Detects bank/UPI transaction notifications to queue expenses while strictly ignoring OTPs, PINs, and passwords.",
                status = if (listenerEnabled) PermissionGrantStatus.GRANTED else PermissionGrantStatus.DENIED,
                isRuntimeRequestable = false,
                isOptional = true,
                policyNote = "SPENDLY ${com.example.BuildConfig.VERSION_NAME} does NOT request READ_SMS or RECEIVE_SMS to protect your privacy and comply with Google Play policy."
            ),
            PermissionAuditItem(
                key = ManagedPermissionKey.FINGERPRINT_HARDWARE,
                title = "Fingerprint Hardware",
                purpose = "Optional fast unlock (OFF by default) using Android BiometricPrompt (BIOMETRIC_STRONG). Face Unlock is strictly excluded; your 6-digit PIN always works as fallback.",
                status = when (fpStatus) {
                    FingerprintAvailability.READY -> PermissionGrantStatus.GRANTED
                    FingerprintAvailability.NO_HARDWARE -> PermissionGrantStatus.UNAVAILABLE
                    else -> PermissionGrantStatus.DENIED
                },
                isRuntimeRequestable = false,
                isOptional = true,
                policyNote = FingerprintAuthManager.statusDescription(fpStatus)
            )
        )
    }

    fun isNotificationPermissionGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun resolveNotificationStatus(
        context: Context,
        activity: Activity?,
        askedBefore: Boolean
    ): PermissionGrantStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return PermissionGrantStatus.NOT_REQUIRED
        }
        if (isNotificationPermissionGranted(context)) {
            return PermissionGrantStatus.GRANTED
        }
        if (askedBefore && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            return PermissionGrantStatus.PERMANENTLY_DENIED
        }
        return PermissionGrantStatus.DENIED
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val expected = ComponentName(context, SpendlyNotificationListenerService::class.java).flattenToString()
        return enabled.split(":").any { it.equals(expected, ignoreCase = true) }
    }

    fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openBiometricEnrollSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
                )
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            openAppSettings(context)
        }
    }
}
