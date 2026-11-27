package com.nfcbridge.toolsapp.hce

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import com.nfcbridge.tools.hce.NdefType4HceEngine
import com.nfcbridge.tools.hce.NfcBridgeHceRepository

/**
 * Servicio HCE (Beta) de `NFC Bridge Tools` que emula una etiqueta NDEF Tipo 4
 * cuando el usuario activa la emulación desde la pestaña `Escribir`.
 */
class ToolsHceService : HostApduService() {
    private val engine = NdefType4HceEngine()

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        val apdu = commandApdu ?: return NdefType4HceEngine.SW_WRONG_LENGTH
        if (!NfcBridgeHceRepository.isEnabled.value) {
            return NdefType4HceEngine.SW_FILE_NOT_FOUND
        }
        val payload = NfcBridgeHceRepository.ndefBytes.value
        return engine.processCommandApdu(apdu, payload) {
            NfcBridgeHceRepository.markServed()
        }
    }

    override fun onDeactivated(reason: Int) {
        engine.reset()
    }
}
