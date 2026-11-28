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

/**
 * Motor de operaciones físicas de lectura/escritura NFC de bajo nivel:
 * - Escritura NDEF con verificación byte-a-byte (Verify-after-Write)
 * - Lectura/escritura de memoria página por página y dumps `.bin`
 * - Borrado, formateo, bloqueo permanente, contraseñas NTAG y consola cruda.
 */
object TagLowLevelEngine {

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
                return WriteOperationResult(
                    success = false,
                    incompleteRepairHint = e.message?.contains("lost", ignoreCase = true) == true,
                    message = e.message ?: "Error al escribir NDEF"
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
                    message = "Etiqueta formateada y escrita (${expectedBytes.size} B)"
                )
            } catch (e: Exception) {
                return WriteOperationResult(success = false, message = e.message ?: "Error al formatear")
            } finally {
                try { formatable.close() } catch (_: Exception) {}
            }
        }

        return WriteOperationResult(success = false, message = "El chip no soporta escritura NDEF directa")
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
            } catch (e: Exception) {
                return WriteOperationResult(success = false, message = e.message ?: "Error al formatear")
            } finally {
                try { formatable.close() } catch (_: Exception) {}
            }
        }
        val nfcA = NfcA.get(tag)
        if (nfcA != null) {
            try {
                nfcA.connect()
                nfcA.timeout = 1000
                // Limpiar primeros bloques TLV de usuario (página 4 = 03 00 FE 00)
                nfcA.transceive(byteArrayOf(0xA2.toByte(), 0x04, 0x03, 0x00, 0xFE.toByte(), 0x00))
                return WriteOperationResult(success = true, message = "Memoria TLV reiniciada (página 4)")
            } catch (e: Exception) {
                return WriteOperationResult(success = false, message = e.message ?: "No se pudo formatear")
            } finally {
                try { nfcA.close() } catch (_: Exception) {}
            }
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
        val baseCfgPage = when (family) {
            ChipFamily.NTAG_213 -> 41
            ChipFamily.NTAG_215 -> 131
            ChipFamily.NTAG_216 -> 227
            else -> return WriteOperationResult(success = false, message = "Configuración de contraseña solo compatible con NTAG213/215/216")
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
            // ACCESS byte (CFG1): bit 7 = PROT (0 = solo escritura protegida, 1 = lectura+escritura) -> usar 0x00 (escritura protegida, NDEF legible)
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
        val baseCfgPage = when (family) {
            ChipFamily.NTAG_213 -> 41
            ChipFamily.NTAG_215 -> 131
            ChipFamily.NTAG_216 -> 227
            else -> return WriteOperationResult(success = false, message = "Eliminación de contraseña solo compatible con NTAG213/215/216")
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

        // 1. NTAG / MIFARE Ultralight (páginas de 4 bytes)
        val nfcA = NfcA.get(tag)
        if (nfcA != null && !rawTechs.any { it.endsWith("MifareClassic") }) {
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

        // 3. NFC-V (ISO 15693 bloques de 4 bytes)
        val nfcV = NfcV.get(tag)
        if (nfcV != null) {
            return try {
                nfcV.connect()
                val pages = mutableListOf<TagMemoryPage>()
                val rawOut = ByteArrayOutputStream()
                for (block in 0 until 64) {
                    val resp = try {
                        nfcV.transceive(byteArrayOf(0x00, 0x20, block.toByte()))
                    } catch (_: Exception) {
                        null
                    }
                    if (resp == null || resp.isEmpty() || resp[0].toInt() != 0) break
                    val data = resp.copyOfRange(1, resp.size)
                    pages.add(TagMemoryPage(block, data, "Bloque $block"))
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
            error = "Volcado directo no soportado para esta familia de chip"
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
        val nfcA = NfcA.get(tag) ?: return WriteOperationResult(
            success = false,
            message = "Escritura de dump .bin requiere chip Type-2 / NTAG / Ultralight (NfcA)"
        )
        return try {
            nfcA.connect()
            nfcA.timeout = 1200
            if (unlockPwd4Bytes != null && unlockPwd4Bytes.size == 4) {
                nfcA.transceive(byteArrayOf(0x1B) + unlockPwd4Bytes)
            }
            val dumpTotalPages = binBytes.size / 4
            val maxWritablePage = when (scan.chipFamily) {
                ChipFamily.NTAG_213 -> 39
                ChipFamily.NTAG_215 -> 129
                ChipFamily.NTAG_216 -> 225
                ChipFamily.MIFARE_ULTRALIGHT -> 15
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
                message = "Dump escrito (${writtenBytes} B de usuario en páginas 4..$maxWritablePage)"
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
        family == ChipFamily.NTAG_213 && page >= 40 -> "Config / PWD"
        family == ChipFamily.NTAG_215 && page >= 130 -> "Config / PWD"
        family == ChipFamily.NTAG_216 && page >= 226 -> "Config / PWD"
        else -> "Datos"
    }
}
