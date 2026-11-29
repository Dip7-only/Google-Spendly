package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.SpendlyApplication
import com.example.widget.SpendlySummaryWidgetProvider
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class BudgetCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val app = applicationContext as SpendlyApplication
            val repo = app.container.repository
            val settings = repo.settingsFlow.first()

            // Refresh home screen widget with latest balances
            SpendlySummaryWidgetProvider.requestRefresh(applicationContext)

            // Run automatic daily local backup if opted in
            if (settings.autoBackupEnabled) {
                val hoursSinceBackup = (System.currentTimeMillis() - settings.lastBackupAtMillis) / (1000L * 60L * 60L)
                if (hoursSinceBackup >= 20L) {
                    repo.runAutoLocalBackup(applicationContext)
                }
            }

            if (settings.notificationsEnabled) {
                val smartAlerts = repo.evaluateAllNotifications()
                if (smartAlerts.isNotEmpty()) {
                    BudgetAlertNotifier.notifySmartAlerts(applicationContext, smartAlerts)
                }
            }
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "spendly_daily_budget_check"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<BudgetCheckWorker>(12, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun runImmediateCheck(context: Context) {
            val request = OneTimeWorkRequestBuilder<BudgetCheckWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
