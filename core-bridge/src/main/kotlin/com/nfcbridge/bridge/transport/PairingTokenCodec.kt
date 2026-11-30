package com.nfcbridge.bridge.transport

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class RelayEnvelopeData(
    val channel: String,
    val pcName: String,
    val relayWs: String,
    val pairToken: String
)

data class SwitchTransportDirective(
    val transport: String,
    val pcName: String,
    val tcpIp: String?,
    val tcpPort: Int,
    val certSha256: String?,
    val btMac: String?,
    val relayUrl: String?,
    val relayChannel: String?,
    val wfdIp: String?,
    val wfdSsid: String?,
    val wfdPass: String?,
    val pairToken: String?
)

data class ProfileRevokedDirective(
    val pcName: String,
    val transport: String?,
    val channel: String?,
    val endpoint: String?,
    val isActive: Boolean,
    val revokedDeviceId: String? = null,
    val remainingDeviceIds: List<String>? = null
)

/**
 * Codec compacto (pure Kotlin, seguro en tests JVM y Android) para almacenar parámetros
 * de emparejamiento y credenciales persistentes dentro de `PcProfile.tokenPin`.
 *
 * Claves soportadas:
 * - `pair`: `pair_token` temporal de un solo uso (se borra tras canjearlo en `HELLO_ACK`)
 * - `dev`: `device_token` permanente guardado en `trusted_devices.json` de Windows
 * - `cert`: huella SHA-256 (64 hex) del certificado TLS del servidor TCP/Wi-Fi Direct
 * - `relay`: URL WebSocket base del Cloud Relay (`wss://...`)
 * - `channel`: ID de canal del equipo Windows (`nb-...`)
 * - `p2p`, `ssid`, `pass`: credenciales Wi-Fi Direct (P2P / Legacy SoftAP)
 */
object PairingTokenCodec {

    fun parse(raw: String?): MutableMap<String, String> {
        val map = linkedMapOf<String, String>()
        if (raw.isNullOrBlank()) return map
        for (part in raw.split('&')) {
            val eq = part.indexOf('=')
            if (eq <= 0) continue
            val k = part.substring(0, eq).trim()
            val v = try {
                URLDecoder.decode(part.substring(eq + 1), "UTF-8")
            } catch (_: Exception) {
                continue
            }
            if (k.isNotEmpty() && v.isNotBlank()) {
                map[k] = v
            }
        }
        return map
    }

    fun encode(map: Map<String, String>): String {
        return map.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .joinToString("&") { (k, v) ->
                "${k}=${URLEncoder.encode(v, "UTF-8")}"
            }
    }

    fun withPermanentDeviceToken(raw: String?, deviceToken: String): String {
        val map = parse(raw)
        map.remove("pair")
        if (deviceToken.isNotBlank()) {
            map["dev"] = deviceToken
        }
        return encode(map)
    }

    fun normalizeSha256Hex(raw: String?): String? {
        val clean = raw?.trim()?.lowercase() ?: return null
        return clean.takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
    }

    fun extractCertSha256(raw: String?): String? =
        normalizeSha256Hex(parse(raw)["cert"])

    fun withCertSha256(raw: String?, certSha256: String?): String {
        val map = parse(raw)
        normalizeSha256Hex(certSha256)?.let { map["cert"] = it }
        return encode(map)
    }

    fun mergeUpdating(existingRaw: String?, incomingRaw: String?): String {
        val merged = parse(existingRaw)
        val incoming = parse(incomingRaw)
        if (!incoming.containsKey("pair")) {
            merged.remove("pair")
        }
        for ((k, v) in incoming) {
            merged[k] = v
        }
        return encode(merged)
    }

    fun withoutTokens(
        raw: String?,
        removePair: Boolean = true,
        removeDevice: Boolean = false
    ): String {
        val map = parse(raw)
        if (removePair) map.remove("pair")
        if (removeDevice) map.remove("dev")
        return encode(map)
    }

