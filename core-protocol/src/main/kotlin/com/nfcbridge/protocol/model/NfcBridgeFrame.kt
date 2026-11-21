package com.nfcbridge.protocol.model

/**
 * Trama inmutable del protocolo NFC-Bridge v1.
 */
data class NfcBridgeFrame(
    val version: Byte = FrameConstants.PROTOCOL_VERSION,
    val type: MessageType,
    val sequenceId: Short,
    val payload: ByteArray = ByteArray(0)
) {
    init {
        require(payload.size <= FrameConstants.MAX_PAYLOAD_SIZE) {
            "El tamaño del payload (${payload.size}) supera el límite de ${FrameConstants.MAX_PAYLOAD_SIZE} bytes."
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NfcBridgeFrame) return false
        return version == other.version &&
                type == other.type &&
                sequenceId == other.sequenceId &&
                payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = version.toInt()
        result = 31 * result + type.hashCode()
        result = 31 * result + sequenceId
        result = 31 * result + payload.contentHashCode()
        return result
    }
}
