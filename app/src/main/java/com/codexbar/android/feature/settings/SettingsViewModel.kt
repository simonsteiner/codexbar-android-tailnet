package com.codexbar.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codexbar.android.core.domain.model.Result
import com.codexbar.android.core.domain.repository.SnapshotRepository
import com.codexbar.android.core.settings.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val repository: SnapshotRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    serverUrl = settings.serverUrl.first(),
                    dashboardToken = settings.dashboardToken.first(),
                    refreshIntervalMinutes = settings.refreshIntervalMinutes.first(),
                    notificationsEnabled = settings.notificationsEnabled.first(),
                    notifyThresholdPercent = settings.notifyThresholdPercent.first()
                )
            }
        }
    }

    // Edits are persisted as they happen; a Save button that can be missed is a support burden.
    fun onServerUrlChange(value: String) {
        _uiState.update { it.copy(serverUrl = value, testState = ConnectionTest.Idle) }
        viewModelScope.launch { settings.setServerUrl(value) }
    }

    fun onTokenChange(value: String) {
        _uiState.update { it.copy(dashboardToken = value, testState = ConnectionTest.Idle) }
        viewModelScope.launch { settings.setDashboardToken(value) }
    }

    fun onRefreshIntervalChange(minutes: Long) {
        val clamped = minutes.coerceAtLeast(SettingsStore.MIN_REFRESH_MINUTES)
        _uiState.update { it.copy(refreshIntervalMinutes = clamped) }
        viewModelScope.launch { settings.setRefreshIntervalMinutes(clamped) }
    }

    fun onNotificationsChange(enabled: Boolean) {
        _uiState.update { it.copy(notificationsEnabled = enabled) }
        viewModelScope.launch { settings.setNotificationsEnabled(enabled) }
    }

    fun onThresholdChange(percent: Int) {
        val clamped = percent.coerceIn(1, 100)
        _uiState.update { it.copy(notifyThresholdPercent = clamped) }
        viewModelScope.launch { settings.setNotifyThresholdPercent(clamped) }
    }

    fun testConnection() {
        viewModelScope.launch {
            _uiState.update { it.copy(testState = ConnectionTest.Running) }
            val result = repository.fetch()
            _uiState.update {
                it.copy(
                    testState = when (result) {
                        is Result.Success -> ConnectionTest.Success(result.value.providers.size)
                        is Result.Failure -> ConnectionTest.Failure(result.error.userMessage)
                    }
                )
            }
        }
    }
}
