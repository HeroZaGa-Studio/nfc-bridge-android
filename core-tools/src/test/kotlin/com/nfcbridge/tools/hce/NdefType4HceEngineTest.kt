package com.nfcbridge.tools.hce

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.ndef.NdefCodec
import org.junit.Test

class NdefType4HceEngineTest {

    @Test
    fun `type 4 hce serves ndef bytes across select and read binary sequence`() {
        val engine = NdefType4HceEngine()
        val ndef = NdefCodec.encodeMessageBytes(
            listOf(NdefRecordSpec(type = NdefRecordType.TEXT, fields = mapOf("lang" to "es", "text" to "HCE OK")))
        )

        val selectAid = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x07, 0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01, 0x00)
        assertThat(engine.processCommandApdu(selectAid, ndef)).isEqualTo(NdefType4HceEngine.SW_OK)

        val selectCc = byteArrayOf(0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, 0xE1.toByte(), 0x03)
        assertThat(engine.processCommandApdu(selectCc, ndef)).isEqualTo(NdefType4HceEngine.SW_OK)

        val readCc = byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x0F)
        val ccResp = engine.processCommandApdu(readCc, ndef)
        assertThat(ccResp.copyOfRange(ccResp.size - 2, ccResp.size)).isEqualTo(NdefType4HceEngine.SW_OK)

        val selectNdef = byteArrayOf(0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, 0xE1.toByte(), 0x04)
        assertThat(engine.processCommandApdu(selectNdef, ndef)).isEqualTo(NdefType4HceEngine.SW_OK)

        val readNlen = byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x02)
        val nlenResp = engine.processCommandApdu(readNlen, ndef)
        val nlen = ((nlenResp[0].toInt() and 0xFF) shl 8) or (nlenResp[1].toInt() and 0xFF)
        assertThat(nlen).isEqualTo(ndef.size)

        var served = false
        val readPayload = byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x02, nlen.toByte())
        val bodyResp = engine.processCommandApdu(readPayload, ndef) { served = true }
        assertThat(served).isTrue()
        assertThat(bodyResp.copyOfRange(0, nlen)).isEqualTo(ndef)
    }
}
