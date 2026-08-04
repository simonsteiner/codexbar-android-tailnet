package com.codexbar.android.core.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "codexbar_settings")

/**
 * App configuration.
 *
 * Deliberately plain (not encrypted) storage: against the tailnet proxy there is no credential to
 * protect — just a hostname. The optional [dashboardToken] exists only for pointing the app
 * straight at `codexbar serve`, which is the deployment that does put a secret on the device.
 */
@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val TOKEN = stringPreferencesKey("dashboard_token")
        val REFRESH_MINUTES = longPreferencesKey("refresh_minutes")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val THRESHOLD = intPreferencesKey("notify_threshold_percent")
        val LAST_SNAPSHOT = stringPreferencesKey("last_snapshot_json")
        val ALERTED = stringSetPreferencesKey("alerted_windows")
    }

    val serverUrl: Flow<String> = context.dataStore.data.map { it[Keys.SERVER_URL].orEmpty() }
    val dashboardToken: Flow<String> = context.dataStore.data.map { it[Keys.TOKEN].orEmpty() }
    val refreshIntervalMinutes: Flow<Long> =
        context.dataStore.data.map { it[Keys.REFRESH_MINUTES] ?: DEFAULT_REFRESH_MINUTES }
    val notificationsEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.NOTIFICATIONS] ?: true }
    val notifyThresholdPercent: Flow<Int> =
        context.dataStore.data.map { it[Keys.THRESHOLD] ?: DEFAULT_THRESHOLD }

    /** Raw last-good snapshot body, so the widget and a cold launch have something to show. */
    val lastSnapshotJson: Flow<String> =
        context.dataStore.data.map { it[Keys.LAST_SNAPSHOT].orEmpty() }

    suspend fun setServerUrl(value: String) = edit { it[Keys.SERVER_URL] = value.trim() }

    suspend fun setDashboardToken(value: String) = edit { it[Keys.TOKEN] = value.trim() }

    suspend fun setRefreshIntervalMinutes(value: Long) = edit {
        // WorkManager will not run periodic work more often than every 15 minutes.
        it[Keys.REFRESH_MINUTES] = value.coerceAtLeast(MIN_REFRESH_MINUTES)
    }

    suspend fun setNotificationsEnabled(value: Boolean) = edit { it[Keys.NOTIFICATIONS] = value }

    suspend fun setNotifyThresholdPercent(value: Int) = edit {
        it[Keys.THRESHOLD] = value.coerceIn(1, 100)
    }

    suspend fun setLastSnapshotJson(value: String) = edit { it[Keys.LAST_SNAPSHOT] = value }

    /** Window keys already alerted on, so a threshold fires once per crossing, not per refresh. */
    val alertedWindows: Flow<Set<String>> =
        context.dataStore.data.map { it[Keys.ALERTED] ?: emptySet() }

    suspend fun setAlertedWindows(value: Set<String>) = edit { it[Keys.ALERTED] = value }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    companion object {
        const val DEFAULT_REFRESH_MINUTES = 30L
        const val MIN_REFRESH_MINUTES = 15L
        const val DEFAULT_THRESHOLD = 90

        /**
         * Resolves the snapshot endpoint for a user-entered base URL.
         *
         * With a token we talk to `codexbar serve` directly; without one we talk to the tailnet
         * proxy, which injects the token host-side. A URL that already names a path is trusted
         * as-is so unusual deployments stay reachable.
         */
        fun snapshotUrl(baseUrl: String, hasToken: Boolean): String {
            val trimmed = baseUrl.trim().trimEnd('/')
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "https://$trimmed"
            }
            val alreadyHasPath = withScheme
                .substringAfter("://", "")
                .substringAfter('/', "")
                .isNotEmpty()
            if (alreadyHasPath) return withScheme
            return if (hasToken) "$withScheme/dashboard/v1/snapshot" else "$withScheme/api/snapshot"
        }
    }
}
