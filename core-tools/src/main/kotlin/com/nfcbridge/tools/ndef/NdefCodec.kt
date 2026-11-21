package com.nfcbridge.tools.ndef

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import com.nfcbridge.protocol.toHexString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.charset.StandardCharsets

/**
 * Typed domain representation of decoded NDEF records.
 */
sealed interface ParsedNdefRecord {
    val typeLabel: String
    val summary: String
    val rawBytesSize: Int

    data class TextRecord(
        val languageCode: String,
        val text: String,
        override val rawBytesSize: Int
    ) : ParsedNdefRecord {
        override val typeLabel: String = "Texto ($languageCode)"
        override val summary: String = text
    }

    data class UriRecord(
        val uri: String,
        override val rawBytesSize: Int
    ) : ParsedNdefRecord {
        override val typeLabel: String = "URL / URI"
        override val summary: String = uri
    }

    data class MimeRecord(
        val mimeType: String,
        val contentPreview: String,
        override val rawBytesSize: Int
    ) : ParsedNdefRecord {
        override val typeLabel: String = "MIME ($mimeType)"
        override val summary: String = contentPreview
    }

    data class AppLaunchRecord(
        val packageName: String,
        override val rawBytesSize: Int
    ) : ParsedNdefRecord {
        override val typeLabel: String = "App Android (AAR)"
        override val summary: String = packageName
    }

    data class UnknownRecord(
        val tnf: Short,
        val hexPayload: String,
        override val rawBytesSize: Int
    ) : ParsedNdefRecord {
        override val typeLabel: String = "Registro TNF $tnf"
        override val summary: String = hexPayload
    }
}

data class NdefReadResult(
    val isWritable: Boolean,
    val maxByteSize: Int,
    val usedByteSize: Int,
    val records: List<ParsedNdefRecord>
)

/**
 * Complete NDEF parser, builder, and tag writer supporting Well-Known Text, URI,
 * MIME (vCard / Wi-Fi), and Android Application Records.
 */
object NdefCodec {

    private val URI_PREFIX_MAP = arrayOf(
        "",
        "http://www.",
        "https://www.",
        "http://",
        "https://",
        "tel:",
        "mailto:",
        "ftp://anonymous:anonymous@",
        "ftp://ftp.",
        "ftps://",
        "sftp://",
        "smb://",
        "nfs://",
        "ftp://",
        "dav://",
        "news:",
        "telnet://",
        "imap:",
        "rtsp://",
        "urn:",
        "pop:",
        "sip:",
        "sips:",
        "tftp:",
        "btspp://",
        "btl2cap://",
        "btgoep://",
        "tcpobex://",
        "irdaobex://",
        "file://",
        "urn:epc:id:",
        "urn:epc:tag:",
        "urn:epc:pat:",
        "urn:epc:raw:",
        "urn:epc:",
        "urn:nfc:"
    )

    fun parseMessage(message: NdefMessage): List<ParsedNdefRecord> =
        message.records.map { parseRecord(it) }

    fun parseRecord(record: NdefRecord): ParsedNdefRecord {
        val payload = record.payload ?: ByteArray(0)
        return when {
            record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_TEXT) -> {
                if (payload.isEmpty()) {
                    ParsedNdefRecord.TextRecord("es", "", 0)
                } else {
                    val status = payload[0].toInt() and 0xFF
                    val isUtf16 = (status and 0x80) != 0
                    val langLen = status and 0x3F
                    val safeLangLen = langLen.coerceAtMost((payload.size - 1).coerceAtLeast(0))
                    val lang = String(payload, 1, safeLangLen, StandardCharsets.US_ASCII)
                    val textOffset = 1 + safeLangLen
                    val textLen = (payload.size - textOffset).coerceAtLeast(0)
                    val charset = if (isUtf16) StandardCharsets.UTF_16 else StandardCharsets.UTF_8
                    val text = String(payload, textOffset, textLen, charset)
                    ParsedNdefRecord.TextRecord(lang, text, payload.size)
                }
            }

            record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_URI) -> {
                if (payload.isEmpty()) {
                    ParsedNdefRecord.UriRecord("", 0)
                } else {
                    val prefixCode = payload[0].toInt() and 0xFF
                    val prefix = URI_PREFIX_MAP.getOrElse(prefixCode) { "" }
                    val rest = String(payload, 1, payload.size - 1, StandardCharsets.UTF_8)
                    ParsedNdefRecord.UriRecord(prefix + rest, payload.size)
                }
            }

            record.tnf == NdefRecord.TNF_EXTERNAL_TYPE &&
                String(record.type, StandardCharsets.US_ASCII) == "android.com:pkg" -> {
                val pkg = String(payload, StandardCharsets.UTF_8)
                ParsedNdefRecord.AppLaunchRecord(pkg, payload.size)
            }

