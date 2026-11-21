package com.nfcbridge.protocol.codec

import com.nfcbridge.protocol.model.FrameConstants
import com.nfcbridge.protocol.model.MessageType
import com.nfcbridge.protocol.model.NfcBridgeFrame
import com.nfcbridge.protocol.model.TagInfo
import com.nfcbridge.protocol.model.TransceiveStatus
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Serializador y deserializador de tramas y payloads para NFC-Bridge Protocol v1.
 */
object FrameCodec {

    /**
     * Codifica un [NfcBridgeFrame] a su representación binaria lista para transmitir.
     * Formato: [Magic: 2B][Version: 1B][Type: 1B][Seq: 2B][Length: 2B][Payload: NB][CRC: 2B]
     */
    fun encode(frame: NfcBridgeFrame): ByteArray {
        val payloadLen = frame.payload.size
        val totalSize = FrameConstants.HEADER_SIZE + payloadLen + FrameConstants.CRC_SIZE
        val buffer = ByteBuffer.allocate(totalSize).order(ByteOrder.BIG_ENDIAN)

        // Cabecera (8 bytes)
        buffer.put(FrameConstants.MAGIC_BYTE_0)
        buffer.put(FrameConstants.MAGIC_BYTE_1)
        buffer.put(frame.version)
        buffer.put(frame.type.code)
        buffer.putShort(frame.sequenceId)
        buffer.putShort(payloadLen.toShort())

        // Carga útil (N bytes)
        if (payloadLen > 0) {
            buffer.put(frame.payload)
        }

        // CRC-16 calculado sobre Header + Payload
        val dataBytes = buffer.array()
        val calculatedCrc = Crc16.compute(dataBytes, 0, FrameConstants.HEADER_SIZE + payloadLen)
        buffer.putShort(calculatedCrc)

        return buffer.array()
    }

    /**
     * Intenta decodificar una trama a partir de un arreglo de bytes exacto.
     * Retorna null si la longitud es insuficiente, los magic bytes no coinciden o el CRC es inválido.
     */
    fun decode(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size): NfcBridgeFrame? {
        if (length < FrameConstants.OVERHEAD_SIZE) return null

        val buffer = ByteBuffer.wrap(bytes, offset, length).order(ByteOrder.BIG_ENDIAN)

        // 1. Validar Magic Bytes
        val m0 = buffer.get()
        val m1 = buffer.get()
        if (m0 != FrameConstants.MAGIC_BYTE_0 || m1 != FrameConstants.MAGIC_BYTE_1) {
            return null
        }

        val version = buffer.get()
        val typeCode = buffer.get()
        val messageType = MessageType.fromCode(typeCode) ?: return null

        val sequenceId = buffer.short
        val payloadLen = buffer.short.toInt() and 0xFFFF

        // Validar que tengamos la trama completa
        val expectedTotal = FrameConstants.HEADER_SIZE + payloadLen + FrameConstants.CRC_SIZE
        if (length < expectedTotal) return null

        // 2. Validar CRC-16
        val dataLength = FrameConstants.HEADER_SIZE + payloadLen
        val expectedCrc = Crc16.compute(bytes, offset, dataLength)

        val crcOffset = offset + dataLength
        val actualCrc = ((bytes[crcOffset].toInt() and 0xFF) shl 8) or
                (bytes[crcOffset + 1].toInt() and 0xFF)

        if ((expectedCrc.toInt() and 0xFFFF) != actualCrc) {
            return null // CRC corrupto
        }

        // 3. Extraer Payload
        val payload = if (payloadLen > 0) {
            val payloadBytes = ByteArray(payloadLen)
            buffer.get(payloadBytes)
            payloadBytes
        } else {
            ByteArray(0)
        }

        return NfcBridgeFrame(
            version = version,
            type = messageType,
            sequenceId = sequenceId,
            payload = payload
        )
    }

    // =========================================================================
    // Helpers de serialización de payloads específicos
    // =========================================================================

    /**
     * Codifica el payload para TAG_ATTACHED (0x10).
     */
    fun encodeTagAttachedPayload(tagInfo: TagInfo): ByteArray {
        val uidLen = tagInfo.uid.size
        val histLen = tagInfo.historicalBytes.size
        // 1 (uidLen) + uidLen + 2 (techMask) + 2 (atqa) + 1 (sak) + 1 (histLen) + histLen
        val size = 1 + uidLen + 2 + 2 + 1 + 1 + histLen
        val buffer = ByteBuffer.allocate(size).order(ByteOrder.BIG_ENDIAN)

        buffer.put(uidLen.toByte())
        buffer.put(tagInfo.uid)
        buffer.putShort(tagInfo.technologyMask)
        buffer.putShort(tagInfo.atqa)
        buffer.put(tagInfo.sak)
        buffer.put(histLen.toByte())
        if (histLen > 0) {
            buffer.put(tagInfo.historicalBytes)
        }
        return buffer.array()
    }

    /**
     * Decodifica el payload de TAG_ATTACHED.
     */
    fun decodeTagAttachedPayload(payload: ByteArray): TagInfo? {
        if (payload.size < 7) return null
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)

        val uidLen = buffer.get().toInt() and 0xFF
        if (buffer.remaining() < uidLen + 6) return null
        val uid = ByteArray(uidLen)
        buffer.get(uid)

        val techMask = buffer.short
        val atqa = buffer.short
        val sak = buffer.get()

        val histLen = buffer.get().toInt() and 0xFF
        val historicalBytes = if (histLen > 0 && buffer.remaining() >= histLen) {
            val h = ByteArray(histLen)
            buffer.get(h)
            h
        } else {
            ByteArray(0)
        }

        return TagInfo(
            uid = uid,
            technologyMask = techMask,
            atqa = atqa,
            sak = sak,
            historicalBytes = historicalBytes
        )
    }

    /**
     * Codifica la respuesta TRANSCEIVE_RESP (0x21).
     */
    fun encodeTransceiveResponsePayload(status: TransceiveStatus, rawResponse: ByteArray): ByteArray {
        val buffer = ByteBuffer.allocate(1 + rawResponse.size)
        buffer.put(status.code)
        buffer.put(rawResponse)
        return buffer.array()
    }

    /**
     * Decodifica la petición TRANSCEIVE_REQ (0x20): [TimeoutMs: 2B][CommandData: NB]
     */
    fun decodeTransceiveRequestPayload(payload: ByteArray): Pair<Int, ByteArray>? {
        if (payload.size < 2) return null
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)
        val timeoutMs = buffer.short.toInt() and 0xFFFF
        val commandData = ByteArray(buffer.remaining())
        buffer.get(commandData)
        return Pair(timeoutMs, commandData)
    }
}
