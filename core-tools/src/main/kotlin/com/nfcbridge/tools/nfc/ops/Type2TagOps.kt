package com.nfcbridge.tools.nfc.ops

import android.content.Context
import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.NfcA
import com.nfcbridge.tools.R
import com.nfcbridge.tools.model.ChipFamily
import com.nfcbridge.tools.model.TagMemoryDumpResult
import com.nfcbridge.tools.model.TagMemoryPage
import com.nfcbridge.tools.model.TagScanResult
import com.nfcbridge.tools.model.WriteOperationResult
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.tools.nfc.ChipInspector
import java.io.ByteArrayOutputStream

internal object Type2TagOps {

    fun setNtagPassword(
        tag: Tag,
        family: ChipFamily,
        pwd4Bytes: ByteArray,
        pack2Bytes: ByteArray = byteArrayOf(0x80.toByte(), 0x80.toByte()),
        protectFromPage: Int = 4,
        context: Context? = null
    ): WriteOperationResult {
        if (pwd4Bytes.size != 4 || pack2Bytes.size != 2) {
            return WriteOperationResult(
                success = false,
                message = tagStr(context, R.string.tools_tag_err_pwd_format, "NTAG password requires 4 bytes and PACK 2 bytes")
            )
        }
        val baseCfgPage = ChipInspector.configBasePageForFamily(family)
        if (baseCfgPage < 0) {
            return WriteOperationResult(
                success = false,
                message = tagStr(context, R.string.tools_tag_err_pwd_chip, "Password configuration is only supported on NTAG210u/212/213/215/216")
            )
        }
        val nfcA = NfcA.get(tag) ?: return WriteOperationResult(
            success = false,
            message = tagStr(context, R.string.tools_tag_err_tech_unavailable, "NfcA technology unavailable", "NfcA")
        )
        return try {
            nfcA.connect()
            nfcA.timeout = 1000
            val pwdPage = baseCfgPage + 2
            val packPage = baseCfgPage + 3
            val cfg1Page = baseCfgPage + 1

            nfcA.transceive(byteArrayOf(0xA2.toByte(), pwdPage.toByte()) + pwd4Bytes)
            nfcA.transceive(byteArrayOf(0xA2.toByte(), packPage.toByte(), pack2Bytes[0], pack2Bytes[1], 0x00, 0x00))
            val cfg1Cur = try { nfcA.transceive(byteArrayOf(0x30, cfg1Page.toByte()))?.copyOfRange(0, 4) } catch (_: Exception) { null }
                ?: byteArrayOf(0x00, 0x05, 0x00, 0x00)
            nfcA.transceive(byteArrayOf(0xA2.toByte(), cfg1Page.toByte(), cfg1Cur[0], cfg1Cur[1], cfg1Cur[2], cfg1Cur[3]))

            val cfg0Cur = try { nfcA.transceive(byteArrayOf(0x30, baseCfgPage.toByte()))?.copyOfRange(0, 4) } catch (_: Exception) { null }
                ?: byteArrayOf(0x04, 0x00, 0x00, 0xFF.toByte())
            cfg0Cur[3] = protectFromPage.coerceIn(0, 0xFF).toByte()
            nfcA.transceive(byteArrayOf(0xA2.toByte(), baseCfgPage.toByte()) + cfg0Cur)

            WriteOperationResult(
                success = true,
                message = tagStr(context, R.string.tools_tag_ok_pwd_set, "Password applied from page $protectFromPage", protectFromPage)
            )
        } catch (e: Exception) {
            WriteOperationResult(
                success = false,
                message = e.message ?: tagStr(context, R.string.tools_tag_err_pwd_set, "Error setting password")
            )
        } finally {
            try { nfcA.close() } catch (_: Exception) {}
        }
    }

