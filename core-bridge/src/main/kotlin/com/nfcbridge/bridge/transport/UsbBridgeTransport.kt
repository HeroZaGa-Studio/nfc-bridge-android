package com.nfcbridge.bridge.transport

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.nfcbridge.protocol.model.NfcBridgeFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Transporte directo por cable USB (Prioridad Máxima en NFC Bridge).
 *
 * Utiliza túnel TCP de ultra-baja latencia (127.0.0.1:45362) vía ADB port forwarding
 * o interfaz AOA (Android Open Accessory).
 * Permite la liberación manual del puente ("Desactivar puente USB") para que el cable
 * quede libre para transferir archivos (MTP) sin desconectar el enchufe físico.
 */
class UsbBridgeTransport(
    private val underlyingTcp: TcpBridgeTransport = TcpBridgeTransport()
) : BridgeTransport {

    companion object {
        /**
         * Determina de manera estricta si el dispositivo está conectado físicamente por USB a una computadora
         * (Host PC, Mac o Linux) y no simplemente a un cargador de pared (enchufe AC/Power Adapter).
         */
        fun isUsbConnectedToHost(context: Context): Boolean {
            try {
                // 1. Filtrar cargadores de pared (AC) o inalámbricos
                val batteryIntent = context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )
                val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
                if (plugged == BatteryManager.BATTERY_PLUGGED_AC ||
                    plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
                ) {
                    return false
                }

                // 2. Verificar estado USB del subsistema Android
                val usbIntent = context.registerReceiver(
                    null,
                    IntentFilter("android.hardware.usb.action.USB_STATE")
                )
                if (usbIntent != null) {
                    val connected = usbIntent.getBooleanExtra("connected", false)
                    val configured = usbIntent.getBooleanExtra("configured", false)
                    if (!connected) return false
                    // Un host PC/Mac/Linux siempre enumera y configura el dispositivo USB
                    if (configured || plugged == BatteryManager.BATTERY_PLUGGED_USB) {
                        return true
                    }
                }

                return (plugged == BatteryManager.BATTERY_PLUGGED_USB)
            } catch (_: Exception) {
                return false
            }
        }

        /**
         * Comprueba de manera no destructiva (sin cerrar sockets existentes) si el daemon
         * NFC Bridge en la PC está respondiendo a través del túnel USB local (127.0.0.1:45362).
         */
        suspend fun probeUsbBridgeReachable(port: Int = 45362, timeoutMs: Int = 1200): Boolean =
            withContext(Dispatchers.IO) {
                try {
                    val sock = java.net.Socket()
                    sock.connect(java.net.InetSocketAddress("127.0.0.1", port), timeoutMs)
                    sock.close()
                    true
                } catch (_: Exception) {
                    false
                }
            }
    }

    override val transportType: TransportType = TransportType.USB

    override val connectionState: StateFlow<ConnectionState> = underlyingTcp.connectionState
    override val incomingFrames: Flow<NfcBridgeFrame> = underlyingTcp.incomingFrames

    private val _isUsbBridgeReleased = MutableStateFlow(false)
    val isUsbBridgeReleased: StateFlow<Boolean> = _isUsbBridgeReleased.asStateFlow()

    override suspend fun connect(target: String, port: Int): Boolean {
        _isUsbBridgeReleased.value = false
        // Conexión directa a través del túnel loopback USB local
        val localTarget = if (target.isBlank() || target == "auto") "127.0.0.1" else target
        return underlyingTcp.connect(localTarget, port)
    }

    override suspend fun sendFrame(frame: NfcBridgeFrame): Boolean {
        if (_isUsbBridgeReleased.value) return false
        return underlyingTcp.sendFrame(frame)
    }

    override suspend fun disconnect() {
        underlyingTcp.disconnect()
    }

    /**
     * Libera el puente USB desde la app móvil.
     * Cierra el canal del lector NFC y permite que la PC y el móvil usen el cable USB
     * para transferencias de datos normales (MTP).
     */
    suspend fun releaseUsbBridge() {
        _isUsbBridgeReleased.value = true
        underlyingTcp.disconnect()
    }
}
