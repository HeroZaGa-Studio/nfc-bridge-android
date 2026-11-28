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

    @Test
    fun `wifi wsc preserves extended auth and enc modes`() {
        val specs = listOf(
            NdefRecordSpec(
                type = NdefRecordType.WIFI_WSC,
                fields = mapOf(
                    "ssid" to "OficinaWiFi",
                    "password" to "Secreta2026",
                    "auth" to "WPA/WPA2-Personal",
                    "enc" to "AES/TKIP"
                )
            )
        )
        val decoded = NdefCodec.decodeMessageBytes(NdefCodec.encodeMessageBytes(specs))
        assertThat(decoded).hasSize(1)
        assertThat(decoded[0].editableSpec?.fields?.get("auth")).isEqualTo("WPA/WPA2-Personal")
        assertThat(decoded[0].editableSpec?.fields?.get("enc")).isEqualTo("AES/TKIP")
        assertThat(decoded[0].editableSpec?.fields?.get("ssid")).isEqualTo("OficinaWiFi")
    }

    @Test
    fun `social and video presets encode valid URIs`() {
        val specs = listOf(
            NdefRecordSpec(
                type = NdefRecordType.SOCIAL,
                fields = mapOf("network" to "https://steamcommunity.com/id/", "handle" to "hectorzaga")
            ),
            NdefRecordSpec(
                type = NdefRecordType.VIDEO,
                fields = mapOf("url" to "vimeo.com/123456")
            ),
            NdefRecordSpec(
                type = NdefRecordType.SEARCH,
                fields = mapOf("engine" to "bing", "query" to "nfc tools")
            )
        )
        val decoded = NdefCodec.decodeMessageBytes(NdefCodec.encodeMessageBytes(specs))
        assertThat(decoded).hasSize(3)
        assertThat(decoded[0].summary).isEqualTo("https://steamcommunity.com/id/hectorzaga")
        assertThat(decoded[1].summary).isEqualTo("https://vimeo.com/123456")
        assertThat(decoded[2].summary).contains("bing.com/search?q=nfc+tools")
    }

    @Test
    fun `extended search, payment, and emergency records encode accurately`() {
        val specs = listOf(
            NdefRecordSpec(
                type = NdefRecordType.SEARCH,
                fields = mapOf("engine" to "wolframalpha.com", "query" to "integral x^2")
            ),
            NdefRecordSpec(
                type = NdefRecordType.SEARCH,
                fields = mapOf("engine" to "store.steampowered.com", "query" to "portal")
            ),
            NdefRecordSpec(
                type = NdefRecordType.PAYMENT_LINK,
                fields = mapOf("provider" to "PayPal", "recipient" to "hector", "amount" to "25", "currency" to "USD")
            ),
            NdefRecordSpec(
                type = NdefRecordType.EMERGENCY,
                fields = mapOf(
                    "lang" to "Español",
                    "name" to "Ana Pérez",
                    "birthDate" to "15/03/1995",
                    "bloodType" to "O+",
                    "organDonor" to "Sí",
                    "contactName" to "Carlos",
                    "contactPhone" to "+51999111222"
                )
            )
        )
        val decoded = NdefCodec.decodeMessageBytes(NdefCodec.encodeMessageBytes(specs))
        assertThat(decoded).hasSize(4)
        assertThat(decoded[0].summary).isEqualTo("https://www.wolframalpha.com/input?i=integral+x%5E2")
        assertThat(decoded[1].summary).isEqualTo("https://store.steampowered.com/search/?term=portal")
        assertThat(decoded[2].summary).isEqualTo("https://www.paypal.com/paypalme/hector/25USD")
        assertThat(decoded[3].type).isEqualTo(NdefRecordType.EMERGENCY)
        assertThat(decoded[3].summary).contains("Ana Pérez")
        assertThat(decoded[3].summary).contains("+51999111222")
    }
}