    fun removeNtagPassword(
        tag: Tag,
        family: ChipFamily,
        currentPwd4Bytes: ByteArray,
        context: Context? = null
    ): WriteOperationResult {
        if (currentPwd4Bytes.size != 4) {
            return WriteOperationResult(
                success = false,
                message = tagStr(context, R.string.tools_tag_err_pwd_current, "4 bytes of the current password are required")
            )
        }
        val baseCfgPage = ChipInspector.configBasePageForFamily(family)
        if (baseCfgPage < 0) {
            return WriteOperationResult(
                success = false,
                message = tagStr(context, R.string.tools_tag_err_pwd_remove_chip, "Password removal is only supported on NTAG210u/212/213/215/216")
            )
        }
        val nfcA = NfcA.get(tag) ?: return WriteOperationResult(
            success = false,
            message = tagStr(context, R.string.tools_tag_err_tech_unavailable, "NfcA technology unavailable", "NfcA")
        )
        return try {
            nfcA.connect()
            nfcA.timeout = 1000
            nfcA.transceive(byteArrayOf(0x1B) + currentPwd4Bytes)
            val cfg0Cur = try { nfcA.transceive(byteArrayOf(0x30, baseCfgPage.toByte()))?.copyOfRange(0, 4) } catch (_: Exception) { null }
                ?: byteArrayOf(0x04, 0x00, 0x00, 0xFF.toByte())
            cfg0Cur[3] = 0xFF.toByte()
            nfcA.transceive(byteArrayOf(0xA2.toByte(), baseCfgPage.toByte()) + cfg0Cur)
            WriteOperationResult(
                success = true,
                message = tagStr(context, R.string.tools_tag_ok_pwd_removed, "Password protection removed (AUTH0 = FF)")
            )
        } catch (e: Exception) {
            WriteOperationResult(
                success = false,
                message = e.message ?: tagStr(context, R.string.tools_tag_err_pwd_remove, "Incorrect password or unlock error")
            )
        } finally {
            try { nfcA.close() } catch (_: Exception) {}
        }
    }

    fun writeType2NdefDirect(
        tag: Tag,
        expectedBytes: ByteArray,
        verifyAfterWrite: Boolean,
        password4Bytes: ByteArray?,
        context: Context? = null
    ): WriteOperationResult {
        val nfcA = NfcA.get(tag) ?: return WriteOperationResult(
            success = false,
            message = tagStr(context, R.string.tools_tag_err_tech_unavailable, "NfcA technology unavailable", "NfcA")
        )
        return try {
            nfcA.connect()
            nfcA.timeout = 1200
            if (password4Bytes != null && password4Bytes.size == 4) {
                try { nfcA.transceive(byteArrayOf(0x1B) + password4Bytes) } catch (_: Exception) {}
            }
            val ver = try { nfcA.transceive(byteArrayOf(0x60)) } catch (_: Exception) { null }
            val family = ChipInspector.parseNtagGetVersionFamily(ver) ?: ChipFamily.NTAG_213
            val maxUserPage = family.maxUserPage ?: 39
            val cc2Byte = (((maxUserPage - 3) * 4) / 8).coerceIn(6, 0xFE)
            val p0to3 = try { nfcA.transceive(byteArrayOf(0x30, 0x00)) } catch (_: Exception) { null }
            if (p0to3 == null || p0to3.size < 16 || (p0to3[12].toInt() and 0xFF) != 0xE1) {
                nfcA.transceive(byteArrayOf(0xA2.toByte(), 0x03, 0xE1.toByte(), 0x10, cc2Byte.toByte(), 0x00))
            }

            val tlv = NdefCodec.wrapType2NdefTlv(expectedBytes, padToMultipleOf4 = true)
            val pagesNeeded = tlv.size / 4
            val availablePages = maxUserPage - 3
            if (pagesNeeded > availablePages) {
                val capBytes = availablePages * 4
                return WriteOperationResult(
                    success = false,
                    message = tagStr(
                        context,
                        R.string.tools_tag_err_capacity,
                        "Message (${expectedBytes.size} B) exceeds available capacity ($capBytes B)",
                        expectedBytes.size,
                        capBytes
                    )
                )
            }
            for (idx in 0 until pagesNeeded) {
                val page = 4 + idx
                val slice = tlv.copyOfRange(idx * 4, idx * 4 + 4)
                nfcA.transceive(byteArrayOf(0xA2.toByte(), page.toByte()) + slice)
                if (verifyAfterWrite) {
                    val rb = nfcA.transceive(byteArrayOf(0x30, page.toByte()))?.copyOfRange(0, 4)
                    if (rb == null || !rb.contentEquals(slice)) {
                        return WriteOperationResult(
                            success = false,
                            bytesWritten = idx * 4,
                            incompleteRepairHint = true,
                            message = tagStr(
                                context,
                                R.string.tools_tag_err_verify_page,
                                "Failed verifying page $page — hold the tag again",
                                page
                            )
                        )
                    }
                }
            }
            WriteOperationResult(
                success = true,
                bytesWritten = expectedBytes.size,
                verifiedAfterWrite = verifyAfterWrite,
                message = tagStr(
                    context,
                    R.string.tools_tag_ok_type2_init,
                    "Type 2 tag initialized and written (${expectedBytes.size} B)",
                    expectedBytes.size
                )
            )
        } catch (e: Exception) {
            WriteOperationResult(
                success = false,
                message = e.message ?: tagStr(context, R.string.tools_tag_err_type2_write, "Error writing Type 2 direct NDEF")
            )
        } finally {
            try { nfcA.close() } catch (_: Exception) {}
        }
    }

