package com.nfcbridge.protocol

/**
 * Constants defined by the NFC-Bridge Binary Protocol v1 specification.
 */
object ProtocolConstants {
    const val MAGIC_BYTE_0: Byte = 0x4E // 'N'
    const val MAGIC_BYTE_1: Byte = 0x42 // 'B'
    const val PROTOCOL_VERSION_V1: Byte = 0x01

    /** Fixed header length before payload: Magic(2) + Version(1) + MsgType(1) + Seq(2) + Len(2) = 8 bytes. */
    const val HEADER_SIZE: Int = 8

    /** Trailing CRC-16 CCITT length in bytes. */
    const val CRC_SIZE: Int = 2

    /** Total frame overhead (8B header + 2B CRC = 10 bytes). */
    const val FRAME_OVERHEAD: Int = HEADER_SIZE + CRC_SIZE

    const val MAX_PAYLOAD_SIZE: Int = 65535
    const val DEFAULT_TCP_PORT: Int = 45362
    const val DEFAULT_USB_REVERSE_HOST: String = "127.0.0.1"
    const val DEFAULT_HEARTBEAT_INTERVAL_MS: Long = 2_000L
    const val DEFAULT_TRANSCEIVE_TIMEOUT_MS: Int = 1_000
}

/**
 * Message type opcodes defined by NFC-Bridge Protocol v1.
 */
enum class MsgType(val code: Byte) {
    HELLO_SYN(0x01),
    HELLO_ACK(0x02),
    HEARTBEAT(0x03),
    HEARTBEAT_ACK(0x04),
    DISCONNECT(0x05),
    TAG_ATTACHED(0x10),
    TAG_DETACHED(0x11),
    READER_STATUS(0x12),
    TRANSCEIVE_REQ(0x20),
    TRANSCEIVE_RESP(0x21),
    DEVICE_STATE(0x30),
    USB_PRIORITY_HINT(0x40),
    ERROR_FRAME(0xFF.toByte());

    companion object {
        private val byCode: Map<Byte, MsgType> = entries.associateBy { it.code }
        fun fromCode(code: Byte): MsgType? = byCode[code]
    }
}

/**
 * Bitmask flags identifying supported RF technologies on an attached NFC tag.
 */
object TechFlags {
    const val NFC_A: Int = 1 shl 0
    const val NFC_B: Int = 1 shl 1
    const val ISO_DEP: Int = 1 shl 2
    const val NFC_F: Int = 1 shl 3
    const val NFC_V: Int = 1 shl 4
    const val MIFARE_CLASSIC: Int = 1 shl 5
    const val MIFARE_ULTRALIGHT: Int = 1 shl 6

    fun toLabels(flags: Int): List<String> = buildList {
        if ((flags and NFC_A) != 0) add("NfcA")
        if ((flags and NFC_B) != 0) add("NfcB")
        if ((flags and ISO_DEP) != 0) add("IsoDep")
        if ((flags and NFC_F) != 0) add("NfcF")
        if ((flags and NFC_V) != 0) add("NfcV")
        if ((flags and MIFARE_CLASSIC) != 0) add("MifareClassic")
        if ((flags and MIFARE_ULTRALIGHT) != 0) add("MifareUltralight")
    }
}

/**
 * Status codes returned in [NfcMessage.TransceiveResp].
 */
enum class TransceiveStatus(val code: Byte) {
    OK(0x00),
    TIMEOUT(0x01),
    TRANSCEIVE_FAILED(0x02),
    TAG_LOST(0x03);

    companion object {
        private val byCode: Map<Byte, TransceiveStatus> = entries.associateBy { it.code }
        fun fromCode(code: Byte): TransceiveStatus = byCode[code] ?: TRANSCEIVE_FAILED
    }
}

/**
 * Hardware reader operational state reported via [NfcMessage.ReaderStatus].
 */
enum class ReaderHardwareState(val code: Byte) {
    ACTIVE(0x00),
    PAUSED(0x01),
    ERROR(0x02);

    companion object {
        private val byCode: Map<Byte, ReaderHardwareState> = entries.associateBy { it.code }
        fun fromCode(code: Byte): ReaderHardwareState = byCode[code] ?: ERROR
    }
}

/**
 * Physical USB link mode reported via [NfcMessage.UsbPriorityHint].
 */
enum class UsbLinkMode(val code: Byte) {
    NONE(0x00),
    ADB_REVERSE(0x01),
    AOA(0x02);

    companion object {
        private val byCode: Map<Byte, UsbLinkMode> = entries.associateBy { it.code }
        fun fromCode(code: Byte): UsbLinkMode = byCode[code] ?: NONE
    }
}

/**
 * Connection state machine matching docs/PROTOCOL.md section 4.
 */
enum class BridgeConnectionState {
    DISCONNECTED,
    CONNECTING,
    HANDSHAKING,
    CONNECTED,
    PAUSED
}

/**
 * Capability flags advertised during [NfcMessage.HelloSyn].
 */
