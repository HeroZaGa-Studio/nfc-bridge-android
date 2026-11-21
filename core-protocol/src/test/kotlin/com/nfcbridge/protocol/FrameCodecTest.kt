package com.nfcbridge.protocol

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FrameCodecTest {

    @Test
    fun roundTripAllMessageTypes() {
        val samples = listOf<NfcMessage>(
            NfcMessage.HelloSyn("8F4A-29C1-E07B", "Pixel 9 Pro", DeviceCapabilities.READER_MODE or DeviceCapabilities.USB_PRIORITY),
            NfcMessage.HelloAck("sess-001", "Master PC Race", accepted = true),
            NfcMessage.Heartbeat(timestampMs = 1_732_200_000_123L),
            NfcMessage.HeartbeatAck(echoTimestampMs = 1_732_200_000_123L),
            NfcMessage.Disconnect(reasonCode = 1, reason = "User requested"),
            NfcMessage.TagAttached(
                uid = byteArrayOf(0x04, 0xA1.toByte(), 0x7C, 0x22, 0x91.toByte(), 0x5E, 0x80.toByte()),
                techFlags = TechFlags.NFC_A or TechFlags.MIFARE_ULTRALIGHT,
                atqa = byteArrayOf(0x00, 0x44),
                sak = 0x00,
                historicalBytes = byteArrayOf(0x01, 0x02, 0x03)
            ),
            NfcMessage.TagDetached(uid = byteArrayOf(0x04, 0xA1.toByte(), 0x7C, 0x22)),
            NfcMessage.ReaderStatus(ReaderHardwareState.ACTIVE, "ReaderMode <5ms"),
            NfcMessage.TransceiveReq(timeoutMs = 750, command = byteArrayOf(0x30, 0x03)),
            NfcMessage.TransceiveResp(TransceiveStatus.OK, byteArrayOf(0xE1.toByte(), 0x10, 0x3E, 0x00)),
            NfcMessage.DeviceStateChange(batteryPercent = 84, isScreenOn = false, isSleepModeActive = true, isFaceDown = true),
            NfcMessage.UsbPriorityHint(usbAvailable = true, mode = UsbLinkMode.ADB_REVERSE, port = 45362),
            NfcMessage.ErrorFrame(errorCode = 400, message = "CRC corrupted")
        )

        samples.forEachIndexed { index, msg ->
            val encoded = FrameCodec.encode(msg, sequenceId = index + 1)
            assertThat(encoded[0]).isEqualTo(ProtocolConstants.MAGIC_BYTE_0)
            assertThat(encoded[1]).isEqualTo(ProtocolConstants.MAGIC_BYTE_1)
            assertThat(encoded[2]).isEqualTo(ProtocolConstants.PROTOCOL_VERSION_V1)

            val decoded = FrameCodec.decode(encoded).getOrThrow()
            assertThat(decoded.sequenceId).isEqualTo(index + 1)
            assertThat(decoded.message).isEqualTo(msg)
        }
    }

    @Test
    fun corruptedCrcIsRejected() {
        val frame = FrameCodec.encode(NfcMessage.Heartbeat(42L), sequenceId = 9)
        frame[frame.lastIndex] = (frame.last().toInt() xor 0xFF).toByte()

        val result = FrameCodec.decode(frame)
        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(FrameDecodeException.CrcMismatch::class.java)
    }

    @Test
    fun streamDecoderHandlesFragmentationAndNoise() {
        val decoder = StreamFrameDecoder()
        val f1 = FrameCodec.encode(NfcMessage.TransceiveReq(1000, byteArrayOf(0x30, 0x00)), sequenceId = 10)
        val f2 = FrameCodec.encode(NfcMessage.Heartbeat(9999L), sequenceId = 11)
        val stream = byteArrayOf(0x00, 0xFF.toByte(), 0x12) + f1 + f2

        val extracted = mutableListOf<ProtocolFrame>()
        for (i in stream.indices step 3) {
            val end = minOf(i + 3, stream.size)
            extracted += decoder.feed(stream.copyOfRange(i, end))
        }

        assertThat(extracted).hasSize(2)
        assertThat(extracted[0].sequenceId).isEqualTo(10)
        assertThat(extracted[1].sequenceId).isEqualTo(11)
    }

    @Test
    fun pairingQrUriRoundTrip() {
        val payload = PairingQrPayload(
            host = "192.168.1.50",
            port = 45362,
            computerUuid = "8F4A-29C1-E07B",
            computerName = "Master PC Race",
            certFingerprint = "ABCDEF123456"
        )
        val uri = SecurityPinning.buildQrUri(payload)
        val parsed = SecurityPinning.parseQrUri(uri).getOrThrow()
        assertThat(parsed).isEqualTo(payload)
    }
}
