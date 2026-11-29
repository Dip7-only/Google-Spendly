package com.example.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.SpendlyApplication
import com.example.data.auth.SupabaseConfig
import com.example.domain.model.AccountMode
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager task for automatic two-way Supabase cloud synchronization
 * and scheduled encrypted cloud backups whenever network connectivity is available.
 */
class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SpendlyApplication ?: return Result.success()
        val container = app.container

        if (!SupabaseConfig.isSupabaseConfigured()) return Result.success()
        val authState = container.sessionStore.getCurrentState()
        if (authState.mode != AccountMode.GOOGLE_SUPABASE || authState.session == null) {
            return Result.success()
        }

        val syncOutcome = container.syncEngine.syncNow()
        if (!syncOutcome.succeeded) {
            if (syncOutcome.isOffline) return Result.retry()
            if (runAttemptCount < 3) return Result.retry()
        }

        val settings = container.settingsDataStore.getCurrentSettings()
        if (settings.autoCloudBackupEnabled) {
            val hoursSinceLastCloudBackup =
                (System.currentTimeMillis() - settings.lastCloudBackupAtMillis) / (1000L * 60L * 60L)
            if (settings.lastCloudBackupAtMillis == 0L || hoursSinceLastCloudBackup >= 24L) {
                val backupOutcome = container.syncEngine.uploadCloudBackup(isAutomatic = true)
                if (!backupOutcome.succeeded && settings.notificationsEnabled) {
                    BudgetAlertNotifier.notifyBackupFailure(applicationContext, backupOutcome.message)
                }
            }
        }

        return Result.success()
    }

    companion object {
        private const val PERIODIC_SYNC_WORK = "spendly_cloud_sync_periodic_v4"
        private const val IMMEDIATE_SYNC_WORK = "spendly_cloud_sync_immediate_v4"

        private fun connectedConstraints(): Constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<CloudSyncWorker>(30, TimeUnit.MINUTES)
                .setConstraints(connectedConstraints())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_SYNC_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun enqueueImmediate(context: Context) {
            val request = OneTimeWorkRequestBuilder<CloudSyncWorker>()
                .setConstraints(connectedConstraints())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_SYNC_WORK,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
