package com.nfcbridge.bridge

import com.nfcbridge.bridge.model.PcProfileRepository
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.nfc.NfcTagEvent
import com.nfcbridge.bridge.nfc.TransceiveResult
import com.nfcbridge.bridge.transport.BridgeTransport
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.bridge.transport.UsbBridgeTransport
import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.model.MessageType
import com.nfcbridge.protocol.model.NfcBridgeFrame
import com.nfcbridge.protocol.model.TransceiveStatus
import com.nfcbridge.ui.components.BridgeLedStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

/**
 * Estados del indicador visual semafórico LED según el diseño de Google Stitch.
 */
enum class LedStatus {
    GREEN,  // Conectado a la PC y listo para transcepcionar
    AMBER,  // Enlazando, reconectando o lector en pausa
    RED     // Desconectado o error de hardware
}

/**
 * Motor central del puente NFC (Fases L1 y L2).
 * Orquesta la captura de hardware NFC, la transcepción en tiempo real,
 * la selección de transportes múltiples y la prioridad USB bidireccional.
 */
class BridgeEngine(
    val nfcManager: NfcReaderManager,
    var transport: BridgeTransport,
    val profileRepository: PcProfileRepository = PcProfileRepository(),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    private val sequenceGenerator = AtomicInteger(1)

    private val _ledStatus = MutableStateFlow(LedStatus.RED)
    val ledStatus: StateFlow<LedStatus> = _ledStatus.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private var tagJob: Job? = null
    private var incomingFramesJob: Job? = null
    private var connectionJob: Job? = null

    fun start() {
        // 1. Observar estado de conexión
        connectionJob = scope.launch {
            transport.connectionState.collect { state ->
                when (state) {
                    is ConnectionState.Connected -> {
                        val status = if (_isPaused.value) LedStatus.AMBER else LedStatus.GREEN
                        _ledStatus.value = status
                        profileRepository.updateActiveStatus(
                            if (_isPaused.value) BridgeLedStatus.PAUSED else BridgeLedStatus.CONNECTED
                        )
                        sendHello()
                    }
                    is ConnectionState.Connecting -> {
                        _ledStatus.value = LedStatus.AMBER
                        profileRepository.updateActiveStatus(BridgeLedStatus.PAUSED)
                    }
                    is ConnectionState.Disconnected -> {
                        _ledStatus.value = LedStatus.RED
                        profileRepository.updateActiveStatus(BridgeLedStatus.DISCONNECTED)
                    }
                    is ConnectionState.Error -> {
                        _ledStatus.value = LedStatus.RED
                        profileRepository.updateActiveStatus(BridgeLedStatus.ERROR)
                    }
                }
            }
        }

        // 2. Observar eventos físicos del lector NFC
        tagJob = scope.launch {
            nfcManager.events.collect { event ->
                if (_isPaused.value) return@collect

                when (event) {
                    is NfcTagEvent.Attached -> {
                        val payload = FrameCodec.encodeTagAttachedPayload(event.tagInfo)
                        val frame = NfcBridgeFrame(
                            type = MessageType.TAG_ATTACHED,
                            sequenceId = nextSeq(),
                            payload = payload
                        )
                        transport.sendFrame(frame)
                    }
                    is NfcTagEvent.Detached -> {
                        val frame = NfcBridgeFrame(
                            type = MessageType.TAG_DETACHED,
                            sequenceId = nextSeq()
                        )
                        transport.sendFrame(frame)
                    }
                    is NfcTagEvent.Error -> {
                        // Manejo de error de hardware
                    }
                }
            }
        }

        // 3. Procesar órdenes entrantes desde la PC
        incomingFramesJob = scope.launch {
            transport.incomingFrames.collect { frame ->
                handleIncomingFrame(frame)
            }
        }
    }

    fun stop() {
        tagJob?.cancel()
        incomingFramesJob?.cancel()
        connectionJob?.cancel()
        scope.launch {
            transport.disconnect()
        }
    }

    fun setPaused(paused: Boolean) {
        _isPaused.value = paused
        if (transport.connectionState.value is ConnectionState.Connected) {
            _ledStatus.value = if (paused) LedStatus.AMBER else LedStatus.GREEN
            profileRepository.updateActiveStatus(
                if (paused) BridgeLedStatus.PAUSED else BridgeLedStatus.CONNECTED
            )
        }
    }

    /**
     * Desactiva el puente USB desde el móvil (Fase L2 / Prioridad USB).
     * Libera el cable USB para transferir archivos (MTP) y desbloquea el cambio a perfiles inalámbricos.
     */
    fun releaseUsbBridge() {
        scope.launch {
            if (transport is UsbBridgeTransport) {
                (transport as UsbBridgeTransport).releaseUsbBridge()
            } else {
                transport.disconnect()
            }
            profileRepository.setUsbPriority(false)
            profileRepository.updateActiveStatus(BridgeLedStatus.DISCONNECTED)
            _ledStatus.value = LedStatus.RED
        }
    }

    private suspend fun handleIncomingFrame(frame: NfcBridgeFrame) {
        when (frame.type) {
            MessageType.TRANSCEIVE_REQ -> {
                val req = FrameCodec.decodeTransceiveRequestPayload(frame.payload)
                if (req == null) {
                    sendTransceiveResponse(frame.sequenceId, TransceiveStatus.TRANSCEIVE_FAILED, ByteArray(0))
                    return
                }

                val (timeoutMs, commandData) = req
                val result = nfcManager.transceive(commandData, timeoutMs)

                when (result) {
                    is TransceiveResult.Success -> {
                        sendTransceiveResponse(frame.sequenceId, TransceiveStatus.SUCCESS, result.response)
                    }
                    is TransceiveResult.Timeout -> {
                        sendTransceiveResponse(frame.sequenceId, TransceiveStatus.TIMEOUT, ByteArray(0))
                    }
                    is TransceiveResult.TagLost -> {
                        sendTransceiveResponse(frame.sequenceId, TransceiveStatus.TAG_LOST, ByteArray(0))
                    }
                    is TransceiveResult.Failure -> {
                        sendTransceiveResponse(frame.sequenceId, TransceiveStatus.TRANSCEIVE_FAILED, ByteArray(0))
                    }
                }
            }
            MessageType.HEARTBEAT -> {
                // Responder con HEARTBEAT_ACK reflejando el mismo sequenceId
                val ack = NfcBridgeFrame(
                    type = MessageType.HEARTBEAT_ACK,
                    sequenceId = frame.sequenceId
                )
                transport.sendFrame(ack)
            }
            else -> {
                // Otros mensajes de control
            }
        }
    }

    private suspend fun sendHello() {
        val hello = NfcBridgeFrame(
            type = MessageType.HELLO_SYN,
            sequenceId = nextSeq()
        )
        transport.sendFrame(hello)
    }

    private suspend fun sendTransceiveResponse(seq: Short, status: TransceiveStatus, data: ByteArray) {
        val payload = FrameCodec.encodeTransceiveResponsePayload(status, data)
        val response = NfcBridgeFrame(
            type = MessageType.TRANSCEIVE_RESP,
            sequenceId = seq,
            payload = payload
        )
        transport.sendFrame(response)
    }

    private fun nextSeq(): Short = (sequenceGenerator.getAndIncrement() and 0x7FFF).toShort()
}
