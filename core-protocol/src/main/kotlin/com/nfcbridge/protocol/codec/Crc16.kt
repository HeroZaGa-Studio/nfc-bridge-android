package com.nfcbridge.protocol.codec

/**
 * Utilidad de cálculo y validación de CRC-16 CCITT (Polinomio 0x1021, Init 0xFFFF).
 */
object Crc16 {
    private const val POLYNOMIAL = 0x1021
    private const val INITIAL_VALUE = 0xFFFF

    private val table = IntArray(256) { i ->
        var temp = i shl 8
        for (j in 0 until 8) {
            temp = if ((temp and 0x8000) != 0) {
                ((temp shl 1) xor POLYNOMIAL) and 0xFFFF
            } else {
                (temp shl 1) and 0xFFFF
            }
        }
        temp
    }

    /**
     * Calcula el checksum CRC-16 para un arreglo de bytes con offset y longitud.
     */
    fun compute(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size): Short {
        var crc = INITIAL_VALUE
        val end = offset + length
        for (i in offset until end) {
            val byteVal = bytes[i].toInt() and 0xFF
            val tableIndex = ((crc ushr 8) xor byteVal) and 0xFF
            crc = (table[tableIndex] xor ((crc shl 8) and 0xFFFF)) and 0xFFFF
        }
        return crc.toShort()
    }
}
