package com.nfcbridge.tools.nfc.ops

import android.content.Context
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.NfcA
import com.nfcbridge.tools.R
import com.nfcbridge.tools.model.ChipFamily
import com.nfcbridge.tools.model.WriteOperationResult
import com.nfcbridge.tools.nfc.ChipInspector
import com.nfcbridge.tools.nfc.DirectNdefReadResult
import java.io.ByteArrayOutputStream

internal object Type4DesfireOps {

    private val TYPE4_NDEF_AID = byteArrayOf(0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01)

    fun buildDesfireType4CcBytes(maxNdefBytes: Int): ByteArray {
        val capped = maxNdefBytes.coerceIn(16, 0x7FFE)
        return byteArrayOf(
            0x00, 0x0F, // CCLen = 15
            0x20,       // Mapping version 2.0
            0x00, 0xF0.toByte(), // MLe = 240
            0x00, 0xE0.toByte(), // MLc = 224
            0x04, 0x06, // NDEF File Control TLV (T=04, L=06)
            0xE1.toByte(), 0x04, // File ID E104
            ((capped ushr 8) and 0xFF).toByte(),
            (capped and 0xFF).toByte(),
            0x00,       // Read access: Free
            0x00        // Write access: Free
        )
    }

    fun probeIsoDepGetVersion(iso: IsoDep): ByteArray? {
        return try {
            val r = iso.transceive(byteArrayOf(0x90.toByte(), 0x60, 0x00, 0x00, 0x00))
            if (r != null && r.size >= 9 && r[r.size - 2] == 0x91.toByte() && (r[r.size - 1] == 0xAF.toByte() || r[r.size - 1] == 0x00.toByte())) {
                var cur = r
                var guard = 0
                while (cur.size >= 2 && cur[cur.size - 2] == 0x91.toByte() && cur[cur.size - 1] == 0xAF.toByte() && guard < 3) {
                    cur = iso.transceive(byteArrayOf(0x90.toByte(), 0xAF.toByte(), 0x00, 0x00, 0x00)) ?: break
                    guard++
                }
                r.copyOfRange(0, r.size - 2)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun readType4NdefDirect(iso: IsoDep): DirectNdefReadResult? {
        val selAid = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x07) + TYPE4_NDEF_AID + byteArrayOf(0x00)
        val rAid = try { iso.transceive(selAid) } catch (_: Exception) { null } ?: return null
        if (!isIsoSuccess(rAid)) return null

        val rSelCc = iso.transceive(byteArrayOf(0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, 0xE1.toByte(), 0x03))
        if (!isIsoSuccess(rSelCc)) return null
        val rCc = iso.transceive(byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x0F))
        if (!isIsoSuccess(rCc) || rCc.size < 17) return null

        val cc = rCc.copyOfRange(0, rCc.size - 2)
        val mle = (((cc[3].toInt() and 0xFF) shl 8) or (cc[4].toInt() and 0xFF)).coerceIn(32, 240)
        val fileIdHi = cc[9]
        val fileIdLo = cc[10]
        val maxSize = ((cc[11].toInt() and 0xFF) shl 8) or (cc[12].toInt() and 0xFF)
        val isWritable = (cc[14].toInt() and 0xFF) == 0x00

        val rSelNdef = iso.transceive(byteArrayOf(0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, fileIdHi, fileIdLo))
        if (!isIsoSuccess(rSelNdef)) return null

        val rLen = iso.transceive(byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x02))
        if (!isIsoSuccess(rLen) || rLen.size < 4) return null
        val nlen = ((rLen[0].toInt() and 0xFF) shl 8) or (rLen[1].toInt() and 0xFF)
        if (nlen == 0) {
            return DirectNdefReadResult(hasNdefContainer = true, maxNdefBytes = maxSize, isWritable = isWritable, ndefBytes = ByteArray(0))
        }

        val out = ByteArrayOutputStream()
        var offset = 2
        val endOffset = 2 + nlen.coerceAtMost(maxSize)
        while (offset < endOffset) {
            val toRead = (endOffset - offset).coerceAtMost(mle.coerceAtMost(120))
            val rChunk = iso.transceive(
                byteArrayOf(
                    0x00, 0xB0.toByte(),
                    ((offset ushr 8) and 0xFF).toByte(),
                    (offset and 0xFF).toByte(),
                    toRead.toByte()
                )
            )
            if (!isIsoSuccess(rChunk) || rChunk.size <= 2) break
            out.write(rChunk, 0, rChunk.size - 2)
            offset += (rChunk.size - 2)
        }
        return DirectNdefReadResult(
            hasNdefContainer = true,
            maxNdefBytes = maxSize,
            isWritable = isWritable,
            ndefBytes = out.toByteArray()
        )
    }

