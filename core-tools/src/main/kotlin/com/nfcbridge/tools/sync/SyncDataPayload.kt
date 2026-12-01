package com.nfcbridge.tools.sync

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/**
 * Tipos de paquete intercambiados mediante `MessageType.SYNC_DATA` (0x50)
 * entre `NFC Bridge Tools` Android y `NFC Bridge Tools` Desktop.
 */
enum class SyncDataKind(val wireId: Byte) {
    PROFILES_PUSH(0x01),
    PROFILES_PULL(0x02),
    BIN_DUMP(0x03),
    VAULT_SYNC(0x04),
    HCE_START(0x05),
    HCE_STOP(0x06),
    REMOTE_APPS_REQ(0x07),
    REMOTE_APPS_RESP(0x08),
    REMOTE_FILES_REQ(0x09),
    REMOTE_FILES_RESP(0x0A),
    REMOTE_CONTACTS_REQ(0x0B),
    REMOTE_CONTACTS_RESP(0x0C),
    REMOTE_APP_ICONS_CHUNK(0x0D);

    companion object {
        fun fromWireId(id: Byte): SyncDataKind =
            entries.firstOrNull { it.wireId == id } ?: PROFILES_PUSH
    }
}

data class SyncDataPacket(
    val kind: SyncDataKind,
    val itemName: String,
    val timestampMs: Long,
    val body: ByteArray
) {
    override fun equals(other: Any?): Boolean =
        other is SyncDataPacket &&
            kind == other.kind &&
            itemName == other.itemName &&
            timestampMs == other.timestampMs &&
            body.contentEquals(other.body)

    override fun hashCode(): Int {
        var r = kind.hashCode()
        r = 31 * r + itemName.hashCode()
        r = 31 * r + timestampMs.hashCode()
        r = 31 * r + body.contentHashCode()
        return r
    }
}

/**
 * Codec binario compacto para `SYNC_DATA` (0x50):
 * `[kind:1][timestampMs:8][nameLen:2][nameUtf8:N][body:M]`
 */
object SyncDataCodec {
    fun encode(packet: SyncDataPacket): ByteArray {
        val nameBytes = packet.itemName.toByteArray(StandardCharsets.UTF_8)
        require(nameBytes.size <= 0xFFFF) { "itemName exceeds 65535 bytes" }
        val out = ByteArrayOutputStream(11 + nameBytes.size + packet.body.size)
        out.write(packet.kind.wireId.toInt() and 0xFF)
        for (shift in 56 downTo 0 step 8) {
            out.write(((packet.timestampMs ushr shift) and 0xFF).toInt())
        }
        out.write((nameBytes.size ushr 8) and 0xFF)
        out.write(nameBytes.size and 0xFF)
        out.write(nameBytes)
        out.write(packet.body)
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray): SyncDataPacket? {
        if (bytes.size < 11) return null
        val kind = SyncDataKind.fromWireId(bytes[0])
        var ts = 0L
        for (i in 1..8) {
            ts = (ts shl 8) or (bytes[i].toLong() and 0xFFL)
        }
        val nameLen = ((bytes[9].toInt() and 0xFF) shl 8) or (bytes[10].toInt() and 0xFF)
        if (11 + nameLen > bytes.size) return null
        val name = String(bytes, 11, nameLen, StandardCharsets.UTF_8)
        val body = bytes.copyOfRange(11 + nameLen, bytes.size)
        return SyncDataPacket(
            kind = kind,
            itemName = name,
            timestampMs = ts,
            body = body
        )
    }
}
