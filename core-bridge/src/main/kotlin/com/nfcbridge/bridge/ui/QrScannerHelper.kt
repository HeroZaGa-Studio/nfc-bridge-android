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
import com.nfcbridge.bridge.transport.TransportType
import org.json.JSONObject
import java.util.UUID

/**
 * Parsea el contenido raw de un código QR para extraer la información de vinculación con la PC.
 * Soporta JSON estructurado, esquemas URI nfcbridge:// o cadenas directas IP:Puerto.
 */
fun parseQrPayload(raw: String): PcProfile? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    // 1. Formato JSON: {"ip":"192.168.1.50", "port":45362, "name":"PC", "id":"...", "token":"..."}
    try {
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            val json = JSONObject(trimmed)
            val ip = json.optString("ip").ifBlank { json.optString("host") }
            if (ip.isNotBlank()) {
                val port = json.optInt("port", 45362)
                val name = json.optString("name").ifBlank { "Mi PC Windows" }
                val id = json.optString("id").ifBlank { UUID.randomUUID().toString().take(8).uppercase() }
                val token = json.optString("token")
                return PcProfile(
                    id = id,
                    name = name,
                    osType = OsType.WINDOWS,
                    transportType = TransportType.TCP,
                    lastUsedEndpoint = ip,
                    lastPort = port,
                    tokenPin = token
                )
            }
        }
    } catch (_: Exception) {}

    // 2. Formato URI: nfcbridge://192.168.1.50:45362?name=HECTOR-MASTER&id=9AAD58D9
    try {
        if (trimmed.startsWith("nfcbridge://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            val uri = Uri.parse(trimmed)
            val host = uri.host
            if (!host.isNullOrBlank()) {
                val port = if (uri.port > 0) uri.port else 45362
                val name = uri.getQueryParameter("name")?.ifBlank { null } ?: "Mi PC Windows"
                val id = uri.getQueryParameter("id")?.ifBlank { null } ?: UUID.randomUUID().toString().take(8).uppercase()
                val token = uri.getQueryParameter("token") ?: ""
                return PcProfile(
                    id = id,
                    name = name,
                    osType = OsType.WINDOWS,
                    transportType = TransportType.TCP,
                    lastUsedEndpoint = host,
                    lastPort = port,
                    tokenPin = token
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
