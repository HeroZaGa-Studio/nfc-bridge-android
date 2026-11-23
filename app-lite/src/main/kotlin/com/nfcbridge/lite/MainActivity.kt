package com.nfcbridge.lite

import android.nfc.NfcAdapter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.nfcbridge.bridge.BridgeEngine
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.settings.SettingsRepository
import com.nfcbridge.bridge.transport.UsbBridgeTransport
import com.nfcbridge.bridge.ui.BridgeScreenContent
import com.nfcbridge.ui.settings.AppThemeMode
import com.nfcbridge.ui.theme.NfcBridgeTheme

class MainActivity : ComponentActivity() {

    private var nfcAdapter: NfcAdapter? = null
    private val nfcManager = NfcReaderManager()
    private val usbTransport = UsbBridgeTransport()
    private lateinit var bridgeEngine: BridgeEngine
    private lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        settingsRepository = SettingsRepository(this)
        bridgeEngine = BridgeEngine(nfcManager, usbTransport)
        bridgeEngine.start()

        setContent {
            val settingsState by settingsRepository.settingsState.collectAsState()
            val isDarkTheme = when (settingsState.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            NfcBridgeTheme(
                darkTheme = isDarkTheme,
                dynamicColor = settingsState.dynamicColors,
                customAccent = if (settingsState.dynamicColors) null else settingsState.accentColor
            ) {
                BridgeScreenContent(
                    engine = bridgeEngine,
                    settingsState = settingsState,
                    onSettingsChanged = { updated ->
                        settingsRepository.updateSettings(updated)
                    },
                    onOpenPairing = {
                        // TODO: Abrir pantalla de escaneo QR / vinculación
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        nfcManager.enableReaderMode(this, nfcAdapter)
    }

    override fun onPause() {
        super.onPause()
        nfcManager.disableReaderMode(this, nfcAdapter)
    }

    override fun onDestroy() {
        super.onDestroy()
        bridgeEngine.stop()
    }
}
