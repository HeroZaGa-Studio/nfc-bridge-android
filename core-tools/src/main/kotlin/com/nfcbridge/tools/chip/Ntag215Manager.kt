package com.nfcbridge.tools.chip

import android.content.Context
import android.net.Uri
import android.nfc.Tag
import android.nfc.tech.NfcA
import com.nfcbridge.protocol.toHexString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Full NTAG215 / Mifare Ultralight memory dump (135 pages x 4 bytes = 540 bytes).
 */
data class NtagDump(
    val uidHex: String,
    val chipLabel: String,
    val totalPages: Int,
    val rawBytes: ByteArray,
    val capabilityContainerHex: String,
    val staticLockHex: String,
    val dynamicLockHex: String,
    val capacityBytes: Int,
    val capturedAtMs: Long = System.currentTimeMillis()
) {
    fun pageBytes(page: Int): ByteArray {
        val start = page * 4
        if (start + 4 > rawBytes.size) return ByteArray(4)
        return rawBytes.copyOfRange(start, start + 4)
    }

    fun formatPageHex(page: Int): String = pageBytes(page).toHexString(" ")

    fun formatPageAscii(page: Int): String =
        pageBytes(page).map { b ->
            val c = b.toInt() and 0xFF
            if (c in 32..126) c.toChar() else '.'
        }.joinToString("")

    fun pageRegionLabel(page: Int): String = when (page) {
        in 0..1 -> "UID / Internal"
        2 -> "Static Lock"
        3 -> "CC (OTP)"
        in 4..129 -> "User Memory"
        130 -> "Dyn Lock"
        in 131..132 -> "CFG0 / CFG1"
        133 -> "PWD"
        134 -> "PACK"
        else -> "Page $page"
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NtagDump) return false
        return uidHex == other.uidHex &&
            totalPages == other.totalPages &&
            rawBytes.contentEquals(other.rawBytes) &&
            capturedAtMs == other.capturedAtMs
    }

    override fun hashCode(): Int = 31 * uidHex.hashCode() + rawBytes.contentHashCode()
}

/**
 * Low-level NTAG213/215/216 & Mifare Ultralight EV1 raw memory manager:
 * - Reads pages 0..134 (540 bytes, compatible with Amiibo .bin dumps) using FAST_READ (0x3A)
 *   with automatic fallback to READ (0x30).
 * - Writes user pages 4..129 using WRITE (0xA2).
 * - Authenticates PWD/PACK via PWD_AUTH (0x1B).
 * - Exports & imports `.bin` dumps cleanly via Android SAF [ContentResolver].
 */
object Ntag215Manager {

    const val NTAG215_PAGES = 135 // Pages 0..134 inclusive
    const val NTAG215_BYTE_SIZE = NTAG215_PAGES * 4 // 540 bytes
    const val USER_MEMORY_START_PAGE = 4
    const val USER_MEMORY_END_PAGE = 129

    private const val CMD_READ: Byte = 0x30
    private const val CMD_FAST_READ: Byte = 0x3A
    private const val CMD_WRITE: Byte = 0xA2.toByte()
    private const val CMD_PWD_AUTH: Byte = 0x1B

    suspend fun readFullDump(tag: Tag, pageCount: Int = NTAG215_PAGES): Result<NtagDump> =
        withContext(Dispatchers.IO) {
            runCatching {
                val nfcA = NfcA.get(tag)
                    ?: throw IOException("Chip no compatible con comandos NfcA / NTAG215")
                val buffer = ByteArray(pageCount * 4)

                nfcA.use { tech ->
                    if (!tech.isConnected) tech.connect()
                    tech.timeout = 1200

                    // Attempt FAST_READ in safe 32-page windows (128 bytes per transceive)
                    var fastReadOk = true
                    var startPage = 0
                    while (startPage < pageCount) {
                        val endPage = minOf(startPage + 31, pageCount - 1)
                        try {
                            val chunk = tech.transceive(
                                byteArrayOf(CMD_FAST_READ, startPage.toByte(), endPage.toByte())
                            )
                            val expectedBytes = (endPage - startPage + 1) * 4
                            if (chunk.size >= expectedBytes) {
                                chunk.copyInto(
                                    destination = buffer,
                                    destinationOffset = startPage * 4,
                                    startIndex = 0,
                                    endIndex = expectedBytes
                                )
                            } else {
                                fastReadOk = false
                                break
                            }
                        } catch (_: IOException) {
                            fastReadOk = false
                            break
                        }
                        startPage = endPage + 1
                    }

                    // Fallback to standard 4-page READ (0x30)
                    if (!fastReadOk) {
                        var page = 0
                        while (page < pageCount) {
                            val response = tech.transceive(byteArrayOf(CMD_READ, page.toByte()))
                            val pagesInResp = minOf(4, pageCount - page)
                            val copyLen = minOf(pagesInResp * 4, response.size)
                            response.copyInto(
                                destination = buffer,
                                destinationOffset = page * 4,
                                startIndex = 0,
                                endIndex = copyLen
                            )
                            page += 4
                        }
                    }
                }

                parseDump(tag.id?.toHexString(":") ?: "00:00:00:00", buffer, pageCount)
            }
        }

