package com.nfcbridge.tools.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import com.nfcbridge.tools.model.ChipFamily
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.TagMemoryDumpResult
import com.nfcbridge.tools.model.TagMemoryPage
import com.nfcbridge.tools.model.WriteOperationResult
import com.nfcbridge.tools.ndef.NdefCodec
import java.io.ByteArrayOutputStream

/**
 * Clase I/O de bajo nivel seleccionable para comandos hexadecimales crudos.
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
 * Motor de operaciones físicas de lectura/escritura NFC de bajo nivel:
 * - Escritura NDEF universal (Ndef estándar, NdefFormatable, fallback directo Type 2 NfcA,
 *   Type 4 IsoDep / DESFire EV1/EV2/EV3 / NTAG 424 DNA / ST25TA, Type 5 NfcV / ST25TV y Type 3 FeliCa)
 * - Verificación byte-a-byte tras la escritura (Verify-after-Write)
 * - Lectura/escritura de memoria página/bloque por página/bloque y dumps `.bin`
 * - Borrado, formateo, bloqueo permanente, contraseñas NTAG y consola cruda.
 */
object TagLowLevelEngine {

    private val TYPE4_NDEF_AID = byteArrayOf(0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01)

    internal fun buildType2NdefTlv(ndefBytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x03) // TLV NDEF Message
        if (ndefBytes.size < 0xFF) {
            out.write(ndefBytes.size)
        } else {
            out.write(0xFF)
            out.write((ndefBytes.size ushr 8) and 0xFF)
            out.write(ndefBytes.size and 0xFF)
        }
        out.write(ndefBytes)
        out.write(0xFE) // TLV Terminator
        while (out.size() % 4 != 0) {
            out.write(0x00)
        }
        return out.toByteArray()
    }

    internal fun buildType5NdefTlv(ndefBytes: ByteArray): ByteArray = buildType2NdefTlv(ndefBytes)

    internal fun parseNdefTlvPayload(rawArea: ByteArray): ByteArray {
        var i = 0
        while (i < rawArea.size) {
            val tag = rawArea[i].toInt() and 0xFF
            when (tag) {
                0x00 -> i++ // NULL TLV
                0xFE -> return ByteArray(0) // Terminator TLV sin mensaje NDEF
                0x03 -> {
                    if (i + 1 >= rawArea.size) return ByteArray(0)
                    val lenByte = rawArea[i + 1].toInt() and 0xFF
                    val len: Int
                    val valStart: Int
                    if (lenByte == 0xFF) {
                        if (i + 3 >= rawArea.size) return ByteArray(0)
                        len = ((rawArea[i + 2].toInt() and 0xFF) shl 8) or (rawArea[i + 3].toInt() and 0xFF)
                        valStart = i + 4
                    } else {
                        len = lenByte
                        valStart = i + 2
                    }
                    if (len <= 0 || valStart + len > rawArea.size) return ByteArray(0)
                    return rawArea.copyOfRange(valStart, valStart + len)
                }
                else -> {
                    if (i + 1 >= rawArea.size) return ByteArray(0)
                    val lenByte = rawArea[i + 1].toInt() and 0xFF
                    if (lenByte == 0xFF) {
                        if (i + 3 >= rawArea.size) return ByteArray(0)
                        val len = ((rawArea[i + 2].toInt() and 0xFF) shl 8) or (rawArea[i + 3].toInt() and 0xFF)
                        i += 4 + len
                    } else {
                        i += 2 + lenByte
                    }
                }
            }
        }
        return ByteArray(0)
    }

    internal fun buildDesfireType4CcBytes(maxNdefBytes: Int): ByteArray {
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

    internal fun parseType5CapabilityContainer(block0: ByteArray): Pair<Int, Boolean>? {
        if (block0.size < 4) return null
        val magic = block0[0].toInt() and 0xFF
        if (magic != 0xE1 && magic != 0xE2) return null
        val mlen = block0[2].toInt() and 0xFF
        val access = block0[1].toInt() and 0xFF
        val writeAccess = access and 0x0F
        return (mlen * 8) to (writeAccess == 0x00)
    }

    fun toAndroidNdefMessage(specs: List<NdefRecordSpec>): NdefMessage {
        val raw = NdefCodec.buildRawRecords(specs)
        require(raw.isNotEmpty()) { "La lista de registros NDEF está vacía" }
        val androidRecords = raw.map { NdefRecord(it.tnf, it.type, it.id, it.payload) }.toTypedArray()
        return NdefMessage(androidRecords)
    }

    fun writeNdefMessage(
        tag: Tag,
        specs: List<NdefRecordSpec>,
        verifyAfterWrite: Boolean = true,
        password4Bytes: ByteArray? = null
    ): WriteOperationResult {
        if (specs.isEmpty()) {
            return WriteOperationResult(success = false, message = "No hay registros para escribir")
        }
        val msg = toAndroidNdefMessage(specs)
        val expectedBytes = msg.toByteArray()

        if (password4Bytes != null && password4Bytes.size == 4) {
            authenticateNtagIfPossible(tag, password4Bytes)
        }

        // 1. Vía estándar Android Ndef
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            try {
                ndef.connect()
                if (!ndef.isWritable) {
                    return WriteOperationResult(success = false, message = "La etiqueta está bloqueada como solo lectura")
                }
                if (expectedBytes.size > ndef.maxSize) {
                    return WriteOperationResult(
                        success = false,
                        message = "El mensaje (${expectedBytes.size} B) supera la capacidad (${ndef.maxSize} B)"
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
                            message = "Escritura incompleta — vuelve a apoyar la etiqueta para reparar"
                        )
                    }
                }
                return WriteOperationResult(
                    success = true,
                    bytesWritten = expectedBytes.size,
                    verifiedAfterWrite = verifyAfterWrite,
                    message = "Escrito correctamente (${expectedBytes.size} B)"
                )
            } catch (e: Exception) {
                // En chips Type 4 (IsoDep) con problemas en stack OEM Ndef, intentar fallback APDU directo antes de abortar
                val hasIsoDep = IsoDep.get(tag) != null
                try { ndef.close() } catch (_: Exception) {}
                if (hasIsoDep) {
                    val directT4 = writeType4OrDesfireNdefDirect(tag, expectedBytes, verifyAfterWrite)
                    if (directT4 != null && directT4.success) return directT4
                }
                return WriteOperationResult(
                    success = false,
                    incompleteRepairHint = e.message?.contains("lost", ignoreCase = true) == true,
                    message = e.message ?: "Error al escribir NDEF"
                )
            } finally {
                try { ndef.close() } catch (_: Exception) {}
            }
        }

        // 2. Vía Android NdefFormatable (si el controlador/OS soporta el formato nativo)
        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            try {
                formatable.connect()
                formatable.format(msg)
                return WriteOperationResult(
                    success = true,
                    bytesWritten = expectedBytes.size,
                    verifiedAfterWrite = false,
                    message = "Etiqueta formateada y escrita (${expectedBytes.size} B)"
                )
            } catch (_: Exception) {
                // Algunos drivers exponen NdefFormatable pero fallan; continuar a formatters de bajo nivel
            } finally {
                try { formatable.close() } catch (_: Exception) {}
            }
        }

        // 3. Fallback directo Type 5 / ISO 15693 (NfcV, p. ej. ST25TV virgen)
        if (NfcV.get(tag) != null) {
            return writeType5NdefDirect(tag, expectedBytes, verifyAfterWrite)
        }

        // 4. Fallback directo Type 4 / ISO-DEP (MIFARE DESFire EV1/EV2/EV3 virgen, NTAG 424 DNA, ST25TA)
        if (IsoDep.get(tag) != null) {
            val res = writeType4OrDesfireNdefDirect(tag, expectedBytes, verifyAfterWrite)
            if (res != null) return res
        }

        // 5. Fallback directo Type 2 / NfcA (NTAG210/210µ/212/213/215/216/22x/I²C/Ultralight sin CC o NdefFormatable)
        if (NfcA.get(tag) != null && MifareClassic.get(tag) == null) {
            return writeType2NdefDirect(tag, expectedBytes, verifyAfterWrite, password4Bytes)
        }

        // 6. Fallback Type 3 / FeliCa (NfcF)
        if (NfcF.get(tag) != null) {
            return writeFeliCaType3NdefDirect(tag, expectedBytes, verifyAfterWrite)
        }

        return WriteOperationResult(success = false, message = "El chip no soporta escritura NDEF ni protocolo compatible")
    }

    fun wipeTag(tag: Tag, verifyAfterWrite: Boolean = true): WriteOperationResult {
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            try {
                ndef.connect()
                if (!ndef.isWritable) {
                    return WriteOperationResult(success = false, message = "La etiqueta está bloqueada en solo lectura")
                }
                val emptyMsg = NdefMessage(arrayOf(NdefRecord(NdefRecord.TNF_EMPTY, null, null, null)))
                ndef.writeNdefMessage(emptyMsg)
                if (verifyAfterWrite) {
                    val check = ndef.ndefMessage?.toByteArray()
                    if (check == null || !check.contentEquals(emptyMsg.toByteArray())) {
                        return WriteOperationResult(
                            success = false,
                            incompleteRepairHint = true,
                            message = "Borrado incompleto — vuelve a apoyar para completar"
                        )
                    }
                }
                return WriteOperationResult(
                    success = true,
                    bytesWritten = 0,
                    verifiedAfterWrite = verifyAfterWrite,
                    message = "Contenido NDEF borrado"
                )
            } catch (e: Exception) {
                return WriteOperationResult(success = false, message = e.message ?: "Error al borrar etiqueta")
            } finally {
                try { ndef.close() } catch (_: Exception) {}
            }
        }
        return formatTag(tag)
    }

    fun formatTag(tag: Tag): WriteOperationResult {
        val formatable = NdefFormatable.get(tag)
        val emptyMsg = NdefMessage(arrayOf(NdefRecord(NdefRecord.TNF_EMPTY, null, null, null)))
        if (formatable != null) {
            try {
                formatable.connect()
                formatable.format(emptyMsg)
                return WriteOperationResult(success = true, message = "Etiqueta formateada a NDEF vacío")
            } catch (_: Exception) {
                // Continuar a formateo por protocolo directo
            } finally {
                try { formatable.close() } catch (_: Exception) {}
            }
        }
        if (NfcV.get(tag) != null) {
            return writeType5NdefDirect(tag, emptyMsg.toByteArray(), verifyAfterWrite = false)
        }
        if (IsoDep.get(tag) != null) {
            val res = writeType4OrDesfireNdefDirect(tag, emptyMsg.toByteArray(), verifyAfterWrite = false)
            if (res != null) return res
        }
        if (NfcA.get(tag) != null && MifareClassic.get(tag) == null) {
            return writeType2NdefDirect(tag, emptyMsg.toByteArray(), verifyAfterWrite = false, password4Bytes = null)
        }
        return WriteOperationResult(success = false, message = "Chip no formateable")
    }

    fun lockTagPermanently(tag: Tag): WriteOperationResult {
        val ndef = Ndef.get(tag) ?: return WriteOperationResult(
            success = false,
            message = "Solo se pueden bloquear etiquetas NDEF compatibles"
        )
        return try {
            ndef.connect()
            if (!ndef.canMakeReadOnly()) {
                WriteOperationResult(success = false, message = "Este chip no permite bloqueo permanente vía NDEF")
            } else if (ndef.makeReadOnly()) {
                WriteOperationResult(success = true, message = "Etiqueta bloqueada permanentemente (Solo lectura)")
            } else {
                WriteOperationResult(success = false, message = "No se pudo aplicar el bloqueo")
            }
        } catch (e: Exception) {
            WriteOperationResult(success = false, message = e.message ?: "Error bloqueando etiqueta")
        } finally {
            try { ndef.close() } catch (_: Exception) {}
        }
    }

    fun setNtagPassword(
        tag: Tag,
        family: ChipFamily,
        pwd4Bytes: ByteArray,
        pack2Bytes: ByteArray = byteArrayOf(0x80.toByte(), 0x80.toByte()),
        protectFromPage: Int = 4
    ): WriteOperationResult {
        if (pwd4Bytes.size != 4 || pack2Bytes.size != 2) {
            return WriteOperationResult(success = false, message = "La contraseña NTAG requiere 4 bytes y PACK 2 bytes")
        }
        val baseCfgPage = ChipInspector.configBasePageForFamily(family)
        if (baseCfgPage < 0) {
            return WriteOperationResult(success = false, message = "Configuración de contraseña solo compatible con NTAG210µ/212/213/215/216")
        }
        val nfcA = NfcA.get(tag) ?: return WriteOperationResult(success = false, message = "Tecnología NfcA no disponible")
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

            WriteOperationResult(success = true, message = "Contraseña aplicada desde página $protectFromPage")
        } catch (e: Exception) {
            WriteOperationResult(success = false, message = e.message ?: "Error al establecer contraseña")
        } finally {
            try { nfcA.close() } catch (_: Exception) {}
        }
    }

    fun removeNtagPassword(
        tag: Tag,
        family: ChipFamily,
        currentPwd4Bytes: ByteArray
    ): WriteOperationResult {
        if (currentPwd4Bytes.size != 4) {
            return WriteOperationResult(success = false, message = "Se requieren 4 bytes de contraseña actual")
        }
        val baseCfgPage = ChipInspector.configBasePageForFamily(family)
        if (baseCfgPage < 0) {
            return WriteOperationResult(success = false, message = "Eliminación de contraseña solo compatible con NTAG210µ/212/213/215/216")
        }
        val nfcA = NfcA.get(tag) ?: return WriteOperationResult(success = false, message = "Tecnología NfcA no disponible")
        return try {
            nfcA.connect()
            nfcA.timeout = 1000
            nfcA.transceive(byteArrayOf(0x1B) + currentPwd4Bytes)
            val cfg0Cur = try { nfcA.transceive(byteArrayOf(0x30, baseCfgPage.toByte()))?.copyOfRange(0, 4) } catch (_: Exception) { null }
                ?: byteArrayOf(0x04, 0x00, 0x00, 0xFF.toByte())
            cfg0Cur[3] = 0xFF.toByte()
            nfcA.transceive(byteArrayOf(0xA2.toByte(), baseCfgPage.toByte()) + cfg0Cur)
            WriteOperationResult(success = true, message = "Protección por contraseña eliminada (AUTH0 = FF)")
        } catch (e: Exception) {
            WriteOperationResult(success = false, message = e.message ?: "Contraseña incorrecta o error al desbloquear")
        } finally {
            try { nfcA.close() } catch (_: Exception) {}
        }
    }

    fun readMemoryDump(tag: Tag, unlockPwd4Bytes: ByteArray? = null): TagMemoryDumpResult {
        val scan = ChipInspector.inspectTag(tag)
        val rawTechs = tag.techList.toList()

        // 1. NTAG / MIFARE Ultralight / NTAG I2C / DNA (páginas de 4 bytes)
        val nfcA = NfcA.get(tag)
        if (nfcA != null && !rawTechs.any { it.endsWith("MifareClassic") } && !rawTechs.any { it.endsWith("IsoDep") }) {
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
                            pages.add(TagMemoryPage(idx, pageBytes, labelForPage(idx, scan.chipFamily)))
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
                            pages.add(TagMemoryPage(p + localIdx, pageBytes, labelForPage(p + localIdx, scan.chipFamily)))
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
                    error = if (pages.isEmpty()) "No se pudieron leer páginas de memoria" else null
                )
            } catch (e: Exception) {
                TagMemoryDumpResult(success = false, uidHex = scan.uidHex, chipFamily = scan.chipFamily, error = e.message)
            } finally {
                try { nfcA.close() } catch (_: Exception) {}
            }
        }

        // 2. MIFARE Classic (bloques de 16 bytes)
        val mc = MifareClassic.get(tag)
        if (mc != null) {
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

        // 3. NFC-V / ISO 15693 / ST25TV (bloques de 4 bytes o blockSize real)
        val nfcV = NfcV.get(tag)
        if (nfcV != null) {
            return try {
                nfcV.connect()
                val uid = tag.id ?: ByteArray(0)
                val sysInfo = ChipInspector.parseType5SystemInfo(transceiveNfcVWithAddressFallback(nfcV, uid, byteArrayOf(0x2B)))
                val totalBlocks = (sysInfo?.totalBlocks ?: scan.totalPages.takeIf { it > 0 } ?: 64).coerceIn(1, 512)
                val pages = mutableListOf<TagMemoryPage>()
                val rawOut = ByteArrayOutputStream()
                for (block in 0 until totalBlocks) {
                    val resp = transceiveNfcVWithAddressFallback(nfcV, uid, byteArrayOf(0x20, block.toByte()))
                    if (resp == null || resp.isEmpty() || resp[0].toInt() != 0) break
                    val data = resp.copyOfRange(1, resp.size)
                    pages.add(TagMemoryPage(block, data, if (block == 0) "CC (ISO 15693)" else "Bloque $block"))
                    rawOut.write(data)
                }
                TagMemoryDumpResult(
                    success = pages.isNotEmpty(),
                    uidHex = scan.uidHex,
                    chipFamily = scan.chipFamily,
                    pageSizeBytes = pages.firstOrNull()?.bytes?.size ?: 4,
                    pages = pages,
                    rawDump = rawOut.toByteArray(),
                    error = if (pages.isEmpty()) "No se pudieron leer bloques ISO 15693" else null
                )
            } catch (e: Exception) {
                TagMemoryDumpResult(success = false, uidHex = scan.uidHex, chipFamily = scan.chipFamily, error = e.message)
            } finally {
                try { nfcV.close() } catch (_: Exception) {}
            }
        }

        return TagMemoryDumpResult(
            success = false,
            uidHex = scan.uidHex,
            chipFamily = scan.chipFamily,
            error = "Volcado directo de memoria no soportado para esta familia de chip"
        )
    }

    fun writeMemoryDump(
        tag: Tag,
        binBytes: ByteArray,
        unlockPwd4Bytes: ByteArray? = null,
        verifyAfterWrite: Boolean = true
    ): WriteOperationResult {
        if (binBytes.size < 20 || binBytes.size % 4 != 0) {
            return WriteOperationResult(success = false, message = "Tamaño de dump .bin inválido (${binBytes.size} B)")
        }
        val scan = ChipInspector.inspectTag(tag)

        // Soporte escritura de dump bloque-a-bloque para ISO 15693 / ST25TV (NfcV)
        val nfcV = NfcV.get(tag)
        if (NfcA.get(tag) == null && nfcV != null) {
            return writeNfcVMemoryDump(nfcV, tag.id ?: ByteArray(0), binBytes, scan, verifyAfterWrite)
        }

        val nfcA = NfcA.get(tag) ?: return WriteOperationResult(
            success = false,
            message = "Escritura de dump .bin requiere chip Type-2 (NfcA) o Type-5 (NfcV)"
        )
        return try {
            nfcA.connect()
            nfcA.timeout = 1200
            if (unlockPwd4Bytes != null && unlockPwd4Bytes.size == 4) {
                nfcA.transceive(byteArrayOf(0x1B) + unlockPwd4Bytes)
            }
            val dumpTotalPages = binBytes.size / 4
            val maxWritablePage = when (scan.chipFamily) {
                ChipFamily.NTAG_210,
                ChipFamily.NTAG_210U,
                ChipFamily.MIFARE_ULTRALIGHT -> 15
                ChipFamily.NTAG_212 -> 35
                ChipFamily.NTAG_213,
                ChipFamily.NTAG_213_TT,
                ChipFamily.NTAG_223_DNA,
                ChipFamily.NTAG_224_DNA -> 39
                ChipFamily.NTAG_215 -> 129
                ChipFamily.NTAG_216,
                ChipFamily.NTAG_I2C_1K,
                ChipFamily.NTAG_I2C_PLUS_2K -> 225
                else -> (dumpTotalPages - 1).coerceAtLeast(4)
            }.coerceAtMost(dumpTotalPages - 1)

            if (maxWritablePage < 4) {
                return WriteOperationResult(success = false, message = "Capacidad del chip destino insuficiente")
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
                            message = "Fallo verificando página $page — vuelve a apoyar la etiqueta"
                        )
                    }
                }
                writtenBytes += 4
            }

            WriteOperationResult(
                success = true,
                bytesWritten = writtenBytes,
                verifiedAfterWrite = verifyAfterWrite,
                message = "Dump escrito ($writtenBytes B de usuario en páginas 4..$maxWritablePage)"
            )
        } catch (e: Exception) {
            WriteOperationResult(
                success = false,
                incompleteRepairHint = true,
                message = e.message ?: "Error al escribir dump .bin"
            )
        } finally {
            try { nfcA.close() } catch (_: Exception) {}
        }
    }

    // =========================================================================
    // Motores directos Type 2 / Type 3 / Type 4 (DESFire, NTAG 424, ST25TA) / Type 5 (ST25TV)
    // =========================================================================

    private fun writeType2NdefDirect(
        tag: Tag,
        expectedBytes: ByteArray,
        verifyAfterWrite: Boolean,
        password4Bytes: ByteArray?
    ): WriteOperationResult {
        val nfcA = NfcA.get(tag) ?: return WriteOperationResult(false, message = "NfcA no disponible")
        return try {
            nfcA.connect()
            nfcA.timeout = 1200
            if (password4Bytes != null && password4Bytes.size == 4) {
                try { nfcA.transceive(byteArrayOf(0x1B) + password4Bytes) } catch (_: Exception) {}
            }
            val ver = try { nfcA.transceive(byteArrayOf(0x60)) } catch (_: Exception) { null }
            val family = ChipInspector.parseNtagGetVersionFamily(ver) ?: ChipFamily.NTAG_213
            val maxUserPage = when (family) {
                ChipFamily.NTAG_210, ChipFamily.NTAG_210U, ChipFamily.MIFARE_ULTRALIGHT -> 15
                ChipFamily.NTAG_212 -> 35
                ChipFamily.NTAG_213, ChipFamily.NTAG_213_TT, ChipFamily.NTAG_223_DNA, ChipFamily.NTAG_224_DNA -> 39
                ChipFamily.NTAG_215 -> 129
                ChipFamily.NTAG_216, ChipFamily.NTAG_I2C_1K, ChipFamily.NTAG_I2C_PLUS_2K -> 225
                else -> 39
            }
            val cc2Byte = (((maxUserPage - 3) * 4) / 8).coerceIn(6, 0xFE)
            val p0to3 = try { nfcA.transceive(byteArrayOf(0x30, 0x00)) } catch (_: Exception) { null }
            if (p0to3 == null || p0to3.size < 16 || (p0to3[12].toInt() and 0xFF) != 0xE1) {
                nfcA.transceive(byteArrayOf(0xA2.toByte(), 0x03, 0xE1.toByte(), 0x10, cc2Byte.toByte(), 0x00))
            }

            val tlv = buildType2NdefTlv(expectedBytes)
            val pagesNeeded = tlv.size / 4
            val availablePages = maxUserPage - 3
            if (pagesNeeded > availablePages) {
                return WriteOperationResult(
                    success = false,
                    message = "El mensaje (${expectedBytes.size} B) supera la capacidad disponible (${availablePages * 4} B)"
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
                            message = "Fallo verificando página $page — vuelve a apoyar la etiqueta"
                        )
                    }
                }
            }
            WriteOperationResult(
                success = true,
                bytesWritten = expectedBytes.size,
                verifiedAfterWrite = verifyAfterWrite,
                message = "Etiqueta Type 2 inicializada y escrita (${expectedBytes.size} B)"
            )
        } catch (e: Exception) {
            WriteOperationResult(success = false, message = e.message ?: "Error al escribir Type 2 directo")
        } finally {
            try { nfcA.close() } catch (_: Exception) {}
        }
    }

    internal fun transceiveNfcVWithAddressFallback(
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

    internal fun readType5NdefDirect(
        nfcV: NfcV,
        uidBytes: ByteArray,
        maxBlocksHint: Int
    ): DirectNdefReadResult? {
        val b0Resp = transceiveNfcVWithAddressFallback(nfcV, uidBytes, byteArrayOf(0x20, 0x00)) ?: return null
        if (b0Resp.size < 5 || b0Resp[0].toInt() != 0x00) return null
        val cc = parseType5CapabilityContainer(b0Resp.copyOfRange(1, 5)) ?: return null
        val (mlenBytes, isWritable) = cc

        val blockSize = (b0Resp.size - 1).coerceAtLeast(4)
        val blocksToRead = ((mlenBytes + blockSize - 1) / blockSize).coerceIn(1, (maxBlocksHint - 1).coerceAtLeast(1)).coerceAtMost(128)
        val rawArea = ByteArrayOutputStream()
        for (blk in 1..blocksToRead) {
            val r = transceiveNfcVWithAddressFallback(nfcV, uidBytes, byteArrayOf(0x20, blk.toByte())) ?: break
            if (r.isEmpty() || r[0].toInt() != 0x00 || r.size < 2) break
            rawArea.write(r, 1, r.size - 1)
            val cur = rawArea.toByteArray()
            if (cur.any { (it.toInt() and 0xFF) == 0xFE }) break
        }
        val ndefBytes = parseNdefTlvPayload(rawArea.toByteArray())
        return DirectNdefReadResult(
            hasNdefContainer = true,
            maxNdefBytes = mlenBytes,
            isWritable = isWritable,
            ndefBytes = ndefBytes
        )
    }

    private fun writeType5NdefDirect(
        tag: Tag,
        expectedBytes: ByteArray,
        verifyAfterWrite: Boolean
    ): WriteOperationResult {
        val nfcV = NfcV.get(tag) ?: return WriteOperationResult(false, message = "NfcV no disponible")
        return try {
            nfcV.connect()
            val uid = tag.id ?: ByteArray(0)
            val sysInfo = ChipInspector.parseType5SystemInfo(transceiveNfcVWithAddressFallback(nfcV, uid, byteArrayOf(0x2B)))
            val blockSize = sysInfo?.blockSizeBytes ?: 4
            if (blockSize != 4) {
                return WriteOperationResult(false, message = "Tamaño de bloque ISO 15693 ($blockSize B) no soportado en formato directo")
            }
            val totalBlocks = sysInfo?.totalBlocks ?: 64
            val maxUserBytes = ((totalBlocks - 1) * 4).coerceAtLeast(0)
            val tlv = buildType5NdefTlv(expectedBytes)
            if (tlv.size > maxUserBytes) {
                return WriteOperationResult(false, message = "El mensaje (${expectedBytes.size} B) supera la capacidad ISO 15693 ($maxUserBytes B)")
            }

            // Escribir Capability Container Type 5 en bloque 0 si falta
            val b0Resp = transceiveNfcVWithAddressFallback(nfcV, uid, byteArrayOf(0x20, 0x00))
            val existingCc = if (b0Resp != null && b0Resp.size >= 5 && b0Resp[0].toInt() == 0x00) {
                parseType5CapabilityContainer(b0Resp.copyOfRange(1, 5))
            } else null

            if (existingCc == null) {
                val mlenField = (maxUserBytes / 8).coerceIn(1, 0xFF)
                val ccCmd = byteArrayOf(0x21, 0x00, 0xE1.toByte(), 0x40, mlenField.toByte(), 0x00)
                val ccRes = transceiveNfcVWithAddressFallback(nfcV, uid, ccCmd, allowOptionFlagOnWrite = true)
                if (ccRes == null || ccRes.isEmpty() || ccRes[0].toInt() != 0x00) {
                    return WriteOperationResult(false, message = "No se pudo escribir Capability Container Type 5 (bloque 0)")
                }
            } else if (!existingCc.second) {
                return WriteOperationResult(false, message = "La etiqueta ISO 15693 está protegida como solo lectura")
            }

            val blocksNeeded = tlv.size / 4
            for (idx in 0 until blocksNeeded) {
                val blk = 1 + idx
                val slice = tlv.copyOfRange(idx * 4, idx * 4 + 4)
                val wCmd = byteArrayOf(0x21, blk.toByte()) + slice
                val wRes = transceiveNfcVWithAddressFallback(nfcV, uid, wCmd, allowOptionFlagOnWrite = true)
                if (wRes == null || wRes.isEmpty() || wRes[0].toInt() != 0x00) {
                    return WriteOperationResult(false, bytesWritten = idx * 4, message = "Error escribiendo bloque ISO 15693 #$blk")
                }
                if (verifyAfterWrite) {
                    val rb = transceiveNfcVWithAddressFallback(nfcV, uid, byteArrayOf(0x20, blk.toByte()))
                    val actual = if (rb != null && rb.size >= 5 && rb[0].toInt() == 0x00) rb.copyOfRange(1, 5) else null
                    if (actual == null || !actual.contentEquals(slice)) {
                        return WriteOperationResult(
                            success = false,
                            bytesWritten = idx * 4,
                            incompleteRepairHint = true,
                            message = "Fallo verificando bloque $blk — vuelve a apoyar la etiqueta"
                        )
                    }
                }
            }

            WriteOperationResult(
                success = true,
                bytesWritten = expectedBytes.size,
                verifiedAfterWrite = verifyAfterWrite,
                message = "Etiqueta Type 5 (ISO 15693) escrita (${expectedBytes.size} B)"
            )
        } catch (e: Exception) {
            WriteOperationResult(success = false, message = e.message ?: "Error al escribir ISO 15693")
        } finally {
            try { nfcV.close() } catch (_: Exception) {}
        }
    }

    private fun writeNfcVMemoryDump(
        nfcV: NfcV,
        uid: ByteArray,
        binBytes: ByteArray,
        scan: com.nfcbridge.tools.model.TagScanResult,
        verifyAfterWrite: Boolean
    ): WriteOperationResult {
        return try {
            nfcV.connect()
            val sysInfo = ChipInspector.parseType5SystemInfo(transceiveNfcVWithAddressFallback(nfcV, uid, byteArrayOf(0x2B)))
            val totalBlocks = sysInfo?.totalBlocks ?: scan.totalPages.takeIf { it > 0 } ?: 64
            val dumpBlocks = (binBytes.size / 4).coerceAtMost(totalBlocks)
            var written = 0
            for (blk in 0 until dumpBlocks) {
                val slice = binBytes.copyOfRange(blk * 4, blk * 4 + 4)
                val wRes = transceiveNfcVWithAddressFallback(nfcV, uid, byteArrayOf(0x21, blk.toByte()) + slice, allowOptionFlagOnWrite = true)
                if (wRes == null || wRes.isEmpty() || wRes[0].toInt() != 0x00) {
                    return WriteOperationResult(false, bytesWritten = written, message = "Error escribiendo bloque ISO 15693 #$blk")
                }
                if (verifyAfterWrite) {
                    val rb = transceiveNfcVWithAddressFallback(nfcV, uid, byteArrayOf(0x20, blk.toByte()))
                    val actual = if (rb != null && rb.size >= 5 && rb[0].toInt() == 0x00) rb.copyOfRange(1, 5) else null
                    if (actual == null || !actual.contentEquals(slice)) {
                        return WriteOperationResult(false, bytesWritten = written, incompleteRepairHint = true, message = "Fallo verificando bloque $blk")
                    }
                }
                written += 4
            }
            WriteOperationResult(true, written, verifyAfterWrite, "Dump ISO 15693 escrito ($written B)")
        } catch (e: Exception) {
            WriteOperationResult(false, message = e.message ?: "Error escribiendo dump ISO 15693")
        } finally {
            try { nfcV.close() } catch (_: Exception) {}
        }
    }

    internal fun probeIsoDepGetVersion(iso: IsoDep): ByteArray? {
        return try {
            val r = iso.transceive(byteArrayOf(0x90.toByte(), 0x60, 0x00, 0x00, 0x00))
            if (r != null && r.size >= 9 && r[r.size - 2] == 0x91.toByte() && (r[r.size - 1] == 0xAF.toByte() || r[r.size - 1] == 0x00.toByte())) {
                // Drenar frames AF pendientes si la tarjeta quedó en medio de GET_VERSION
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

    internal fun readType4NdefDirect(iso: IsoDep): DirectNdefReadResult? {
        val selAid = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x07) + TYPE4_NDEF_AID + byteArrayOf(0x00)
        val rAid = try { iso.transceive(selAid) } catch (_: Exception) { null } ?: return null
        if (!isIsoSuccess(rAid)) return null

        // Seleccionar archivo Capability Container (E103)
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

    private fun writeType4OrDesfireNdefDirect(
        tag: Tag,
        expectedBytes: ByteArray,
        verifyAfterWrite: Boolean
    ): WriteOperationResult? {
        val iso = IsoDep.get(tag) ?: return null
        return try {
            iso.connect()
            iso.timeout = 2000

            // 1. Intentar seleccionar aplicación NDEF Type 4 ya existente (DESFire formateado / NTAG 424 DNA / ST25TA)
            val selAid = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x07) + TYPE4_NDEF_AID + byteArrayOf(0x00)
            val rAid = iso.transceive(selAid)
            if (isIsoSuccess(rAid)) {
                return updateExistingType4Ndef(iso, expectedBytes, verifyAfterWrite)
            }

            // 2. Si no existe app NDEF y es MIFARE DESFire (virgen), crear estructura Type 4 estándar (AID 0x010000 + E103 + E104)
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
                    message = "La tarjeta ISO-DEP no tiene aplicación NDEF Type 4 activa"
                )
            }

            val totalStorage = verInfo?.storageBytes?.takeIf { it > 0 } ?: 2048
            val maxNdefSize = (totalStorage - 192).coerceIn(256, 30720)
            if (expectedBytes.size > maxNdefSize) {
                return WriteOperationResult(
                    success = false,
                    message = "El mensaje (${expectedBytes.size} B) supera la capacidad DESFire ($maxNdefSize B)"
                )
            }

            // Select PICC (00 00 00)
            val rPicc = iso.transceive(byteArrayOf(0x90.toByte(), 0x5A, 0x00, 0x00, 0x03, 0x00, 0x00, 0x00, 0x00))
            if (!isDesfireOk(rPicc)) {
                return WriteOperationResult(false, message = "No se pudo seleccionar nivel PICC en DESFire")
            }

            // CreateApplication AID=010000, KeySettings=0F, NumKeys=21 (ISO file IDs), ISO_ID=05E1, DF_NAME=D2760000850101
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
                    message = "DESFire rechazó crear aplicación NDEF (SW $sw — ¿requiere autenticación PICC?)"
                )
            }

            // Select NDEF App (01 00 00)
            val rSelApp = iso.transceive(byteArrayOf(0x90.toByte(), 0x5A, 0x00, 0x00, 0x03, 0x01, 0x00, 0x00, 0x00))
            if (!isDesfireOk(rSelApp)) {
                return WriteOperationResult(false, message = "No se pudo seleccionar la aplicación NDEF en DESFire")
            }

            // CreateStdDataFile 0x01 (CC E103, 15 bytes, acceso libre EE EE)
            val createCc = byteArrayOf(
                0x90.toByte(), 0xCD.toByte(), 0x00, 0x00, 0x09,
                0x01, 0x03, 0xE1.toByte(), 0x00, 0xEE.toByte(), 0xEE.toByte(),
                0x0F, 0x00, 0x00,
                0x00
            )
            val rCcFile = iso.transceive(createCc)
            if (!isDesfireOk(rCcFile) && !isDesfireStatus(rCcFile, 0xDE.toByte())) {
                return WriteOperationResult(false, message = "No se pudo crear archivo CC en DESFire")
            }

            // Escribir 15 bytes del CC
            val ccBytes = buildDesfireType4CcBytes(maxNdefSize)
            if (!desfireWriteData(iso, fileNo = 0x01, offset = 0, data = ccBytes)) {
                return WriteOperationResult(false, message = "Error escribiendo Capability Container en DESFire")
            }

            // CreateStdDataFile 0x02 (NDEF E104, tamaño = maxNdefSize + 2)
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
                return WriteOperationResult(false, message = "No se pudo crear archivo NDEF en DESFire")
            }

            // Escribir [NLEN (2B) + NDEF payload]
            val fullPayload = byteArrayOf(
                ((expectedBytes.size ushr 8) and 0xFF).toByte(),
                (expectedBytes.size and 0xFF).toByte()
            ) + expectedBytes
            if (!desfireWriteData(iso, fileNo = 0x02, offset = 0, data = fullPayload)) {
                return WriteOperationResult(false, message = "Error escribiendo payload NDEF en DESFire")
            }

            WriteOperationResult(
                success = true,
                bytesWritten = expectedBytes.size,
                verifiedAfterWrite = false,
                message = "DESFire formateado a NDEF Type 4 y escrito (${expectedBytes.size} B)"
            )
        } catch (e: Exception) {
            WriteOperationResult(
                success = false,
                incompleteRepairHint = e.message?.contains("lost", ignoreCase = true) == true,
                message = e.message ?: "Error al escribir Type 4 / DESFire"
            )
        } finally {
            try { iso.close() } catch (_: Exception) {}
        }
    }

    private fun updateExistingType4Ndef(
        iso: IsoDep,
        expectedBytes: ByteArray,
        verifyAfterWrite: Boolean
    ): WriteOperationResult {
        val rSelCc = iso.transceive(byteArrayOf(0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, 0xE1.toByte(), 0x03))
        if (!isIsoSuccess(rSelCc)) return WriteOperationResult(false, message = "No se encontró archivo CC (E103)")
        val rCc = iso.transceive(byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x0F))
        if (!isIsoSuccess(rCc) || rCc.size < 17) return WriteOperationResult(false, message = "Error leyendo CC Type 4")

        val cc = rCc.copyOfRange(0, rCc.size - 2)
        val mlc = (((cc[5].toInt() and 0xFF) shl 8) or (cc[6].toInt() and 0xFF)).coerceIn(24, 240)
        val fileIdHi = cc[9]
        val fileIdLo = cc[10]
        val maxSize = ((cc[11].toInt() and 0xFF) shl 8) or (cc[12].toInt() and 0xFF)
        if ((cc[14].toInt() and 0xFF) != 0x00) {
            return WriteOperationResult(false, message = "La aplicación NDEF Type 4 está protegida en solo lectura o requiere PIN/AUTH")
        }
        if (expectedBytes.size > maxSize) {
            return WriteOperationResult(false, message = "El mensaje (${expectedBytes.size} B) supera la capacidad Type 4 ($maxSize B)")
        }

        val rSelNdef = iso.transceive(byteArrayOf(0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02, fileIdHi, fileIdLo))
        if (!isIsoSuccess(rSelNdef)) return WriteOperationResult(false, message = "No se pudo seleccionar el archivo NDEF Type 4")

        // Paso 1: NLEN = 00 00
        if (!isIsoSuccess(iso.transceive(byteArrayOf(0x00, 0xD6.toByte(), 0x00, 0x00, 0x02, 0x00, 0x00)))) {
            return WriteOperationResult(false, message = "Error reiniciando longitud NDEF Type 4 (¿requiere autenticación?)")
        }
        // Paso 2: Escribir payload en chunks desde offset 2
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
                return WriteOperationResult(false, bytesWritten = off, message = "Error escribiendo chunk Type 4 en offset $fileOff")
            }
            off = end
        }
        // Paso 3: Confirmar NLEN real
        val lenHi = ((expectedBytes.size ushr 8) and 0xFF).toByte()
        val lenLo = (expectedBytes.size and 0xFF).toByte()
        if (!isIsoSuccess(iso.transceive(byteArrayOf(0x00, 0xD6.toByte(), 0x00, 0x00, 0x02, lenHi, lenLo)))) {
            return WriteOperationResult(false, message = "Error actualizando longitud NDEF Type 4")
        }

        if (verifyAfterWrite) {
            val check = readType4NdefDirect(iso)
            if (check == null || !check.ndefBytes.contentEquals(expectedBytes)) {
                return WriteOperationResult(
                    success = false,
                    bytesWritten = expectedBytes.size,
                    verifiedAfterWrite = false,
                    incompleteRepairHint = true,
                    message = "Verificación Type 4 incompleta — vuelve a apoyar la etiqueta"
                )
            }
        }
        return WriteOperationResult(
            success = true,
            bytesWritten = expectedBytes.size,
            verifiedAfterWrite = verifyAfterWrite,
            message = "Escrito en Type 4 (${expectedBytes.size} B)"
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

    internal fun readFeliCaType3NdefDirect(nfcF: NfcF, uid: ByteArray): DirectNdefReadResult? {
        if (uid.size != 8) return null
        // Read Without Encryption (0x06): [Len, 0x06, IDm(8), NumService=1, Service=0x0B 0x00 (LE), NumBlocks=1, BlockList=0x80 0x00]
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

    private fun writeFeliCaType3NdefDirect(
        tag: Tag,
        expectedBytes: ByteArray,
        verifyAfterWrite: Boolean
    ): WriteOperationResult {
        val nfcF = NfcF.get(tag) ?: return WriteOperationResult(false, message = "NfcF no disponible")
        return try {
            nfcF.connect()
            nfcF.timeout = 1200
            val sys = nfcF.systemCode ?: ByteArray(0)
            if (sys.size < 2 || (sys[0].toInt() and 0xFF) != 0x12 || (sys[1].toInt() and 0xFF) != 0xFC) {
                return WriteOperationResult(
                    success = false,
                    message = "Tarjeta FeliCa sin System Code NFC Forum Type 3 (0x12FC)"
                )
            }
            val uid = tag.id ?: ByteArray(0)
            val info = readFeliCaType3NdefDirect(nfcF, uid)
                ?: return WriteOperationResult(false, message = "No se pudo leer bloque de atributos Type 3 FeliCa")
            if (!info.isWritable) {
                return WriteOperationResult(false, message = "Etiqueta FeliCa protegida como solo lectura")
            }
            if (expectedBytes.size > info.maxNdefBytes) {
                return WriteOperationResult(false, message = "El mensaje (${expectedBytes.size} B) supera capacidad FeliCa (${info.maxNdefBytes} B)")
            }
            // Leer attr original para conservar Ver/Nbr/Nbw/NmaxB y actualizar WriteFlag + Ln + Checksum
            val readAttr = byteArrayOf(
                16, 0x06, uid[0], uid[1], uid[2], uid[3], uid[4], uid[5], uid[6], uid[7],
                0x01, 0x0B, 0x00, 0x01, 0x80.toByte(), 0x00
            )
            val rAttr = nfcF.transceive(readAttr)
            val attr = rAttr.copyOfRange(13, 29)
            // Escribir bloques de datos (16 bytes c/u) con Service 0x0009 (Read/Write)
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
                    return WriteOperationResult(false, bytesWritten = idx * 16, message = "Error escribiendo bloque FeliCa #$blk")
                }
            }
            // Actualizar NDEF length y Checksum en bloque 0 (Attr)
            attr[9] = 0x00 // WriteFlag OFF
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
                return WriteOperationResult(false, message = "Error actualizando bloque de atributos FeliCa")
            }

            if (verifyAfterWrite) {
                val rb = readFeliCaType3NdefDirect(nfcF, uid)
                if (rb == null || !rb.ndefBytes.contentEquals(expectedBytes)) {
                    return WriteOperationResult(false, bytesWritten = expectedBytes.size, incompleteRepairHint = true, message = "Verificación FeliCa incompleta")
                }
            }
            WriteOperationResult(true, expectedBytes.size, verifyAfterWrite, "Escrito en FeliCa Type 3 (${expectedBytes.size} B)")
        } catch (e: Exception) {
            WriteOperationResult(false, message = e.message ?: "Error al escribir FeliCa Type 3")
        } finally {
            try { nfcF.close() } catch (_: Exception) {}
        }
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

    // =========================================================================
    // Consola cruda de comandos hexadecimales
    // =========================================================================

    fun sendRawCommand(
        tag: Tag,
        commandBytes: ByteArray,
        ioClass: NfcIoClass = NfcIoClass.AUTO,
        timeoutMs: Int = 1500
    ): Result<ByteArray> {
        if (commandBytes.isEmpty()) return Result.failure(IllegalArgumentException("Comando vacío"))

        return when (ioClass) {
            NfcIoClass.NFC_A -> transceiveNfcA(tag, commandBytes, timeoutMs)
            NfcIoClass.NFC_B -> transceiveNfcB(tag, commandBytes)
            NfcIoClass.NFC_F -> transceiveNfcF(tag, commandBytes, timeoutMs)
            NfcIoClass.NFC_V -> transceiveNfcV(tag, commandBytes)
            NfcIoClass.ISO_DEP -> transceiveIsoDep(tag, commandBytes, timeoutMs)
            NfcIoClass.MIFARE_CLASSIC -> transceiveMifareClassic(tag, commandBytes, timeoutMs)
            NfcIoClass.MIFARE_ULTRALIGHT -> transceiveMifareUltralight(tag, commandBytes, timeoutMs)
            NfcIoClass.AUTO -> when {
                IsoDep.get(tag) != null -> transceiveIsoDep(tag, commandBytes, timeoutMs)
                NfcA.get(tag) != null -> transceiveNfcA(tag, commandBytes, timeoutMs)
                NfcB.get(tag) != null -> transceiveNfcB(tag, commandBytes)
                NfcF.get(tag) != null -> transceiveNfcF(tag, commandBytes, timeoutMs)
                NfcV.get(tag) != null -> transceiveNfcV(tag, commandBytes)
                else -> Result.failure(IllegalStateException("Sin tecnología NFC compatible"))
            }
        }
    }

    /**
     * Ejecuta una secuencia de comandos hexadecimales dentro de la misma conexión
     * física con la etiqueta para mantener estado de selección o autenticación.
     */
    fun sendRawCommandSequence(
        tag: Tag,
        commands: List<ByteArray>,
        ioClass: NfcIoClass = NfcIoClass.AUTO,
        timeoutMs: Int = 1500
    ): List<Pair<ByteArray, Result<ByteArray>>> {
        if (commands.isEmpty()) return emptyList()
        if (commands.size == 1) {
            return listOf(commands[0] to sendRawCommand(tag, commands[0], ioClass, timeoutMs))
        }
        val effectiveClass = if (ioClass == NfcIoClass.AUTO) {
            when {
                IsoDep.get(tag) != null -> NfcIoClass.ISO_DEP
                NfcA.get(tag) != null -> NfcIoClass.NFC_A
                NfcB.get(tag) != null -> NfcIoClass.NFC_B
                NfcF.get(tag) != null -> NfcIoClass.NFC_F
                NfcV.get(tag) != null -> NfcIoClass.NFC_V
                else -> return listOf(commands[0] to Result.failure(IllegalStateException("Sin tecnología NFC compatible")))
            }
        } else ioClass

        return when (effectiveClass) {
            NfcIoClass.NFC_A -> runTechSequence(NfcA.get(tag), "La etiqueta no soporta NfcA", commands) { t, c ->
                t.timeout = timeoutMs
                t.transceive(c)
            }
            NfcIoClass.NFC_B -> runTechSequence(NfcB.get(tag), "La etiqueta no soporta NfcB", commands) { t, c ->
                t.transceive(c)
            }
            NfcIoClass.NFC_F -> runTechSequence(NfcF.get(tag), "La etiqueta no soporta NfcF", commands) { t, c ->
                t.timeout = timeoutMs
                t.transceive(c)
            }
            NfcIoClass.NFC_V -> runTechSequence(NfcV.get(tag), "La etiqueta no soporta NfcV", commands) { t, c ->
                t.transceive(c)
            }
            NfcIoClass.ISO_DEP -> runTechSequence(IsoDep.get(tag), "La etiqueta no soporta IsoDep", commands) { t, c ->
                t.timeout = timeoutMs
                t.transceive(c)
            }
            NfcIoClass.MIFARE_CLASSIC -> runTechSequence(MifareClassic.get(tag), "La etiqueta no soporta MifareClassic", commands) { t, c ->
                t.timeout = timeoutMs
                t.transceive(c)
            }
            NfcIoClass.MIFARE_ULTRALIGHT -> runTechSequence(MifareUltralight.get(tag), "La etiqueta no soporta MifareUltralight", commands) { t, c ->
                t.timeout = timeoutMs
                t.transceive(c)
            }
            NfcIoClass.AUTO -> emptyList()
        }
    }

    private inline fun <T : android.nfc.tech.TagTechnology> runTechSequence(
        tech: T?,
        missingMsg: String,
        commands: List<ByteArray>,
        transceive: (T, ByteArray) -> ByteArray
    ): List<Pair<ByteArray, Result<ByteArray>>> {
        if (tech == null) {
            return listOf(commands.first() to Result.failure(IllegalStateException(missingMsg)))
        }
        val results = mutableListOf<Pair<ByteArray, Result<ByteArray>>>()
        try {
            tech.connect()
            for (cmd in commands) {
                val stepResult = try {
                    Result.success(transceive(tech, cmd))
                } catch (e: Exception) {
                    Result.failure(e)
                }
                results += cmd to stepResult
                if (stepResult.isFailure) break
            }
        } catch (e: Exception) {
            if (results.isEmpty()) {
                results += commands.first() to Result.failure(e)
            }
        } finally {
            try { tech.close() } catch (_: Exception) {}
        }
        return results
    }

    private inline fun <T : android.nfc.tech.TagTechnology> runTechTransceive(
        tech: T?,
        missingMsg: String,
        action: (T) -> ByteArray
    ): Result<ByteArray> {
        if (tech == null) return Result.failure(IllegalStateException(missingMsg))
        return try {
            tech.connect()
            Result.success(action(tech))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try { tech.close() } catch (_: Exception) {}
        }
    }

    private fun transceiveIsoDep(tag: Tag, cmd: ByteArray, timeoutMs: Int): Result<ByteArray> =
        runTechTransceive(IsoDep.get(tag), "La etiqueta no soporta IsoDep") {
            it.timeout = timeoutMs
            it.transceive(cmd)
        }

    private fun transceiveNfcA(tag: Tag, cmd: ByteArray, timeoutMs: Int): Result<ByteArray> =
        runTechTransceive(NfcA.get(tag), "La etiqueta no soporta NfcA") {
            it.timeout = timeoutMs
            it.transceive(cmd)
        }

    private fun transceiveNfcB(tag: Tag, cmd: ByteArray): Result<ByteArray> =
        runTechTransceive(NfcB.get(tag), "La etiqueta no soporta NfcB") {
            it.transceive(cmd)
        }

    private fun transceiveNfcF(tag: Tag, cmd: ByteArray, timeoutMs: Int): Result<ByteArray> =
        runTechTransceive(NfcF.get(tag), "La etiqueta no soporta NfcF") {
            it.timeout = timeoutMs
            it.transceive(cmd)
        }

    private fun transceiveNfcV(tag: Tag, cmd: ByteArray): Result<ByteArray> =
        runTechTransceive(NfcV.get(tag), "La etiqueta no soporta NfcV") {
            it.transceive(cmd)
        }

    private fun transceiveMifareClassic(tag: Tag, cmd: ByteArray, timeoutMs: Int): Result<ByteArray> =
        runTechTransceive(MifareClassic.get(tag), "La etiqueta no soporta MifareClassic") {
            it.timeout = timeoutMs
            it.transceive(cmd)
        }

    private fun transceiveMifareUltralight(tag: Tag, cmd: ByteArray, timeoutMs: Int): Result<ByteArray> =
        runTechTransceive(MifareUltralight.get(tag), "La etiqueta no soporta MifareUltralight") {
            it.timeout = timeoutMs
            it.transceive(cmd)
        }

    private fun authenticateNtagIfPossible(tag: Tag, pwd4Bytes: ByteArray) {
        val nfcA = NfcA.get(tag) ?: return
        try {
            nfcA.connect()
            nfcA.timeout = 600
            nfcA.transceive(byteArrayOf(0x1B) + pwd4Bytes)
        } catch (_: Exception) {
        } finally {
            try { nfcA.close() } catch (_: Exception) {}
        }
    }

    private fun labelForPage(page: Int, family: ChipFamily): String = when {
        page <= 1 -> "UID / Serial"
        page == 2 -> "Lock Bytes"
        page == 3 -> "CC (Capability)"
        (family == ChipFamily.NTAG_210 || family == ChipFamily.NTAG_210U) && page >= 16 -> "Config / PWD"
        family == ChipFamily.NTAG_212 && page >= 36 -> "Config / PWD"
        (family == ChipFamily.NTAG_213 || family == ChipFamily.NTAG_213_TT ||
            family == ChipFamily.NTAG_223_DNA || family == ChipFamily.NTAG_224_DNA) && page >= 40 -> "Config / PWD"
        family == ChipFamily.NTAG_215 && page >= 130 -> "Config / PWD"
        (family == ChipFamily.NTAG_216 || family == ChipFamily.NTAG_I2C_1K ||
            family == ChipFamily.NTAG_I2C_PLUS_2K) && page >= 226 -> "Config / PWD"
        else -> "Datos"
    }
}
