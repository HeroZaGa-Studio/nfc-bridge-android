package com.nfcbridge.protocol

import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.model.MessageType
import com.nfcbridge.protocol.model.NfcBridgeFrame
import com.nfcbridge.protocol.model.SyncDataCodec
import com.nfcbridge.protocol.model.SyncDataKind
import com.nfcbridge.protocol.model.SyncDataPacket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SyncDataCodecTest {

    @Test
    fun `sync data packet roundtrips inside protocol frame`() {
        val original = SyncDataPacket(
            kind = SyncDataKind.BIN_DUMP,
            itemName = "amiibo_backup.bin",
            timestampMs = 1795800000123L,
            body = byteArrayOf(0x04, 0x1A, 0x2B, 0x3C, 0x4D)
        )
        val payload = SyncDataCodec.encode(original)
        val frame = NfcBridgeFrame(
            type = MessageType.SYNC_DATA,
            sequenceId = 42,
            payload = payload
        )
        val wire = FrameCodec.encode(frame)
        val decodedFrame = FrameCodec.decode(wire)
        assertNotNull(decodedFrame)
        assertEquals(MessageType.SYNC_DATA, decodedFrame!!.type)

        val decodedPacket = SyncDataCodec.decode(decodedFrame.payload)
        assertEquals(original, decodedPacket)
    }
}
