package com.nfcbridge.bridge.model

import com.nfcbridge.protocol.BridgeConnectionState
import com.nfcbridge.protocol.ProtocolConstants
import com.nfcbridge.ui.components.LinkLedState
import com.nfcbridge.ui.components.TransportBadgeKind

/**
 * Physical link types supported by NFC Bridge Android.
 */
enum class TransportType(val badge: TransportBadgeKind) {
    TCP_WIFI(TransportBadgeKind.TCP_WIFI),
    WIFI_DIRECT(TransportBadgeKind.WIFI_DIRECT),
    BLUETOOTH_SPP(TransportBadgeKind.BLUETOOTH_SPP),
    USB_CABLE(TransportBadgeKind.USB_CABLE)
}

/**
 * Saved Windows host computer paired via QR code, manual IP, or USB cable.
 */
data class PairedComputer(
    val uuid: String,
    val name: String,
    val host: String,
    val port: Int = ProtocolConstants.DEFAULT_TCP_PORT,
    val preferredTransport: TransportType = TransportType.TCP_WIFI,
    val bluetoothAddress: String = "",
    val certFingerprint: String = "",
    val lastSeenEpochMs: Long = System.currentTimeMillis()
) {
    fun endpointSummary(): String = when (preferredTransport) {
        TransportType.USB_CABLE -> "USB ADB/AOA • $host:$port"
        TransportType.BLUETOOTH_SPP -> "Bluetooth SPP • ${bluetoothAddress.ifBlank { "RFCOMM" }}"
        TransportType.WIFI_DIRECT -> "Wi-Fi Direct P2P • $host:$port"
        TransportType.TCP_WIFI -> "TCP Red Local • $host:$port"
    }
}

/**
 * Metadata snapshot of an NFC tag currently in the RF field.
 */
data class NfcTagSnapshot(
    val uidHex: String,
    val uidBytes: ByteArray,
    val techFlags: Int,
    val techLabels: List<String>,
    val atqaHex: String,
    val sakHex: String,
    val historicalHex: String,
    val detectedAtMs: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NfcTagSnapshot) return false
        return uidHex == other.uidHex &&
            techFlags == other.techFlags &&
            atqaHex == other.atqaHex &&
            sakHex == other.sakHex &&
            detectedAtMs == other.detectedAtMs
    }

    override fun hashCode(): Int {
        var result = uidHex.hashCode()
        result = 31 * result + techFlags
        result = 31 * result + atqaHex.hashCode()
        result = 31 * result + sakHex.hashCode()
        result = 31 * result + detectedAtMs.hashCode()
        return result
    }
}

/**
 * Persisted bridge & visual preferences shared between Lite and Tools.
 */
data class BridgeConfig(
    val autoSleepFaceDown: Boolean = true,
    val vibrateOnTag: Boolean = true,
    val usbPriorityAutoSwitch: Boolean = true,
    val useDynamicColor: Boolean = false,
    val useOledBlack: Boolean = false,
    val customAccentArgb: Int? = null,
    val preferredTransport: TransportType = TransportType.TCP_WIFI
)

/**
 * Single immutable UI state exposed by [com.nfcbridge.bridge.viewmodel.BridgeViewModel].
 */
data class BridgeUiState(
    val connectionState: BridgeConnectionState = BridgeConnectionState.DISCONNECTED,
    val activeTransport: TransportType = TransportType.TCP_WIFI,
    val isBridgeMasterEnabled: Boolean = true,
    val isPaused: Boolean = false,
    val isSleepCoverVisible: Boolean = false,
    val isFaceDownDetected: Boolean = false,
    val isNfcHardwareAvailable: Boolean = true,
    val isNfcEnabled: Boolean = true,
    val isUsbCableAttached: Boolean = false,
    val isTransceiving: Boolean = false,
    val latencyMs: Int? = null,
    val transceiveCount: Int = 0,
    val currentTag: NfcTagSnapshot? = null,
    val activeComputer: PairedComputer? = null,
    val savedComputers: List<PairedComputer> = emptyList(),
    val discoveredHosts: List<String> = emptyList(),
    val statusDetail: String = "Listo para enlazar con tu PC",
    val config: BridgeConfig = BridgeConfig()
) {
    val ledState: LinkLedState
        get() = when {
            !isBridgeMasterEnabled -> LinkLedState.DISCONNECTED
            isPaused -> LinkLedState.PAUSED_OR_CONNECTING
            connectionState == BridgeConnectionState.CONNECTED -> LinkLedState.CONNECTED
            connectionState == BridgeConnectionState.CONNECTING ||
                connectionState == BridgeConnectionState.HANDSHAKING ||
                connectionState == BridgeConnectionState.PAUSED -> LinkLedState.PAUSED_OR_CONNECTING
            else -> LinkLedState.DISCONNECTED
        }

    val isConnected: Boolean
        get() = connectionState == BridgeConnectionState.CONNECTED ||
            connectionState == BridgeConnectionState.PAUSED
}

/**
 * One-shot side effects emitted by [com.nfcbridge.bridge.viewmodel.BridgeViewModel].
 */
sealed interface BridgeUiEffect {
    data class ShowMessage(val message: String) : BridgeUiEffect
    data object VibrateTagDetected : BridgeUiEffect
    data object OpenNfcSettings : BridgeUiEffect
}
