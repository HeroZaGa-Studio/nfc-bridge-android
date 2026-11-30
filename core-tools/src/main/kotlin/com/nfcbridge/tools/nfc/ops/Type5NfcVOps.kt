package com.nfcbridge.tools.nfc.ops

import android.content.Context
import android.nfc.Tag
import android.nfc.tech.NfcV
import com.nfcbridge.tools.R
import com.nfcbridge.tools.model.TagMemoryDumpResult
import com.nfcbridge.tools.model.TagMemoryPage
import com.nfcbridge.tools.model.TagScanResult
import com.nfcbridge.tools.model.WriteOperationResult
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.tools.nfc.ChipInspector
import com.nfcbridge.tools.nfc.DirectNdefReadResult
import java.io.ByteArrayOutputStream

internal object Type5NfcVOps {

    fun parseType5CapabilityContainer(block0: ByteArray): Pair<Int, Boolean>? {
        if (block0.size < 4) return null
        val magic = block0[0].toInt() and 0xFF
        if (magic != 0xE1 && magic != 0xE2) return null
        val mlen = block0[2].toInt() and 0xFF
        val access = block0[1].toInt() and 0xFF
        val writeAccess = access and 0x0F
        return (mlen * 8) to (writeAccess == 0x00)
    }

    fun transceiveWithAddressFallback(
        nfcV: NfcV,
        uidBytes: ByteArray,
        cmdWithoutFlags: ByteArray,
        allowOptionFlagOnWrite: Boolean = false
    ): ByteArray? {
        if (cmdWithoutFlags.isEmpty()) return null
        val unaddressed = byteArrayOf(0x02) + cmdWithoutFlags
        val r1 = try { nfcV.transceive(unaddressed) } catch (_: Exception) { null }
        if (r1 != null && r1.isNotEmpty() && r1[0].toInt() == 0x00) return r1

        if (uidBytes.size == 8) {
            val addressed = byteArrayOf(0x22, cmdWithoutFlags[0]) + uidBytes + cmdWithoutFlags.copyOfRange(1, cmdWithoutFlags.size)
            val r2 = try { nfcV.transceive(addressed) } catch (_: Exception) { null }
            if (r2 != null && r2.isNotEmpty() && r2[0].toInt() == 0x00) return r2
        }

        if (allowOptionFlagOnWrite) {
            val optUnaddressed = byteArrayOf(0x42) + cmdWithoutFlags
            val r3 = try { nfcV.transceive(optUnaddressed) } catch (_: Exception) { null }
            if (r3 != null && r3.isNotEmpty() && r3[0].toInt() == 0x00) return r3
        }
        return r1
    }

    fun readType5NdefDirect(
        nfcV: NfcV,
        uidBytes: ByteArray,
        maxBlocksHint: Int
    ): DirectNdefReadResult? {
        val b0Resp = transceiveWithAddressFallback(nfcV, uidBytes, byteArrayOf(0x20, 0x00)) ?: return null
        if (b0Resp.size < 5 || b0Resp[0].toInt() != 0x00) return null
        val cc = parseType5CapabilityContainer(b0Resp.copyOfRange(1, 5)) ?: return null
        val (mlenBytes, isWritable) = cc

        val blockSize = (b0Resp.size - 1).coerceAtLeast(4)
        val blocksToRead = ((mlenBytes + blockSize - 1) / blockSize).coerceIn(1, (maxBlocksHint - 1).coerceAtLeast(1)).coerceAtMost(128)
        val rawArea = ByteArrayOutputStream()
        for (blk in 1..blocksToRead) {
            val r = transceiveWithAddressFallback(nfcV, uidBytes, byteArrayOf(0x20, blk.toByte())) ?: break
            if (r.isEmpty() || r[0].toInt() != 0x00 || r.size < 2) break
            rawArea.write(r, 1, r.size - 1)
            val cur = rawArea.toByteArray()
            if (cur.any { (it.toInt() and 0xFF) == 0xFE }) break
        }
        val ndefBytes = NdefCodec.extractNdefFromType2UserMemory(rawArea.toByteArray()) ?: ByteArray(0)
        return DirectNdefReadResult(
            hasNdefContainer = true,
            maxNdefBytes = mlenBytes,
            isWritable = isWritable,
            ndefBytes = ndefBytes
        )
    }

