package com.nfcbridge.tools.hce

import android.nfc.NdefMessage
import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import com.nfcbridge.tools.ndef.NdefCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Arrays

/**
 * ISO/IEC 7816-4 Type 4 Tag Host Card Emulation (HCE) service.
 * Emulates standard NDEF Tag Application (`D2760000850101`) with Capability Container (`E103`)
 * and NDEF File (`E104`) so external NFC readers can read custom NDEF payloads directly from the phone.
 */
class BridgeHostApduService : HostApduService() {

    private var selectedFile: SelectedFile = SelectedFile.NONE

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        val apdu = commandApdu ?: return SW_FAILED
        if (!_isEnabled.value) return SW_FUNC_NOT_SUPPORTED
        if (apdu.size < 4) return SW_FAILED

        val cla = apdu[0].toInt() and 0xFF
        val ins = apdu[1].toInt() and 0xFF
        val p1 = apdu[2].toInt() and 0xFF
        val p2 = apdu[3].toInt() and 0xFF

        if (cla != 0x00) return SW_FAILED

        return when (ins) {
            INS_SELECT -> handleSelect(apdu, p1, p2)
            INS_READ_BINARY -> handleReadBinary(apdu, p1, p2)
            else -> SW_FUNC_NOT_SUPPORTED
        }
    }

    override fun onDeactivated(reason: Int) {
        selectedFile = SelectedFile.NONE
    }

    private fun handleSelect(apdu: ByteArray, p1: Int, p2: Int): ByteArray {
        val lc = apdu.getOrNull(4)?.toInt()?.and(0xFF) ?: return SW_FAILED
        if (apdu.size < 5 + lc) return SW_FAILED
        val data = Arrays.copyOfRange(apdu, 5, 5 + lc)

        return when {
            p1 == 0x04 && p2 == 0x00 -> {
                if (data.contentEquals(NDEF_APP_AID) || data.contentEquals(BRIDGE_CUSTOM_AID)) {
                    selectedFile = SelectedFile.APP
                    _apduHits.value = _apduHits.value + 1
                    SW_OK
                } else {
                    SW_FILE_NOT_FOUND
                }
            }

            p1 == 0x00 && p2 == 0x0C && data.size == 2 -> {
                when {
                    data.contentEquals(CC_FILE_ID) -> {
                        selectedFile = SelectedFile.CC
                        SW_OK
                    }

                    data.contentEquals(NDEF_FILE_ID) -> {
                        selectedFile = SelectedFile.NDEF
                        SW_OK
                    }

                    else -> SW_FILE_NOT_FOUND
                }
            }

            else -> SW_FILE_NOT_FOUND
        }
    }

    private fun handleReadBinary(apdu: ByteArray, p1: Int, p2: Int): ByteArray {
        val offset = (p1 shl 8) or p2
        val le = apdu.getOrNull(4)?.toInt()?.and(0xFF) ?: 0
        val source = when (selectedFile) {
            SelectedFile.CC -> CC_FILE_BYTES
            SelectedFile.NDEF -> buildNdefFileBytes()
            else -> return SW_FILE_NOT_FOUND
        }
        if (offset >= source.size) return SW_WRONG_OFFSET
        val length = if (le == 0) source.size - offset else minOf(le, source.size - offset)
        val slice = Arrays.copyOfRange(source, offset, offset + length)
        return slice + SW_OK
    }

    private fun buildNdefFileBytes(): ByteArray {
        val payloadText = _emulatedPayload.value.ifBlank { "NFC Bridge Tools HCE" }
        val record = if (payloadText.startsWith("http://", true) || payloadText.startsWith("https://", true)) {
            NdefCodec.buildUriRecord(payloadText)
        } else {
            NdefCodec.buildTextRecord(payloadText, "es")
        }
        val ndefBytes = NdefMessage(arrayOf(record)).toByteArray()
        val nlen = ndefBytes.size
        val file = ByteArray(2 + nlen)
        file[0] = ((nlen ushr 8) and 0xFF).toByte()
        file[1] = (nlen and 0xFF).toByte()
        ndefBytes.copyInto(file, destinationOffset = 2)
        return file
    }

    private enum class SelectedFile { NONE, APP, CC, NDEF }

    companion object {
        private const val INS_SELECT = 0xA4
        private const val INS_READ_BINARY = 0xB0

        private val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
        private val SW_FILE_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
        private val SW_WRONG_OFFSET = byteArrayOf(0x6B, 0x00)
        private val SW_FUNC_NOT_SUPPORTED = byteArrayOf(0x6A, 0x81.toByte())
        private val SW_FAILED = byteArrayOf(0x6F, 0x00)

        private val NDEF_APP_AID = byteArrayOf(
            0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01
        )
        private val BRIDGE_CUSTOM_AID = byteArrayOf(
            0xF0.toByte(), 0x4E, 0x46, 0x43, 0x42, 0x52, 0x49, 0x44
        )
        private val CC_FILE_ID = byteArrayOf(0xE1.toByte(), 0x03)
        private val NDEF_FILE_ID = byteArrayOf(0xE1.toByte(), 0x04)

        // Standard NFC Forum Type 4 Tag Capability Container (15 bytes, read-only NDEF 2048B)
        private val CC_FILE_BYTES = byteArrayOf(
            0x00, 0x0F,             // CCLEN = 15
            0x20,                   // Mapping Version 2.0
            0x00, 0x3B,             // MLe = 59 bytes
            0x00, 0x34,             // MLc = 52 bytes
            0x04, 0x06,             // NDEF File Control TLV (T=04, L=06)
            0xE1.toByte(), 0x04,    // NDEF File ID = E104
            0x08, 0x00,             // Max NDEF size = 2048 bytes
            0x00,                   // Read access without security
            0xFF.toByte()           // Write access denied
        )

        private val _isEnabled = MutableStateFlow(false)
        val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

        private val _emulatedPayload = MutableStateFlow("https://github.com/HectorZaGa/nfc-bridge-android")
        val emulatedPayload: StateFlow<String> = _emulatedPayload.asStateFlow()

        private val _apduHits = MutableStateFlow(0)
        val apduHits: StateFlow<Int> = _apduHits.asStateFlow()

        fun configure(enabled: Boolean, payload: String? = null) {
            _isEnabled.value = enabled
            if (payload != null) {
                _emulatedPayload.value = payload
            }
        }
    }
}
