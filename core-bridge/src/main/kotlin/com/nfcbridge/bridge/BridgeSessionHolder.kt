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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Contenedor compartido de la sesión activa para que `MainActivity`,
 * `BridgeForegroundService` y `NfcBackgroundDispatchActivity` operen sobre
 * el mismo `BridgeEngine` y `NfcReaderManager`.
 */
object BridgeSessionHolder {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var engineInstance: BridgeEngine? = null

    fun getOrCreateEngine(context: Context): BridgeEngine {
        val existing = engineInstance
        if (existing != null) return existing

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
                    created.start()
                    engineInstance = created
                }
            }
        }
    }

    fun currentEngineOrNull(): BridgeEngine? = engineInstance

    /**
     * Sincroniza la lectura NFC en primer plano (`enableReaderMode`, solo con Activity resumida)
     * y el receptor transparente en segundo plano (`NfcBackgroundDispatchActivity`) cuando está
     * activada la opción "Leer con la app minimizada".
     */
    fun syncNfcSession(
        activity: Activity,
        nfcAdapter: NfcAdapter?,
        isActivityResumed: Boolean,
        readWhenMinimized: Boolean
    ) {
        val engine = currentEngineOrNull() ?: return
        val hasProfile = engine.profileRepository.activeProfile.value != null
        val isConnected = engine.ledStatus.value == LedStatus.GREEN
        val isPaused = engine.isPaused.value
        val nfcEnabled = (nfcAdapter?.isEnabled == true)
        val sessionReady = hasProfile && isConnected && !isPaused && nfcEnabled

        if (sessionReady && isActivityResumed) {
            engine.nfcManager.enableReaderMode(activity, nfcAdapter)
        } else {
            // Siempre liberar ReaderMode en onPause/segundo plano para que:
            // 1) Android pueda re-activarlo limpiamente al volver a onResume()
            // 2) El Tag Dispatcher del sistema pueda despachar tags al receptor minimizado
            engine.nfcManager.disableReaderMode(activity, nfcAdapter)
        }

        val allowBackgroundDispatch = sessionReady && !isActivityResumed && readWhenMinimized
        setBackgroundDispatchEnabled(activity.applicationContext, allowBackgroundDispatch)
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
            if (appContext.packageManager.getComponentEnabledSetting(component) != desiredState) {
                appContext.packageManager.setComponentEnabledSetting(
                    component,
                    desiredState,
                    PackageManager.DONT_KILL_APP
                )
            }
        } catch (_: Exception) {}
    }
}
