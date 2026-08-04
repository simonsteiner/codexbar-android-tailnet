package com.codexbar.android.core.workmanager

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.codexbar.android.core.domain.model.Result
import com.codexbar.android.core.domain.model.Snapshot
import com.codexbar.android.core.domain.repository.SnapshotRepository
import com.codexbar.android.core.notification.QuotaNotificationService
import com.codexbar.android.core.settings.SettingsStore
import com.codexbar.android.core.widget.QuotaGlanceWidget
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * Periodic background refresh: fetch, alert on newly-crossed thresholds, repaint the widget.
 *
 * One fetch covers every provider, so unlike the original — which refreshed three providers plus
 * their OAuth tokens independently — there is a single failure mode here.
 */
@HiltWorker
class QuotaRefreshWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val repository: SnapshotRepository,
    private val settings: SettingsStore,
    private val notifications: QuotaNotificationService
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return when (val fetched = repository.fetch()) {
            is com.codexbar.android.core.domain.model.Result.Success -> {
                maybeNotify(fetched.value)
                QuotaGlanceWidget.refreshAll(applicationContext)
                Result.success()
            }
            // Retry rather than fail: the host being asleep or off-tailnet is expected and
            // transient, and WorkManager's backoff is the right response to it.
            is com.codexbar.android.core.domain.model.Result.Failure -> Result.retry()
        }
    }

    /**
     * Alerts only on the *transition* past the threshold. Without remembering what already fired,
     * a window sitting at 95% would notify on every single refresh.
     */
    private suspend fun maybeNotify(snapshot: Snapshot) {
        if (!settings.notificationsEnabled.first()) return
        val threshold = settings.notifyThresholdPercent.first()
        val alreadyAlerted = settings.alertedWindows.first()
        val stillOver = mutableSetOf<String>()

        for (provider in snapshot.providers) {
            for (window in provider.windows) {
                val key = "${provider.id}:${window.label}"
                if (window.usedPercent < threshold) continue
                stillOver += key
                if (key !in alreadyAlerted) notifications.notifyThresholdCrossed(provider, window)
            }
        }

        // Drop keys that fell back under the threshold (a window reset), so the next crossing alerts.
        settings.setAlertedWindows(stillOver)
    }
}