    fun readNfcAMemoryDump(
        nfcA: NfcA,
        scan: TagScanResult,
        unlockPwd4Bytes: ByteArray?,
        context: Context?
    ): TagMemoryDumpResult {
        return try {
            nfcA.connect()
            nfcA.timeout = 1200
            if (unlockPwd4Bytes != null && unlockPwd4Bytes.size == 4) {
                try { nfcA.transceive(byteArrayOf(0x1B) + unlockPwd4Bytes) } catch (_: Exception) {}
            }
            val totalPages = if (scan.totalPages > 0) scan.totalPages else 45
            val pages = mutableListOf<TagMemoryPage>()
            val rawOut = ByteArrayOutputStream()

            var p = 0
            while (p < totalPages) {
                val end = (p + 15).coerceAtMost(totalPages - 1)
                val chunk = try {
                    nfcA.transceive(byteArrayOf(0x3A, p.toByte(), end.toByte()))
                } catch (_: Exception) {
                    null
                }
                if (chunk != null && chunk.size >= (end - p + 1) * 4) {
                    for (idx in p..end) {
                        val off = (idx - p) * 4
                        val pageBytes = chunk.copyOfRange(off, off + 4)
                        pages.add(TagMemoryPage(idx, pageBytes, labelForPage(idx, scan.chipFamily, context)))
                        rawOut.write(pageBytes)
                    }
                    p = end + 1
                } else {
                    val fourPages = try {
                        nfcA.transceive(byteArrayOf(0x30, p.toByte()))
                    } catch (_: Exception) {
                        null
                    } ?: break
                    var localIdx = 0
                    while (localIdx < 4 && (p + localIdx) < totalPages && (localIdx + 1) * 4 <= fourPages.size) {
                        val pageBytes = fourPages.copyOfRange(localIdx * 4, localIdx * 4 + 4)
                        pages.add(TagMemoryPage(p + localIdx, pageBytes, labelForPage(p + localIdx, scan.chipFamily, context)))
                        rawOut.write(pageBytes)
                        localIdx++
                    }
                    p += localIdx.coerceAtLeast(1)
                }
            }
            TagMemoryDumpResult(
                success = pages.isNotEmpty(),
                uidHex = scan.uidHex,
                chipFamily = scan.chipFamily,
                pageSizeBytes = 4,
                pages = pages,
                rawDump = rawOut.toByteArray(),
                error = if (pages.isEmpty()) tagStr(context, R.string.tools_tag_err_dump_read, "Could not read memory pages") else null
            )
        } catch (e: Exception) {
            TagMemoryDumpResult(success = false, uidHex = scan.uidHex, chipFamily = scan.chipFamily, error = e.message)
        } finally {
            try { nfcA.close() } catch (_: Exception) {}
        }
    }

