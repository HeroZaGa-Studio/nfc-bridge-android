package com.nfcbridge.tools

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.tools.model.ChipFamily
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.nfc.ChipInspector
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
        ).isEqualTo("ISO 14443-4 / 3A")
    }
}
