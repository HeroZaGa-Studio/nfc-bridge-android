package com.nfcbridge.bridge.nfc

import android.nfc.Tag
import com.nfcbridge.protocol.model.TagInfo

/**
 * Eventos emitidos por el gestor de lectura de hardware NFC.
 */
sealed interface NfcTagEvent {
    data class Attached(val tag: Tag, val tagInfo: TagInfo) : NfcTagEvent
    data object Detached : NfcTagEvent
    data class Error(val throwable: Throwable) : NfcTagEvent
}

/**
 * Resultado de una operación transceive cruda con la tarjeta.
 */
sealed interface TransceiveResult {
    data class Success(val response: ByteArray) : TransceiveResult
    data object Timeout : TransceiveResult
    data object TagLost : TransceiveResult
    data class Failure(val message: String) : TransceiveResult
}