    fun readMifareClassicDump(
        mc: MifareClassic,
        scan: TagScanResult
    ): TagMemoryDumpResult {
        return try {
            mc.connect()
            mc.timeout = 1200
            val pages = mutableListOf<TagMemoryPage>()
            val rawOut = ByteArrayOutputStream()
            val keys = listOf(
                MifareClassic.KEY_DEFAULT,
                MifareClassic.KEY_NFC_FORUM,
                MifareClassic.KEY_MIFARE_APPLICATION_DIRECTORY
            )
            for (sector in 0 until mc.sectorCount) {
                val authed = keys.any { key ->
                    try { mc.authenticateSectorWithKeyA(sector, key) } catch (_: Exception) { false }
                } || keys.any { key ->
                    try { mc.authenticateSectorWithKeyB(sector, key) } catch (_: Exception) { false }
                }
                val firstBlock = mc.sectorToBlock(sector)
                val count = mc.getBlockCountInSector(sector)
                for (b in 0 until count) {
                    val absBlock = firstBlock + b
                    val blockBytes = if (authed) {
                        try { mc.readBlock(absBlock) } catch (_: Exception) { ByteArray(16) }
                    } else {
                        ByteArray(16)
                    }
                    pages.add(TagMemoryPage(absBlock, blockBytes, if (b == count - 1) "Trailer S$sector" else "Sector $sector"))
                    rawOut.write(blockBytes)
                }
            }
            TagMemoryDumpResult(
                success = pages.isNotEmpty(),
                uidHex = scan.uidHex,
                chipFamily = scan.chipFamily,
                pageSizeBytes = 16,
                pages = pages,
                rawDump = rawOut.toByteArray()
            )
        } catch (e: Exception) {
            TagMemoryDumpResult(success = false, uidHex = scan.uidHex, chipFamily = scan.chipFamily, error = e.message)
        } finally {
            try { mc.close() } catch (_: Exception) {}
        }
    }

    fun writeType2MemoryDump(
        nfcA: NfcA,
        binBytes: ByteArray,
        scan: TagScanResult,
        unlockPwd4Bytes: ByteArray?,
        verifyAfterWrite: Boolean,
        context: Context?
    ): WriteOperationResult {
        return try {
            nfcA.connect()
            nfcA.timeout = 1200
            if (unlockPwd4Bytes != null && unlockPwd4Bytes.size == 4) {
                nfcA.transceive(byteArrayOf(0x1B) + unlockPwd4Bytes)
            }
            val dumpTotalPages = binBytes.size / 4
            val maxWritablePage = (scan.chipFamily.maxUserPage ?: (dumpTotalPages - 1).coerceAtLeast(4))
                .coerceAtMost(dumpTotalPages - 1)

            if (maxWritablePage < 4) {
                return WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_dump_dest_cap, "Insufficient target chip capacity")
                )
            }

            var writtenBytes = 0
            for (page in 4..maxWritablePage) {
                val off = page * 4
                val slice = binBytes.copyOfRange(off, off + 4)
                nfcA.transceive(byteArrayOf(0xA2.toByte(), page.toByte()) + slice)
                if (verifyAfterWrite) {
                    val verify = nfcA.transceive(byteArrayOf(0x30, page.toByte()))
                    val actual = verify?.copyOfRange(0, 4)
                    if (actual == null || !actual.contentEquals(slice)) {
                        return WriteOperationResult(
                            success = false,
                            bytesWritten = writtenBytes,
                            incompleteRepairHint = true,
                            message = tagStr(
                                context,
                                R.string.tools_tag_err_verify_page,
                                "Failed verifying page $page — hold the tag again",
                                page
                            )
                        )
                    }
                }
                writtenBytes += 4
            }

            WriteOperationResult(
                success = true,
                bytesWritten = writtenBytes,
                verifiedAfterWrite = verifyAfterWrite,
                message = tagStr(
                    context,
                    R.string.tools_tag_ok_dump_written,
                    "Dump written ($writtenBytes user B on pages 4..$maxWritablePage)",
                    writtenBytes,
                    maxWritablePage
                )
            )
        } catch (e: Exception) {
            WriteOperationResult(
                success = false,
                incompleteRepairHint = true,
                message = e.message ?: tagStr(context, R.string.tools_tag_err_dump_write, "Error writing .bin dump")
            )
        } finally {
            try { nfcA.close() } catch (_: Exception) {}
        }
    }

    private fun labelForPage(page: Int, family: ChipFamily, context: Context?): String {
        val userMax = family.maxUserPage
        return when {
            page <= 1 -> "UID / Serial"
            page == 2 -> "Lock Bytes"
            page == 3 -> "CC (Capability)"
            userMax != null && family != ChipFamily.MIFARE_ULTRALIGHT && page > userMax -> "Config / PWD"
            else -> tagStr(context, R.string.tools_tag_note_data, "Data")
        }
    }
}
