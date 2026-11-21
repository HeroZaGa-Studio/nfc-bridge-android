package com.nfcbridge.protocol

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Errors raised while decoding binary protocol frames.
 */
sealed class FrameDecodeException(message: String) : Exception(message) {
    class FrameTooShort(actual: Int) : FrameDecodeException("Frame too short: $actual bytes")
    class InvalidMagic(b0: Byte, b1: Byte) : FrameDecodeException("Invalid magic: 0x%02X 0x%02X".format(b0, b1))
    class UnsupportedVersion(version: Byte) : FrameDecodeException("Unsupported protocol version: $version")
    class UnknownMsgType(code: Byte) : FrameDecodeException("Unknown message type: 0x%02X".format(code))
    class PayloadLengthMismatch(expected: Int, actual: Int) :
        FrameDecodeException("Payload length mismatch: expected=$expected, actual=$actual")
    class CrcMismatch(expected: Int, computed: Int) :
        FrameDecodeException("CRC-16 mismatch: expected=0x%04X, computed=0x%04X".format(expected, computed))
    class MalformedPayload(detail: String) : FrameDecodeException("Malformed payload: $detail")
}

/**
 * Binary serializer and deserializer for NFC-Bridge Protocol v1:
 * `[Magic: 2B][Ver: 1B][MsgType: 1B][Seq: 2B][Len: 2B][Payload: NB][CRC16: 2B]`
 */
object FrameCodec {

    /**
     * Encodes [message] with [sequenceId] into a complete binary protocol frame with CRC-16 CCITT.
     */
    fun encode(message: NfcMessage, sequenceId: Int): ByteArray {
        val payload = encodePayload(message)
        require(payload.size <= ProtocolConstants.MAX_PAYLOAD_SIZE) {
            "Payload exceeds maximum protocol size: ${payload.size}"
        }
        val seq = sequenceId and 0xFFFF
        val totalSize = ProtocolConstants.FRAME_OVERHEAD + payload.size
        val frame = ByteArray(totalSize)

        frame[0] = ProtocolConstants.MAGIC_BYTE_0
        frame[1] = ProtocolConstants.MAGIC_BYTE_1
        frame[2] = ProtocolConstants.PROTOCOL_VERSION_V1
        frame[3] = message.msgType.code
        frame[4] = ((seq ushr 8) and 0xFF).toByte()
        frame[5] = (seq and 0xFF).toByte()
        frame[6] = ((payload.size ushr 8) and 0xFF).toByte()
        frame[7] = (payload.size and 0xFF).toByte()

        if (payload.isNotEmpty()) {
            payload.copyInto(frame, destinationOffset = ProtocolConstants.HEADER_SIZE)
        }

        val crcOffset = ProtocolConstants.HEADER_SIZE + payload.size
        val crc = Crc16.compute(frame, offset = 0, length = crcOffset)
        frame[crcOffset] = ((crc ushr 8) and 0xFF).toByte()
        frame[crcOffset + 1] = (crc and 0xFF).toByte()

        return frame
    }

    /**
     * Decodes a complete binary frame into a [ProtocolFrame], validating magic, version, length, and CRC-16.
     */
    fun decode(frameBytes: ByteArray): Result<ProtocolFrame> {
        if (frameBytes.size < ProtocolConstants.FRAME_OVERHEAD) {
            return Result.failure(FrameDecodeException.FrameTooShort(frameBytes.size))
        }
        if (frameBytes[0] != ProtocolConstants.MAGIC_BYTE_0 || frameBytes[1] != ProtocolConstants.MAGIC_BYTE_1) {
            return Result.failure(FrameDecodeException.InvalidMagic(frameBytes[0], frameBytes[1]))
        }
        val version = frameBytes[2]
        if (version != ProtocolConstants.PROTOCOL_VERSION_V1) {
            return Result.failure(FrameDecodeException.UnsupportedVersion(version))
        }
        val msgType = MsgType.fromCode(frameBytes[3])
            ?: return Result.failure(FrameDecodeException.UnknownMsgType(frameBytes[3]))

        val sequenceId = ((frameBytes[4].toInt() and 0xFF) shl 8) or (frameBytes[5].toInt() and 0xFF)
        val payloadLength = ((frameBytes[6].toInt() and 0xFF) shl 8) or (frameBytes[7].toInt() and 0xFF)
        val expectedFrameSize = ProtocolConstants.FRAME_OVERHEAD + payloadLength

        if (frameBytes.size != expectedFrameSize) {
            return Result.failure(
                FrameDecodeException.PayloadLengthMismatch(
                    expected = payloadLength,
                    actual = frameBytes.size - ProtocolConstants.FRAME_OVERHEAD
                )
            )
        }

        val crcOffset = ProtocolConstants.HEADER_SIZE + payloadLength
        val expectedCrc = ((frameBytes[crcOffset].toInt() and 0xFF) shl 8) or
            (frameBytes[crcOffset + 1].toInt() and 0xFF)
        val computedCrc = Crc16.compute(frameBytes, offset = 0, length = crcOffset)
        if (expectedCrc != computedCrc) {
            return Result.failure(FrameDecodeException.CrcMismatch(expectedCrc, computedCrc))
        }

        val payload = frameBytes.copyOfRange(ProtocolConstants.HEADER_SIZE, crcOffset)
        return runCatching {
            val message = decodePayload(msgType, payload)
            ProtocolFrame(version = version, sequenceId = sequenceId, message = message)
        }
    }

