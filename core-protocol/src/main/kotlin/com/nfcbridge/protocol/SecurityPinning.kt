package com.nfcbridge.protocol

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Pairing payload exchanged via QR code between Windows desktop driver and Android client.
 * URI format: `nfcbridge://pair?host=192.168.1.42&port=45362&uuid=8F4A-29C1-E07B&name=Master+PC+Race&fp=<sha256>`
 */
data class PairingQrPayload(
    val host: String,
    val port: Int = ProtocolConstants.DEFAULT_TCP_PORT,
    val computerUuid: String,
    val computerName: String,
    val certFingerprint: String = "",
    val sessionToken: String = ""
)

/**
 * Verifies session tokens and ephemeral TLS certificate fingerprints exchanged via QR pairing.
 */
object SecurityPinning {

    private const val SCHEME = "nfcbridge"
    private const val AUTHORITY = "pair"

    fun buildQrUri(payload: PairingQrPayload): String {
        val encodedName = URLEncoder.encode(payload.computerName, StandardCharsets.UTF_8.name())
        val encodedUuid = URLEncoder.encode(payload.computerUuid, StandardCharsets.UTF_8.name())
        val encodedHost = URLEncoder.encode(payload.host, StandardCharsets.UTF_8.name())
        val sb = StringBuilder("$SCHEME://$AUTHORITY?host=$encodedHost&port=${payload.port}&uuid=$encodedUuid&name=$encodedName")
        if (payload.certFingerprint.isNotBlank()) {
            sb.append("&fp=").append(URLEncoder.encode(payload.certFingerprint, StandardCharsets.UTF_8.name()))
        }
        if (payload.sessionToken.isNotBlank()) {
            sb.append("&token=").append(URLEncoder.encode(payload.sessionToken, StandardCharsets.UTF_8.name()))
        }
        return sb.toString()
    }

    fun parseQrUri(rawUri: String): Result<PairingQrPayload> = runCatching {
        val trimmed = rawUri.trim()
        val uri = URI(trimmed)
        require(uri.scheme.equals(SCHEME, ignoreCase = true)) {
            "Esquema inválido: se esperaba $SCHEME://"
        }
        require(uri.host.equals(AUTHORITY, ignoreCase = true) || uri.authority.equals(AUTHORITY, ignoreCase = true)) {
            "Formato de código QR no reconocido"
        }

        val params = parseQueryParams(uri.rawQuery.orEmpty())
        val host = params["host"]?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Falta dirección IP/host en el QR")
        val port = params["port"]?.toIntOrNull()?.takeIf { it in 1..65535 }
            ?: ProtocolConstants.DEFAULT_TCP_PORT
        val uuid = params["uuid"]?.takeIf { it.isNotBlank() }
            ?: computeShortUuid(host, port)
        val name = params["name"]?.takeIf { it.isNotBlank() } ?: "Windows PC"
        val fp = params["fp"].orEmpty()
        val token = params["token"].orEmpty()

        PairingQrPayload(
            host = host,
            port = port,
            computerUuid = uuid,
            computerName = name,
            certFingerprint = fp,
            sessionToken = token
        )
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.toHexString(separator = "")
    }

    fun verifyFingerprint(expectedHex: String, actualCertDer: ByteArray): Boolean {
        if (expectedHex.isBlank()) return true
        val normalizedExpected = expectedHex.replace(":", "").trim().uppercase()
        val computed = sha256Hex(actualCertDer).uppercase()
        return constantTimeEquals(normalizedExpected, computed)
    }

    fun computeShortUuid(host: String, port: Int): String {
        val hash = sha256Hex("$host:$port".encodeToByteArray())
        return "${hash.substring(0, 4)}-${hash.substring(4, 8)}-${hash.substring(8, 12)}"
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        return rawQuery.split("&")
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name())
                val value = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
                key to value
            }
            .toMap()
    }
}
