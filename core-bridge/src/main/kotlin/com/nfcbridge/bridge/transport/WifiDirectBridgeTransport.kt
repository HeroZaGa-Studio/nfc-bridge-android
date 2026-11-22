package com.nfcbridge.bridge.transport

import com.nfcbridge.protocol.model.NfcBridgeFrame
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Transporte Wi-Fi Direct (P2P) para comunicación directa punto a punto sin necesidad de router.
 *
 * Una vez establecido el grupo Wi-Fi Direct (Group Owner en PC o Android), la comunicación
 * de tramas binarias se realiza a través de un socket TCP sobre la IP asignada del grupo.
 */
class WifiDirectBridgeTransport(
    private val underlyingTcp: TcpBridgeTransport = TcpBridgeTransport()
) : BridgeTransport {

    override val transportType: TransportType = TransportType.WIFI_DIRECT

    override val connectionState: StateFlow<ConnectionState> = underlyingTcp.connectionState
    override val incomingFrames: Flow<NfcBridgeFrame> = underlyingTcp.incomingFrames

    override suspend fun connect(target: String, port: Int): Boolean {
        // Conexión TCP directa hacia la IP del Group Owner de Wi-Fi Direct
        return underlyingTcp.connect(target, port)
    }

    override suspend fun sendFrame(frame: NfcBridgeFrame): Boolean {
        return underlyingTcp.sendFrame(frame)
    }

    override suspend fun disconnect() {
        underlyingTcp.disconnect()
    }
}
