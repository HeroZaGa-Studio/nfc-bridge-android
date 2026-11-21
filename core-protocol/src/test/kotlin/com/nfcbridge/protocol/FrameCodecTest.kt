package com.nfcbridge.protocol

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.codec.StreamFrameDecoder
import com.nfcbridge.protocol.model.MessageType
import com.nfcbridge.protocol.model.NfcBridgeFrame
import com.nfcbridge.protocol.model.TagInfo
import com.nfcbridge.protocol.model.TechnologyFlags
import com.nfcbridge.protocol.model.TransceiveStatus
import org.junit.Test

class FrameCodecTest {

    @Test
    fun `encode and decode HELLO_SYN without payload`() {
        val original = NfcBridgeFrame(
            type = MessageType.HELLO_SYN,
            sequenceId = 1,
            payload = ByteArray(0)
        )

        val encoded = FrameCodec.encode(original)
        assertThat(encoded.size).isEqualTo(10) // 8 header + 0 payload + 2 CRC

        val decoded = FrameCodec.decode(encoded)
        assertThat(decoded).isNotNull()
        assertThat(decoded!!.type).isEqualTo(MessageType.HELLO_SYN)
        assertThat(decoded.sequenceId).isEqualTo(1)
        assertThat(decoded.payload).isEmpty()
    }

    @Test
    fun `encode and decode TAG_ATTACHED with custom TagInfo payload`() {
        val tagInfo = TagInfo(
            uid = byteArrayOf(0x04.toByte(), 0xA1.toByte(), 0xB2.toByte(), 0xC3.toByte()),
            technologyMask = (TechnologyFlags.NFC_A.toInt() or TechnologyFlags.MIFARE_ULTRALIGHT.toInt()).toShort(),
            atqa = 0x0044.toShort(),
            sak = 0x00.toByte()
        )

        val payload = FrameCodec.encodeTagAttachedPayload(tagInfo)
        val frame = NfcBridgeFrame(
            type = MessageType.TAG_ATTACHED,
            sequenceId = 42,
            payload = payload
        )

        val encoded = FrameCodec.encode(frame)
        val decoded = FrameCodec.decode(encoded)

        assertThat(decoded).isNotNull()
        assertThat(decoded!!.type).isEqualTo(MessageType.TAG_ATTACHED)
        assertThat(decoded.sequenceId).isEqualTo(42)

        val decodedTag = FrameCodec.decodeTagAttachedPayload(decoded.payload)
        assertThat(decodedTag).isNotNull()
        assertThat(decodedTag!!.uid).isEqualTo(tagInfo.uid)
        assertThat(decodedTag.technologyMask).isEqualTo(tagInfo.technologyMask)
        assertThat(decodedTag.isNfcA).isTrue()
        assertThat(decodedTag.isMifareUltralight).isTrue()
        assertThat(decodedTag.uidToHex()).isEqualTo("04A1B2C3")
    }

    @Test
    fun `decode returns null when CRC is corrupted`() {
        val frame = NfcBridgeFrame(
            type = MessageType.HEARTBEAT,
            sequenceId = 5,
            payload = byteArrayOf(0x01, 0x02)
        )

        val encoded = FrameCodec.encode(frame)
        // Corromper el último byte del CRC
        encoded[encoded.size - 1] = (encoded[encoded.size - 1] + 1).toByte()

        val decoded = FrameCodec.decode(encoded)
        assertThat(decoded).isNull()
    }

    @Test
    fun `StreamFrameDecoder handles concatenated and fragmented frames`() {
        val decoder = StreamFrameDecoder()

        val frame1 = NfcBridgeFrame(type = MessageType.HEARTBEAT, sequenceId = 1)
        val frame2 = NfcBridgeFrame(type = MessageType.HEARTBEAT_ACK, sequenceId = 2)

        val bytes1 = FrameCodec.encode(frame1)
        val bytes2 = FrameCodec.encode(frame2)
        val concatenated = bytes1 + bytes2

        // Alimentar en 3 fragmentos desiguales
        val part1 = concatenated.copyOfRange(0, 5)
        val part2 = concatenated.copyOfRange(5, 15)
        val part3 = concatenated.copyOfRange(15, concatenated.size)

        val res1 = decoder.feed(part1)
        assertThat(res1).isEmpty() // Aún no hay trama completa

        val res2 = decoder.feed(part2)
        assertThat(res2).hasSize(1)
        assertThat(res2[0].type).isEqualTo(MessageType.HEARTBEAT)

        val res3 = decoder.feed(part3)
        assertThat(res3).hasSize(1)
        assertThat(res3[0].type).isEqualTo(MessageType.HEARTBEAT_ACK)
    }

    @Test
    fun `encode and decode TRANSCEIVE_REQ and TRANSCEIVE_RESP`() {
        val command = byteArrayOf(0x30.toByte(), 0x04.toByte()) // READ page 4
        val timeout = 500

        // Armar payload request
        val buffer = java.nio.ByteBuffer.allocate(2 + command.size).order(java.nio.ByteOrder.BIG_ENDIAN)
        buffer.putShort(timeout.toShort())
        buffer.put(command)

        val reqPayload = buffer.array()
        val parsedReq = FrameCodec.decodeTransceiveRequestPayload(reqPayload)
        assertThat(parsedReq).isNotNull()
        assertThat(parsedReq!!.first).isEqualTo(500)
        assertThat(parsedReq.second).isEqualTo(command)

        // Respuesta
        val rawTagResponse = byteArrayOf(0x11, 0x22, 0x33, 0x44)
        val respPayload = FrameCodec.encodeTransceiveResponsePayload(TransceiveStatus.SUCCESS, rawTagResponse)
        val respStatus = TransceiveStatus.fromCode(respPayload[0])
        val respData = respPayload.copyOfRange(1, respPayload.size)

        assertThat(respStatus).isEqualTo(TransceiveStatus.SUCCESS)
        assertThat(respData).isEqualTo(rawTagResponse)
    }
}
