package com.nfcbridge.tools.nfc.ops

import android.content.Context
import android.nfc.Tag
import android.nfc.tech.NfcF
import com.nfcbridge.tools.R
import com.nfcbridge.tools.model.WriteOperationResult
import com.nfcbridge.tools.nfc.DirectNdefReadResult
import java.io.ByteArrayOutputStream

internal object FeliCaType3Ops {

    fun readFeliCaType3NdefDirect(nfcF: NfcF, uid: ByteArray): DirectNdefReadResult? {
        if (uid.size != 8) return null
        val readAttrCmd = byteArrayOf(
            16, 0x06,
            uid[0], uid[1], uid[2], uid[3], uid[4], uid[5], uid[6], uid[7],
            0x01, 0x0B, 0x00, 0x01, 0x80.toByte(), 0x00
        )
        val rAttr = try { nfcF.transceive(readAttrCmd) } catch (_: Exception) { null } ?: return null
        if (rAttr.size < 29 || rAttr[10].toInt() != 0x00 || rAttr[11].toInt() != 0x00) return null
        val attr = rAttr.copyOfRange(13, 29)
        val nmaxB = ((attr[3].toInt() and 0xFF) shl 8) or (attr[4].toInt() and 0xFF)
        val rwFlag = attr[10].toInt() and 0xFF
        val len = ((attr[11].toInt() and 0xFF) shl 16) or
            ((attr[12].toInt() and 0xFF) shl 8) or
            (attr[13].toInt() and 0xFF)
        val maxBytes = nmaxB * 16
        val isWritable = rwFlag == 0x01
        if (len <= 0) {
            return DirectNdefReadResult(hasNdefContainer = true, maxNdefBytes = maxBytes, isWritable = isWritable, ndefBytes = ByteArray(0))
        }
        val blocksToRead = ((len + 15) / 16).coerceAtMost(nmaxB)
        val out = ByteArrayOutputStream()
        var blk = 1
        while (blk <= blocksToRead) {
            val readBlkCmd = byteArrayOf(
                16, 0x06,
                uid[0], uid[1], uid[2], uid[3], uid[4], uid[5], uid[6], uid[7],
                0x01, 0x0B, 0x00, 0x01, 0x80.toByte(), blk.toByte()
            )
            val rBlk = try { nfcF.transceive(readBlkCmd) } catch (_: Exception) { null } ?: break
            if (rBlk.size < 29 || rBlk[10].toInt() != 0x00 || rBlk[11].toInt() != 0x00) break
            out.write(rBlk, 13, 16)
            blk++
        }
        val allBytes = out.toByteArray()
        val trimmed = if (allBytes.size >= len) allBytes.copyOfRange(0, len) else allBytes
        return DirectNdefReadResult(hasNdefContainer = true, maxNdefBytes = maxBytes, isWritable = isWritable, ndefBytes = trimmed)
    }

