package com.nfcbridge.bridge.transport

import com.nfcbridge.protocol.model.NfcBridgeFrame
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Estados del enlace físico de transporte con la PC.
 */
sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val endpoint: String) : ConnectionState
    data class Connected(val endpoint: String, val latencyMs: Long = 0) : ConnectionState
    data class Error(val message: String) : ConnectionState
}

enum class TransportType {
    TCP,
    WIFI_DIRECT,
    BLUETOOTH,
    RELAY,
    USB
}

/**
 * Contrato común para cualquier medio físico de transporte hacia la PC.
 */
interface BridgeTransport {
    val transportType: TransportType
    val connectionState: StateFlow<ConnectionState>
    val incomingFrames: Flow<NfcBridgeFrame>

    suspend fun connect(target: String, port: Int = 45362): Boolean
    suspend fun sendFrame(frame: NfcBridgeFrame): Boolean
    suspend fun disconnect()
}
