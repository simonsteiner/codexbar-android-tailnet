package com.codexbar.android.core.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.codexbar.android.core.domain.model.ProviderUsage
import com.codexbar.android.core.domain.repository.SnapshotRepository
import com.codexbar.android.ui.theme.CodexBarTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Widget setup: pick which providers this instance shows.
 *
 * The list comes from the cached snapshot rather than a fixed enum, so it reflects whatever the
 * host actually has enabled. Selecting nothing means "whatever is closest to its limit".
 */
@AndroidEntryPoint
class WidgetConfigurationActivity : ComponentActivity() {

    @Inject
    lateinit var repository: SnapshotRepository

    @Inject
    lateinit var widgetPrefs: WidgetPrefsManager

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Cancelled unless the user explicitly confirms, per the widget-binding contract.
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            CodexBarTheme {
                val providers by produceState(initialValue = emptyList<ProviderUsage>()) {
                    value = repository.cached()?.providers.orEmpty()
                }
                val selected = remember { mutableStateOf(widgetPrefs.getSelectedProviders(appWidgetId)) }

                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Show providers", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Leave all unchecked to show whichever windows are closest to " +
                            "their limit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (providers.isEmpty()) {
                        Text(
                            "No cached data yet — open CodexBar once, then add the widget.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(providers, key = { it.id }) { provider ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selected.value = selected.value.toMutableSet().apply {
                                            if (!add(provider.id)) remove(provider.id)
                                        }
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = provider.id in selected.value,
                                    onCheckedChange = null
                                )
                                Text(provider.name, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }

                    Button(
                        onClick = { confirm(selected.value) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add widget")
                    }
                }
            }
        }
    }

    private fun confirm(selection: Set<String>) {
        widgetPrefs.saveSelectedProviders(appWidgetId, selection)
        lifecycleScope.launch {
            QuotaGlanceWidget.refreshAll(this@WidgetConfigurationActivity)
            setResult(
                RESULT_OK,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            )
            finish()
        }
    }
}
