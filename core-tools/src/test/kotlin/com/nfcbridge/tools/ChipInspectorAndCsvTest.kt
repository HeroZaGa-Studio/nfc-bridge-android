package com.nfcbridge.tools

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.tools.model.ChipFamily
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.nfc.ChipInspector
import com.nfcbridge.tools.nfc.TagLowLevelEngine
import com.nfcbridge.tools.storage.WriteProfilesRepository
import org.junit.Test

class ChipInspectorAndCsvTest {

    @Test
    fun `classifyChip identifies ntag215 via get_version response`() {
        val getVersion215 = byteArrayOf(
            0x00, 0x04, 0x04, 0x02, 0x01, 0x00, 0x11, 0x03
        )
        val family = ChipInspector.classifyChip(
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.MifareUltralight"),
            ntagGetVersion = getVersion215
        )
        assertThat(family).isEqualTo(ChipFamily.NTAG_215)
    }

    @Test
    fun `classifyChip falls back to ndef max size when get_version absent`() {
        val family = ChipInspector.classifyChip(
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.MifareUltralight", "android.nfc.tech.Ndef"),
            ndefMaxSize = 144
        )
        assertThat(family).isEqualTo(ChipFamily.NTAG_213)
    }

    @Test
    fun `csv parser creates one record batch per row`() {
        val csv = """
            type,text,url,ssid,password
            TEXT,"Hola, mundo",,,
            URL,,https://example.com,,
            WIFI,,,RedTaller,secreta123
        """.trimIndent()

        val batches = WriteProfilesRepository.parseCsvToBatches(csv)
        assertThat(batches).hasSize(3)
        assertThat(batches[0][0].type).isEqualTo(NdefRecordType.TEXT)
        assertThat(batches[0][0].fields["text"]).isEqualTo("Hola, mundo")
        assertThat(batches[1][0].type).isEqualTo(NdefRecordType.URI)
        assertThat(batches[1][0].fields["url"]).isEqualTo("https://example.com")
        assertThat(batches[2][0].type).isEqualTo(NdefRecordType.WIFI_WSC)
        assertThat(batches[2][0].fields["ssid"]).isEqualTo("RedTaller")
    }

    @Test
    fun `atqa sak and tag standard label match nfc tools formatting`() {
        assertThat(ChipInspector.formatAtqaHex(byteArrayOf(0x04, 0x00))).isEqualTo("0x0004")
        assertThat(ChipInspector.formatSakHex(0x88.toShort())).isEqualTo("0x88")
        assertThat(
            ChipInspector.resolveTagStandardLabel(
                listOf("android.nfc.tech.MifareClassic", "android.nfc.tech.NfcA")
            )
        ).isEqualTo("ISO 14443-3A")
        assertThat(
            ChipInspector.resolveTagStandardLabel(
                listOf("android.nfc.tech.IsoDep", "android.nfc.tech.NfcA")
            )
        ).isEqualTo("ISO 14443-4")
    }

