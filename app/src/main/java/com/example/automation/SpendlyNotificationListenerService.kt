package com.example.automation

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.SpendlyApplication
import com.example.domain.model.AutoTrackSource
import com.example.domain.util.TransactionMessageParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Play-policy compliant opt-in NotificationListenerService.
 * Only inspects notifications from allowlisted payment/bank/messaging apps when the user
 * has explicitly enabled Notification Access in Android Settings AND turned on Auto-Track in Spendly.
 * Never logs or stores OTPs, UPI PINs, passwords, or banking credentials.
 */
class SpendlyNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val pkg = posted.packageName ?: return
        if (pkg == packageName) return
        if (!isEligiblePackage(pkg)) return

        val extras = posted.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        val combined = "$title $text".trim()
        if (combined.length < 10) return

        // Immediate security filter before touching coroutine/storage
        if (TransactionMessageParser.isSecuritySensitiveMessage(combined)) return

        serviceScope.launch {
            runCatching {
                val app = applicationContext as? SpendlyApplication ?: return@launch
                val repo = app.container.repository
                val settings = repo.settingsFlow.first()
                if (!settings.autoTrackingEnabled) return@launch

                repo.ingestAutomatedMessage(
                    sender = title.ifBlank { pkg.substringAfterLast('.') },
                    rawText = combined,
                    source = AutoTrackSource.NOTIFICATION,
                    autoApproveIfHighConfidence = settings.autoApproveHighConfidence
                )
            }.onFailure { err ->
                Log.w(TAG, "Auto-track notification skipped: ${err.localizedMessage}")
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun isEligiblePackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return ALLOWED_PACKAGE_KEYWORDS.any { lower.contains(it) }
    }

    companion object {
        private const val TAG = "SpendlyAutoTrack"

        private val ALLOWED_PACKAGE_KEYWORDS = listOf(
            "paisa", "gpay", "phonepe", "paytm", "bhim", "cred", "amazon",
            "bkash", "nagad", "rocket", "upay",
            "hdfc", "icici", "sbi", "axis", "kotak", "idfc", "indusind", "yesbank", "pnb", "bob", "canara", "brac", "dutchbangla", "citybank",
            "messaging", "mms", "sms", "messages"
        )

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val expected = ComponentName(context, SpendlyNotificationListenerService::class.java).flattenToString()
            return enabledListeners.contains(expected, ignoreCase = true) ||
                enabledListeners.contains(context.packageName, ignoreCase = true)
        }

        fun openNotificationAccessSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