            record.tnf == NdefRecord.TNF_MIME_MEDIA -> {
                val mime = String(record.type, StandardCharsets.US_ASCII)
                val preview = String(payload, StandardCharsets.UTF_8).take(120)
                ParsedNdefRecord.MimeRecord(mime, preview, payload.size)
            }

            else -> ParsedNdefRecord.UnknownRecord(
                tnf = record.tnf,
                hexPayload = payload.take(24).toByteArray().toHexString(" "),
                rawBytesSize = payload.size
            )
        }
    }

    fun buildTextRecord(text: String, languageCode: String = "es"): NdefRecord {
        val langBytes = languageCode.take(63).toByteArray(StandardCharsets.US_ASCII)
        val textBytes = text.toByteArray(StandardCharsets.UTF_8)
        val payload = ByteArray(1 + langBytes.size + textBytes.size)
        payload[0] = (langBytes.size and 0x3F).toByte()
        langBytes.copyInto(payload, destinationOffset = 1)
        textBytes.copyInto(payload, destinationOffset = 1 + langBytes.size)
        return NdefRecord(
            NdefRecord.TNF_WELL_KNOWN,
            NdefRecord.RTD_TEXT,
            ByteArray(0),
            payload
        )
    }

    fun buildUriRecord(uri: String): NdefRecord {
        val trimmed = uri.trim()
        var bestPrefixIndex = 0
        var bestPrefixLength = 0
        for (i in 1 until URI_PREFIX_MAP.size) {
            val prefix = URI_PREFIX_MAP[i]
            if (trimmed.startsWith(prefix, ignoreCase = true) && prefix.length > bestPrefixLength) {
                bestPrefixIndex = i
                bestPrefixLength = prefix.length
            }
        }
        val bodyBytes = trimmed.substring(bestPrefixLength).toByteArray(StandardCharsets.UTF_8)
        val payload = ByteArray(1 + bodyBytes.size)
        payload[0] = bestPrefixIndex.toByte()
        bodyBytes.copyInto(payload, destinationOffset = 1)
        return NdefRecord(
            NdefRecord.TNF_WELL_KNOWN,
            NdefRecord.RTD_URI,
            ByteArray(0),
            payload
        )
    }

    fun buildAppRecord(packageName: String): NdefRecord =
        NdefRecord.createApplicationRecord(packageName.trim())

    fun buildVCardRecord(fullName: String, phone: String, email: String): NdefRecord {
        val vcard = buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("FN:${fullName.trim()}")
            if (phone.isNotBlank()) appendLine("TEL:${phone.trim()}")
            if (email.isNotBlank()) appendLine("EMAIL:${email.trim()}")
            append("END:VCARD")
        }
        return NdefRecord.createMime("text/vcard", vcard.toByteArray(StandardCharsets.UTF_8))
    }

    fun buildWifiRecord(ssid: String, password: String): NdefRecord {
        val payload = "WIFI:T:WPA;S:${ssid.trim()};P:${password};;".toByteArray(StandardCharsets.UTF_8)
        return NdefRecord.createMime("application/vnd.wfa.wsc", payload)
    }

    suspend fun readFromTag(tag: Tag): Result<NdefReadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val ndef = Ndef.get(tag)
                ?: throw IOException("La etiqueta no contiene estructura NDEF")
            ndef.use { tech ->
                if (!tech.isConnected) tech.connect()
                val msg = tech.ndefMessage ?: tech.cachedNdefMessage
                val records = msg?.let { parseMessage(it) } ?: emptyList()
                val used = msg?.toByteArray()?.size ?: 0
                NdefReadResult(
                    isWritable = tech.isWritable,
                    maxByteSize = tech.maxSize,
                    usedByteSize = used,
                    records = records
                )
            }
        }
    }

    suspend fun writeToTag(tag: Tag, records: List<NdefRecord>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(records.isNotEmpty()) { "Agrega al menos un registro NDEF" }
            val message = NdefMessage(records.toTypedArray())
            val byteSize = message.toByteArray().size

            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.use { tech ->
                    if (!tech.isConnected) tech.connect()
                    if (!tech.isWritable) throw IOException("La etiqueta está protegida contra escritura")
                    if (byteSize > tech.maxSize) {
                        throw IOException("El mensaje ($byteSize B) excede la capacidad (${tech.maxSize} B)")
                    }
                    tech.writeNdefMessage(message)
                }
                return@runCatching byteSize
            }

            val formatable = NdefFormatable.get(tag)
                ?: throw IOException("Etiqueta no compatible con escritura NDEF")
            formatable.use { tech ->
                tech.connect()
                tech.format(message)
            }
            byteSize
        }
    }

    suspend fun eraseTag(tag: Tag): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val emptyRecord = NdefRecord(NdefRecord.TNF_EMPTY, ByteArray(0), ByteArray(0), ByteArray(0))
            writeToTag(tag, listOf(emptyRecord)).getOrThrow()
            Unit
        }
    }
}
