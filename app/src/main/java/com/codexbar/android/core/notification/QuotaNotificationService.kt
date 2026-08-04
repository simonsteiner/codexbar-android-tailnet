package com.codexbar.android.core.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.codexbar.android.MainActivity
import com.codexbar.android.R
import com.codexbar.android.core.domain.model.ProviderUsage
import com.codexbar.android.core.domain.model.UsageWindow
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Threshold alerts.
 *
 * Fires when a window crosses the configured level, and only on the transition — the worker tracks
 * which windows have already alerted so a quota that sits at 95% for a day doesn't notify on every
 * refresh.
 */
@Singleton
class QuotaNotificationService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    init {
        createChannel()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Quota alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Fires when a provider's usage window passes your threshold."
        }
        context.getSystemService(NotificationManager::class.java)
            ?.createNotificationChannel(channel)
    }

    fun notifyThresholdCrossed(provider: ProviderUsage, window: UsageWindow) {
        val title = "${provider.name} · ${window.label}"
        val body = if (window.isExhausted) {
            "Exhausted. ${resetSuffix(window)}"
        } else {
            "${window.remainingPercent}% left (${window.usedPercent}% used). ${resetSuffix(window)}"
        }

        val intent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_quota)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()

        // POST_NOTIFICATIONS may be denied on 13+; the manager throws rather than no-ops.
        runCatching {
            NotificationManagerCompat.from(context)
                .notify("${provider.id}:${window.label}".hashCode(), notification)
        }
    }

    private fun resetSuffix(window: UsageWindow): String =
        window.resetsAt?.let { "Resets $it." } ?: "No reset reported."

    companion object {
        private const val CHANNEL_ID = "quota_alerts"

        /** Broadcast that [RefreshReceiver] turns into a one-off refresh. */
        const val ACTION_REFRESH = "com.codexbar.android.action.REFRESH"
    }
}
