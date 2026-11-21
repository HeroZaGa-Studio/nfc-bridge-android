package com.nfcbridge.protocol.model

/**
 * Constantes fundamentales del protocolo binario NFC-Bridge (v1).
 */
object FrameConstants {
    /** Magic bytes ASCII 'N', 'B' (0x4E, 0x42) */
    const val MAGIC_BYTE_0: Byte = 0x4E.toByte()
    const val MAGIC_BYTE_1: Byte = 0x42.toByte()

    /** Versión actual del protocolo */
    const val PROTOCOL_VERSION: Byte = 0x01.toByte()

    /** Tamaño fijo de la cabecera en bytes (Magic: 2, Ver: 1, Type: 1, Seq: 2, Length: 2) */
    const val HEADER_SIZE: Int = 8

    /** Tamaño del checksum CRC-16 al final de la trama */
    const val CRC_SIZE: Int = 2

    /** Sobrecarga fija de la trama (Header + CRC) */
    const val OVERHEAD_SIZE: Int = HEADER_SIZE + CRC_SIZE // 10 bytes

    /** Tamaño máximo permitido de payload (64 KB) */
    const val MAX_PAYLOAD_SIZE: Int = 65535
}
