package com.codexbar.android.core.workmanager

import android.content.Context
import androidx.startup.Initializer
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import androidx.work.WorkManagerInitializer as AndroidWorkManagerInitializer

/**
 * Only one periodic job remains. The old token-refresh worker existed to keep on-device provider
 * OAuth tokens alive; the CodexBar host owns those now, so there is nothing here to refresh.
 */
class WorkManagerInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        schedulePeriodicRefresh(context)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> =
        listOf(AndroidWorkManagerInitializer::class.java)

    companion object {
        private const val QUOTA_WORK_NAME = "quota_periodic_refresh"
        const val MIN_INTERVAL_MINUTES = 15L

        fun schedulePeriodicRefresh(context: Context, intervalMinutes: Long = 30) {
            if (intervalMinutes <= 0) {
                WorkManager.getInstance(context).cancelUniqueWork(QUOTA_WORK_NAME)
                return
            }

            val request = PeriodicWorkRequestBuilder<QuotaRefreshWorker>(
                intervalMinutes.coerceAtLeast(MIN_INTERVAL_MINUTES), TimeUnit.MINUTES
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .addTag("quota_refresh")
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                QUOTA_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