    @Test
    fun `classifyChip identifies all ntag variants desfire ev2 ev3 ntag424 st25 and felica`() {
        val type2Tech = listOf("android.nfc.tech.NfcA", "android.nfc.tech.MifareUltralight")
        assertThat(
            ChipInspector.classifyChip(type2Tech, ntagGetVersion = byteArrayOf(0x00, 0x04, 0x04, 0x01, 0x01, 0x00, 0x0B, 0x03))
        ).isEqualTo(ChipFamily.NTAG_210)
        assertThat(
            ChipInspector.classifyChip(type2Tech, ntagGetVersion = byteArrayOf(0x00, 0x04, 0x04, 0x02, 0x01, 0x00, 0x0B, 0x03))
        ).isEqualTo(ChipFamily.NTAG_210U)
        assertThat(
            ChipInspector.classifyChip(type2Tech, ntagGetVersion = byteArrayOf(0x00, 0x04, 0x04, 0x02, 0x01, 0x00, 0x0E, 0x03))
        ).isEqualTo(ChipFamily.NTAG_212)
        assertThat(
            ChipInspector.classifyChip(type2Tech, ntagGetVersion = byteArrayOf(0x00, 0x04, 0x04, 0x06, 0x01, 0x00, 0x0F, 0x03))
        ).isEqualTo(ChipFamily.NTAG_213_TT)
        assertThat(
            ChipInspector.classifyChip(type2Tech, ntagGetVersion = byteArrayOf(0x00, 0x04, 0x04, 0x08, 0x01, 0x00, 0x0F, 0x03))
        ).isEqualTo(ChipFamily.NTAG_223_DNA)
        assertThat(
            ChipInspector.classifyChip(type2Tech, ntagGetVersion = byteArrayOf(0x00, 0x04, 0x04, 0x09, 0x01, 0x00, 0x0F, 0x03))
        ).isEqualTo(ChipFamily.NTAG_224_DNA)
        assertThat(
            ChipInspector.classifyChip(type2Tech, ntagGetVersion = byteArrayOf(0x00, 0x04, 0x04, 0x05, 0x02, 0x01, 0x15, 0x03))
        ).isEqualTo(ChipFamily.NTAG_I2C_PLUS_2K)

        val isoTech = listOf("android.nfc.tech.IsoDep", "android.nfc.tech.NfcA")
        assertThat(
            ChipInspector.classifyChip(isoTech, isoDepGetVersion = byteArrayOf(0x04, 0x04, 0x02, 0x30, 0x00, 0x11, 0x05))
        ).isEqualTo(ChipFamily.NTAG_424_DNA)

        val ev2Info = ChipInspector.parseIsoDepGetVersion(byteArrayOf(0x04, 0x01, 0x01, 0x12, 0x00, 0x18, 0x05))
        assertThat(ev2Info?.family).isEqualTo(ChipFamily.MIFARE_DESFIRE_EV2)
        assertThat(ev2Info?.storageBytes).isEqualTo(4096)

        val ev3Info = ChipInspector.parseIsoDepGetVersion(byteArrayOf(0x04, 0x01, 0x01, 0x33, 0x00, 0x1E, 0x05))
        assertThat(ev3Info?.family).isEqualTo(ChipFamily.MIFARE_DESFIRE_EV3)
        assertThat(ev3Info?.storageBytes).isEqualTo(32768)

        assertThat(
            ChipInspector.classifyChip(isoTech, uid = byteArrayOf(0x02, 0x80.toByte(), 0x00, 0x11, 0x22, 0x33, 0x44))
        ).isEqualTo(ChipFamily.ST25_TA)
        assertThat(
            ChipInspector.classifyChip(
                listOf("android.nfc.tech.NfcV"),
                uid = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x25, 0x02, 0xE0.toByte())
            )
        ).isEqualTo(ChipFamily.ST25_TV)
        assertThat(
            ChipInspector.classifyChip(listOf("android.nfc.tech.NfcF"))
        ).isEqualTo(ChipFamily.FELICA)
    }

    @Test
    fun `tlv and capability container builders round trip short and long ndef payloads`() {
        val shortPayload = byteArrayOf(0xD1.toByte(), 0x01, 0x0A, 0x55, 0x04) + "nfc.dev".toByteArray()
        val shortTlv = TagLowLevelEngine.buildType2NdefTlv(shortPayload)
        assertThat(shortTlv.size % 4).isEqualTo(0)
        assertThat(TagLowLevelEngine.parseNdefTlvPayload(shortTlv)).isEqualTo(shortPayload)

        val longPayload = ByteArray(310) { (it and 0x7F).toByte() }
        val longTlv = TagLowLevelEngine.buildType5NdefTlv(longPayload)
        assertThat(longTlv[0]).isEqualTo(0x03.toByte())
        assertThat(longTlv[1]).isEqualTo(0xFF.toByte())
        assertThat(TagLowLevelEngine.parseNdefTlvPayload(longTlv)).isEqualTo(longPayload)

        val cc5 = TagLowLevelEngine.parseType5CapabilityContainer(byteArrayOf(0xE1.toByte(), 0x40, 0x20, 0x00))
        assertThat(cc5).isEqualTo(256 to true)

        val cc4 = TagLowLevelEngine.buildDesfireType4CcBytes(8000)
        assertThat(cc4).hasLength(15)
        assertThat(((cc4[11].toInt() and 0xFF) shl 8) or (cc4[12].toInt() and 0xFF)).isEqualTo(8000)
    }

    @Test
    fun `type5 get system info parser reads block count and size`() {
        // Response flags 0x00, InfoFlags 0x04 (VICC mem size), 8-byte UID, 63 -> 64 blocks, 3 -> 4 bytes/block
        val sysResp = byteArrayOf(0x00, 0x04, 1, 2, 3, 4, 5, 6, 7, 8, 63, 0x03)
        val parsed = ChipInspector.parseType5SystemInfo(sysResp)
        assertThat(parsed?.totalBlocks).isEqualTo(64)
        assertThat(parsed?.blockSizeBytes).isEqualTo(4)
    }
}
