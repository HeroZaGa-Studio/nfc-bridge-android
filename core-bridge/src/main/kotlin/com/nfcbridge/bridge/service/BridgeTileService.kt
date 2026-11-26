package com.nfcbridge.bridge.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.nfcbridge.bridge.BridgeSessionHolder
import com.nfcbridge.bridge.LedStatus
import com.nfcbridge.bridge.PauseReason
import com.nfcbridge.ui.R

/**
 * Quick Settings Tile conectado a `BridgeSessionHolder` para consultar o pausar/reanudar
 * el puente NFC Bridge con un solo toque desde el panel de ajustes rápidos.
 */
@RequiresApi(Build.VERSION_CODES.N)
class BridgeTileService : TileService() {

    override fun onTileAdded() {
        super.onTileAdded()
        refreshTile()
    }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val engine = BridgeSessionHolder.currentEngineOrNull()
        val activeProfile = engine?.profileRepository?.activeProfile?.value
        val hasLiveSession = engine != null &&
            activeProfile != null &&
            (engine.ledStatus.value == LedStatus.GREEN || engine.ledStatus.value == LedStatus.AMBER)

        if (!hasLiveSession) {
            refreshTile()
            launchMainApp()
            return
        }

        val currentEngine = engine ?: return
        val reason = currentEngine.pauseReason.value
        if (!currentEngine.isPaused.value) {
            currentEngine.setPaused(true)
            refreshTile()
        } else if (reason == PauseReason.MANUAL || BridgeSessionHolder.isAppInForeground) {
            currentEngine.setPaused(false)
            refreshTile()
        } else {
            // Para motivos que requieren traer NFC Bridge a primer plano (minimizada / NFC off),
            // abrimos la app directamente para reactivar ReaderMode o mostrar el aviso.
            launchMainApp()
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val engine = BridgeSessionHolder.currentEngineOrNull()
        val activeProfile = engine?.profileRepository?.activeProfile?.value
        val ledStatus = engine?.ledStatus?.value ?: LedStatus.RED
        val isPaused = engine?.isPaused?.value == true
        val pauseReason = engine?.pauseReason?.value ?: PauseReason.NONE
        val hasLiveSession = engine != null &&
            activeProfile != null &&
            (ledStatus == LedStatus.GREEN || ledStatus == LedStatus.AMBER)

        val isActive = hasLiveSession && !isPaused
        tile.icon = Icon.createWithResource(this, R.drawable.ic_symbols_nfc)
        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = activeProfile?.name ?: "NFC Bridge"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !hasLiveSession -> getString(R.string.tile_disconnected)
                !isPaused -> getString(R.string.tile_connected)
                pauseReason == PauseReason.MINIMIZED -> getString(R.string.tile_paused_minimized)
                pauseReason == PauseReason.SCREEN_LOCKED -> getString(R.string.tile_paused_locked)
                pauseReason == PauseReason.NFC_DISABLED -> getString(R.string.tile_paused_nfc)
                else -> getString(R.string.tile_paused)
            }
        }
        tile.updateTile()
    }

    private fun launchMainApp() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        } ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
