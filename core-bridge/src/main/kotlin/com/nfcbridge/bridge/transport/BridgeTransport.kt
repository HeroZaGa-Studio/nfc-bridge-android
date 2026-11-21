package com.nfcbridge.bridge.transport

import com.nfcbridge.bridge.model.TransportType
import com.nfcbridge.protocol.ProtocolConstants
import com.nfcbridge.protocol.ProtocolFrame
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Target endpoint descriptor passed to any [BridgeTransport] implementation.
 */
data class TransportEndpoint(
    val host: String,
    val port: Int = ProtocolConstants.DEFAULT_TCP_PORT,
    val bluetoothAddress: String = ""
)

enum class TransportLinkState {
    IDLE,
    CONNECTING,
    CONNECTED,
    ERROR
}

/**
 * Common transport abstraction over TCP Wi-Fi, Wi-Fi Direct, Bluetooth SPP, and USB Cable.
 */
interface BridgeTransport {
    val type: TransportType
    val linkState: StateFlow<TransportLinkState>
    val incomingFrames: SharedFlow<ProtocolFrame>
    val lastError: StateFlow<String?>

    suspend fun connect(endpoint: TransportEndpoint): Result<Unit>
    suspend fun send(frameBytes: ByteArray): Result<Unit>
    suspend fun disconnect()
}
