package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.BudgetAlertEvaluation
import com.example.data.repository.SmartAlertChannel
import com.example.data.repository.SpendlySmartNotification
import com.example.domain.model.BudgetAlertStatus
import com.example.domain.model.CurrencyOption
import com.example.domain.util.MoneyFormatter

object BudgetAlertNotifier {

    const val CHANNEL_BUDGET = "spendly_budget_alerts"
    const val CHANNEL_BILLS_EMI = "spendly_bills_emi_alerts"
    const val CHANNEL_INSIGHTS = "spendly_smart_insights"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_BUDGET,
                "Budget & Balance Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "50%, 80%, and 100% budget milestone alerts and low wallet balance warnings."
            },
            NotificationChannel(
                CHANNEL_BILLS_EMI,
                "EMI, Bills & Subscriptions",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Upcoming EMI due dates, subscription renewals, and recurring bill reminders."
            },
            NotificationChannel(
                CHANNEL_INSIGHTS,
                "Daily Summary & Milestones",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Daily spending summaries, unusual expense flags, and savings goal milestones."
            }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    private fun createLaunchIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun notifyAlerts(
        context: Context,
        alerts: List<BudgetAlertEvaluation>,
        currency: CurrencyOption
    ) {
        if (alerts.isEmpty() || !canPostNotifications(context)) return
        ensureChannel(context)

        val top = alerts.first()
        val spentStr = MoneyFormatter.format(top.spentMinor, currency)
        val limitStr = MoneyFormatter.format(top.limitMinor, currency)

        val title = if (top.status == BudgetAlertStatus.EXCEEDED) {
            "${top.label} Exceeded"
        } else {
            "Approaching ${top.label}"
        }
        val body = if (alerts.size == 1) {
            "Spent $spentStr of $limitStr limit."
        } else {
            "$title ($spentStr / $limitStr) and ${alerts.size - 1} other budget alert(s)."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_BUDGET)
            .setSmallIcon(R.drawable.ic_stat_spendly)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(createLaunchIntent(context))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(1001, notification)
        }
    }

    fun notifySmartAlerts(context: Context, alerts: List<SpendlySmartNotification>) {
        if (alerts.isEmpty() || !canPostNotifications(context)) return
        ensureChannel(context)
        val launchIntent = createLaunchIntent(context)
        val nm = NotificationManagerCompat.from(context)

        // Dispatch up to 4 notifications per cycle to prevent notification fatigue
        alerts.take(4).forEach { alert ->
            val channelId = when (alert.channel) {
                SmartAlertChannel.BUDGET -> CHANNEL_BUDGET
                SmartAlertChannel.BILLS_EMI -> CHANNEL_BILLS_EMI
                SmartAlertChannel.INSIGHTS -> CHANNEL_INSIGHTS
            }
            val priority = when (alert.channel) {
                SmartAlertChannel.BILLS_EMI -> NotificationCompat.PRIORITY_HIGH
                SmartAlertChannel.BUDGET -> NotificationCompat.PRIORITY_DEFAULT
                SmartAlertChannel.INSIGHTS -> NotificationCompat.PRIORITY_LOW
            }
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_spendly)
                .setContentTitle(alert.title)
                .setContentText(alert.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.body))
                .setContentIntent(launchIntent)
                .setPriority(priority)
                .setAutoCancel(true)
                .build()

            runCatching {
                nm.notify(alert.notificationId, notification)
            }
        }
    }

    fun notifyBackupFailure(context: Context, reason: String) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_BUDGET)
            .setSmallIcon(R.drawable.ic_stat_spendly)
            .setContentTitle("Cloud Backup Needs Attention")
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
            .setContentIntent(createLaunchIntent(context))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(1099, notification)
        }
    }
}