    private fun encodePayload(message: NfcMessage): ByteArray {
        val out = ByteArrayOutputStream()
        when (message) {
            is NfcMessage.HelloSyn -> {
                writeLengthPrefixedString(out, message.deviceUuid)
                writeLengthPrefixedString(out, message.deviceName)
                writeUInt32(out, message.capabilitiesMask)
            }

            is NfcMessage.HelloAck -> {
                out.write(if (message.accepted) 1 else 0)
                writeLengthPrefixedString(out, message.sessionId)
                writeLengthPrefixedString(out, message.serverName)
            }

            is NfcMessage.Heartbeat -> {
                writeInt64(out, message.timestampMs)
            }

            is NfcMessage.HeartbeatAck -> {
                writeInt64(out, message.echoTimestampMs)
            }

            is NfcMessage.Disconnect -> {
                out.write(message.reasonCode and 0xFF)
                writeLengthPrefixedString(out, message.reason)
            }

            is NfcMessage.TagAttached -> {
                val uidLen = message.uid.size.coerceAtMost(255)
                out.write(uidLen)
                out.write(message.uid, 0, uidLen)
                writeUInt16(out, message.techFlags)
                val atqa = ByteArray(2)
                message.atqa.copyInto(atqa, endIndex = minOf(2, message.atqa.size))
                out.write(atqa)
                out.write(message.sak.toInt() and 0xFF)
                val histLen = message.historicalBytes.size.coerceAtMost(255)
                out.write(histLen)
                if (histLen > 0) {
                    out.write(message.historicalBytes, 0, histLen)
                }
            }

            is NfcMessage.TagDetached -> {
                val uidLen = message.uid.size.coerceAtMost(255)
                out.write(uidLen)
                if (uidLen > 0) {
                    out.write(message.uid, 0, uidLen)
                }
            }

            is NfcMessage.ReaderStatus -> {
                out.write(message.state.code.toInt() and 0xFF)
                writeLengthPrefixedString(out, message.detail)
            }

            is NfcMessage.TransceiveReq -> {
                writeUInt16(out, message.timeoutMs.coerceIn(0, 65535))
                out.write(message.command)
            }

            is NfcMessage.TransceiveResp -> {
                out.write(message.status.code.toInt() and 0xFF)
                out.write(message.response)
            }

            is NfcMessage.DeviceStateChange -> {
                out.write(message.batteryPercent.coerceIn(0, 100))
                var flags = 0
                if (message.isScreenOn) flags = flags or 0x01
                if (message.isSleepModeActive) flags = flags or 0x02
                if (message.isFaceDown) flags = flags or 0x04
                out.write(flags)
            }

            is NfcMessage.UsbPriorityHint -> {
                out.write(if (message.usbAvailable) 1 else 0)
                out.write(message.mode.code.toInt() and 0xFF)
                writeUInt16(out, message.port.coerceIn(0, 65535))
            }

            is NfcMessage.ErrorFrame -> {
                writeUInt16(out, message.errorCode and 0xFFFF)
                writeLengthPrefixedString(out, message.message)
            }
        }
        return out.toByteArray()
    }

