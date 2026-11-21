package com.nfcbridge.protocol.model

/**
 * Banderas de tecnologías soportadas por la tarjeta en campo.
 */
object TechnologyFlags {
    const val NFC_A: Short = 1 shl 0
    const val NFC_B: Short = 1 shl 1
    const val ISO_DEP: Short = 1 shl 2
    const val NFC_F: Short = 1 shl 3
    const val NFC_V: Short = 1 shl 4
    const val MIFARE_CLASSIC: Short = 1 shl 5
    const val MIFARE_ULTRALIGHT: Short = 1 shl 6
    const val NDEF: Short = 1 shl 7
}

/**
 * Información completa de una etiqueta NFC detectada por el lector.
 */
data class TagInfo(
    val uid: ByteArray,
    val technologyMask: Short,
    val atqa: Short = 0,
    val sak: Byte = 0,
    val historicalBytes: ByteArray = ByteArray(0)
) {
    val isNfcA: Boolean get() = (technologyMask.toInt() and TechnologyFlags.NFC_A.toInt()) != 0
    val isIsoDep: Boolean get() = (technologyMask.toInt() and TechnologyFlags.ISO_DEP.toInt()) != 0
    val isMifareUltralight: Boolean get() = (technologyMask.toInt() and TechnologyFlags.MIFARE_ULTRALIGHT.toInt()) != 0

    fun uidToHex(): String = uid.joinToString("") { "%02X".format(it) }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TagInfo) return false
        return uid.contentEquals(other.uid) &&
                technologyMask == other.technologyMask &&
                atqa == other.atqa &&
                sak == other.sak &&
                historicalBytes.contentEquals(other.historicalBytes)
    }

    override fun hashCode(): Int {
        var result = uid.contentHashCode()
        result = 31 * result + technologyMask
        result = 31 * result + atqa
        result = 31 * result + sak
        result = 31 * result + historicalBytes.contentHashCode()
        return result
    }
}
