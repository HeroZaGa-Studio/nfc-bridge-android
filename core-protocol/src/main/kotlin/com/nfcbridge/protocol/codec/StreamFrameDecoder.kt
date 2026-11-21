package com.nfcbridge.protocol.codec

import com.nfcbridge.protocol.model.FrameConstants
import com.nfcbridge.protocol.model.NfcBridgeFrame
import java.io.ByteArrayOutputStream

/**
 * Decodificador de flujo continuo orientado a sockets TCP y canales de bytes.
 * Maneja fragmentación de paquetes, concatenación y resincronización ante bytes corruptos.
 */
class StreamFrameDecoder {
    private val buffer = ByteArrayOutputStream()

    /**
     * Alimenta el decodificador con bytes recién leídos del socket y retorna
     * la lista de tramas completas y validadas que se hayan acumulado.
     */
    @Synchronized
    fun feed(incoming: ByteArray, offset: Int = 0, length: Int = incoming.size): List<NfcBridgeFrame> {
        buffer.write(incoming, offset, length)
        val frames = mutableListOf<NfcBridgeFrame>()

        var currentBytes = buffer.toByteArray()
        var readIndex = 0

        while (true) {
            val available = currentBytes.size - readIndex
            if (available < FrameConstants.HEADER_SIZE) {
                break
            }

            // Buscar Magic Bytes (0x4E, 0x42)
            if (currentBytes[readIndex] != FrameConstants.MAGIC_BYTE_0 ||
                currentBytes[readIndex + 1] != FrameConstants.MAGIC_BYTE_1
            ) {
                readIndex++ // Resincronizar byte por byte
                continue
            }

            // Leer longitud del payload desde el header
            val payloadLen = ((currentBytes[readIndex + 6].toInt() and 0xFF) shl 8) or
                    (currentBytes[readIndex + 7].toInt() and 0xFF)

            val totalFrameSize = FrameConstants.HEADER_SIZE + payloadLen + FrameConstants.CRC_SIZE

            if (available < totalFrameSize) {
                // Aún no llega la trama completa, esperar más datos del socket
                break
            }

            // Intentar decodificar y validar CRC
            val decodedFrame = FrameCodec.decode(currentBytes, readIndex, totalFrameSize)
            if (decodedFrame != null) {
                frames.add(decodedFrame)
                readIndex += totalFrameSize
            } else {
                // CRC o trama inválida, saltar el magic byte erróneo y continuar buscando
                readIndex++
            }
        }

        // Conservar únicamente los bytes no consumidos en el buffer interno
        buffer.reset()
        if (readIndex < currentBytes.size) {
            buffer.write(currentBytes, readIndex, currentBytes.size - readIndex)
        }

        return frames
    }

    /**
     * Limpia el buffer interno ante desconexiones.
     */
    @Synchronized
    fun reset() {
        buffer.reset()
    }
}
