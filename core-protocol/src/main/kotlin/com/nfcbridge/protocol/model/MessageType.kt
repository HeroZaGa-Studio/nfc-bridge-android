package com.nfcbridge.protocol.model

/**
 * Catálogo de tipos de mensaje (Opcodes) del protocolo NFC-Bridge.
 */
enum class MessageType(val code: Byte) {
    // Control de Conexión (0x01 - 0x0F)
    HELLO_SYN(0x01.toByte()),
    HELLO_ACK(0x02.toByte()),
    HEARTBEAT(0x03.toByte()),
    HEARTBEAT_ACK(0x04.toByte()),
    DISCONNECT(0x05.toByte()),

    // Eventos y Estados del Lector NFC (0x10 - 0x1F)
    TAG_ATTACHED(0x10.toByte()),
    TAG_DETACHED(0x11.toByte()),
    READER_STATUS(0x12.toByte()),

    // Transcepción de Datos APDU / Raw (0x20 - 0x2F)
    TRANSCEIVE_REQ(0x20.toByte()),
    TRANSCEIVE_RESP(0x21.toByte()),

    // Estado del Dispositivo y Prioridad (0x30 - 0x4F)
    DEVICE_STATE(0x30.toByte()),
    USB_PRIORITY_HINT(0x40.toByte()),
    SWITCH_TRANSPORT(0x41.toByte()),
    PROFILE_REVOKED(0x42.toByte()),

    // Sincronización Pro Tools <-> Tools (0x50 - 0x5F)
    SYNC_DATA(0x50.toByte()),

    // Errores Genéricos (0xF0 - 0xFF)
    ERROR_FRAME(0xFF.toByte());

    companion object {
        private val codeMap = entries.associateBy { it.code }

        fun fromCode(code: Byte): MessageType? = codeMap[code]
    }
}

/**
 * Códigos de estado devueltos en la respuesta TRANSCEIVE_RESP (0x21).
 */
enum class TransceiveStatus(val code: Byte) {
    SUCCESS(0x00.toByte()),
    TIMEOUT(0x01.toByte()),
    TRANSCEIVE_FAILED(0x02.toByte()),
    TAG_LOST(0x03.toByte()),
    UNSUPPORTED_TECHNOLOGY(0x04.toByte());

    companion object {
        private val codeMap = entries.associateBy { it.code }

        fun fromCode(code: Byte): TransceiveStatus = codeMap[code] ?: TRANSCEIVE_FAILED
    }
}