    fun writeType5NdefDirect(
        tag: Tag,
        expectedBytes: ByteArray,
        verifyAfterWrite: Boolean,
        context: Context? = null
    ): WriteOperationResult {
        val nfcV = NfcV.get(tag) ?: return WriteOperationResult(
            false,
            message = tagStr(context, R.string.tools_tag_err_tech_unavailable, "NfcV technology unavailable", "NfcV")
        )
        return try {
            nfcV.connect()
            val uid = tag.id ?: ByteArray(0)
            val sysInfo = ChipInspector.parseType5SystemInfo(transceiveWithAddressFallback(nfcV, uid, byteArrayOf(0x2B)))
            val blockSize = sysInfo?.blockSizeBytes ?: 4
            if (blockSize != 4) {
                return WriteOperationResult(
                    false,
                    message = tagStr(
                        context,
                        R.string.tools_tag_err_type5_block_size,
                        "ISO 15693 block size ($blockSize B) not supported for direct formatting",
                        blockSize
                    )
                )
            }
            val totalBlocks = sysInfo?.totalBlocks ?: 64
            val maxUserBytes = ((totalBlocks - 1) * 4).coerceAtLeast(0)
            val tlv = NdefCodec.wrapType2NdefTlv(expectedBytes, padToMultipleOf4 = true)
            if (tlv.size > maxUserBytes) {
                return WriteOperationResult(
                    false,
                    message = tagStr(
                        context,
                        R.string.tools_tag_err_capacity,
                        "Message (${expectedBytes.size} B) exceeds available capacity ($maxUserBytes B)",
                        expectedBytes.size,
                        maxUserBytes
                    )
                )
            }

            val b0Resp = transceiveWithAddressFallback(nfcV, uid, byteArrayOf(0x20, 0x00))
            val existingCc = if (b0Resp != null && b0Resp.size >= 5 && b0Resp[0].toInt() == 0x00) {
                parseType5CapabilityContainer(b0Resp.copyOfRange(1, 5))
            } else null

            if (existingCc == null) {
                val mlenField = (maxUserBytes / 8).coerceIn(1, 0xFF)
                val ccCmd = byteArrayOf(0x21, 0x00, 0xE1.toByte(), 0x40, mlenField.toByte(), 0x00)
                val ccRes = transceiveWithAddressFallback(nfcV, uid, ccCmd, allowOptionFlagOnWrite = true)
                if (ccRes == null || ccRes.isEmpty() || ccRes[0].toInt() != 0x00) {
                    return WriteOperationResult(
                        false,
                        message = tagStr(context, R.string.tools_tag_err_type5_cc, "Could not write Type 5 Capability Container (block 0)")
                    )
                }
            } else if (!existingCc.second) {
                return WriteOperationResult(
                    false,
                    message = tagStr(context, R.string.tools_tag_err_type5_ro, "ISO 15693 tag is protected as read-only")
                )
            }

            val blocksNeeded = tlv.size / 4
            for (idx in 0 until blocksNeeded) {
                val blk = 1 + idx
                val slice = tlv.copyOfRange(idx * 4, idx * 4 + 4)
                val wCmd = byteArrayOf(0x21, blk.toByte()) + slice
                val wRes = transceiveWithAddressFallback(nfcV, uid, wCmd, allowOptionFlagOnWrite = true)
                if (wRes == null || wRes.isEmpty() || wRes[0].toInt() != 0x00) {
                    return WriteOperationResult(
                        false,
                        bytesWritten = idx * 4,
                        message = tagStr(context, R.string.tools_tag_err_type5_blk, "Error writing ISO 15693 block #$blk", blk)
                    )
                }
                if (verifyAfterWrite) {
                    val rb = transceiveWithAddressFallback(nfcV, uid, byteArrayOf(0x20, blk.toByte()))
                    val actual = if (rb != null && rb.size >= 5 && rb[0].toInt() == 0x00) rb.copyOfRange(1, 5) else null
                    if (actual == null || !actual.contentEquals(slice)) {
                        return WriteOperationResult(
                            success = false,
                            bytesWritten = idx * 4,
                            incompleteRepairHint = true,
                            message = tagStr(
                                context,
                                R.string.tools_tag_err_verify_block,
                                "Failed verifying block $blk — hold the tag again",
                                blk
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
                    R.string.tools_tag_ok_type5_written,
                    "Type 5 (ISO 15693) tag written (${expectedBytes.size} B)",
                    expectedBytes.size
                )
            )
        } catch (e: Exception) {
            WriteOperationResult(
                success = false,
                message = e.message ?: tagStr(context, R.string.tools_tag_err_type5_write, "Error writing ISO 15693")
            )
        } finally {
            try { nfcV.close() } catch (_: Exception) {}
        }
    }

    fun readNfcVMemoryDump(
        nfcV: NfcV,
        uid: ByteArray,
        scan: TagScanResult,
        context: Context?
    ): TagMemoryDumpResult {
        return try {
            nfcV.connect()
            val sysInfo = ChipInspector.parseType5SystemInfo(transceiveWithAddressFallback(nfcV, uid, byteArrayOf(0x2B)))
            val totalBlocks = (sysInfo?.totalBlocks ?: scan.totalPages.takeIf { it > 0 } ?: 64).coerceIn(1, 512)
            val pages = mutableListOf<TagMemoryPage>()
            val rawOut = ByteArrayOutputStream()
            for (block in 0 until totalBlocks) {
                val resp = transceiveWithAddressFallback(nfcV, uid, byteArrayOf(0x20, block.toByte()))
                if (resp == null || resp.isEmpty() || resp[0].toInt() != 0) break
                val data = resp.copyOfRange(1, resp.size)
                pages.add(TagMemoryPage(block, data, if (block == 0) "CC (ISO 15693)" else "Block $block"))
                rawOut.write(data)
            }
            TagMemoryDumpResult(
                success = pages.isNotEmpty(),
                uidHex = scan.uidHex,
                chipFamily = scan.chipFamily,
                pageSizeBytes = pages.firstOrNull()?.bytes?.size ?: 4,
                pages = pages,
                rawDump = rawOut.toByteArray(),
                error = if (pages.isEmpty()) tagStr(context, R.string.tools_tag_err_dump_iso15693, "Could not read ISO 15693 blocks") else null
            )
        } catch (e: Exception) {
            TagMemoryDumpResult(success = false, uidHex = scan.uidHex, chipFamily = scan.chipFamily, error = e.message)
        } finally {
            try { nfcV.close() } catch (_: Exception) {}
        }
    }

    fun writeNfcVMemoryDump(
        nfcV: NfcV,
        uid: ByteArray,
        binBytes: ByteArray,
        scan: TagScanResult,
        verifyAfterWrite: Boolean,
        context: Context? = null
    ): WriteOperationResult {
        return try {
            nfcV.connect()
            val sysInfo = ChipInspector.parseType5SystemInfo(transceiveWithAddressFallback(nfcV, uid, byteArrayOf(0x2B)))
            val totalBlocks = sysInfo?.totalBlocks ?: scan.totalPages.takeIf { it > 0 } ?: 64
            val dumpBlocks = (binBytes.size / 4).coerceAtMost(totalBlocks)
            var written = 0
            for (blk in 0 until dumpBlocks) {
                val slice = binBytes.copyOfRange(blk * 4, blk * 4 + 4)
                val wRes = transceiveWithAddressFallback(nfcV, uid, byteArrayOf(0x21, blk.toByte()) + slice, allowOptionFlagOnWrite = true)
                if (wRes == null || wRes.isEmpty() || wRes[0].toInt() != 0x00) {
                    return WriteOperationResult(
                        false,
                        bytesWritten = written,
                        message = tagStr(context, R.string.tools_tag_err_type5_blk, "Error writing ISO 15693 block #$blk", blk)
                    )
                }
                if (verifyAfterWrite) {
                    val rb = transceiveWithAddressFallback(nfcV, uid, byteArrayOf(0x20, blk.toByte()))
                    val actual = if (rb != null && rb.size >= 5 && rb[0].toInt() == 0x00) rb.copyOfRange(1, 5) else null
                    if (actual == null || !actual.contentEquals(slice)) {
                        return WriteOperationResult(
                            false,
                            bytesWritten = written,
                            incompleteRepairHint = true,
                            message = tagStr(
                                context,
                                R.string.tools_tag_err_verify_block,
                                "Failed verifying block $blk — hold the tag again",
                                blk
                            )
                        )
                    }
                }
                written += 4
            }
            WriteOperationResult(
                true,
                written,
                verifyAfterWrite,
                tagStr(context, R.string.tools_tag_ok_type5_dump, "ISO 15693 dump written ($written B)", written)
            )
        } catch (e: Exception) {
            WriteOperationResult(
                false,
                message = e.message ?: tagStr(context, R.string.tools_tag_err_type5_dump, "Error writing ISO 15693 dump")
            )
        } finally {
            try { nfcV.close() } catch (_: Exception) {}
        }
    }
}
