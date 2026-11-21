package com.nfcbridge.protocol

/**
 * CRC-16 CCITT (False) calculator matching NFC-Bridge Protocol v1 specification:
 * Polynomial: 0x1021, Initial value: 0xFFFF, No final XOR, No reflection.
 */
object Crc16 {

    private const val POLYNOMIAL = 0x1021
    private const val INITIAL_VALUE = 0xFFFF

    private val table: IntArray = IntArray(256) { index ->
        var crc = index shl 8
        repeat(8) {
            crc = if ((crc and 0x8000) != 0) {
                ((crc shl 1) xor POLYNOMIAL) and 0xFFFF
            } else {
                (crc shl 1) and 0xFFFF
            }
        }
        crc
    }

    /**
     * Computes CRC-16 CCITT over [data] in the range [[offset], [offset] + [length]).
     */
    fun compute(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        require(offset >= 0 && length >= 0 && offset + length <= data.size) {
            "Invalid slice: offset=$offset, length=$length, size=${data.size}"
        }
        var crc = INITIAL_VALUE
        val end = offset + length
        for (i in offset until end) {
            val byteValue = data[i].toInt() and 0xFF
            val tableIndex = ((crc ushr 8) xor byteValue) and 0xFF
            crc = ((crc shl 8) xor table[tableIndex]) and 0xFFFF
        }
        return crc
    }
}
