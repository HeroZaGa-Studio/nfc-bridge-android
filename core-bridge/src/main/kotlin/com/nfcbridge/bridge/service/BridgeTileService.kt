package com.nfcbridge.bridge.service

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.nfcbridge.ui.R

/**
 * Quick Settings Tile para activar o pausar NFC Bridge con un solo toque
 * desde el centro de control o barra de estado de Android.
 */
@RequiresApi(Build.VERSION_CODES.N)
class BridgeTileService : TileService() {

    override fun onTileAdded() {
        super.onTileAdded()
        updateTileState(isActive = false)
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTileState(isActive = false)
    }

    override fun onClick() {
        super.onClick()
        val currentTile = qsTile ?: return

        val isCurrentlyActive = currentTile.state == Tile.STATE_ACTIVE
        val newActiveState = !isCurrentlyActive

        updateTileState(newActiveState)

        if (newActiveState) {
            // Abrir la aplicación principal si se activa desde el Quick Tile
            val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            if (intent != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pendingIntent = android.app.PendingIntent.getActivity(
                        this,
                        0,
                        intent,
                        android.app.PendingIntent.FLAG_IMMUTABLE
                    )
                    startActivityAndCollapse(pendingIntent)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(intent)
                }
            }
        }
    }

    private fun updateTileState(isActive: Boolean) {
        val tile = qsTile ?: return
        tile.icon = android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_symbols_nfc)
        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "NFC Bridge"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isActive) getString(R.string.tile_connected) else getString(R.string.tile_disconnected)
        }
        tile.updateTile()
    }
}
