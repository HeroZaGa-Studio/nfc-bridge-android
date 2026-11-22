package com.nfcbridge.bridge.transport

import com.nfcbridge.protocol.model.NfcBridgeFrame
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
