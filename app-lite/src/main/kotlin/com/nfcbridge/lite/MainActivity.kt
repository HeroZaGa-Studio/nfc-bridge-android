package com.nfcbridge.lite

import android.nfc.NfcAdapter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.nfcbridge.bridge.BridgeEngine
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.transport.UsbBridgeTransport
import com.nfcbridge.bridge.ui.BridgeScreenContent
import com.nfcbridge.ui.theme.NfcBridgeTheme

class MainActivity : ComponentActivity() {

    private var nfcAdapter: NfcAdapter? = null
    private val nfcManager = NfcReaderManager()
    private val usbTransport = UsbBridgeTransport()
    private lateinit var bridgeEngine: BridgeEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        bridgeEngine = BridgeEngine(nfcManager, usbTransport)
        bridgeEngine.start()

        setContent {
            var customAccentColor by remember { mutableStateOf<Color?>(null) }

            NfcBridgeTheme(customAccent = customAccentColor) {
                BridgeScreenContent(
                    engine = bridgeEngine,
                    onOpenPairing = {
                        // TODO: Abrir pantalla de escaneo QR / vinculación
                    },
                    onAccentColorChanged = { newColor ->
                        customAccentColor = newColor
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
