package com.nfcbridge.bridge.model

import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.components.LedState

enum class OsType {
    WINDOWS,
    LINUX,
    MACOS
}

/**
 * Perfil representativo de una computadora emparejada con NFC Bridge.
 */
data class PcProfile(
    val id: String,
    val name: String,
    val osType: OsType = OsType.WINDOWS,
    val lastUsedEndpoint: String = "127.0.0.1",
    val lastPort: Int = 45362,
    val transportType: TransportType = TransportType.TCP,
    val tokenPin: String = "",
    val isUsbPrioritized: Boolean = false,
    val status: LedState = LedState.DISCONNECTED,
    val isCustomName: Boolean = false
)
