package com.nfcbridge.bridge

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import com.nfcbridge.bridge.model.PcProfileRepository
import com.nfcbridge.bridge.nfc.NfcBackgroundDispatchActivity
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.transport.UsbBridgeTransport
import com.nfcbridge.ui.settings.NfcBridgeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Contenedor compartido de la sesión activa para que `MainActivity`,
 * `BridgeForegroundService` y `NfcBackgroundDispatchActivity` operen sobre
 * el mismo `BridgeEngine` y `NfcReaderManager`.
 */
object BridgeSessionHolder {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var engineInstance: BridgeEngine? = null

    @Volatile
    private var stateSyncJob: Job? = null

    @Volatile
    private var lastIsActivityResumed: Boolean = false

    @Volatile
    private var lastReadWhenMinimized: Boolean = false

    fun getOrCreateEngine(context: Context): BridgeEngine {
        val existing = engineInstance
        if (existing != null) return existing

        return synchronized(this) {
            engineInstance ?: run {
                val appContext = context.applicationContext
                // Limpiar cualquier estado residual de un cierre forzado anterior
                setBackgroundDispatchEnabled(appContext, false)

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
                    created.start()
                    engineInstance = created
                    startBackgroundSyncObserver(appContext, created)
                }
            }
        }
    }

    private fun startBackgroundSyncObserver(appContext: Context, engine: BridgeEngine) {
        stateSyncJob?.cancel()
        stateSyncJob = appScope.launch {
            combine(
                engine.ledStatus,
                engine.isPaused,
                engine.profileRepository.activeProfile
            ) { _, _, _ -> Unit }.collect {
                syncBackgroundDispatchFromState(appContext)
            }
        }
    }

    fun currentEngineOrNull(): BridgeEngine? = engineInstance

    fun isSessionReadyForReading(context: Context, nfcAdapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(context)): Boolean {
        val engine = engineInstance ?: return false
        val hasProfile = engine.profileRepository.activeProfile.value != null
        val isConnected = engine.ledStatus.value == LedStatus.GREEN
        val isPaused = engine.isPaused.value
        val nfcEnabled = (nfcAdapter?.isEnabled == true)
        return hasProfile && isConnected && !isPaused && nfcEnabled
    }

    fun syncBackgroundDispatchFromState(
        context: Context,
        nfcAdapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(context)
    ) {
        val allowBackgroundDispatch =
            isSessionReadyForReading(context, nfcAdapter) &&
                !lastIsActivityResumed &&
                lastReadWhenMinimized
        NfcBridgeLog.log(
            "Session",
            "syncBg: ready=${isSessionReadyForReading(context, nfcAdapter)} resumed=$lastIsActivityResumed prefMin=$lastReadWhenMinimized -> allowBg=$allowBackgroundDispatch"
        )
        setBackgroundDispatchEnabled(context.applicationContext, allowBackgroundDispatch)
    }

    /**
     * Sincroniza la lectura NFC en primer plano (`enableReaderMode`, solo con Activity resumida)
     * y el receptor transparente en segundo plano (`NfcBackgroundDispatchActivity`) cuando está
     * activada la opción "Leer con la app minimizada" y existe una sesión activa conectada y no pausada.
     */
    fun syncNfcSession(
        activity: Activity,
        nfcAdapter: NfcAdapter?,
        isActivityResumed: Boolean,
        readWhenMinimized: Boolean
    ) {
        lastIsActivityResumed = isActivityResumed
        lastReadWhenMinimized = readWhenMinimized

        val engine = currentEngineOrNull() ?: return
        val nfcEnabled = (nfcAdapter?.isEnabled == true)
        val sessionReady = isSessionReadyForReading(activity.applicationContext, nfcAdapter)

        if (isActivityResumed && nfcEnabled) {
            // Si la app está abierta pero desconectada o pausada, entra en modo pasivo silencioso
            // para evitar que Android muestre el aviso del sistema "Tarjeta NFC detectada".
            engine.nfcManager.enableReaderMode(
                activity = activity,
                nfcAdapter = nfcAdapter,
                passiveIgnore = !sessionReady
            )
        } else {
            // Siempre liberar ReaderMode en onPause/segundo plano para que:
            // 1) Android pueda re-activarlo limpiamente al volver a onResume()
            // 2) El Tag Dispatcher del sistema pueda despachar tags al receptor minimizado si aplica
            engine.nfcManager.disableReaderMode(activity, nfcAdapter)
        }

        syncBackgroundDispatchFromState(activity.applicationContext, nfcAdapter)
    }

    fun setBackgroundDispatchEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        val component = ComponentName(appContext, NfcBackgroundDispatchActivity::class.java)
        val desiredState = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        try {
            val current = appContext.packageManager.getComponentEnabledSetting(component)
            if (current != desiredState) {
                appContext.packageManager.setComponentEnabledSetting(
                    component,
                    desiredState,
                    PackageManager.DONT_KILL_APP
                )
                NfcBridgeLog.log("BgComp", "setEnabled=$enabled (prev=$current -> $desiredState)")
            }
        } catch (e: Exception) {
            NfcBridgeLog.log("BgComp", "setEnabled($enabled) error: ${e.message}")
        }
    }
}
