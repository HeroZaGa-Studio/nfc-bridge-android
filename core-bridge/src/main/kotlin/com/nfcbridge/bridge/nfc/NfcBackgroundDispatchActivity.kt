package com.nfcbridge.bridge.nfc

import android.app.Activity
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import com.nfcbridge.bridge.BridgeSessionHolder
import com.nfcbridge.bridge.LedStatus
import com.nfcbridge.ui.settings.NfcBridgeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Activity transparente sin historial para recibir despachos NFC del sistema
 * mientras `MainActivity` está minimizada y "Leer con la app minimizada" está activo.
 * Evita traer la pantalla principal al frente sobre la app que esté usando el usuario.
 */
class NfcBackgroundDispatchActivity : Activity() {

    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dispatchTagIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        dispatchTagIntent(intent)
    }

    private fun dispatchTagIntent(intent: Intent?) {
        val action = intent?.action
        NfcBridgeLog.log("BgDispatch", "received action=$action")
        if (action != NfcAdapter.ACTION_TECH_DISCOVERED &&
            action != NfcAdapter.ACTION_TAG_DISCOVERED &&
            action != NfcAdapter.ACTION_NDEF_DISCOVERED
        ) {
            NfcBridgeLog.log("BgDispatch", "ignored non-NFC action=$action")
            finishWithoutAnimation()
            return
        }

        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }

        val engine = BridgeSessionHolder.currentEngineOrNull()
        val readWhenMinimized = com.nfcbridge.bridge.settings.SettingsRepository(this)
            .settingsState.value.readWhenMinimized
        if (tag == null ||
            engine == null ||
            engine.profileRepository.activeProfile.value == null ||
            engine.ledStatus.value != LedStatus.GREEN ||
            engine.isPaused.value ||
            !readWhenMinimized
        ) {
            NfcBridgeLog.log(
                "BgDispatch",
                "rejected: tag=${tag != null} engine=${engine != null} profile=${engine?.profileRepository?.activeProfile?.value != null} led=${engine?.ledStatus?.value} paused=${engine?.isPaused?.value} prefMin=$readWhenMinimized"
            )
            BridgeSessionHolder.setBackgroundDispatchEnabled(this, false)
            finishWithoutAnimation()
            return
        }

        NfcBridgeLog.log("BgDispatch", "forwarding tag uid=${tag.id.joinToString("") { "%02X".format(it) }}")
        uiScope.launch {
            withContext(Dispatchers.IO) {
                engine.nfcManager.onTagDiscovered(tag)
            }
            if (!isFinishing) {
                finishWithoutAnimation()
            }
        }
    }

    private fun finishWithoutAnimation() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    override fun onDestroy() {
        uiScope.cancel()
        super.onDestroy()
    }
}
