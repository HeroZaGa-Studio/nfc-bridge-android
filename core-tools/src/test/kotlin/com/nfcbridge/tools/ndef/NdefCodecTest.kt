package com.nfcbridge.tools.ndef

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType
import org.junit.Test

class NdefCodecTest {

    @Test
    fun `text and uri records roundtrip cleanly`() {
        val specs = listOf(
            NdefRecordSpec(
                type = NdefRecordType.TEXT,
                fields = mapOf("lang" to "es", "text" to "Hola Amiibo")
            ),
            NdefRecordSpec(
                type = NdefRecordType.URI,
                fields = mapOf("url" to "https://github.com/HectorZaGa/nfc-bridge-android")
            )
        )

        val bytes = NdefCodec.encodeMessageBytes(specs)
        val decoded = NdefCodec.decodeMessageBytes(bytes)

        assertThat(decoded).hasSize(2)
        assertThat(decoded[0].type).isEqualTo(NdefRecordType.TEXT)
        assertThat(decoded[0].summary).isEqualTo("Hola Amiibo")
        assertThat(decoded[1].type).isEqualTo(NdefRecordType.URI)
        assertThat(decoded[1].summary).isEqualTo("https://github.com/HectorZaGa/nfc-bridge-android")
    }

    @Test
    fun `wifi wsc and bluetooth oob records encode and decode fields`() {
        val specs = listOf(
            NdefRecordSpec(
                type = NdefRecordType.WIFI_WSC,
                fields = mapOf("ssid" to "MiCasa5G", "password" to "ClaveSegura99", "auth" to "WPA2")
            ),
            NdefRecordSpec(
                type = NdefRecordType.BLUETOOTH_OOB,
                fields = mapOf("mac" to "AA:BB:CC:DD:EE:FF", "name" to "AuricularesNFC")
            )
        )

        val bytes = NdefCodec.encodeMessageBytes(specs)
        val decoded = NdefCodec.decodeMessageBytes(bytes)

        assertThat(decoded).hasSize(2)
        assertThat(decoded[0].type).isEqualTo(NdefRecordType.WIFI_WSC)
        assertThat(decoded[0].summary).contains("MiCasa5G")
        assertThat(decoded[0].detailLines.joinToString("\n")).contains("ClaveSegura99")

        assertThat(decoded[1].type).isEqualTo(NdefRecordType.BLUETOOTH_OOB)
        assertThat(decoded[1].summary).contains("AuricularesNFC")
        assertThat(decoded[1].summary).contains("AA:BB:CC:DD:EE:FF")
    }

    @Test
    fun `type2 tlv wrapper extracts ndef message bytes accurately`() {
        val specs = listOf(
            NdefRecordSpec(
                type = NdefRecordType.APPLICATION,
                fields = mapOf("package" to "com.nfcbridge.tools")
            )
        )
        val ndefBytes = NdefCodec.encodeMessageBytes(specs)
        val tlv = NdefCodec.wrapType2NdefTlv(ndefBytes)

        val extracted = NdefCodec.extractNdefFromType2UserMemory(byteArrayOf(0x00, 0x00) + tlv + byteArrayOf(0x00))
        assertThat(extracted).isEqualTo(ndefBytes)
    }

    @Test
    fun `parseHexCommandSequence handles single and comma separated commands safely`() {
        val single = NdefCodec.parseHexCommandSequence("30:04")
        assertThat(single).hasSize(1)
        assertThat(single[0]).isEqualTo(byteArrayOf(0x30, 0x04))

        val chained = NdefCodec.parseHexCommandSequence("00:A4:04:00:07:D2:76:00:00:85:01:00, 90:3C:00:00:01:00:00")
        assertThat(chained).hasSize(2)
        assertThat(NdefCodec.bytesToHex(chained[0])).isEqualTo("00A4040007D2760000850100")
        assertThat(NdefCodec.bytesToHex(chained[1])).isEqualTo("903C0000010000")

        assertThat(NdefCodec.parseHexCommandSequence("ZZ:00")).isEmpty()
        assertThat(NdefCodec.parseHexCommandSequence("30:04,123")).isEmpty()
        assertThat(NdefCodec.parseHexCommandSequence("   ")).isEmpty()
    }
}