object DeviceCapabilities {
    const val READER_MODE: Int = 1 shl 0
    const val EXTENDED_APDU: Int = 1 shl 1
    const val USB_PRIORITY: Int = 1 shl 2
    const val OLED_SLEEP_MODE: Int = 1 shl 3
    const val HCE_EMULATION: Int = 1 shl 4
    const val DUMP_SYNC: Int = 1 shl 5
}

/**
 * Decoded binary protocol frame with header metadata and typed payload.
 */
data class ProtocolFrame(
    val version: Byte = ProtocolConstants.PROTOCOL_VERSION_V1,
    val sequenceId: Int,
    val message: NfcMessage
) {
    val msgType: MsgType get() = message.msgType
}

/**
 * Sealed hierarchy representing every message in NFC-Bridge Binary Protocol v1.
 */
sealed interface NfcMessage {
    val msgType: MsgType

    data class HelloSyn(
        val deviceUuid: String,
        val deviceName: String,
        val capabilitiesMask: Int = DeviceCapabilities.READER_MODE or
            DeviceCapabilities.EXTENDED_APDU or
            DeviceCapabilities.USB_PRIORITY or
            DeviceCapabilities.OLED_SLEEP_MODE
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.HELLO_SYN
    }

    data class HelloAck(
        val sessionId: String,
        val serverName: String,
        val accepted: Boolean
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.HELLO_ACK
    }

    data class Heartbeat(
        val timestampMs: Long
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.HEARTBEAT
    }

    data class HeartbeatAck(
        val echoTimestampMs: Long
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.HEARTBEAT_ACK
    }

    data class Disconnect(
        val reasonCode: Int = 0,
        val reason: String = ""
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.DISCONNECT
    }

    data class TagAttached(
        val uid: ByteArray,
        val techFlags: Int,
        val atqa: ByteArray = byteArrayOf(0x00, 0x00),
        val sak: Byte = 0x00,
        val historicalBytes: ByteArray = ByteArray(0)
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.TAG_ATTACHED

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is TagAttached) return false
            return uid.contentEquals(other.uid) &&
                techFlags == other.techFlags &&
                atqa.contentEquals(other.atqa) &&
                sak == other.sak &&
                historicalBytes.contentEquals(other.historicalBytes)
        }

        override fun hashCode(): Int {
            var result = uid.contentHashCode()
            result = 31 * result + techFlags
            result = 31 * result + atqa.contentHashCode()
            result = 31 * result + sak
            result = 31 * result + historicalBytes.contentHashCode()
            return result
        }
    }

    data class TagDetached(
        val uid: ByteArray = ByteArray(0)
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.TAG_DETACHED

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is TagDetached) return false
            return uid.contentEquals(other.uid)
        }

        override fun hashCode(): Int = uid.contentHashCode()
    }

    data class ReaderStatus(
        val state: ReaderHardwareState,
        val detail: String = ""
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.READER_STATUS
    }

    data class TransceiveReq(
        val timeoutMs: Int = ProtocolConstants.DEFAULT_TRANSCEIVE_TIMEOUT_MS,
        val command: ByteArray
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.TRANSCEIVE_REQ

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is TransceiveReq) return false
            return timeoutMs == other.timeoutMs && command.contentEquals(other.command)
        }

        override fun hashCode(): Int = 31 * timeoutMs + command.contentHashCode()
    }

    data class TransceiveResp(
        val status: TransceiveStatus,
        val response: ByteArray = ByteArray(0)
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.TRANSCEIVE_RESP

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is TransceiveResp) return false
            return status == other.status && response.contentEquals(other.response)
        }

        override fun hashCode(): Int = 31 * status.hashCode() + response.contentHashCode()
    }

    data class DeviceStateChange(
        val batteryPercent: Int,
        val isScreenOn: Boolean,
        val isSleepModeActive: Boolean,
        val isFaceDown: Boolean
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.DEVICE_STATE
    }

    data class UsbPriorityHint(
        val usbAvailable: Boolean,
        val mode: UsbLinkMode,
        val port: Int = ProtocolConstants.DEFAULT_TCP_PORT
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.USB_PRIORITY_HINT
    }

    data class ErrorFrame(
        val errorCode: Int,
        val message: String
    ) : NfcMessage {
        override val msgType: MsgType = MsgType.ERROR_FRAME
    }
}

/**
 * Formats raw byte arrays into uppercase hex notation (e.g. "04:A1:7C:22").
 */
fun ByteArray.toHexString(separator: String = ":"): String =
    joinToString(separator) { byte -> "%02X".format(byte.toInt() and 0xFF) }

/**
 * Parses a hex string (with or without separators/spaces) into a [ByteArray].
 */
fun String.hexToByteArray(): ByteArray {
    val clean = replace(Regex("[^0-9A-Fa-f]"), "")
    require(clean.length % 2 == 0) { "Hex string must have even length" }
    return ByteArray(clean.length / 2) { i ->
        clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
}
