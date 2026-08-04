package com.codexbar.android.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codexbar.android.core.domain.model.Result
import com.codexbar.android.core.domain.repository.SnapshotRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: SnapshotRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        // Paint the cache first so a launch is never a blank screen, then refresh behind it.
        viewModelScope.launch {
            repository.cached()?.let { cached ->
                _uiState.update {
                    it.copy(
                        snapshot = cached,
                        isFromCache = true,
                        isStale = cached.isStaleAt(Instant.now())
                    )
                }
            }
            refresh()
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            when (val result = repository.fetch()) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        snapshot = result.value,
                        isRefreshing = false,
                        error = null,
                        isFromCache = false,
                        isStale = result.value.isStaleAt(Instant.now())
                    )
                }
                // Keep whatever is on screen. Losing the last known numbers because a refresh
                // failed is strictly worse than showing them next to a banner.
                is Result.Failure -> _uiState.update {
                    it.copy(isRefreshing = false, error = result.error)
                }
            }
        }
    }

    fun dismissError() = _uiState.update { it.copy(error = null) }
}
