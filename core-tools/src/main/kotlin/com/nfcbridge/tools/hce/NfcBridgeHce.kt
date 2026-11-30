package com.nfcbridge.tools.hce

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Estado global del emulador HCE Tipo 4 (Beta) para comunicar la UI de `Escribir`
 * con el `HostApduService` del proceso Android.
 */
object NfcBridgeHceRepository {
    private val _isEnabled = MutableStateFlow(false)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _ndefBytes = MutableStateFlow(ByteArray(0))
    val ndefBytes: StateFlow<ByteArray> = _ndefBytes.asStateFlow()

    private val _summary = MutableStateFlow("")
    val summary: StateFlow<String> = _summary.asStateFlow()

    private val _serveCount = MutableStateFlow(0)
    val serveCount: StateFlow<Int> = _serveCount.asStateFlow()

    fun startEmulation(ndefPayloadBytes: ByteArray, summaryLabel: String) {
        _ndefBytes.value = ndefPayloadBytes
        _summary.value = summaryLabel
        _isEnabled.value = ndefPayloadBytes.isNotEmpty()
    }

    fun stopEmulation() {
        _isEnabled.value = false
    }

    fun markServed() {
        _serveCount.update { it + 1 }
    }
}

/**
 * Máquina de estados ISO 7816-4 para emulación de etiqueta NFC Forum Type 4 (NDEF) sobre HCE.
 */
class NdefType4HceEngine {
    enum class SelectedFile {
        NONE,
        NDEF_APP,
        CC,
        NDEF_FILE
    }

    private var selected = SelectedFile.NONE

    fun reset() {
        selected = SelectedFile.NONE
    }

    fun processCommandApdu(apdu: ByteArray, ndefBytes: ByteArray, onNdefRead: () -> Unit = {}): ByteArray {
        if (apdu.size < 4) return SW_WRONG_LENGTH

        // 1. SELECT AID NDEF Type 4: D2 76 00 00 85 01 01
        if (matchesSelectAid(apdu)) {
            selected = SelectedFile.NDEF_APP
            return SW_OK
        }

        // 2. SELECT FILE (E103 = CC, E104 = NDEF)
        if (apdu.size >= 7 &&
            apdu[0] == 0x00.toByte() &&
            apdu[1] == 0xA4.toByte() &&
            apdu[2] == 0x00.toByte() &&
            apdu[4] == 0x02.toByte()
        ) {
            val fid0 = apdu[5].toInt() and 0xFF
            val fid1 = apdu[6].toInt() and 0xFF
            return when {
                fid0 == 0xE1 && fid1 == 0x03 -> {
                    selected = SelectedFile.CC
                    SW_OK
                }
                fid0 == 0xE1 && fid1 == 0x04 -> {
                    selected = SelectedFile.NDEF_FILE
                    SW_OK
                }
                else -> SW_FILE_NOT_FOUND
            }
        }

        // 3. READ BINARY (00 B0 P1 P2 Le)
        if (apdu.size >= 5 && apdu[0] == 0x00.toByte() && apdu[1] == 0xB0.toByte()) {
            val offset = ((apdu[2].toInt() and 0xFF) shl 8) or (apdu[3].toInt() and 0xFF)
            val leRaw = apdu[4].toInt() and 0xFF
            val le = if (leRaw == 0) 256 else leRaw

            val fileBytes = when (selected) {
                SelectedFile.CC -> CC_FILE
                SelectedFile.NDEF_FILE -> {
                    val len = ndefBytes.size.coerceAtMost(0x7FFD)
                    val out = ByteArray(2 + len)
                    out[0] = ((len ushr 8) and 0xFF).toByte()
                    out[1] = (len and 0xFF).toByte()
                    System.arraycopy(ndefBytes, 0, out, 2, len)
                    out
                }
                else -> return SW_COMMAND_NOT_ALLOWED
            }

            if (offset >= fileBytes.size) return SW_WRONG_P1_P2
            val end = (offset + le).coerceAtMost(fileBytes.size)
            val slice = fileBytes.copyOfRange(offset, end)
            if (selected == SelectedFile.NDEF_FILE && offset >= 2 && slice.isNotEmpty()) {
                onNdefRead()
            }
            return slice + SW_OK
        }

        return SW_INS_NOT_SUPPORTED
    }

    private fun matchesSelectAid(apdu: ByteArray): Boolean {
        if (apdu.size < 12) return false
        if (apdu[0] != 0x00.toByte() || apdu[1] != 0xA4.toByte() || apdu[2] != 0x04.toByte()) {
            return false
        }
        val lc = apdu[4].toInt() and 0xFF
        if (lc != NDEF_AID.size || apdu.size < 5 + lc) return false
        for (i in NDEF_AID.indices) {
            if (apdu[5 + i] != NDEF_AID[i]) return false
        }
        return true
    }

    companion object {
        private val NDEF_AID = byteArrayOf(
            0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01
        )
        private val CC_FILE = byteArrayOf(
            0x00, 0x0F, // CCLEN = 15
            0x20,       // Mapping version 2.0
            0x00, 0xFF.toByte(), // MLe max R-APDU
            0x00, 0xFF.toByte(), // MLc max C-APDU
            0x04, 0x06,          // NDEF File Control TLV
            0xE1.toByte(), 0x04, // File ID E104
            0x7F, 0xFF.toByte(), // Max NDEF size
            0x00,                // Read access granted
            0xFF.toByte()        // Read-only (no remote overwrite)
        )
        val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
        val SW_WRONG_LENGTH = byteArrayOf(0x67, 0x00)
        val SW_WRONG_P1_P2 = byteArrayOf(0x6B, 0x00)
        val SW_COMMAND_NOT_ALLOWED = byteArrayOf(0x69, 0x86.toByte())
        val SW_FILE_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
        val SW_INS_NOT_SUPPORTED = byteArrayOf(0x6D, 0x00)
    }
}
