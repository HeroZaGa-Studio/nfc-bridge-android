package com.nfcbridge.tools.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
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

    fun sendRawCommand(tag: Tag, commandBytes: ByteArray, timeoutMs: Int = 1500): Result<ByteArray> {
        if (commandBytes.isEmpty()) return Result.failure(IllegalArgumentException("Comando vacío"))

        IsoDep.get(tag)?.let { iso ->
            return try {
                iso.connect()
                iso.timeout = timeoutMs
                Result.success(iso.transceive(commandBytes))
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                try { iso.close() } catch (_: Exception) {}
            }
        }
        NfcA.get(tag)?.let { nfcA ->
            return try {
                nfcA.connect()
                nfcA.timeout = timeoutMs
                Result.success(nfcA.transceive(commandBytes))
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                try { nfcA.close() } catch (_: Exception) {}
            }
        }
        NfcB.get(tag)?.let { nfcB ->
            return try {
                nfcB.connect()
                Result.success(nfcB.transceive(commandBytes))
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                try { nfcB.close() } catch (_: Exception) {}
            }
        }
        NfcF.get(tag)?.let { nfcF ->
            return try {
                nfcF.connect()
                nfcF.timeout = timeoutMs
                Result.success(nfcF.transceive(commandBytes))
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                try { nfcF.close() } catch (_: Exception) {}
            }
        }
        NfcV.get(tag)?.let { nfcV ->
            return try {
                nfcV.connect()
                Result.success(nfcV.transceive(commandBytes))
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                try { nfcV.close() } catch (_: Exception) {}
            }
        }
        return Result.failure(IllegalStateException("Sin tecnología NFC compatible"))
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
