package com.codexbar.android.core.tile

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.codexbar.android.core.domain.repository.SnapshotRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Quick Settings tile showing the tightest window at a glance.
 *
 * Reads the cached snapshot only — a tile listener is not the place to make a network call that
 * could take as long as a full provider fan-out.
 */
@AndroidEntryPoint
class QuotaTileService : TileService() {

    @Inject
    lateinit var repository: SnapshotRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun updateTile() {
        scope.launch {
            val snapshot = repository.cached()
            val tightest = snapshot?.mostConsumedWindow()
            val label = when {
                tightest == null -> "CodexBar"
                else -> "${tightest.first.name} ${tightest.second.remainingPercent}% left"
            }
            withContext(Dispatchers.Main) {
                qsTile?.apply {
                    state = if (tightest == null) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
                    this.label = label
                    updateTile()
                }
            }
        }
    }
}
