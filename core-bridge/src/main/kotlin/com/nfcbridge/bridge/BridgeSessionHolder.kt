package com.nfcbridge.bridge

import android.app.Activity
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.nfc.NfcAdapter
import android.os.Build
import android.service.quicksettings.TileService
import com.nfcbridge.bridge.model.PcProfileRepository
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.service.BridgeForegroundService
import com.nfcbridge.bridge.service.BridgeTileService
import com.nfcbridge.bridge.transport.UsbBridgeTransport
import com.nfcbridge.ui.settings.NfcBridgeLog
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Contenedor compartido de la sesión activa para que `MainActivity`,
 * `BridgeForegroundService` y `BridgeTileService` operen sobre
 * el mismo `BridgeEngine` y `NfcReaderManager`.
 */
object BridgeSessionHolder {

    private val scopeExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        NfcBridgeLog.logError("Scope", "Excepción no capturada en corrutina", throwable)
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + scopeExceptionHandler)

    @Volatile
    private var engineInstance: BridgeEngine? = null

    @Volatile
    private var stateSyncJob: Job? = null

    @Volatile
    var isAppInForeground: Boolean = false
        private set

    @Volatile
    var onEnableSyncRequested: (() -> Unit)? = null

    fun getOrCreateEngine(
        context: Context,
        settingsRepository: com.nfcbridge.bridge.settings.SettingsRepository? = null
    ): BridgeEngine {
        val existing = engineInstance
        if (existing != null) {
            if (settingsRepository != null && existing.settingsStateProvider == null) {
                existing.settingsStateProvider = { settingsRepository.settingsState.value }
            }
            return existing
        }

        return synchronized(this) {
            engineInstance ?: run {
                val appContext = context.applicationContext
                val nfcManager = NfcReaderManager(scope = appScope)
                val usbTransport = UsbBridgeTransport(scope = appScope)
                val profileRepository = PcProfileRepository(appContext)
                BridgeEngine(
                    nfcManager = nfcManager,
                    transport = usbTransport,
                    profileRepository = profileRepository,
                    context = appContext,
                    scope = appScope
                ).also { created ->
                    if (settingsRepository != null) {
                        created.settingsStateProvider = { settingsRepository.settingsState.value }
                    }
                    created.start()
                    engineInstance = created
                    startTileSyncObserver(appContext, created)
                }
            }
        }
    }

    private fun startTileSyncObserver(appContext: Context, engine: BridgeEngine) {
        stateSyncJob?.cancel()
        stateSyncJob = appScope.launch {
            combine(
                engine.ledStatus,
                engine.pauseReason,
                engine.profileRepository.activeProfile
            ) { _, _, _ -> Unit }.collect {
                requestTileUpdate(appContext)
            }
        }
    }

    fun currentEngineOrNull(): BridgeEngine? = engineInstance

    fun isSessionReadyForReading(
        context: Context,
        nfcAdapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(context)
    ): Boolean {
        val engine = engineInstance ?: return false
        val hasProfile = engine.profileRepository.activeProfile.value != null
        val isConnected = engine.ledStatus.value == LedStatus.GREEN
        val isPaused = engine.isPaused.value
        val nfcEnabled = (nfcAdapter?.isEnabled == true)
        return hasProfile && isConnected && !isPaused && nfcEnabled
    }

    /**
     * Sincroniza la lectura NFC en primer plano (`enableReaderMode` solo con la app activa
     * y pantalla desbloqueada) y los motivos automáticos de pausa ámbar en `BridgeEngine`
     * (`MINIMIZED`, `SCREEN_LOCKED`, `NFC_DISABLED`).
     */
    fun syncNfcSession(
        activity: Activity,
        nfcAdapter: NfcAdapter?,
        isForeground: Boolean,
        isActivityResumed: Boolean,
        syncModeEnabled: Boolean = true,
        allowLocalWhenPaused: Boolean = false
    ) {
        isAppInForeground = isForeground
        val engine = currentEngineOrNull() ?: return
        val keyguardManager = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isScreenLocked = keyguardManager?.isKeyguardLocked == true
        val nfcEnabled = (nfcAdapter?.isEnabled == true)

        if (!syncModeEnabled) {
            engine.isBridgeSuspendedForLocalTools = true
            engine.nfcManager.localDirectMode = true
            if (isActivityResumed && nfcEnabled && !isScreenLocked) {
                engine.nfcManager.enableReaderMode(
                    activity = activity,
                    nfcAdapter = nfcAdapter,
                    passiveIgnore = false
                )
            } else {
                engine.nfcManager.disableReaderMode(activity, nfcAdapter)
            }
            requestTileUpdate(activity.applicationContext)
            return
        }

        engine.isBridgeSuspendedForLocalTools = false
        engine.setAutoPauseReason(PauseReason.NFC_DISABLED, !nfcEnabled)
        engine.setAutoPauseReason(PauseReason.SCREEN_LOCKED, isScreenLocked)
        engine.setAutoPauseReason(PauseReason.MINIMIZED, !isForeground)

        val isPausedNow = engine.isPaused.value
        val allowPausedLocal = allowLocalWhenPaused && isPausedNow
        engine.nfcManager.localDirectMode = allowPausedLocal

        val sessionReady = isSessionReadyForReading(activity.applicationContext, nfcAdapter)

        if (isActivityResumed && nfcEnabled && !isScreenLocked) {
            engine.nfcManager.enableReaderMode(
                activity = activity,
                nfcAdapter = nfcAdapter,
                passiveIgnore = !sessionReady && !allowPausedLocal
            )
        } else {
            engine.nfcManager.disableReaderMode(activity, nfcAdapter)
        }

        requestTileUpdate(activity.applicationContext)
    }

    /**
     * Refresca inmediatamente los estados de entorno (`SCREEN_LOCKED`, `NFC_DISABLED`)
     * ante broadcasts del sistema como bloqueo de pantalla o cambio de adaptador NFC.
     */
    fun refreshEnvironmentState(
        context: Context,
        forceScreenLocked: Boolean? = null,
        nfcAdapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(context)
    ) {
        val engine = currentEngineOrNull() ?: return
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isScreenLocked = forceScreenLocked ?: (keyguardManager?.isKeyguardLocked == true)
        val nfcEnabled = (nfcAdapter?.isEnabled == true)

        engine.setAutoPauseReason(PauseReason.NFC_DISABLED, !nfcEnabled)
        engine.setAutoPauseReason(PauseReason.SCREEN_LOCKED, isScreenLocked)

        if (engine.isPaused.value) {
            BridgeForegroundService.syncPauseStateIfRunning(
                context = context,
                isPaused = true,
                pauseReason = engine.pauseReason.value
            )
        }
        requestTileUpdate(context)
    }

    fun requestTileUpdate(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val appContext = context.applicationContext
        try {
            TileService.requestListeningState(
                appContext,
                ComponentName(appContext, BridgeTileService::class.java)
            )
        } catch (e: Exception) {
            NfcBridgeLog.log("QuickTile", "requestListeningState error: ${e.message}")
        }
    }
}
