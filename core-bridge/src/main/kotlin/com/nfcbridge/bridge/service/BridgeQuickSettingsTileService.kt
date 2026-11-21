package com.nfcbridge.bridge.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android Quick Settings Tile allowing users to toggle the NFC Bridge link directly
 * from the notification shade.
 */
class BridgeQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val next = !_tileBridgeRequestedActive.value
        _tileBridgeRequestedActive.value = next
        if (next) {
            BridgeForegroundService.startOrUpdate(
                context = this,
                title = "NFC Bridge activo",
                subtitle = "Iniciado desde panel rápido",
                isPaused = false
            )
        } else {
            BridgeForegroundService.stop(this)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val active = _tileBridgeRequestedActive.value
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "NFC Bridge"
        tile.updateTile()
    }

    companion object {
        private val _tileBridgeRequestedActive = MutableStateFlow(false)
        val tileBridgeRequestedActive: StateFlow<Boolean> = _tileBridgeRequestedActive.asStateFlow()

        fun syncExternalState(active: Boolean) {
            _tileBridgeRequestedActive.value = active
        }
    }
}
