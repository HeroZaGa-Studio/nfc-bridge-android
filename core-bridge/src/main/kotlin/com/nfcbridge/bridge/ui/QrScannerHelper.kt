package com.nfcbridge.bridge.ui

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.PairingTokenCodec
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.bridge.transport.WifiDirectBridgeTransport
import org.json.JSONObject
import java.util.UUID

private fun buildScannedProfile(
    host: String,
    port: Int,
    name: String,
    id: String,
    token: String,
    pairToken: String?,
    transportRaw: String?,
    ssid: String?,
    passphrase: String?,
    p2pAddress: String?,
    relayUrl: String?,
    relayChannel: String?,
    btMac: String?,
    certSha256: String? = null
): PcProfile {
    val normalizedTransport = transportRaw?.trim()?.lowercase()
    val tokenMap = PairingTokenCodec.parse(token)
    if (!pairToken.isNullOrBlank()) tokenMap["pair"] = pairToken.trim()
    val cleanCert = certSha256?.trim()?.lowercase()
        ?.takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
    if (cleanCert != null) tokenMap["cert"] = cleanCert

    if (normalizedTransport == "relay" || (!relayChannel.isNullOrBlank() && !relayUrl.isNullOrBlank())) {
        val baseRelay = relayUrl?.trim().orEmpty()
        val channel = relayChannel?.trim().orEmpty()
        if (baseRelay.isNotBlank()) tokenMap["relay"] = baseRelay
        if (channel.isNotBlank()) tokenMap["channel"] = channel
        val resolvedId = channel.ifBlank { id }.take(12).uppercase()
        return PcProfile(
            id = resolvedId,
            name = name,
            osType = OsType.WINDOWS,
            transportType = TransportType.RELAY,
            lastUsedEndpoint = baseRelay,
            lastPort = 443,
            tokenPin = PairingTokenCodec.encode(tokenMap)
        )
    }

    if (normalizedTransport == "bluetooth" || normalizedTransport == "bt" || !btMac.isNullOrBlank()) {
        val mac = btMac?.takeIf { it.isNotBlank() } ?: host
        return PcProfile(
            id = mac.replace(":", "").takeLast(8).uppercase().ifBlank { id },
            name = name,
            osType = OsType.WINDOWS,
            transportType = TransportType.BLUETOOTH,
            lastUsedEndpoint = mac,
            lastPort = 0,
            tokenPin = PairingTokenCodec.encode(tokenMap)
        )
    }

    val isWifiDirect = normalizedTransport == "wifi_direct" ||
        normalizedTransport == "wifi-direct" ||
        !ssid.isNullOrBlank() ||
        !p2pAddress.isNullOrBlank()

    if (isWifiDirect) {
        if (!p2pAddress.isNullOrBlank()) tokenMap["p2p"] = p2pAddress.trim()
        if (!ssid.isNullOrBlank()) tokenMap["ssid"] = ssid.trim()
        if (!passphrase.isNullOrBlank()) tokenMap["pass"] = passphrase.trim()
        return PcProfile(
            id = id,
            name = name,
            osType = OsType.WINDOWS,
            transportType = TransportType.WIFI_DIRECT,
            lastUsedEndpoint = host.ifBlank { WifiDirectBridgeTransport.DEFAULT_SOFTAP_HOST },
            lastPort = port,
            tokenPin = PairingTokenCodec.encode(tokenMap)
        )
    }

    return PcProfile(
        id = id,
        name = name,
        osType = OsType.WINDOWS,
        transportType = TransportType.TCP,
        lastUsedEndpoint = host,
        lastPort = port,
        tokenPin = PairingTokenCodec.encode(tokenMap)
    )
}

/**
 * Parsea el contenido raw de un código QR o Link único para extraer la vinculación con la PC.
 * Soporta cualquier método inalámbrico (`relay`, `bluetooth`, `wifi_direct`, `tcp`) en JSON,
 * URI `nfcbridge://`, links `https://.../connect?...` o cadenas directas `IP:Puerto`.
 */
