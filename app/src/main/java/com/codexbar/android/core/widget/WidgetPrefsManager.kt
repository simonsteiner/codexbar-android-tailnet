package com.codexbar.android.core.widget

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Per-widget provider selection.
 *
 * This used to also cache usage values per service, because each provider was fetched separately
 * and the widget had no single source to read. Now the repository caches the whole snapshot, so
 * all this needs to remember is which providers a given widget instance shows.
 *
 * Backed by SharedPreferences rather than DataStore because widget deletion callbacks are not
 * suspending.
 */
@Singleton
class WidgetPrefsManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("codexbar_widget_prefs", Context.MODE_PRIVATE)
    }

    /** Empty means "no explicit choice" — the widget then shows the most-consumed windows. */
    fun saveSelectedProviders(appWidgetId: Int, providerIds: Set<String>) {
        prefs.edit().putStringSet(key(appWidgetId), providerIds).apply()
    }

    fun getSelectedProviders(appWidgetId: Int): Set<String> =
        prefs.getStringSet(key(appWidgetId), emptySet()).orEmpty()

    fun deleteWidgetConfig(appWidgetId: Int) {
        prefs.edit().remove(key(appWidgetId)).apply()
    }

    private fun key(appWidgetId: Int) = "widget_${appWidgetId}_providers"
}
