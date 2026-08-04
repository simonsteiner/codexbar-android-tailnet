package com.codexbar.android.core.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codexbar.android.core.di.SnapshotEntryPoint
import com.codexbar.android.core.domain.model.ProviderUsage
import com.codexbar.android.core.domain.model.UsageWindow
import dagger.hilt.android.EntryPointAccessors
import java.time.Duration
import java.time.Instant

/**
 * Home-screen widget.
 *
 * Renders from the repository's cached snapshot rather than fetching: `provideGlance` runs whenever
 * the launcher asks, which is far more often than we want to hit the host. [QuotaRefreshWorker]
 * owns refreshing and calls [refreshAll] afterwards.
 */
class QuotaGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            SnapshotEntryPoint::class.java
        )
        val snapshot = entryPoint.snapshotRepository().cached()
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val selected = entryPoint.widgetPrefsManager().getSelectedProviders(appWidgetId)

        val rows = snapshot?.windowsByUrgency()
            ?.filter { (provider, _) -> selected.isEmpty() || provider.id in selected }
            ?.take(MAX_ROWS)
            .orEmpty()

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(GlanceTheme.colors.widgetBackground)
                        .padding(12.dp)
                ) {
                    if (rows.isEmpty()) {
                        Text(
                            text = if (snapshot == null) "Open CodexBar to connect"
                            else "No usage windows",
                            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp)
                        )
                    } else {
                        rows.forEach { (provider, window) ->
                            WindowRow(provider, window)
                            Spacer(GlanceModifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun WindowRow(provider: ProviderUsage, window: UsageWindow) {
        Column(modifier = GlanceModifier.fillMaxWidth()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${provider.name} · ${window.label}",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    // Leads with headroom, matching the phone and PWA surfaces.
                    text = "${window.remainingPercent}% left",
                    style = TextStyle(
                        color = ColorProvider(barColor(window)),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(GlanceModifier.height(3.dp))
            ProgressBar(window)
            window.resetsAt?.let {
                Text(
                    text = "resets in ${formatCountdown(it)}",
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp)
                )
            }
        }
    }

    /**
     * Glance has no progress primitive, so the bar is two backgrounded boxes. Widths are whole
     * percentage steps because Glance resolves sizes at composition time, not layout time.
     */
    @Composable
    private fun ProgressBar(window: UsageWindow) {
        val filledSteps = (window.utilization * BAR_STEPS).toInt().coerceIn(0, BAR_STEPS)
        Row(modifier = GlanceModifier.fillMaxWidth().height(4.dp)) {
            repeat(BAR_STEPS) { index ->
                Spacer(
                    GlanceModifier
                        .defaultWeight()
                        .height(4.dp)
                        .background(
                            if (index < filledSteps) ColorProvider(barColor(window))
                            else ColorProvider(Color(0xFF2A2A32))
                        )
                )
            }
        }
    }

    private fun barColor(window: UsageWindow): Color = when {
        window.utilization >= 0.90 -> Color(0xFFF5455C)
        window.utilization >= 0.75 -> Color(0xFFF5A524)
        else -> Color(0xFF16D3B4)
    }

    private fun formatCountdown(resetsAt: Instant): String {
        val minutes = Duration.between(Instant.now(), resetsAt).toMinutes()
        if (minutes <= 0) return "now"
        val days = minutes / 1440
        val hours = (minutes % 1440) / 60
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${minutes % 60}m"
            else -> "${minutes}m"
        }
    }

    companion object {
        private const val MAX_ROWS = 4
        private const val BAR_STEPS = 20

        suspend fun refreshAll(context: Context) {
            QuotaGlanceWidget().updateAll(context)
        }
    }
}