fun parseQrPayload(raw: String): PcProfile? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    // 1. Formato JSON
    try {
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            val json = JSONObject(trimmed)
            val ip = json.optString("ip").ifBlank { json.optString("host") }
            val ssid = json.optString("ssid").takeIf { it.isNotBlank() }
            val p2p = json.optString("p2p").takeIf { it.isNotBlank() }
            val relay = json.optString("relay").takeIf { it.isNotBlank() }
            val channel = json.optString("channel").takeIf { it.isNotBlank() }
            val mac = json.optString("mac").takeIf { it.isNotBlank() }
            if (ip.isNotBlank() || ssid != null || p2p != null || (relay != null && channel != null) || mac != null) {
                val port = json.optInt("port", 45362)
                val name = json.optString("name").ifBlank { "Mi PC Windows" }
                val id = json.optString("id").ifBlank { UUID.randomUUID().toString().take(8).uppercase() }
                val token = json.optString("token")
                val pair = json.optString("pair").ifBlank { json.optString("pair_token") }
                val pass = json.optString("pass").ifBlank { json.optString("passphrase") }
                val cert = json.optString("cert").takeIf { it.isNotBlank() }
                return buildScannedProfile(
                    host = ip,
                    port = port,
                    name = name,
                    id = id,
                    token = token,
                    pairToken = pair,
                    transportRaw = json.optString("transport"),
                    ssid = ssid,
                    passphrase = pass,
                    p2pAddress = p2p,
                    relayUrl = relay,
                    relayChannel = channel,
                    btMac = mac,
                    certSha256 = cert
                )
            }
        }
    } catch (_: Exception) {}

    // 2. Formato URI: nfcbridge://... o https://.../connect?...
    try {
        if (trimmed.startsWith("nfcbridge://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            val uri = Uri.parse(trimmed)
            val host = uri.host
            val encryptedPayload = uri.getQueryParameter("d")?.let {
                PairingTokenCodec.decryptRelayEnvelope(it)
            }
            val transportParam = uri.getQueryParameter("transport")?.trim()?.lowercase()
                ?: if (encryptedPayload != null) "relay" else null
            val ssid = uri.getQueryParameter("ssid")?.takeIf { it.isNotBlank() }
            val p2p = uri.getQueryParameter("p2p")?.takeIf { it.isNotBlank() }
            val channel = uri.getQueryParameter("channel")?.takeIf { it.isNotBlank() }
                ?: encryptedPayload?.channel
            var relay = uri.getQueryParameter("relay")?.takeIf { it.isNotBlank() }
                ?: encryptedPayload?.relayWs?.takeIf { it.isNotBlank() }
            if (relay == null && (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) && !host.isNullOrBlank() && channel != null) {
                val schemeWs = if (uri.scheme.equals("https", ignoreCase = true)) "wss" else "ws"
                val portPart = if (uri.port > 0) ":${uri.port}" else ""
                relay = "$schemeWs://$host$portPart"
            }

            val btMac = if (host.equals("bt", ignoreCase = true)) {
                uri.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
            } else {
                uri.getQueryParameter("mac")?.takeIf { it.isNotBlank() }
            }

            val isRelayHost = host.equals("relay", ignoreCase = true) || transportParam == "relay" || encryptedPayload != null
            if (!host.isNullOrBlank() || ssid != null || p2p != null || btMac != null || isRelayHost) {
                val port = if (uri.port > 0) uri.port else 45362
                val name = uri.getQueryParameter("name")?.ifBlank { null }
                    ?: encryptedPayload?.pcName?.ifBlank { null }
                    ?: "Mi PC Windows"
                val id = uri.getQueryParameter("id")?.ifBlank { null } ?: UUID.randomUUID().toString().take(8).uppercase()
                val token = uri.getQueryParameter("token") ?: ""
                val pair = uri.getQueryParameter("pair")?.ifBlank { null }
                    ?: uri.getQueryParameter("pair_token")
                    ?: encryptedPayload?.pairToken
                val pass = uri.getQueryParameter("pass")?.ifBlank { null }
                    ?: uri.getQueryParameter("passphrase")
                val cert = uri.getQueryParameter("cert")?.takeIf { it.isNotBlank() }
                return buildScannedProfile(
                    host = if (isRelayHost || host.equals("bt", ignoreCase = true)) "" else host.orEmpty(),
                    port = port,
                    name = name,
                    id = id,
                    token = token,
                    pairToken = pair,
                    transportRaw = transportParam ?: if (isRelayHost) "relay" else if (btMac != null) "bluetooth" else null,
                    ssid = ssid,
                    passphrase = pass,
                    p2pAddress = p2p,
                    relayUrl = relay,
                    relayChannel = channel,
                    btMac = btMac,
                    certSha256 = cert
                )
            }
        }
    } catch (_: Exception) {}

    // 3. Formato IP simple o IP:Puerto (ej: 192.168.1.50:45362)
    try {
        val parts = trimmed.split(":")
        if (parts.isNotEmpty()) {
            val ip = parts[0].trim()
            val ipRegex = Regex("""^\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}$""")
            if (ipRegex.matches(ip)) {
                val port = parts.getOrNull(1)?.toIntOrNull() ?: 45362
                val name = parts.getOrNull(2)?.trim()?.ifBlank { null } ?: "Mi PC Windows"
                return PcProfile(
                    id = UUID.randomUUID().toString().take(8).uppercase(),
                    name = name,
                    osType = OsType.WINDOWS,
                    transportType = TransportType.TCP,
                    lastUsedEndpoint = ip,
                    lastPort = port
                )
            }
        }
    } catch (_: Exception) {}

    return null
}

