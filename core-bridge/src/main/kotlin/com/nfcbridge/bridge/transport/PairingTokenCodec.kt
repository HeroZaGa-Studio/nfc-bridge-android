package com.nfcbridge.bridge.transport

import java.net.URLDecoder
import java.net.URLEncoder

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

    fun extractCertSha256(raw: String?): String? {
        val rawCert = parse(raw)["cert"]?.trim()?.lowercase() ?: return null
        return rawCert.takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
    }

    fun withCertSha256(raw: String?, certSha256: String?): String {
        val map = parse(raw)
        val clean = certSha256?.trim()?.lowercase()
        if (!clean.isNullOrBlank() && clean.length == 64 && clean.all { ch -> ch in '0'..'9' || ch in 'a'..'f' }) {
            map["cert"] = clean
        }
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
        isPaused: Boolean = false
    ): ByteArray {
        val map = parse(rawTokenPin)
        val cleanName = deviceName?.trim()?.takeIf { it.isNotBlank() }
        val pair = map["pair"]?.takeIf { it.isNotBlank() }
        val dev = map["dev"]?.takeIf { it.isNotBlank() }

        val fields = mutableListOf<String>()
        if (cleanName != null) fields.add(""""device_name":"${escapeJson(cleanName)}"""")
        if (pair != null) fields.add(""""pair_token":"${escapeJson(pair)}"""")
        if (dev != null) fields.add(""""device_token":"${escapeJson(dev)}"""")
        if (isPaused) fields.add(""""paused":true""")
        if (fields.isEmpty()) return ByteArray(0)
        return fields.joinToString(prefix = "{", postfix = "}").toByteArray(Charsets.UTF_8)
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