    private fun decodePayload(msgType: MsgType, payload: ByteArray): NfcMessage {
        val buf = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)
        return when (msgType) {
            MsgType.HELLO_SYN -> {
                val uuid = readLengthPrefixedString(buf)
                val name = readLengthPrefixedString(buf)
                val caps = if (buf.remaining() >= 4) buf.int else 0
                NfcMessage.HelloSyn(deviceUuid = uuid, deviceName = name, capabilitiesMask = caps)
            }

            MsgType.HELLO_ACK -> {
                requireRemaining(buf, 1, "HELLO_ACK.accepted")
                val accepted = buf.get().toInt() != 0
                val sessionId = readLengthPrefixedString(buf)
                val serverName = readLengthPrefixedString(buf)
                NfcMessage.HelloAck(sessionId = sessionId, serverName = serverName, accepted = accepted)
            }

            MsgType.HEARTBEAT -> {
                requireRemaining(buf, 8, "HEARTBEAT.timestampMs")
                NfcMessage.Heartbeat(timestampMs = buf.long)
            }

            MsgType.HEARTBEAT_ACK -> {
                requireRemaining(buf, 8, "HEARTBEAT_ACK.echoTimestampMs")
                NfcMessage.HeartbeatAck(echoTimestampMs = buf.long)
            }

            MsgType.DISCONNECT -> {
                val code = if (buf.hasRemaining()) buf.get().toInt() and 0xFF else 0
                val reason = if (buf.hasRemaining()) readLengthPrefixedString(buf) else ""
                NfcMessage.Disconnect(reasonCode = code, reason = reason)
            }

            MsgType.TAG_ATTACHED -> {
                requireRemaining(buf, 1, "TAG_ATTACHED.uidLength")
                val uidLen = buf.get().toInt() and 0xFF
                requireRemaining(buf, uidLen + 6, "TAG_ATTACHED.body")
                val uid = ByteArray(uidLen)
                buf.get(uid)
                val techFlags = buf.short.toInt() and 0xFFFF
                val atqa = ByteArray(2)
                buf.get(atqa)
                val sak = buf.get()
                val histLen = buf.get().toInt() and 0xFF
                requireRemaining(buf, histLen, "TAG_ATTACHED.historicalBytes")
                val historical = ByteArray(histLen)
                if (histLen > 0) {
                    buf.get(historical)
                }
                NfcMessage.TagAttached(
                    uid = uid,
                    techFlags = techFlags,
                    atqa = atqa,
                    sak = sak,
                    historicalBytes = historical
                )
            }

            MsgType.TAG_DETACHED -> {
                val uid = if (buf.hasRemaining()) {
                    val uidLen = buf.get().toInt() and 0xFF
                    requireRemaining(buf, uidLen, "TAG_DETACHED.uid")
                    ByteArray(uidLen).also { buf.get(it) }
                } else {
                    ByteArray(0)
                }
                NfcMessage.TagDetached(uid = uid)
            }

            MsgType.READER_STATUS -> {
                requireRemaining(buf, 1, "READER_STATUS.state")
                val state = ReaderHardwareState.fromCode(buf.get())
                val detail = if (buf.hasRemaining()) readLengthPrefixedString(buf) else ""
                NfcMessage.ReaderStatus(state = state, detail = detail)
            }

            MsgType.TRANSCEIVE_REQ -> {
                requireRemaining(buf, 2, "TRANSCEIVE_REQ.timeoutMs")
                val timeoutMs = buf.short.toInt() and 0xFFFF
                val command = ByteArray(buf.remaining())
                buf.get(command)
                NfcMessage.TransceiveReq(timeoutMs = timeoutMs, command = command)
            }

            MsgType.TRANSCEIVE_RESP -> {
                requireRemaining(buf, 1, "TRANSCEIVE_RESP.status")
                val status = TransceiveStatus.fromCode(buf.get())
                val response = ByteArray(buf.remaining())
                buf.get(response)
                NfcMessage.TransceiveResp(status = status, response = response)
            }

            MsgType.DEVICE_STATE -> {
                requireRemaining(buf, 2, "DEVICE_STATE")
                val battery = buf.get().toInt() and 0xFF
                val flags = buf.get().toInt() and 0xFF
                NfcMessage.DeviceStateChange(
                    batteryPercent = battery,
                    isScreenOn = (flags and 0x01) != 0,
                    isSleepModeActive = (flags and 0x02) != 0,
                    isFaceDown = (flags and 0x04) != 0
                )
            }

            MsgType.USB_PRIORITY_HINT -> {
                requireRemaining(buf, 4, "USB_PRIORITY_HINT")
                val available = buf.get().toInt() != 0
                val mode = UsbLinkMode.fromCode(buf.get())
                val port = buf.short.toInt() and 0xFFFF
                NfcMessage.UsbPriorityHint(usbAvailable = available, mode = mode, port = port)
            }

            MsgType.ERROR_FRAME -> {
                requireRemaining(buf, 2, "ERROR_FRAME.code")
                val errorCode = buf.short.toInt() and 0xFFFF
                val msg = if (buf.hasRemaining()) readLengthPrefixedString(buf) else ""
                NfcMessage.ErrorFrame(errorCode = errorCode, message = msg)
            }
        }
    }

    private fun writeUInt16(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeUInt32(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeInt64(out: ByteArrayOutputStream, value: Long) {
        for (shift in 56 downTo 0 step 8) {
            out.write(((value ushr shift) and 0xFF).toInt())
        }
    }

    private fun writeLengthPrefixedString(out: ByteArrayOutputStream, value: String) {
        val bytes = value.encodeToByteArray()
        val len = bytes.size.coerceAtMost(65535)
        writeUInt16(out, len)
        if (len > 0) {
            out.write(bytes, 0, len)
        }
    }

    private fun readLengthPrefixedString(buf: ByteBuffer): String {
        requireRemaining(buf, 2, "string.length")
        val len = buf.short.toInt() and 0xFFFF
        requireRemaining(buf, len, "string.bytes")
        val bytes = ByteArray(len)
        buf.get(bytes)
        return bytes.decodeToString()
    }

    private fun requireRemaining(buf: ByteBuffer, needed: Int, field: String) {
        if (buf.remaining() < needed) {
            throw FrameDecodeException.MalformedPayload(
                "Need $needed bytes for $field, remaining=${buf.remaining()}"
            )
        }
    }
}

/**
 * Stateful streaming frame accumulator for TCP, RFCOMM SPP, and USB byte streams.
 * Resynchronizes automatically on magic bytes [0x4E, 0x42] and emits decoded [ProtocolFrame]s.
 */
class StreamFrameDecoder(
    private val maxBufferBytes: Int = 131_072
) {
    private var buffer = ByteArray(0)

    fun reset() {
        buffer = ByteArray(0)
    }

    /**
     * Appends [chunk] bytes from a transport stream and returns all complete valid frames.
     * Corrupted frames trigger [onError] and resynchronization continues automatically.
     */
    fun feed(
        chunk: ByteArray,
        length: Int = chunk.size,
        onError: ((Throwable) -> Unit)? = null
    ): List<ProtocolFrame> {
        if (length <= 0) return emptyList()
        val combined = ByteArray(buffer.size + length)
        buffer.copyInto(combined)
        chunk.copyInto(combined, destinationOffset = buffer.size, startIndex = 0, endIndex = length)
        buffer = if (combined.size > maxBufferBytes) {
            combined.copyOfRange(combined.size - maxBufferBytes, combined.size)
        } else {
            combined
        }

        val frames = mutableListOf<ProtocolFrame>()
        var cursor = 0

        while (cursor <= buffer.size - ProtocolConstants.FRAME_OVERHEAD) {
            // Find magic header 0x4E 0x42
            if (buffer[cursor] != ProtocolConstants.MAGIC_BYTE_0 ||
                buffer[cursor + 1] != ProtocolConstants.MAGIC_BYTE_1
            ) {
                cursor++
                continue
            }

            val payloadLen = ((buffer[cursor + 6].toInt() and 0xFF) shl 8) or
                (buffer[cursor + 7].toInt() and 0xFF)
            val frameLen = ProtocolConstants.FRAME_OVERHEAD + payloadLen

            // Wait for more bytes if frame is incomplete
            if (cursor + frameLen > buffer.size) {
                break
            }

            val candidate = buffer.copyOfRange(cursor, cursor + frameLen)
            val result = FrameCodec.decode(candidate)
            if (result.isSuccess) {
                frames += result.getOrThrow()
                cursor += frameLen
            } else {
                onError?.invoke(result.exceptionOrNull() ?: IllegalStateException("Decode error"))
                // Advance past first magic byte to resync on next valid header
                cursor += 1
            }
        }

        buffer = if (cursor > 0) {
            buffer.copyOfRange(cursor, buffer.size)
        } else {
            buffer
        }
        return frames
    }
}
