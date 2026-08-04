package com.codexbar.android.feature.dashboard

import com.codexbar.android.core.domain.model.AppError
import com.codexbar.android.core.domain.model.Snapshot

/**
 * A single state object rather than a sealed hierarchy, because the interesting states overlap:
 * the app routinely shows a cached snapshot *and* an error banner at once when the host is asleep.
 * Modelling that as mutually exclusive states forced a choice between showing stale data and
 * showing the failure, when the honest answer is both.
 */
data class DashboardUiState(
    val snapshot: Snapshot? = null,
    val isRefreshing: Boolean = false,
    val error: AppError? = null,
    /** True when the shown snapshot came from cache and no successful fetch has landed since. */
    val isFromCache: Boolean = false,
    /** True when the snapshot is older than the host's own staleness hint. */
    val isStale: Boolean = false
) {
    val hasContent: Boolean get() = snapshot?.providers?.isNotEmpty() == true
    val isInitialLoad: Boolean get() = snapshot == null && isRefreshing
    val isEmpty: Boolean get() = snapshot != null && snapshot.providers.isEmpty()
}