/**
 * Lanza el escáner oficial de Google Play Services para escanear el código QR de vinculación.
 * Ventajas:
 * 1. Cero impacto de peso en el APK (las librerías C++ y modelos residen en Google Play Services).
 * 2. Cero permisos de cámara requeridos para la aplicación.
 * 3. Interfaz fluida, segura y libre de cuelgues o conflictos de ciclo de vida de CameraX.
 */
fun launchQrCodeScanner(
    context: Context,
    onProfileScanned: (PcProfile) -> Unit,
    onInvalidQr: (() -> Unit)? = null,
    onCanceled: (() -> Unit)? = null,
    onError: ((Exception) -> Unit)? = null
) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()

    val scanner = GmsBarcodeScanning.getClient(context, options)
    scanner.startScan()
        .addOnSuccessListener { barcode ->
            val raw = barcode.rawValue
            if (!raw.isNullOrBlank()) {
                val profile = parseQrPayload(raw)
                if (profile != null) {
                    try {
                        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            vibrator?.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            vibrator?.vibrate(100)
                        }
                    } catch (_: Exception) {}
                    onProfileScanned(profile)
                } else {
                    onInvalidQr?.invoke()
                }
            } else {
                onCanceled?.invoke()
            }
        }
        .addOnCanceledListener {
            onCanceled?.invoke()
        }
        .addOnFailureListener { e ->
            // En varios ROMs (incluyendo HyperOS/MIUI), el gesto táctil de retroceso dentro de
            // GmsBarcodeScanning dispara addOnFailureListener con "Failed to scan code." o
            // CODE_SCANNER_CANCELLED / CANCELLED / ABORTED en lugar de addOnCanceledListener.
            val isUserCancelOrBack = (e is MlKitException && (
                e.errorCode == MlKitException.CODE_SCANNER_CANCELLED ||
                    e.errorCode == MlKitException.CANCELLED ||
                    e.errorCode == MlKitException.ABORTED
                )) ||
                e.message?.contains("Failed to scan code", ignoreCase = true) == true ||
                e.message?.contains("cancel", ignoreCase = true) == true

            if (isUserCancelOrBack) {
                onCanceled?.invoke()
            } else {
                onError?.invoke(e)
            }
        }
}