    /**
     * Writes user memory pages (4..129) from a 540-byte `.bin` image onto an NTAG215 chip.
     */
    suspend fun writeUserMemory(tag: Tag, dumpBytes: ByteArray): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(dumpBytes.size >= (USER_MEMORY_END_PAGE + 1) * 4) {
                    "Archivo .bin incompleto: se requieren al menos ${(USER_MEMORY_END_PAGE + 1) * 4} bytes"
                }
                val nfcA = NfcA.get(tag)
                    ?: throw IOException("Chip no compatible con escritura NfcA / NTAG215")

                var pagesWritten = 0
                nfcA.use { tech ->
                    if (!tech.isConnected) tech.connect()
                    tech.timeout = 1500

                    for (page in USER_MEMORY_START_PAGE..USER_MEMORY_END_PAGE) {
                        val offset = page * 4
                        val cmd = byteArrayOf(
                            CMD_WRITE,
                            page.toByte(),
                            dumpBytes[offset],
                            dumpBytes[offset + 1],
                            dumpBytes[offset + 2],
                            dumpBytes[offset + 3]
                        )
                        tech.transceive(cmd)
                        pagesWritten++
                    }
                }
                pagesWritten
            }
        }

    /**
     * Sends PWD_AUTH (0x1B) with a 4-byte password to unlock protected NTAG21x pages.
     */
    suspend fun authenticatePassword(tag: Tag, password4Bytes: ByteArray): Result<ByteArray> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(password4Bytes.size == 4) { "La contraseña NTAG debe tener exactamente 4 bytes" }
                val nfcA = NfcA.get(tag)
                    ?: throw IOException("Chip no compatible con PWD_AUTH")
                nfcA.use { tech ->
                    if (!tech.isConnected) tech.connect()
                    tech.timeout = 1000
                    tech.transceive(byteArrayOf(CMD_PWD_AUTH) + password4Bytes)
                }
            }
        }

    fun parseDump(uidHex: String, rawBytes: ByteArray, pageCount: Int = rawBytes.size / 4): NtagDump {
        val ccOffset = 3 * 4
        val ccBytes = if (rawBytes.size >= ccOffset + 4) {
            rawBytes.copyOfRange(ccOffset, ccOffset + 4)
        } else {
            ByteArray(4)
        }
        val capacityByte = ccBytes[2].toInt() and 0xFF
        val capacityBytes = capacityByte * 8
        val chipLabel = when (capacityByte) {
            0x12 -> "NTAG213 (144 B)"
            0x3E -> "NTAG215 (504 B / 540 B total)"
            0x6D -> "NTAG216 (888 B)"
            else -> if (rawBytes.size == NTAG215_BYTE_SIZE) "NTAG215 (540 B)" else "Ultralight / NTAG"
        }

        val staticLock = if (rawBytes.size >= 12) {
            rawBytes.copyOfRange(10, 12).toHexString(" ")
        } else {
            "00 00"
        }
        val dynLockOffset = 130 * 4
        val dynLock = if (rawBytes.size >= dynLockOffset + 3) {
            rawBytes.copyOfRange(dynLockOffset, dynLockOffset + 3).toHexString(" ")
        } else {
            "00 00 00"
        }

        return NtagDump(
            uidHex = uidHex,
            chipLabel = chipLabel,
            totalPages = pageCount,
            rawBytes = rawBytes,
            capabilityContainerHex = ccBytes.toHexString(" "),
            staticLockHex = staticLock,
            dynamicLockHex = dynLock,
            capacityBytes = capacityBytes
        )
    }

    suspend fun exportBinToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: throw IOException("No se pudo abrir destino de exportación .bin")
                out.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                }
                bytes.size
            }
        }

    suspend fun importBinFromUri(context: Context, uri: Uri): Result<ByteArray> =
        withContext(Dispatchers.IO) {
            runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("No se pudo abrir archivo .bin")
                input.use { it.readBytes() }
            }
        }
}