    fun writeType4OrDesfireNdefDirect(
        tag: Tag,
        expectedBytes: ByteArray,
        verifyAfterWrite: Boolean,
        context: Context? = null
    ): WriteOperationResult? {
        val iso = IsoDep.get(tag) ?: return null
        return try {
            iso.connect()
            iso.timeout = 2000

            val selAid = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x07) + TYPE4_NDEF_AID + byteArrayOf(0x00)
            val rAid = iso.transceive(selAid)
            if (isIsoSuccess(rAid)) {
                return updateExistingType4Ndef(iso, expectedBytes, verifyAfterWrite, context)
            }

            val hwVer = probeIsoDepGetVersion(iso)
            val verInfo = ChipInspector.parseIsoDepGetVersion(hwVer)
            val nfcA = NfcA.get(tag)
            val looksDesfire = verInfo?.family in setOf(
                ChipFamily.MIFARE_DESFIRE,
                ChipFamily.MIFARE_DESFIRE_EV2,
                ChipFamily.MIFARE_DESFIRE_EV3
            ) || (nfcA != null && (nfcA.sak.toInt() and 0xFF) == 0x20 && (nfcA.atqa.getOrNull(0)?.toInt()?.and(0xFF) == 0x44))

            if (!looksDesfire) {
                return WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_type4_no_app, "ISO-DEP card has no active Type 4 NDEF application")
                )
            }

            val totalStorage = verInfo?.storageBytes?.takeIf { it > 0 } ?: 2048
            val maxNdefSize = (totalStorage - 192).coerceIn(256, 30720)
            if (expectedBytes.size > maxNdefSize) {
                return WriteOperationResult(
                    success = false,
                    message = tagStr(
                        context,
                        R.string.tools_tag_err_capacity,
                        "Message (${expectedBytes.size} B) exceeds available capacity ($maxNdefSize B)",
                        expectedBytes.size,
                        maxNdefSize
                    )
                )
            }

            val rPicc = iso.transceive(byteArrayOf(0x90.toByte(), 0x5A, 0x00, 0x00, 0x03, 0x00, 0x00, 0x00, 0x00))
            if (!isDesfireOk(rPicc)) {
                return WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_desfire_picc, "Could not select PICC level on DESFire")
                )
            }

            val createApp = byteArrayOf(
                0x90.toByte(), 0xCA.toByte(), 0x00, 0x00, 0x0E,
                0x01, 0x00, 0x00,
                0x0F, 0x21,
                0x05, 0xE1.toByte()
            ) + TYPE4_NDEF_AID + byteArrayOf(0x00)
            val rCreateApp = iso.transceive(createApp)
            if (!isDesfireOk(rCreateApp) && !isDesfireStatus(rCreateApp, 0xDE.toByte())) {
                val sw = "%02X%02X".format(rCreateApp.getOrNull(rCreateApp.size - 2) ?: 0, rCreateApp.lastOrNull() ?: 0)
                return WriteOperationResult(
                    success = false,
                    message = tagStr(
                        context,
                        R.string.tools_tag_err_desfire_create_app,
                        "DESFire rejected creating NDEF application (SW $sw — PICC auth required?)",
                        sw
                    )
                )
            }

            val rSelApp = iso.transceive(byteArrayOf(0x90.toByte(), 0x5A, 0x00, 0x00, 0x03, 0x01, 0x00, 0x00, 0x00))
            if (!isDesfireOk(rSelApp)) {
                return WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_desfire_sel_app, "Could not select NDEF application on DESFire")
                )
            }

            val createCc = byteArrayOf(
                0x90.toByte(), 0xCD.toByte(), 0x00, 0x00, 0x09,
                0x01, 0x03, 0xE1.toByte(), 0x00, 0xEE.toByte(), 0xEE.toByte(),
                0x0F, 0x00, 0x00,
                0x00
            )
            val rCcFile = iso.transceive(createCc)
            if (!isDesfireOk(rCcFile) && !isDesfireStatus(rCcFile, 0xDE.toByte())) {
                return WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_desfire_cc_file, "Could not create CC file on DESFire")
                )
            }

            val ccBytes = buildDesfireType4CcBytes(maxNdefSize)
            if (!desfireWriteData(iso, fileNo = 0x01, offset = 0, data = ccBytes)) {
                return WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_desfire_cc, "Error writing DESFire Capability Container")
                )
            }

            val fileAllocSize = maxNdefSize + 2
            val createNdefFile = byteArrayOf(
                0x90.toByte(), 0xCD.toByte(), 0x00, 0x00, 0x09,
                0x02, 0x04, 0xE1.toByte(), 0x00, 0xEE.toByte(), 0xEE.toByte(),
                (fileAllocSize and 0xFF).toByte(),
                ((fileAllocSize ushr 8) and 0xFF).toByte(),
                ((fileAllocSize ushr 16) and 0xFF).toByte(),
                0x00
            )
            val rNdefFile = iso.transceive(createNdefFile)
            if (!isDesfireOk(rNdefFile) && !isDesfireStatus(rNdefFile, 0xDE.toByte())) {
                return WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_desfire_ndef_file, "Could not create NDEF file on DESFire")
                )
            }

            val fullPayload = byteArrayOf(
                ((expectedBytes.size ushr 8) and 0xFF).toByte(),
                (expectedBytes.size and 0xFF).toByte()
            ) + expectedBytes
            if (!desfireWriteData(iso, fileNo = 0x02, offset = 0, data = fullPayload)) {
                return WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_desfire_payload, "Error writing NDEF payload on DESFire")
                )
            }

            WriteOperationResult(
                success = true,
                bytesWritten = expectedBytes.size,
                verifiedAfterWrite = false,
                message = tagStr(
                    context,
                    R.string.tools_tag_ok_desfire_written,
                    "DESFire formatted to Type 4 NDEF and written (${expectedBytes.size} B)",
                    expectedBytes.size
                )
            )
        } catch (e: Exception) {
            WriteOperationResult(
                success = false,
                incompleteRepairHint = e.message?.contains("lost", ignoreCase = true) == true,
                message = e.message ?: tagStr(context, R.string.tools_tag_err_type4_write, "Error writing Type 4 / DESFire")
            )
        } finally {
            try { iso.close() } catch (_: Exception) {}
        }
    }

    private fun updateExistingType4Ndef(
        iso: IsoDep,
        expectedBytes: ByteArray,
        verifyAfterWrite: Boolean,
        context: Context?
    ): WriteOperationResult {
        val rSelCc = iso.transceive(byteArrayOf(0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, 0xE1.toByte(), 0x03))
        if (!isIsoSuccess(rSelCc)) {
            return WriteOperationResult(false, message = tagStr(context, R.string.tools_tag_err_type4_cc_missing, "CC file (E103) not found"))
        }
        val rCc = iso.transceive(byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x0F))
        if (!isIsoSuccess(rCc) || rCc.size < 17) {
            return WriteOperationResult(false, message = tagStr(context, R.string.tools_tag_err_type4_cc_read, "Error reading Type 4 CC"))
        }

        val cc = rCc.copyOfRange(0, rCc.size - 2)
        val mlc = (((cc[5].toInt() and 0xFF) shl 8) or (cc[6].toInt() and 0xFF)).coerceIn(24, 240)
        val fileIdHi = cc[9]
        val fileIdLo = cc[10]
        val maxSize = ((cc[11].toInt() and 0xFF) shl 8) or (cc[12].toInt() and 0xFF)
        if ((cc[14].toInt() and 0xFF) != 0x00) {
            return WriteOperationResult(
                false,
                message = tagStr(context, R.string.tools_tag_err_type4_ro, "Type 4 NDEF application is read-only or requires PIN/AUTH")
            )
        }
        if (expectedBytes.size > maxSize) {
            return WriteOperationResult(
                false,
                message = tagStr(
                    context,
                    R.string.tools_tag_err_capacity,
                    "Message (${expectedBytes.size} B) exceeds available capacity ($maxSize B)",
                    expectedBytes.size,
                    maxSize
                )
            )
        }

        val rSelNdef = iso.transceive(byteArrayOf(0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, fileIdHi, fileIdLo))
        if (!isIsoSuccess(rSelNdef)) {
            return WriteOperationResult(false, message = tagStr(context, R.string.tools_tag_err_type4_sel_ndef, "Could not select Type 4 NDEF file"))
        }

        if (!isIsoSuccess(iso.transceive(byteArrayOf(0x00, 0xD6.toByte(), 0x00, 0x00, 0x02, 0x00, 0x00)))) {
            return WriteOperationResult(
                false,
                message = tagStr(context, R.string.tools_tag_err_type4_reset_len, "Error resetting Type 4 NDEF length (authentication required?)")
            )
        }
        val chunkMax = (mlc - 8).coerceIn(16, 48)
        var off = 0
        while (off < expectedBytes.size) {
            val end = (off + chunkMax).coerceAtMost(expectedBytes.size)
            val slice = expectedBytes.copyOfRange(off, end)
            val fileOff = 2 + off
            val apdu = byteArrayOf(
                0x00, 0xD6.toByte(),
                ((fileOff ushr 8) and 0xFF).toByte(),
                (fileOff and 0xFF).toByte(),
                slice.size.toByte()
            ) + slice
            if (!isIsoSuccess(iso.transceive(apdu))) {
                return WriteOperationResult(
                    false,
                    bytesWritten = off,
                    message = tagStr(
                        context,
                        R.string.tools_tag_err_type4_chunk,
                        "Error writing Type 4 chunk at offset $fileOff",
                        fileOff
                    )
                )
            }
            off = end
        }
        val lenHi = ((expectedBytes.size ushr 8) and 0xFF).toByte()
        val lenLo = (expectedBytes.size and 0xFF).toByte()
        if (!isIsoSuccess(iso.transceive(byteArrayOf(0x00, 0xD6.toByte(), 0x00, 0x00, 0x02, lenHi, lenLo)))) {
            return WriteOperationResult(false, message = tagStr(context, R.string.tools_tag_err_type4_upd_len, "Error updating Type 4 NDEF length"))
        }

        if (verifyAfterWrite) {
            val check = readType4NdefDirect(iso)
            if (check == null || !check.ndefBytes.contentEquals(expectedBytes)) {
                return WriteOperationResult(
                    success = false,
                    bytesWritten = expectedBytes.size,
                    verifiedAfterWrite = false,
                    incompleteRepairHint = true,
                    message = tagStr(context, R.string.tools_tag_err_type4_verify, "Type 4 verification incomplete — hold the tag again")
                )
            }
        }
        return WriteOperationResult(
            success = true,
            bytesWritten = expectedBytes.size,
            verifiedAfterWrite = verifyAfterWrite,
            message = tagStr(context, R.string.tools_tag_ok_type4_written, "Written to Type 4 (${expectedBytes.size} B)", expectedBytes.size)
        )
    }

    private fun desfireWriteData(iso: IsoDep, fileNo: Byte, offset: Int, data: ByteArray): Boolean {
        var pos = 0
        while (pos < data.size) {
            val len = (data.size - pos).coerceAtMost(48)
            val absOff = offset + pos
            val apdu = ByteArrayOutputStream().apply {
                write(0x90)
                write(0x3D)
                write(0x00)
                write(0x00)
                write(7 + len)
                write(fileNo.toInt() and 0xFF)
                write(absOff and 0xFF)
                write((absOff ushr 8) and 0xFF)
                write((absOff ushr 16) and 0xFF)
                write(len and 0xFF)
                write((len ushr 8) and 0xFF)
                write((len ushr 16) and 0xFF)
                write(data, pos, len)
                write(0x00)
            }.toByteArray()
            val resp = iso.transceive(apdu)
            if (!isDesfireOk(resp)) return false
            pos += len
        }
        return true
    }

    private fun isIsoSuccess(resp: ByteArray?): Boolean =
        resp != null && resp.size >= 2 && resp[resp.size - 2] == 0x90.toByte() && resp[resp.size - 1] == 0x00.toByte()

    private fun isDesfireOk(resp: ByteArray?): Boolean =
        resp != null && resp.size >= 2 && (
            (resp[resp.size - 2] == 0x91.toByte() && resp[resp.size - 1] == 0x00.toByte()) ||
                (resp[resp.size - 2] == 0x90.toByte() && resp[resp.size - 1] == 0x00.toByte())
            )

    private fun isDesfireStatus(resp: ByteArray?, status2: Byte): Boolean =
        resp != null && resp.size >= 2 && resp[resp.size - 2] == 0x91.toByte() && resp[resp.size - 1] == status2
}
