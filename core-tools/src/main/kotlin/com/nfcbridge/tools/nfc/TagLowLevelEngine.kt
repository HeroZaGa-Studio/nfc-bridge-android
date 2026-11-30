package com.nfcbridge.tools.nfc

import android.content.Context
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import com.nfcbridge.tools.R
import com.nfcbridge.tools.model.ChipFamily
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.TagMemoryDumpResult
import com.nfcbridge.tools.model.WriteOperationResult
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.tools.nfc.ops.FeliCaType3Ops
import com.nfcbridge.tools.nfc.ops.RawTransceiveEngine
import com.nfcbridge.tools.nfc.ops.Type2TagOps
import com.nfcbridge.tools.nfc.ops.Type4DesfireOps
import com.nfcbridge.tools.nfc.ops.Type5NfcVOps
import com.nfcbridge.tools.nfc.ops.tagStr

/**
 * Low-level NFC I/O class selectable for raw hexadecimal commands.
 */
enum class NfcIoClass(val label: String) {
    NFC_A("NfcA (ISO 14443-3A)"),
    NFC_B("NfcB (ISO 14443-3B)"),
    NFC_F("NfcF (FeliCa)"),
    NFC_V("NfcV (ISO 15693)"),
    ISO_DEP("IsoDep (ISO 14443-4 APDU)"),
    MIFARE_CLASSIC("MifareClassic"),
    MIFARE_ULTRALIGHT("MifareUltralight"),
    AUTO("Auto")
}

internal data class DirectNdefReadResult(
    val hasNdefContainer: Boolean,
    val maxNdefBytes: Int,
    val isWritable: Boolean,
    val ndefBytes: ByteArray
)

/**
 * High-level facade coordinating physical NFC read/write operations across
 * standard Android NDEF APIs and direct protocol engines under `nfc.ops`.
 */
object TagLowLevelEngine {

    internal fun buildType2NdefTlv(ndefBytes: ByteArray): ByteArray =
        NdefCodec.wrapType2NdefTlv(ndefBytes, padToMultipleOf4 = true)

    internal fun buildType5NdefTlv(ndefBytes: ByteArray): ByteArray =
        buildType2NdefTlv(ndefBytes)

    internal fun parseNdefTlvPayload(rawArea: ByteArray): ByteArray =
        NdefCodec.extractNdefFromType2UserMemory(rawArea) ?: ByteArray(0)

    internal fun buildDesfireType4CcBytes(maxNdefBytes: Int): ByteArray =
        Type4DesfireOps.buildDesfireType4CcBytes(maxNdefBytes)

    internal fun parseType5CapabilityContainer(block0: ByteArray): Pair<Int, Boolean>? =
        Type5NfcVOps.parseType5CapabilityContainer(block0)

    internal fun transceiveNfcVWithAddressFallback(
        nfcV: NfcV,
        uidBytes: ByteArray,
        cmdWithoutFlags: ByteArray,
        allowOptionFlagOnWrite: Boolean = false
    ): ByteArray? = Type5NfcVOps.transceiveWithAddressFallback(nfcV, uidBytes, cmdWithoutFlags, allowOptionFlagOnWrite)

    internal fun readType5NdefDirect(
        nfcV: NfcV,
        uidBytes: ByteArray,
        maxBlocksHint: Int
    ): DirectNdefReadResult? = Type5NfcVOps.readType5NdefDirect(nfcV, uidBytes, maxBlocksHint)

    internal fun probeIsoDepGetVersion(iso: IsoDep): ByteArray? =
        Type4DesfireOps.probeIsoDepGetVersion(iso)

    internal fun readType4NdefDirect(iso: IsoDep): DirectNdefReadResult? =
        Type4DesfireOps.readType4NdefDirect(iso)

    internal fun readFeliCaType3NdefDirect(nfcF: NfcF, uid: ByteArray): DirectNdefReadResult? =
        FeliCaType3Ops.readFeliCaType3NdefDirect(nfcF, uid)

    fun toAndroidNdefMessage(specs: List<NdefRecordSpec>): NdefMessage {
        val raw = NdefCodec.buildRawRecords(specs)
        require(raw.isNotEmpty()) { "NDEF record list is empty" }
        val androidRecords = raw.map { NdefRecord(it.tnf, it.type, it.id, it.payload) }.toTypedArray()
        return NdefMessage(androidRecords)
    }

