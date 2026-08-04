package com.codexbar.android.feature.settings

import com.codexbar.android.core.settings.SettingsStore

data class SettingsUiState(
    val serverUrl: String = "",
    /** Optional, and empty in the recommended setup — the tailnet proxy holds the token host-side. */
    val dashboardToken: String = "",
    val refreshIntervalMinutes: Long = SettingsStore.DEFAULT_REFRESH_MINUTES,
    val notificationsEnabled: Boolean = true,
    val notifyThresholdPercent: Int = SettingsStore.DEFAULT_THRESHOLD,
    val testState: ConnectionTest = ConnectionTest.Idle
) {
    /** What the app will actually call, so the user can see the resolved path before saving. */
    val resolvedUrl: String
        get() = if (serverUrl.isBlank()) "" else
            SettingsStore.snapshotUrl(serverUrl, hasToken = dashboardToken.isNotBlank())
}

sealed interface ConnectionTest {
    data object Idle : ConnectionTest
    data object Running : ConnectionTest
    data class Success(val providerCount: Int) : ConnectionTest
    data class Failure(val message: String) : ConnectionTest
}