    fun writeFeliCaType3NdefDirect(
        tag: Tag,
        expectedBytes: ByteArray,
        verifyAfterWrite: Boolean,
        context: Context? = null
    ): WriteOperationResult {
        val nfcF = NfcF.get(tag) ?: return WriteOperationResult(
            false,
            message = tagStr(context, R.string.tools_tag_err_tech_unavailable, "NfcF technology unavailable", "NfcF")
        )
        return try {
            nfcF.connect()
            nfcF.timeout = 1200
            val sys = nfcF.systemCode ?: ByteArray(0)
            if (sys.size < 2 || (sys[0].toInt() and 0xFF) != 0x12 || (sys[1].toInt() and 0xFF) != 0xFC) {
                return WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_felica_sys, "FeliCa card lacks NFC Forum Type 3 System Code (0x12FC)")
                )
            }
            val uid = tag.id ?: ByteArray(0)
            val info = readFeliCaType3NdefDirect(nfcF, uid)
                ?: return WriteOperationResult(
                    false,
                    message = tagStr(context, R.string.tools_tag_err_felica_attr, "Could not read FeliCa Type 3 attribute block")
                )
            if (!info.isWritable) {
                return WriteOperationResult(
                    false,
                    message = tagStr(context, R.string.tools_tag_err_felica_ro, "FeliCa tag is protected as read-only")
                )
            }
            if (expectedBytes.size > info.maxNdefBytes) {
                return WriteOperationResult(
                    false,
                    message = tagStr(
                        context,
                        R.string.tools_tag_err_felica_cap,
                        "Message (${expectedBytes.size} B) exceeds FeliCa capacity (${info.maxNdefBytes} B)",
                        expectedBytes.size,
                        info.maxNdefBytes
                    )
                )
            }
            val readAttr = byteArrayOf(
                16, 0x06, uid[0], uid[1], uid[2], uid[3], uid[4], uid[5], uid[6], uid[7],
                0x01, 0x0B, 0x00, 0x01, 0x80.toByte(), 0x00
            )
            val rAttr = nfcF.transceive(readAttr)
            val attr = rAttr.copyOfRange(13, 29)
            val blocksCount = (expectedBytes.size + 15) / 16
            for (idx in 0 until blocksCount) {
                val blk = 1 + idx
                val blkBuf = ByteArray(16)
                val copyLen = (expectedBytes.size - idx * 16).coerceAtMost(16)
                System.arraycopy(expectedBytes, idx * 16, blkBuf, 0, copyLen)
                val writeCmd = byteArrayOf(
                    32, 0x08, uid[0], uid[1], uid[2], uid[3], uid[4], uid[5], uid[6], uid[7],
                    0x01, 0x09, 0x00, 0x01, 0x80.toByte(), blk.toByte()
                ) + blkBuf
                val rWr = nfcF.transceive(writeCmd)
                if (rWr.size < 12 || rWr[10].toInt() != 0x00 || rWr[11].toInt() != 0x00) {
                    return WriteOperationResult(
                        false,
                        bytesWritten = idx * 16,
                        message = tagStr(context, R.string.tools_tag_err_felica_blk, "Error writing FeliCa block #$blk", blk)
                    )
                }
            }
            attr[9] = 0x00
            attr[11] = ((expectedBytes.size ushr 16) and 0xFF).toByte()
            attr[12] = ((expectedBytes.size ushr 8) and 0xFF).toByte()
            attr[13] = (expectedBytes.size and 0xFF).toByte()
            var sum = 0
            for (k in 0..13) sum += (attr[k].toInt() and 0xFF)
            attr[14] = ((sum ushr 8) and 0xFF).toByte()
            attr[15] = (sum and 0xFF).toByte()

            val wrAttrCmd = byteArrayOf(
                32, 0x08, uid[0], uid[1], uid[2], uid[3], uid[4], uid[5], uid[6], uid[7],
                0x01, 0x09, 0x00, 0x01, 0x80.toByte(), 0x00
            ) + attr
            val rWrAttr = nfcF.transceive(wrAttrCmd)
            if (rWrAttr.size < 12 || rWrAttr[10].toInt() != 0x00 || rWrAttr[11].toInt() != 0x00) {
                return WriteOperationResult(
                    false,
                    message = tagStr(context, R.string.tools_tag_err_felica_attr_upd, "Error updating FeliCa attribute block")
                )
            }

            if (verifyAfterWrite) {
                val rb = readFeliCaType3NdefDirect(nfcF, uid)
                if (rb == null || !rb.ndefBytes.contentEquals(expectedBytes)) {
                    return WriteOperationResult(
                        false,
                        bytesWritten = expectedBytes.size,
                        incompleteRepairHint = true,
                        message = tagStr(context, R.string.tools_tag_err_felica_verify, "FeliCa verification incomplete")
                    )
                }
            }
            WriteOperationResult(
                true,
                expectedBytes.size,
                verifyAfterWrite,
                tagStr(
                    context,
                    R.string.tools_tag_ok_felica_written,
                    "Written to FeliCa Type 3 (${expectedBytes.size} B)",
                    expectedBytes.size
                )
            )
        } catch (e: Exception) {
            WriteOperationResult(
                false,
                message = e.message ?: tagStr(context, R.string.tools_tag_err_felica_write, "Error writing FeliCa Type 3")
            )
        } finally {
            try { nfcF.close() } catch (_: Exception) {}
        }
    }
}