    fun writeNdefMessage(
        tag: Tag,
        specs: List<NdefRecordSpec>,
        verifyAfterWrite: Boolean = true,
        password4Bytes: ByteArray? = null,
        context: Context? = null
    ): WriteOperationResult {
        if (specs.isEmpty()) {
            return WriteOperationResult(
                success = false,
                message = tagStr(context, R.string.tools_tag_err_empty_records, "No records to write")
            )
        }
        val msg = toAndroidNdefMessage(specs)
        val expectedBytes = msg.toByteArray()

        if (password4Bytes != null && password4Bytes.size == 4 && NfcA.get(tag) != null) {
            // Authenticating and writing within one NfcA session preserves PWD_AUTH state.
            val directT2 = Type2TagOps.writeType2NdefDirect(tag, expectedBytes, verifyAfterWrite, password4Bytes, context)
            if (directT2.success || Ndef.get(tag) == null) return directT2
        }

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            try {
                ndef.connect()
                if (!ndef.isWritable) {
                    return WriteOperationResult(
                        success = false,
                        message = tagStr(context, R.string.tools_tag_err_read_only, "Tag is locked as read-only")
                    )
                }
                if (expectedBytes.size > ndef.maxSize) {
                    return WriteOperationResult(
                        success = false,
                        message = tagStr(
                            context,
                            R.string.tools_tag_err_capacity_max,
                            "Message (${expectedBytes.size} B) exceeds capacity (${ndef.maxSize} B)",
                            expectedBytes.size,
                            ndef.maxSize
                        )
                    )
                }
                ndef.writeNdefMessage(msg)

                if (verifyAfterWrite) {
                    val readBack = ndef.ndefMessage?.toByteArray()
                    if (readBack == null || !readBack.contentEquals(expectedBytes)) {
                        return WriteOperationResult(
                            success = false,
                            bytesWritten = expectedBytes.size,
                            verifiedAfterWrite = false,
                            incompleteRepairHint = true,
                            message = tagStr(
                                context,
                                R.string.tools_tag_err_write_incomplete,
                                "Write incomplete — hold the tag again to repair"
                            )
                        )
                    }
                }
                return WriteOperationResult(
                    success = true,
                    bytesWritten = expectedBytes.size,
                    verifiedAfterWrite = verifyAfterWrite,
                    message = tagStr(
                        context,
                        R.string.tools_tag_ok_written,
                        "Written successfully (${expectedBytes.size} B)",
                        expectedBytes.size
                    )
                )
            } catch (e: Exception) {
                val hasIsoDep = IsoDep.get(tag) != null
                try { ndef.close() } catch (_: Exception) {}
                if (hasIsoDep) {
                    val directT4 = Type4DesfireOps.writeType4OrDesfireNdefDirect(tag, expectedBytes, verifyAfterWrite, context)
                    if (directT4 != null && directT4.success) return directT4
                }
                return WriteOperationResult(
                    success = false,
                    incompleteRepairHint = e.message?.contains("lost", ignoreCase = true) == true,
                    message = e.message ?: tagStr(context, R.string.tools_tag_err_write_failed, "Error writing NDEF")
                )
            } finally {
                try { ndef.close() } catch (_: Exception) {}
            }
        }

        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            try {
                formatable.connect()
                formatable.format(msg)
                return WriteOperationResult(
                    success = true,
                    bytesWritten = expectedBytes.size,
                    verifiedAfterWrite = false,
                    message = tagStr(
                        context,
                        R.string.tools_tag_ok_formatted_written,
                        "Tag formatted and written (${expectedBytes.size} B)",
                        expectedBytes.size
                    )
                )
            } catch (_: Exception) {
                // Fall through to protocol-specific formatters
            } finally {
                try { formatable.close() } catch (_: Exception) {}
            }
        }

        if (NfcV.get(tag) != null) {
            return Type5NfcVOps.writeType5NdefDirect(tag, expectedBytes, verifyAfterWrite, context)
        }
        if (IsoDep.get(tag) != null) {
            val res = Type4DesfireOps.writeType4OrDesfireNdefDirect(tag, expectedBytes, verifyAfterWrite, context)
            if (res != null) return res
        }
        if (NfcA.get(tag) != null && MifareClassic.get(tag) == null) {
            return Type2TagOps.writeType2NdefDirect(tag, expectedBytes, verifyAfterWrite, password4Bytes, context)
        }
        if (NfcF.get(tag) != null) {
            return FeliCaType3Ops.writeFeliCaType3NdefDirect(tag, expectedBytes, verifyAfterWrite, context)
        }

        return WriteOperationResult(
            success = false,
            message = tagStr(context, R.string.tools_tag_err_unsupported_ndef, "Chip does not support NDEF or compatible protocol writing")
        )
    }

    fun wipeTag(tag: Tag, verifyAfterWrite: Boolean = true, context: Context? = null): WriteOperationResult {
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            try {
                ndef.connect()
                if (!ndef.isWritable) {
                    return WriteOperationResult(
                        success = false,
                        message = tagStr(context, R.string.tools_tag_err_read_only, "Tag is locked as read-only")
                    )
                }
                val emptyMsg = NdefMessage(arrayOf(NdefRecord(NdefRecord.TNF_EMPTY, null, null, null)))
                ndef.writeNdefMessage(emptyMsg)
                if (verifyAfterWrite) {
                    val check = ndef.ndefMessage?.toByteArray()
                    if (check == null || !check.contentEquals(emptyMsg.toByteArray())) {
                        return WriteOperationResult(
                            success = false,
                            incompleteRepairHint = true,
                            message = tagStr(
                                context,
                                R.string.tools_tag_err_wipe_incomplete,
                                "Erase incomplete — hold the tag again to complete"
                            )
                        )
                    }
                }
                return WriteOperationResult(
                    success = true,
                    bytesWritten = 0,
                    verifiedAfterWrite = verifyAfterWrite,
                    message = tagStr(context, R.string.tools_tag_ok_wiped, "NDEF content erased")
                )
            } catch (e: Exception) {
                return WriteOperationResult(
                    success = false,
                    message = e.message ?: tagStr(context, R.string.tools_tag_err_wipe_failed, "Error erasing tag")
                )
            } finally {
                try { ndef.close() } catch (_: Exception) {}
            }
        }
        return formatTag(tag, context)
    }

    fun formatTag(tag: Tag, context: Context? = null): WriteOperationResult {
        val formatable = NdefFormatable.get(tag)
        val emptyMsg = NdefMessage(arrayOf(NdefRecord(NdefRecord.TNF_EMPTY, null, null, null)))
        if (formatable != null) {
            try {
                formatable.connect()
                formatable.format(emptyMsg)
                return WriteOperationResult(
                    success = true,
                    message = tagStr(context, R.string.tools_tag_ok_formatted_empty, "Tag formatted to empty NDEF")
                )
            } catch (_: Exception) {
                // Fall through to protocol-specific formatters
            } finally {
                try { formatable.close() } catch (_: Exception) {}
            }
        }
        if (NfcV.get(tag) != null) {
            return Type5NfcVOps.writeType5NdefDirect(tag, emptyMsg.toByteArray(), verifyAfterWrite = false, context = context)
        }
        if (IsoDep.get(tag) != null) {
            val res = Type4DesfireOps.writeType4OrDesfireNdefDirect(tag, emptyMsg.toByteArray(), verifyAfterWrite = false, context = context)
            if (res != null) return res
        }
        if (NfcA.get(tag) != null && MifareClassic.get(tag) == null) {
            return Type2TagOps.writeType2NdefDirect(tag, emptyMsg.toByteArray(), verifyAfterWrite = false, password4Bytes = null, context = context)
        }
        return WriteOperationResult(
            success = false,
            message = tagStr(context, R.string.tools_tag_err_not_formattable, "Chip cannot be formatted")
        )
    }

    fun lockTagPermanently(tag: Tag, context: Context? = null): WriteOperationResult {
        val ndef = Ndef.get(tag) ?: return WriteOperationResult(
            success = false,
            message = tagStr(context, R.string.tools_tag_err_lock_ndef_only, "Only NDEF-compatible tags can be locked")
        )
        return try {
            ndef.connect()
            if (!ndef.canMakeReadOnly()) {
                WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_lock_unsupported, "This chip does not support permanent NDEF read-only lock")
                )
            } else if (ndef.makeReadOnly()) {
                WriteOperationResult(
                    success = true,
                    message = tagStr(context, R.string.tools_tag_ok_locked, "Tag locked permanently (Read-only)")
                )
            } else {
                WriteOperationResult(
                    success = false,
                    message = tagStr(context, R.string.tools_tag_err_lock_failed, "Could not apply read-only lock")
                )
            }
        } catch (e: Exception) {
            WriteOperationResult(
                success = false,
                message = e.message ?: tagStr(context, R.string.tools_tag_err_lock_exc, "Error locking tag")
            )
        } finally {
            try { ndef.close() } catch (_: Exception) {}
        }
    }

    fun setNtagPassword(
        tag: Tag,
        family: ChipFamily,
        pwd4Bytes: ByteArray,
        pack2Bytes: ByteArray = byteArrayOf(0x80.toByte(), 0x80.toByte()),
        protectFromPage: Int = 4,
        context: Context? = null
    ): WriteOperationResult = Type2TagOps.setNtagPassword(tag, family, pwd4Bytes, pack2Bytes, protectFromPage, context)

    fun removeNtagPassword(
        tag: Tag,
        family: ChipFamily,
        currentPwd4Bytes: ByteArray,
        context: Context? = null
    ): WriteOperationResult = Type2TagOps.removeNtagPassword(tag, family, currentPwd4Bytes, context)

    fun readMemoryDump(
        tag: Tag,
        unlockPwd4Bytes: ByteArray? = null,
        context: Context? = null
    ): TagMemoryDumpResult {
        val scan = ChipInspector.inspectTag(tag, context = context)
        val rawTechs = tag.techList.toList()

        val nfcA = NfcA.get(tag)
        if (nfcA != null && !rawTechs.any { it.endsWith("MifareClassic") } && !rawTechs.any { it.endsWith("IsoDep") }) {
            return Type2TagOps.readNfcAMemoryDump(nfcA, scan, unlockPwd4Bytes, context)
        }

        val mc = MifareClassic.get(tag)
        if (mc != null) {
            return Type2TagOps.readMifareClassicDump(mc, scan)
        }

        val nfcV = NfcV.get(tag)
        if (nfcV != null) {
            return Type5NfcVOps.readNfcVMemoryDump(nfcV, tag.id ?: ByteArray(0), scan, context)
        }

        return TagMemoryDumpResult(
            success = false,
            uidHex = scan.uidHex,
            chipFamily = scan.chipFamily,
            error = tagStr(context, R.string.tools_tag_err_dump_unsupported, "Direct memory dump not supported for this chip family")
        )
    }

    fun writeMemoryDump(
        tag: Tag,
        binBytes: ByteArray,
        unlockPwd4Bytes: ByteArray? = null,
        verifyAfterWrite: Boolean = true,
        context: Context? = null
    ): WriteOperationResult {
        if (binBytes.size < 20 || binBytes.size % 4 != 0) {
            return WriteOperationResult(
                success = false,
                message = tagStr(
                    context,
                    R.string.tools_tag_err_dump_bin_size,
                    "Invalid .bin dump size (${binBytes.size} B)",
                    binBytes.size
                )
            )
        }
        val scan = ChipInspector.inspectTag(tag, context = context)

        val nfcV = NfcV.get(tag)
        if (NfcA.get(tag) == null && nfcV != null) {
            return Type5NfcVOps.writeNfcVMemoryDump(nfcV, tag.id ?: ByteArray(0), binBytes, scan, verifyAfterWrite, context)
        }

        val nfcA = NfcA.get(tag) ?: return WriteOperationResult(
            success = false,
            message = tagStr(context, R.string.tools_tag_err_dump_write_chip, "Writing a .bin dump requires a Type-2 (NfcA) or Type-5 (NfcV) chip")
        )
        return Type2TagOps.writeType2MemoryDump(nfcA, binBytes, scan, unlockPwd4Bytes, verifyAfterWrite, context)
    }

    fun sendRawCommandSequence(
        tag: Tag,
        commands: List<ByteArray>,
        ioClass: NfcIoClass = NfcIoClass.AUTO,
        timeoutMs: Int = 1500,
        context: Context? = null
    ): List<Pair<ByteArray, Result<ByteArray>>> =
        RawTransceiveEngine.sendRawCommandSequence(tag, commands, ioClass, timeoutMs, context)
}