    fun buildHelloPayloadJson(
        deviceName: String?,
        rawTokenPin: String?,
        isPaused: Boolean = false,
        mobileId: String? = null,
        transport: String? = null,
        deviceOs: String? = null
    ): ByteArray {
        val map = parse(rawTokenPin)
        val cleanName = deviceName?.trim()?.takeIf { it.isNotBlank() }
        val cleanMobileId = mobileId?.trim()?.takeIf { it.isNotBlank() }
        val cleanTransport = transport?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        val cleanDeviceOs = deviceOs?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        val pair = map["pair"]?.takeIf { it.isNotBlank() }
        val dev = map["dev"]?.takeIf { it.isNotBlank() }

        val fields = mutableListOf<String>()
        if (cleanName != null) fields.add(""""device_name":"${escapeJson(cleanName)}"""")
        if (cleanMobileId != null) fields.add(""""mobile_id":"${escapeJson(cleanMobileId)}"""")
        if (cleanTransport != null) fields.add(""""transport":"${escapeJson(cleanTransport)}"""")
        if (cleanDeviceOs != null) fields.add(""""device_os":"${escapeJson(cleanDeviceOs)}"""")
        if (pair != null) fields.add(""""pair_token":"${escapeJson(pair)}"""")
        if (dev != null) fields.add(""""device_token":"${escapeJson(dev)}"""")
        if (isPaused) fields.add(""""paused":true""")
        if (fields.isEmpty()) return ByteArray(0)
        return fields.joinToString(prefix = "{", postfix = "}").toByteArray(Charsets.UTF_8)
    }

    private const val RELAY_ENVELOPE_DOMAIN = "NFC-BRIDGE-RELAY-LINK-ENVELOPE-V1|v1|2026"
    private const val RELAY_ENVELOPE_AAD = "nb-link-v1"
    private val ENVELOPE_C_REGEX = Regex(""""c"\s*:\s*"((?:[^"\\]|\\.)*)"""")
    private val ENVELOPE_N_REGEX = Regex(""""n"\s*:\s*"((?:[^"\\]|\\.)*)"""")
    private val ENVELOPE_R_REGEX = Regex(""""r"\s*:\s*"((?:[^"\\]|\\.)*)"""")
    private val ENVELOPE_P_REGEX = Regex(""""p"\s*:\s*"((?:[^"\\]|\\.)*)"""")

    fun decryptRelayEnvelope(rawEnvelope: String?): RelayEnvelopeData? {
        val trimmed = rawEnvelope?.trim() ?: return null
        val isV2 = trimmed.startsWith("v2.")
        val isV1 = trimmed.startsWith("v1.")
        if (!isV2 && !isV1) return null
        val encodedBody = trimmed.substring(3)
        val combined = try {
            Base64.getUrlDecoder().decode(encodedBody)
        } catch (_: Exception) {
            return null
        }
        if (combined.size <= 12 + 16) return null

        val nonce = combined.copyOfRange(0, 12)
        val ciphertext = combined.copyOfRange(12, combined.size)
        val plainBytes = try {
            val keyBytes = MessageDigest.getInstance("SHA-256")
                .digest(RELAY_ENVELOPE_DOMAIN.toByteArray(Charsets.UTF_8))
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, nonce))
            cipher.updateAAD(RELAY_ENVELOPE_AAD.toByteArray(Charsets.UTF_8))
            cipher.doFinal(ciphertext)
        } catch (_: Exception) {
            return null
        }

        if (isV2) {
            var pos = 0
            fun readLenBytes(): ByteArray? {
                if (pos >= plainBytes.size) return null
                val len = plainBytes[pos].toInt() and 0xFF
                pos += 1
                if (pos + len > plainBytes.size) return null
                val slice = plainBytes.copyOfRange(pos, pos + len)
                pos += len
                return slice
            }
            if (plainBytes.isEmpty()) return null
            val flags = plainBytes[pos].toInt() and 0xFF
            pos += 1
            val chRaw = readLenBytes() ?: return null
            val pairRaw = readLenBytes() ?: return null
            val nameRaw = readLenBytes() ?: return null
            val relayRaw = readLenBytes() ?: return null

            val c = if ((flags and 0x01) != 0) {
                "nb-" + chRaw.joinToString("") { "%02x".format(it) }
            } else {
                chRaw.toString(Charsets.UTF_8)
            }
            val p = if ((flags and 0x02) != 0) {
                "PAIR-" + pairRaw.joinToString("") { "%02X".format(it) }
            } else {
                pairRaw.toString(Charsets.UTF_8)
            }
            val n = nameRaw.toString(Charsets.UTF_8).ifBlank { "Mi PC Windows" }
            val r = relayRaw.toString(Charsets.UTF_8)
            if (c.isBlank() || p.isBlank()) return null
            return RelayEnvelopeData(channel = c, pcName = n, relayWs = r, pairToken = p)
        }

        val plain = plainBytes.toString(Charsets.UTF_8)
        val c = unescapeJsonString(ENVELOPE_C_REGEX.find(plain)?.groupValues?.getOrNull(1)) ?: return null
        val n = unescapeJsonString(ENVELOPE_N_REGEX.find(plain)?.groupValues?.getOrNull(1)) ?: "Mi PC Windows"
        val r = unescapeJsonString(ENVELOPE_R_REGEX.find(plain)?.groupValues?.getOrNull(1)) ?: ""
        val p = unescapeJsonString(ENVELOPE_P_REGEX.find(plain)?.groupValues?.getOrNull(1)) ?: return null
        if (c.isBlank() || p.isBlank()) return null
        return RelayEnvelopeData(channel = c, pcName = n, relayWs = r, pairToken = p)
    }

    private fun extractJsonStringField(json: String, key: String): String? {
        val regex = Regex(""""${Regex.escape(key)}"\s*:\s*"((?:[^"\\]|\\.)*)"""")
        return unescapeJsonString(regex.find(json)?.groupValues?.getOrNull(1))
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    fun parseSwitchTransportDirective(payload: ByteArray): SwitchTransportDirective? {
        if (payload.isEmpty()) return null
        val json = payload.toString(Charsets.UTF_8)
        val transport = extractJsonStringField(json, "transport")?.lowercase() ?: return null
        val tcpPort = Regex(""""tcp_port"\s*:\s*(\d+)""")
            .find(json)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: 45362
        return SwitchTransportDirective(
            transport = transport,
            pcName = extractJsonStringField(json, "pc_name") ?: "PC Windows",
            tcpIp = extractJsonStringField(json, "tcp_ip"),
            tcpPort = tcpPort,
            certSha256 = extractJsonStringField(json, "cert"),
            btMac = extractJsonStringField(json, "bt_mac"),
            relayUrl = extractJsonStringField(json, "relay_url"),
            relayChannel = extractJsonStringField(json, "relay_channel"),
            wfdIp = extractJsonStringField(json, "wfd_ip"),
            wfdSsid = extractJsonStringField(json, "wfd_ssid"),
            wfdPass = extractJsonStringField(json, "wfd_pass"),
            pairToken = extractJsonStringField(json, "pair_token")
        )
    }

    fun parseProfileRevokedDirective(payload: ByteArray): ProfileRevokedDirective? {
        if (payload.isEmpty()) return null
        val json = payload.toString(Charsets.UTF_8)
        val activeMatch = Regex(""""active"\s*:\s*(true|false)""")
            .find(json)
            ?.groupValues
            ?.getOrNull(1)
            ?.toBooleanStrictOrNull()
            ?: true
        return ProfileRevokedDirective(
            pcName = extractJsonStringField(json, "pc_name") ?: "PC Windows",
            transport = extractJsonStringField(json, "transport")?.lowercase(),
            channel = extractJsonStringField(json, "channel"),
            endpoint = extractJsonStringField(json, "endpoint"),
            isActive = activeMatch,
            revokedDeviceId = extractJsonStringField(json, "revoked_device_id"),
            remainingDeviceIds = parseStringListField(json, "remaining_device_ids")
        )
    }

    fun buildPendingRevocationsJson(pcName: String, revokedDeviceIds: List<String>): ByteArray {
        val idsJson = revokedDeviceIds.joinToString(",") { "\"${escapeJson(it)}\"" }
        return """{"pc_name":"${escapeJson(pcName)}","revoked_device_ids":[$idsJson],"active":false,"reason":"deleted_on_mobile"}"""
            .toByteArray(Charsets.UTF_8)
    }

    fun buildProfileRevokedJson(
        pcName: String,
        transport: String,
        channel: String,
        deviceId: String?,
        isActive: Boolean
    ): ByteArray {
        val devIdField = if (deviceId != null) ""","device_id":"${escapeJson(deviceId)}"""" else ""
        return """{"pc_name":"${escapeJson(pcName)}","transport":"${escapeJson(transport)}","channel":"${escapeJson(channel)}"$devIdField,"active":$isActive,"reason":"deleted_on_mobile"}"""
            .toByteArray(Charsets.UTF_8)
    }

    fun devicePublicId(deviceToken: String): String {
        var hash: ULong = 0xcbf29ce484222325uL
        for (b in deviceToken.toByteArray(Charsets.UTF_8)) {
            hash = hash xor b.toUByte().toULong()
            hash *= 0x100000001b3uL
        }
        val masked = (hash and 0x0000_FFFF_FFFF_FFFFuL).toLong()
        return String.format(java.util.Locale.US, "dev-%012x", masked)
    }

    fun extractDeviceToken(raw: String?): String? =
        parse(raw)["dev"]?.trim()?.takeIf { it.isNotBlank() }

    fun parseStringListField(json: String, key: String): List<String>? {
        val arrRegex = Regex(""""${Regex.escape(key)}"\s*:\s*\[([^\]]*)\]""")
        val body = arrRegex.find(json)?.groupValues?.getOrNull(1) ?: return null
        val itemRegex = Regex(""""((?:[^"\\]|\\.)*)"""")
        return itemRegex.findAll(body)
            .mapNotNull { unescapeJsonString(it.groupValues.getOrNull(1))?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .toList()
    }

    private fun unescapeJsonString(raw: String?): String? {
        if (raw == null) return null
        val out = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                val next = raw[i + 1]
                when (next) {
                    '"', '\\', '/' -> out.append(next)
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    't' -> out.append('\t')
                    else -> out.append(next)
                }
                i += 2
            } else {
                out.append(ch)
                i += 1
            }
        }
        return out.toString()
    }

    private fun escapeJson(s: String): String {
        return buildString(s.length) {
            for (ch in s) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
    }
}
