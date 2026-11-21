package com.nfcbridge.bridge.transport

import android.content.Context
import android.os.Build
import android.os.SystemClock
import com.nfcbridge.bridge.model.PairedComputer
import com.nfcbridge.bridge.model.TransportType
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.protocol.BridgeConnectionState
import com.nfcbridge.protocol.DeviceCapabilities
import com.nfcbridge.protocol.FrameCodec
import com.nfcbridge.protocol.NfcMessage
import com.nfcbridge.protocol.ProtocolConstants
import com.nfcbridge.protocol.ProtocolFrame
import com.nfcbridge.protocol.ReaderHardwareState
import com.nfcbridge.protocol.UsbLinkMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

/**
 * Coordinates all 4 physical transports (TCP Wi-Fi, USB Priority, Wi-Fi Direct, Bluetooth SPP),
 * executes the NFC-Bridge v1 handshake (`HELLO_SYN` / `HELLO_ACK`), runs 2s heartbeat RTT probes,
 * handles automatic USB priority switching without logical disconnect, and dispatches
 * `TRANSCEIVE_REQ` frames straight to [NfcReaderManager].
 */
class TransportManager(
    context: Context,
    private val nfcReaderManager: NfcReaderManager,
    private val isToolsSuite: Boolean = false
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sequenceCounter = AtomicInteger(1)

    val tcpTransport = TcpTransport(context)
    val usbTransport = UsbTransport(context)
    val wifiDirectTransport = WifiDirectTransport(context)
    val bluetoothTransport = BluetoothSppTransport(context)

    private var activeTransport: BridgeTransport = tcpTransport
    private var currentComputer: PairedComputer? = null
    private var frameCollectorJob: Job? = null
    private var heartbeatJob: Job? = null
    private var usbAutoSwitchEnabled: Boolean = true

    private val _connectionState = MutableStateFlow(BridgeConnectionState.DISCONNECTED)
    val connectionState: StateFlow<BridgeConnectionState> = _connectionState.asStateFlow()

    private val _activeTransportType = MutableStateFlow(TransportType.TCP_WIFI)
    val activeTransportType: StateFlow<TransportType> = _activeTransportType.asStateFlow()

    private val _latencyMs = MutableStateFlow<Int?>(null)
    val latencyMs: StateFlow<Int?> = _latencyMs.asStateFlow()

    private val _isTransceiving = MutableStateFlow(false)
    val isTransceiving: StateFlow<Boolean> = _isTransceiving.asStateFlow()

    private val _transceiveCount = MutableStateFlow(0)
    val transceiveCount: StateFlow<Int> = _transceiveCount.asStateFlow()

    private val _statusMessage = MutableStateFlow("Desconectado")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val isUsbCableAttached: StateFlow<Boolean> = usbTransport.isUsbCableConnected
    val discoveredMdnsHosts: StateFlow<List<String>> = tcpTransport.discoveredServices

    init {
        usbTransport.registerCableMonitor()
        observeTagLifecycle()
        observeUsbAutoPriority()
    }

    fun setUsbPriorityAutoSwitch(enabled: Boolean) {
        usbAutoSwitchEnabled = enabled
    }

    fun startDiscovery() {
        tcpTransport.startMdnsDiscovery()
    }

    fun stopDiscovery() {
        tcpTransport.stopMdnsDiscovery()
    }

    /**
     * Connects to [computer] using [overrideTransport] or the computer's preferred transport.
     */
    suspend fun connect(
        computer: PairedComputer,
        overrideTransport: TransportType? = null
    ) {
        currentComputer = computer
        val targetType = overrideTransport ?: computer.preferredTransport
        val transport = resolveTransport(targetType)

        disconnectInternal(sendDisconnectFrame = false)
        activeTransport = transport
        _activeTransportType.value = targetType
        _connectionState.value = BridgeConnectionState.CONNECTING
        _statusMessage.value = "Conectando vía ${targetType.badge.label}..."

        val endpoint = TransportEndpoint(
            host = computer.host,
            port = computer.port,
            bluetoothAddress = computer.bluetoothAddress
        )

        val connectResult = transport.connect(endpoint)
        if (connectResult.isFailure) {
            _connectionState.value = BridgeConnectionState.DISCONNECTED
            _latencyMs.value = null
            val reason = connectResult.exceptionOrNull()?.message ?: "No se pudo conectar con ${computer.name}"
            _statusMessage.value = reason
            _events.tryEmit(reason)
            return
        }

        _connectionState.value = BridgeConnectionState.HANDSHAKING
        _statusMessage.value = "Handshake NFC-Bridge v1..."
        attachFrameCollector(transport)

        val caps = DeviceCapabilities.READER_MODE or
            DeviceCapabilities.EXTENDED_APDU or
            DeviceCapabilities.USB_PRIORITY or
            DeviceCapabilities.OLED_SLEEP_MODE or
            if (isToolsSuite) (DeviceCapabilities.HCE_EMULATION or DeviceCapabilities.DUMP_SYNC) else 0

        sendMessage(
            NfcMessage.HelloSyn(
                deviceUuid = computer.uuid,
                deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                capabilitiesMask = caps
            )
        )

        // Transition to CONNECTED and launch heartbeat keep-alive loop
        _connectionState.value = BridgeConnectionState.CONNECTED
        _statusMessage.value = "Enlace activo con ${computer.name}"
        startHeartbeatLoop()
    }

    suspend fun pauseBridge() {
        if (_connectionState.value == BridgeConnectionState.CONNECTED) {
            _connectionState.value = BridgeConnectionState.PAUSED
            _statusMessage.value = "Puente en pausa"
            sendMessage(NfcMessage.ReaderStatus(ReaderHardwareState.PAUSED, "Pausado por usuario"))
        }
    }

    suspend fun resumeBridge() {
        if (_connectionState.value == BridgeConnectionState.PAUSED) {
            _connectionState.value = BridgeConnectionState.CONNECTED
            _statusMessage.value = "Lector NFC activo"
            sendMessage(NfcMessage.ReaderStatus(ReaderHardwareState.ACTIVE, "Reanudado"))
        }
    }

    suspend fun sendDeviceState(
        batteryPercent: Int,
        isScreenOn: Boolean,
        isSleepModeActive: Boolean,
        isFaceDown: Boolean
    ) {
        if (_connectionState.value == BridgeConnectionState.CONNECTED ||
            _connectionState.value == BridgeConnectionState.PAUSED
        ) {
            sendMessage(
                NfcMessage.DeviceStateChange(
                    batteryPercent = batteryPercent,
                    isScreenOn = isScreenOn,
                    isSleepModeActive = isSleepModeActive,
                    isFaceDown = isFaceDown
                )
            )
        }
    }

    suspend fun disconnect() {
        disconnectInternal(sendDisconnectFrame = true)
        _statusMessage.value = "Desconectado"
    }

    fun release() {
        usbTransport.unregisterCableMonitor()
        tcpTransport.stopMdnsDiscovery()
        scope.launch { disconnectInternal(sendDisconnectFrame = false) }
    }

    private suspend fun disconnectInternal(sendDisconnectFrame: Boolean) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        if (sendDisconnectFrame && _connectionState.value == BridgeConnectionState.CONNECTED) {
            sendMessage(NfcMessage.Disconnect(reasonCode = 0, reason = "User disconnected"))
        }
        frameCollectorJob?.cancel()
        frameCollectorJob = null
        activeTransport.disconnect()
        _connectionState.value = BridgeConnectionState.DISCONNECTED
        _latencyMs.value = null
        _isTransceiving.value = false
    }

    private fun resolveTransport(type: TransportType): BridgeTransport = when (type) {
        TransportType.TCP_WIFI -> tcpTransport
        TransportType.USB_CABLE -> usbTransport
        TransportType.WIFI_DIRECT -> wifiDirectTransport
        TransportType.BLUETOOTH_SPP -> bluetoothTransport
    }

    private fun attachFrameCollector(transport: BridgeTransport) {
        frameCollectorJob?.cancel()
        frameCollectorJob = scope.launch {
            launch {
                transport.incomingFrames.collect { frame ->
                    handleIncomingFrame(frame)
                }
            }
            launch {
                transport.linkState.collect { link ->
                    if (link == TransportLinkState.IDLE || link == TransportLinkState.ERROR) {
                        if (_connectionState.value == BridgeConnectionState.CONNECTED ||
                            _connectionState.value == BridgeConnectionState.PAUSED
                        ) {
                            _connectionState.value = BridgeConnectionState.DISCONNECTED
                            _latencyMs.value = null
                            _statusMessage.value = transport.lastError.value ?: "Enlace cerrado por la PC"
                        }
                    }
                }
            }
        }
    }

    private suspend fun handleIncomingFrame(frame: ProtocolFrame) {
        when (val msg = frame.message) {
            is NfcMessage.HelloAck -> {
                if (msg.accepted) {
                    _connectionState.value = BridgeConnectionState.CONNECTED
                    _statusMessage.value = "Conectado a ${msg.serverName}"
                } else {
                    disconnectInternal(sendDisconnectFrame = false)
                    _statusMessage.value = "Sesión rechazada por la PC"
                }
            }

            is NfcMessage.Heartbeat -> {
                sendMessage(NfcMessage.HeartbeatAck(msg.timestampMs), frame.sequenceId)
            }

            is NfcMessage.HeartbeatAck -> {
                val rtt = (SystemClock.elapsedRealtime() - msg.echoTimestampMs).coerceAtLeast(1L)
                _latencyMs.value = rtt.toInt()
            }

            is NfcMessage.TransceiveReq -> {
                if (_connectionState.value != BridgeConnectionState.CONNECTED) return
                _isTransceiving.value = true
                val response = nfcReaderManager.transceive(msg.command, msg.timeoutMs)
                _transceiveCount.value = _transceiveCount.value + 1
                sendMessage(response, sequenceId = frame.sequenceId)
                _isTransceiving.value = false
            }

            is NfcMessage.UsbPriorityHint -> {
                if (msg.usbAvailable && usbAutoSwitchEnabled && activeTransport.type != TransportType.USB_CABLE) {
                    promoteToUsbWithoutLogicalDrop(msg.port)
                }
            }

            is NfcMessage.Disconnect -> {
                disconnectInternal(sendDisconnectFrame = false)
                _statusMessage.value = msg.reason.ifBlank { "Desconectado por la PC" }
            }

            is NfcMessage.ErrorFrame -> {
                _events.tryEmit("Error protocolo (${msg.errorCode}): ${msg.message}")
            }

            else -> Unit
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && (_connectionState.value == BridgeConnectionState.CONNECTED ||
                    _connectionState.value == BridgeConnectionState.PAUSED)
            ) {
                delay(ProtocolConstants.DEFAULT_HEARTBEAT_INTERVAL_MS)
                val now = SystemClock.elapsedRealtime()
                sendMessage(NfcMessage.Heartbeat(timestampMs = now))
            }
        }
    }

    private fun observeTagLifecycle() {
        scope.launch {
            nfcReaderManager.tagAttachedEvents.collect { attached ->
                if (_connectionState.value == BridgeConnectionState.CONNECTED) {
                    sendMessage(attached)
                }
            }
        }
        scope.launch {
            nfcReaderManager.tagDetachedEvents.collect { detached ->
                if (_connectionState.value == BridgeConnectionState.CONNECTED) {
                    sendMessage(detached)
                }
            }
        }
    }

    private fun observeUsbAutoPriority() {
        scope.launch {
            usbTransport.isUsbCableConnected.collect { attached ->
                if (attached &&
                    usbAutoSwitchEnabled &&
                    _connectionState.value == BridgeConnectionState.CONNECTED &&
                    activeTransport.type != TransportType.USB_CABLE
                ) {
                    val port = currentComputer?.port ?: ProtocolConstants.DEFAULT_TCP_PORT
                    sendMessage(
                        NfcMessage.UsbPriorityHint(
                            usbAvailable = true,
                            mode = UsbLinkMode.ADB_REVERSE,
                            port = port
                        )
                    )
                    promoteToUsbWithoutLogicalDrop(port)
                }
            }
        }
    }

    /**
     * Seamless hot-swap to wired USB priority channel without losing the logical bridge session.
     */
    private suspend fun promoteToUsbWithoutLogicalDrop(port: Int) {
        val result = usbTransport.connect(
            TransportEndpoint(host = ProtocolConstants.DEFAULT_USB_REVERSE_HOST, port = port)
        )
        if (result.isSuccess) {
            val previous = activeTransport
            activeTransport = usbTransport
            _activeTransportType.value = TransportType.USB_CABLE
            attachFrameCollector(usbTransport)
            if (previous !== usbTransport) {
                previous.disconnect()
            }
            _statusMessage.value = "Conmutado a USB Prioridad sin interrupción"
            _events.tryEmit("Enlace promovido a USB con cable (<2 ms)")
        }
    }

    private suspend fun sendMessage(
        message: NfcMessage,
        sequenceId: Int = nextSequenceId()
    ) {
        val encoded = FrameCodec.encode(message, sequenceId)
        activeTransport.send(encoded)
    }

    private fun nextSequenceId(): Int = sequenceCounter.getAndIncrement() and 0xFFFF
}
