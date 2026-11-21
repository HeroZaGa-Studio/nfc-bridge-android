package com.nfcbridge.tools

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.tools.chip.Ntag215Manager
import org.junit.Test

class Ntag215ManagerTest {

    @Test
    fun parses540ByteNtag215DumpCorrectly() {
        val raw = ByteArray(Ntag215Manager.NTAG215_BYTE_SIZE)
        // Page 2 lock bytes (bytes 10..11)
        raw[10] = 0x0F
        raw[11] = 0x00
        // Page 3 Capability Container: E1 10 3E 00 (NTAG215 = 0x3E * 8 = 496/504B)
        raw[12] = 0xE1.toByte()
        raw[13] = 0x10
        raw[14] = 0x3E
        raw[15] = 0x00
        // Page 4 user data "NFC!"
        raw[16] = 'N'.code.toByte()
        raw[17] = 'F'.code.toByte()
        raw[18] = 'C'.code.toByte()
        raw[19] = '!'.code.toByte()

        val dump = Ntag215Manager.parseDump("04:A1:7C:22:91:5E:80", raw)

        assertThat(dump.totalPages).isEqualTo(135)
        assertThat(dump.chipLabel).contains("NTAG215")
        assertThat(dump.capabilityContainerHex).isEqualTo("E1 10 3E 00")
        assertThat(dump.staticLockHex).isEqualTo("0F 00")
        assertThat(dump.formatPageAscii(4)).isEqualTo("NFC!")
        assertThat(dump.pageRegionLabel(0)).isEqualTo("UID / Internal")
        assertThat(dump.pageRegionLabel(4)).isEqualTo("User Memory")
        assertThat(dump.pageRegionLabel(134)).isEqualTo("PACK")
    }
}
