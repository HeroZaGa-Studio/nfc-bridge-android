package com.nfcbridge.bridge

import com.nfcbridge.bridge.discovery.LanDiscoveryService
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.model.PcProfileRepository
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.nfc.NfcTagEvent
import com.nfcbridge.bridge.nfc.TransceiveResult
import com.nfcbridge.bridge.transport.BluetoothBridgeTransport
import com.nfcbridge.bridge.transport.BridgeTransport
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.bridge.transport.PairingTokenCodec
import com.nfcbridge.bridge.transport.RelayBridgeTransport
import com.nfcbridge.bridge.transport.TcpBridgeTransport
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.bridge.transport.UsbBridgeTransport
import com.nfcbridge.bridge.transport.WifiDirectBridgeTransport
import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.model.MessageType
import com.nfcbridge.protocol.model.NfcBridgeFrame
import com.nfcbridge.protocol.model.SyncDataCodec
import com.nfcbridge.protocol.model.SyncDataPacket
import com.nfcbridge.protocol.model.TransceiveStatus
import com.nfcbridge.ui.components.LedState
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Estados del indicador visual semafórico LED según el diseño de Google Stitch.
 */
enum class LedStatus {
    GREEN,  // Conectado a la PC y listo para transcepcionar
    AMBER,  // Enlazando, reconectando o lector en pausa
    RED     // Desconectado o error de hardware
}

enum class PauseReason(val wireName: String) {
    NONE("none"),
    MANUAL("manual"),
    MINIMIZED("minimized"),
    SCREEN_LOCKED("screen_locked"),
    NFC_DISABLED("nfc_disabled");

    companion object {
        fun fromWireName(value: String?): PauseReason =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) } ?: MANUAL
    }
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
    val context: android.content.Context? = null,
    val scope: CoroutineScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, t ->
            com.nfcbridge.ui.settings.NfcBridgeLog.logError("BridgeEngine", "Uncaught coroutine error", t)
        }
    ),
    val discoveryService: LanDiscoveryService = LanDiscoveryService(context, scope)
) {
    private val sequenceGenerator = AtomicInteger(1)
    private val connectionEpoch = AtomicLong(0L)

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _ledStatus = MutableStateFlow(LedStatus.RED)
    val ledStatus: StateFlow<LedStatus> = _ledStatus.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _pauseReason = MutableStateFlow(PauseReason.NONE)
    val pauseReason: StateFlow<PauseReason> = _pauseReason.asStateFlow()

    private val pauseLock = Any()
    private var manualPaused = false
    private val autoPauseReasons = LinkedHashSet<PauseReason>()

    private val _isTagPresent = MutableStateFlow(false)
    val isTagPresent: StateFlow<Boolean> = _isTagPresent.asStateFlow()

    private val _liveLatencyMs = MutableStateFlow<Long?>(null)
    val liveLatencyMs: StateFlow<Long?> = _liveLatencyMs.asStateFlow()

    val tcpTransport: TcpBridgeTransport by lazy {
        (transport as? TcpBridgeTransport) ?: TcpBridgeTransport(scope = scope)
    }

    val usbTransport: UsbBridgeTransport by lazy {
        (transport as? UsbBridgeTransport) ?: UsbBridgeTransport(scope = scope)
    }

    val bluetoothTransport: BluetoothBridgeTransport by lazy {
        (transport as? BluetoothBridgeTransport)
            ?: BluetoothBridgeTransport(context = context, scope = scope)
    }

    val wifiDirectTransport: WifiDirectBridgeTransport by lazy {
        (transport as? WifiDirectBridgeTransport)
            ?: WifiDirectBridgeTransport(context = context, scope = scope)
    }

    val relayTransport: RelayBridgeTransport by lazy {
        (transport as? RelayBridgeTransport)
            ?: RelayBridgeTransport(scope = scope)
    }

    @Volatile
    var usbUserOverrodeToWireless: Boolean = false

    private val _pairingRejectedEvent = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)
    val pairingRejectedEvent: kotlinx.coroutines.flow.SharedFlow<String> = _pairingRejectedEvent

    private val _usbAutoPriorityHint = kotlinx.coroutines.flow.MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val usbAutoPriorityHint: kotlinx.coroutines.flow.SharedFlow<Boolean> = _usbAutoPriorityHint

    private val _pendingSwitchRequest =
        MutableStateFlow<com.nfcbridge.bridge.transport.SwitchTransportDirective?>(null)
    val pendingSwitchRequest: StateFlow<com.nfcbridge.bridge.transport.SwitchTransportDirective?> =
        _pendingSwitchRequest.asStateFlow()

    private val _profileRevokedEvent = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)
    val profileRevokedEvent: kotlinx.coroutines.flow.SharedFlow<String> = _profileRevokedEvent

    data class InvalidPairingNotice(
        val profileId: String,
        val pcName: String,
        val reason: String,
        val transportType: TransportType? = null
    )

    private val invalidPairingLock = Any()
    private val invalidPairingQueue = ArrayDeque<InvalidPairingNotice>()
    private val _invalidPairingNotice = MutableStateFlow<InvalidPairingNotice?>(null)
    val invalidPairingNotice: StateFlow<InvalidPairingNotice?> = _invalidPairingNotice.asStateFlow()

    private val _verifyProfileRequest = kotlinx.coroutines.flow.MutableSharedFlow<PcProfile>(extraBufferCapacity = 4)
    val verifyProfileRequest: kotlinx.coroutines.flow.SharedFlow<PcProfile> = _verifyProfileRequest

    private fun enqueueInvalidNotice(notice: InvalidPairingNotice) {
        synchronized(invalidPairingLock) {
            val current = _invalidPairingNotice.value
            if (current == null) {
                _invalidPairingNotice.value = notice
                return
            }
            if (current.profileId != notice.profileId && invalidPairingQueue.none { it.profileId == notice.profileId }) {
                invalidPairingQueue.addLast(notice)
            }
        }
    }

    @Volatile
    var isReadOnlyMode: Boolean = false
    @Volatile
    var vibrateOnTag: Boolean = true
    @Volatile
    var soundConfirmation: Boolean = true
    @Volatile
    var autoAcceptSyncSwitch: Boolean = false
    @Volatile
    var isBridgeSuspendedForLocalTools: Boolean = false

    private val hapticHelper by lazy {
        context?.let { com.nfcbridge.bridge.sensor.HapticFeedbackHelper(it) }
    }

    private var tagJob: Job? = null
    private var incomingFramesJob: Job? = null
    private var connectionJob: Job? = null
    private var latencyJob: Job? = null

    @Volatile
    private var helloSentNs: Long = 0L

    @Volatile
    private var pendingPingSeq: Short? = null

    @Volatile
    private var pendingPingSentNs: Long = 0L

    @Volatile
    private var lastRemoteActivityNs: Long = 0L

    @Volatile
    private var cleanDisconnectRequested: Boolean = false

    @Volatile
    private var previousProfileBeforeSwitch: PcProfile? = null

    @Volatile
    private var wasConnectedBeforeSwitch: Boolean = false

    @Volatile
    private var internalSwitchRevertInProgress: Boolean = false

    fun ensureStarted() {
        if (connectionJob?.isActive != true || incomingFramesJob?.isActive != true || tagJob?.isActive != true) {
            start()
        }
    }

    /**
     * Cambia dinámicamente el transporte activo (TCP, USB AOA, Bluetooth, Wi-Fi Direct)
     * manteniendo el motor NFC y la sesión sincronizados.
     */
    suspend fun switchTransport(newTransport: BridgeTransport) {
        cleanDisconnectRequested = false
        if (transport !== newTransport) {
            _isTagPresent.value = false
            connectionJob?.cancel()
            incomingFramesJob?.cancel()
            transport.disconnect()
            transport = newTransport
            _connectionState.value = newTransport.connectionState.value
            start()
        } else {
            ensureStarted()
        }
    }

    fun connect(target: String, port: Int) {
        if (isBridgeSuspendedForLocalTools) {
            com.nfcbridge.ui.settings.NfcBridgeLog.log("BridgeEngine", "Blocked connect($target:$port) while Sync is disabled")
            return
        }
        cleanDisconnectRequested = false
        ensureStarted()
        scope.launch {
            transport.connect(target, port)
        }
    }

    fun connectToProfile(profile: PcProfile, moveToTop: Boolean = true) {
        if (isBridgeSuspendedForLocalTools) {
            com.nfcbridge.ui.settings.NfcBridgeLog.log("BridgeEngine", "Blocked connectToProfile(${profile.name}) while Sync is disabled")
            return
        }
        val epoch = connectionEpoch.incrementAndGet()
        com.nfcbridge.ui.settings.NfcBridgeLog.log(
            "BridgeEngine",
            "connectToProfile name=${profile.name} transport=${profile.transportType.name} endpoint=${profile.lastUsedEndpoint}:${profile.lastPort}"
        )
        scope.launch {
            try {
                if (connectionEpoch.get() != epoch) return@launch
                if (!internalSwitchRevertInProgress) {
                    val curActive = profileRepository.activeProfile.value
                    if (curActive != null && curActive.id != profile.id && previousProfileBeforeSwitch == null) {
                        previousProfileBeforeSwitch = curActive
                        wasConnectedBeforeSwitch = (_connectionState.value is ConnectionState.Connected ||
                            _ledStatus.value == LedStatus.GREEN ||
                            _ledStatus.value == LedStatus.AMBER)
                    }
                }
                internalSwitchRevertInProgress = false
                if (profile.transportType != TransportType.USB) {
                    usbUserOverrodeToWireless = true
                }
                when (profile.transportType) {
                    TransportType.BLUETOOTH -> {
                        val existing = profileRepository.savedProfiles.value.find {
                            it.transportType == TransportType.BLUETOOTH &&
                                it.lastUsedEndpoint.equals(profile.lastUsedEndpoint, ignoreCase = true)
                        }
                        val targetProfile = if (existing != null) {
                            existing.copy(
                                name = if (existing.isCustomName) existing.name else profile.name,
                                tokenPin = PairingTokenCodec.mergeUpdating(existing.tokenPin, profile.tokenPin)
                            )
                        } else {
                            profile
                        }
                        switchTransport(bluetoothTransport)
                        if (connectionEpoch.get() != epoch) return@launch
                        profileRepository.addOrUpdateProfile(targetProfile, moveToTop = moveToTop)
                        profileRepository.selectProfile(targetProfile.id, moveToTop = moveToTop)
                        bluetoothTransport.connect(targetProfile.lastUsedEndpoint, 0)
                    }
                    TransportType.TCP -> {
                        val existing = profileRepository.savedProfiles.value.find {
                            it.transportType == TransportType.TCP &&
                                it.lastUsedEndpoint.equals(profile.lastUsedEndpoint, ignoreCase = true) &&
                                it.lastPort == profile.lastPort
                        }
                        val targetProfile = if (existing != null) {
                            existing.copy(
                                name = if (existing.isCustomName) existing.name else profile.name,
                                tokenPin = PairingTokenCodec.mergeUpdating(existing.tokenPin, profile.tokenPin)
                            )
                        } else {
                            profile
                        }
                        switchTransport(tcpTransport)
                        if (connectionEpoch.get() != epoch) return@launch
                        profileRepository.addOrUpdateProfile(targetProfile, moveToTop = moveToTop)
                        profileRepository.selectProfile(targetProfile.id, moveToTop = moveToTop)
                        val expectedCert = PairingTokenCodec.extractCertSha256(targetProfile.tokenPin)
                        tcpTransport.connectPinned(targetProfile.lastUsedEndpoint, targetProfile.lastPort, expectedCert) { fp ->
                            val cur = profileRepository.activeProfile.value?.tokenPin
                            profileRepository.updateActiveToken(PairingTokenCodec.withCertSha256(cur, fp))
                        }
                    }
                    TransportType.USB -> {
                        if (connectionEpoch.get() != epoch) return@launch
                        context?.let { connectUsbAoa(it) }
                    }
                    TransportType.WIFI_DIRECT -> {
                        val existing = profileRepository.savedProfiles.value.find {
                            it.transportType == TransportType.WIFI_DIRECT &&
                                ((it.tokenPin.isNotBlank() && it.tokenPin == profile.tokenPin) ||
                                    it.lastUsedEndpoint.equals(profile.lastUsedEndpoint, ignoreCase = true))
                        }
                        val targetProfile = if (existing != null) {
                            existing.copy(
                                name = if (existing.isCustomName) existing.name else profile.name,
                                lastUsedEndpoint = profile.lastUsedEndpoint,
                                lastPort = profile.lastPort,
                                tokenPin = PairingTokenCodec.mergeUpdating(existing.tokenPin, profile.tokenPin)
                            )
                        } else {
                            profile
                        }
                        switchTransport(wifiDirectTransport)
                        if (connectionEpoch.get() != epoch) return@launch
                        profileRepository.addOrUpdateProfile(targetProfile, moveToTop = moveToTop)
                        profileRepository.selectProfile(targetProfile.id, moveToTop = moveToTop)
                        wifiDirectTransport.connectProfile(targetProfile) { fp ->
                            val cur = profileRepository.activeProfile.value?.tokenPin
                            profileRepository.updateActiveToken(PairingTokenCodec.withCertSha256(cur, fp))
                        }
                    }
                    TransportType.RELAY -> {
                        val incomingChannel = PairingTokenCodec.parse(profile.tokenPin)["channel"]
                        val existing = profileRepository.savedProfiles.value.find { saved ->
                            saved.transportType == TransportType.RELAY &&
                                (saved.id == profile.id ||
                                    (!incomingChannel.isNullOrBlank() &&
                                        PairingTokenCodec.parse(saved.tokenPin)["channel"] == incomingChannel))
                        }
                        val targetProfile = if (existing != null) {
                            existing.copy(
                                name = if (existing.isCustomName) existing.name else profile.name,
                                lastUsedEndpoint = profile.lastUsedEndpoint,
                                tokenPin = PairingTokenCodec.mergeUpdating(existing.tokenPin, profile.tokenPin)
                            )
                        } else {
                            profile
                        }
                        switchTransport(relayTransport)
                        if (connectionEpoch.get() != epoch) return@launch
                        profileRepository.addOrUpdateProfile(targetProfile, moveToTop = moveToTop)
                        profileRepository.selectProfile(targetProfile.id, moveToTop = moveToTop)
                        relayTransport.connectProfile(targetProfile)
                    }
                }
            } catch (t: Throwable) {
                com.nfcbridge.ui.settings.NfcBridgeLog.logError("BridgeEngine", "connectToProfile failed", t)
                _connectionState.value = ConnectionState.Error(t.message ?: "Error al conectar perfil")
                _ledStatus.value = LedStatus.RED
                profileRepository.updateActiveStatus(LedState.DISCONNECTED)
                context?.let {
                    com.nfcbridge.bridge.service.BridgeForegroundService.handleDisconnectedEvent(it)
                    BridgeSessionHolder.requestTileUpdate(it)
                }
            }
        }
    }

    suspend fun connectUsbAoa(
        ctx: android.content.Context,
        accessory: android.hardware.usb.UsbAccessory? = null
    ): Boolean {
        if (isBridgeSuspendedForLocalTools) {
            com.nfcbridge.ui.settings.NfcBridgeLog.log("BridgeEngine", "Blocked connectUsbAoa while Sync is disabled")
            return false
        }
        usbUserOverrodeToWireless = false
        switchTransport(usbTransport)
        val ok = usbTransport.connectAccessory(ctx, accessory)
        if (ok) {
            profileRepository.setUsbPriority(true)
        }
        return ok
    }

    fun disconnect() {
        previousProfileBeforeSwitch = null
        wasConnectedBeforeSwitch = false
        finalizeCleanDisconnect(sendDisconnectFrame = true)
    }

    private fun finalizeCleanDisconnect(sendDisconnectFrame: Boolean) {
        val epoch = connectionEpoch.incrementAndGet()
        cleanDisconnectRequested = true
        resetPauseStateLocked()
        _isTagPresent.value = false
        context?.let {
            com.nfcbridge.bridge.service.BridgeForegroundService.handleDisconnectedEvent(it)
            BridgeSessionHolder.requestTileUpdate(it)
        }
        stopLatencyProbe()
        scope.launch {
            try {
                if (sendDisconnectFrame && transport.connectionState.value is ConnectionState.Connected) {
                    transport.sendFrame(
                        NfcBridgeFrame(
                            type = MessageType.DISCONNECT,
                            sequenceId = nextSeq(),
                            payload = """{"reason":"manual_disconnect"}""".toByteArray(Charsets.UTF_8)
                        )
                    )
                }
                if (connectionEpoch.get() == epoch) {
                    transport.disconnect()
                    _connectionState.value = ConnectionState.Disconnected
                    profileRepository.updateActiveStatus(LedState.DISCONNECTED)
                    _ledStatus.value = LedStatus.RED
                }
            } catch (_: Throwable) {}
        }
    }

    fun start() {
        stopLatencyProbe()
        tagJob?.cancel()
        incomingFramesJob?.cancel()
        connectionJob?.cancel()

        // 1. Observar estado de conexión
        connectionJob = scope.launch {
            transport.connectionState.collect { state ->
                _connectionState.value = state
                when (state) {
                    is ConnectionState.Connected -> {
                        com.nfcbridge.ui.settings.NfcBridgeLog.log("Transport", "Connected via ${transport.transportType.name}")
                        cleanDisconnectRequested = false
                        // El socket está abierto, pero esperamos HELLO_ACK para confirmar enlace 100%
                        _ledStatus.value = LedStatus.AMBER
                        profileRepository.updateActiveStatus(LedState.PAUSED)
                        sendHello()
                    }
                    is ConnectionState.Connecting -> {
                        com.nfcbridge.ui.settings.NfcBridgeLog.log("Transport", "Connecting via ${transport.transportType.name}")
                        cleanDisconnectRequested = false
                        _ledStatus.value = LedStatus.AMBER
                        profileRepository.updateActiveStatus(LedState.PAUSED)
                    }
                    is ConnectionState.Disconnected -> {
                        com.nfcbridge.ui.settings.NfcBridgeLog.log("Transport", "Disconnected (${transport.transportType.name})")
                        stopLatencyProbe()
                        cleanDisconnectRequested = false
                        resetPauseStateLocked()
                        _isTagPresent.value = false
                        _ledStatus.value = LedStatus.RED
                        profileRepository.updateActiveStatus(LedState.DISCONNECTED)
                        context?.let {
                            com.nfcbridge.bridge.service.BridgeForegroundService.handleDisconnectedEvent(it)
                            BridgeSessionHolder.requestTileUpdate(it)
                        }
                    }
                    is ConnectionState.Error -> {
                        com.nfcbridge.ui.settings.NfcBridgeLog.logError("Transport", "Connection error (${transport.transportType.name}): ${state.message}")
                        stopLatencyProbe()
                        _ledStatus.value = LedStatus.RED
                        profileRepository.updateActiveStatus(LedState.DISCONNECTED)
                        context?.let {
                            BridgeSessionHolder.requestTileUpdate(it)
                        }
                    }
                }
            }
        }

        // 2. Observar eventos físicos del lector NFC
        tagJob = scope.launch {
            nfcManager.events.collect { event ->
                if (_isPaused.value || isBridgeSuspendedForLocalTools) return@collect

                when (event) {
                    is NfcTagEvent.Attached -> {
                        _isTagPresent.value = true
                        hapticHelper?.let { haptics ->
                            if (vibrateOnTag) haptics.performTagDetected()
                            if (soundConfirmation) haptics.playConfirmationSound()
                        }
                        val payload = FrameCodec.encodeTagAttachedPayload(event.tagInfo)
                        val frame = NfcBridgeFrame(
                            type = MessageType.TAG_ATTACHED,
                            sequenceId = nextSeq(),
                            payload = payload
                        )
                        transport.sendFrame(frame)
                    }
                    is NfcTagEvent.Detached -> {
                        _isTagPresent.value = false
                        val frame = NfcBridgeFrame(
                            type = MessageType.TAG_DETACHED,
                            sequenceId = nextSeq()
                        )
                        transport.sendFrame(frame)
                    }
                    is NfcTagEvent.Error -> {
                        _isTagPresent.value = false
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
        stopLatencyProbe()
        _isTagPresent.value = false
        tagJob?.cancel()
        incomingFramesJob?.cancel()
        connectionJob?.cancel()
        scope.launch {
            transport.disconnect()
        }
        context?.let { BridgeSessionHolder.requestTileUpdate(it) }
    }

    fun suspendForLocalTools(suspended: Boolean) {
        com.nfcbridge.ui.settings.NfcBridgeLog.log("BridgeEngine", "suspendForLocalTools suspended=$suspended")
        isBridgeSuspendedForLocalTools = suspended
        nfcManager.localDirectMode = suspended
        if (suspended) {
            _isTagPresent.value = false
            disconnect()
            context?.let {
                com.nfcbridge.bridge.service.BridgeForegroundService.stopService(it)
            }
        }
    }

    fun setPaused(paused: Boolean, notifyRemote: Boolean = true) {
        synchronized(pauseLock) {
            manualPaused = paused
        }
        applyEffectivePauseState(notifyRemote = notifyRemote)
    }

    fun setAutoPauseReason(reason: PauseReason, active: Boolean, notifyRemote: Boolean = true) {
        require(reason != PauseReason.NONE && reason != PauseReason.MANUAL)
        val changed = synchronized(pauseLock) {
            if (active) autoPauseReasons.add(reason) else autoPauseReasons.remove(reason)
        }
        if (changed) {
            applyEffectivePauseState(notifyRemote = notifyRemote)
        }
    }

    private fun resetPauseStateLocked() {
        synchronized(pauseLock) {
            manualPaused = false
            autoPauseReasons.clear()
        }
        _isPaused.value = false
        _pauseReason.value = PauseReason.NONE
    }

    private fun computeEffectivePauseReason(): PauseReason = synchronized(pauseLock) {
        when {
            autoPauseReasons.contains(PauseReason.NFC_DISABLED) -> PauseReason.NFC_DISABLED
            autoPauseReasons.contains(PauseReason.SCREEN_LOCKED) -> PauseReason.SCREEN_LOCKED
            autoPauseReasons.contains(PauseReason.MINIMIZED) -> PauseReason.MINIMIZED
            manualPaused -> PauseReason.MANUAL
            else -> PauseReason.NONE
        }
    }

    private fun applyEffectivePauseState(notifyRemote: Boolean = true) {
        val reason = computeEffectivePauseReason()
        val paused = reason != PauseReason.NONE
        val prevPaused = _isPaused.value
        val prevReason = _pauseReason.value
        _isPaused.value = paused
        _pauseReason.value = reason
        if (paused) {
            _isTagPresent.value = false
        }
        if (transport.connectionState.value is ConnectionState.Connected) {
            _ledStatus.value = if (paused) LedStatus.AMBER else LedStatus.GREEN
            profileRepository.updateActiveStatus(
                if (paused) LedState.PAUSED else LedState.CONNECTED
            )
            context?.let {
                com.nfcbridge.bridge.service.BridgeForegroundService.syncPauseStateIfRunning(it, paused, reason)
                BridgeSessionHolder.requestTileUpdate(it)
            }
            if (notifyRemote && (prevPaused != paused || prevReason != reason)) {
                sendDeviceStateFrame(paused, reason)
            }
        }
    }

    private fun sendDeviceStateFrame(paused: Boolean, reason: PauseReason) {
        scope.launch {
            transport.sendFrame(
                NfcBridgeFrame(
                    type = MessageType.DEVICE_STATE,
                    sequenceId = nextSeq(),
                    payload = """{"paused":$paused,"reason":"${reason.wireName}"}""".toByteArray(Charsets.UTF_8)
                )
            )
        }
    }

    /**
     * Envía un paquete [SyncDataPacket] (`MessageType.SYNC_DATA`, 0x50) hacia
     * `NFC Bridge Tools` Desktop cuando Sync está conectado a una PC.
     */
    fun sendSyncDataPacket(packet: SyncDataPacket): Boolean {
        if (transport.connectionState.value !is ConnectionState.Connected) return false
        scope.launch {
            transport.sendFrame(
                NfcBridgeFrame(
                    type = MessageType.SYNC_DATA,
                    sequenceId = nextSeq(),
                    payload = SyncDataCodec.encode(packet)
                )
            )
        }
        return true
    }

    /**
     * Desactiva el puente USB desde el móvil (Fase L2 / Prioridad USB).
     * Libera el cable USB para transferir archivos (MTP) y desbloquea el cambio a perfiles inalámbricos.
     */
    fun releaseUsbBridge() {
        stopLatencyProbe()
        scope.launch {
            _isTagPresent.value = false
            if (transport is UsbBridgeTransport) {
                (transport as UsbBridgeTransport).releaseUsbBridge()
            } else {
                transport.disconnect()
            }
            profileRepository.setUsbPriority(false)
            profileRepository.updateActiveStatus(LedState.DISCONNECTED)
            _ledStatus.value = LedStatus.RED
        }
    }

    private suspend fun handleIncomingFrame(frame: NfcBridgeFrame) {
        lastRemoteActivityNs = System.nanoTime()
        when (frame.type) {
            MessageType.TRANSCEIVE_REQ -> {
                val req = FrameCodec.decodeTransceiveRequestPayload(frame.payload)
                if (req == null) {
                    sendTransceiveResponse(frame.sequenceId, TransceiveStatus.TRANSCEIVE_FAILED, ByteArray(0))
                    return
                }

                val (timeoutMs, commandData) = req

                // Si el Modo Solo Lectura está activo, bloqueamos comandos de escritura en tags físicos
                if (isReadOnlyMode && isWriteCommand(commandData)) {
                    sendTransceiveResponse(frame.sequenceId, TransceiveStatus.TRANSCEIVE_FAILED, byteArrayOf(0x69.toByte(), 0x82.toByte()))
                    return
                }

                val result = nfcManager.transceive(commandData, timeoutMs)

                when (result) {
                    is TransceiveResult.Success -> {
                        if (isWriteCommand(commandData)) {
                            hapticHelper?.let { haptics ->
                                if (vibrateOnTag) haptics.performTagDetected()
                                if (soundConfirmation) haptics.playConfirmationSound()
                            }
                        }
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
            MessageType.HELLO_ACK -> {
                if (helloSentNs > 0L) {
                    _liveLatencyMs.value = ((System.nanoTime() - helloSentNs) / 1_000_000L).coerceAtLeast(1L)
                }
                // Handshake bidireccional confirmado: extraer estado, nombre de la PC y device_token permanente
                val payloadStr = frame.payload.toString(Charsets.UTF_8)
                val status = STATUS_REGEX.find(payloadStr)?.groupValues?.getOrNull(1)
                if (status.equals("rejected", ignoreCase = true)) {
                    val reason = REASON_REGEX.find(payloadStr)?.groupValues?.getOrNull(1) ?: "rejected"
                    val currentProf = profileRepository.activeProfile.value
                    val curTok = currentProf?.tokenPin
                    val prevToRestore = previousProfileBeforeSwitch
                    val prevWasConnected = wasConnectedBeforeSwitch
                    previousProfileBeforeSwitch = null
                    wasConnectedBeforeSwitch = false

                    if ((reason == "device_token_unknown" || reason == "pairing_credentials_missing") &&
                        currentProf != null &&
                        currentProf.transportType != TransportType.USB
                    ) {
                        previousProfileBeforeSwitch = null
                        wasConnectedBeforeSwitch = false
                        enqueueInvalidNotice(
                            InvalidPairingNotice(
                                profileId = currentProf.id,
                                pcName = currentProf.name,
                                reason = reason,
                                transportType = currentProf.transportType
                            )
                        )
                    } else if (reason != "switch_declined_by_pc" && !curTok.isNullOrBlank()) {
                        val cleaned = when (reason) {
                            "pair_token_expired" -> PairingTokenCodec.withoutTokens(curTok, removePair = true, removeDevice = false)
                            "device_token_unknown" -> PairingTokenCodec.withoutTokens(curTok, removePair = true, removeDevice = true)
                            else -> curTok
                        }
                        if (cleaned != curTok) {
                            profileRepository.updateActiveToken(cleaned)
                        }
                    }
                    if (reason != "device_token_unknown" && reason != "pairing_credentials_missing") {
                        _pairingRejectedEvent.tryEmit(reason)
                    }
                    if (reason == "switch_declined_by_pc" && prevToRestore != null) {
                        transport.disconnect()
                        _connectionState.value = ConnectionState.Disconnected
                        profileRepository.selectProfile(prevToRestore.id)
                        if (prevWasConnected) {
                            internalSwitchRevertInProgress = true
                            kotlinx.coroutines.delay(140)
                            connectToProfile(prevToRestore)
                        } else {
                            profileRepository.updateActiveStatus(LedState.DISCONNECTED)
                            _ledStatus.value = LedStatus.RED
                        }
                        return
                    }
                    disconnect()
                    return
                }
                previousProfileBeforeSwitch = null
                wasConnectedBeforeSwitch = false

                val permanentDeviceToken = DEVICE_TOKEN_REGEX
                    .find(payloadStr)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.takeIf { it.isNotBlank() }
                if (permanentDeviceToken != null) {
                    val currentToken = profileRepository.activeProfile.value?.tokenPin
                    profileRepository.updateActiveToken(
                        PairingTokenCodec.withPermanentDeviceToken(currentToken, permanentDeviceToken)
                    )
                }

                val pcName = PC_NAME_REGEX
                    .find(payloadStr)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.takeIf { it.isNotBlank() }

                if (pcName != null) {
                    profileRepository.updateActiveName(pcName)
                }

                val resolvedPcName = pcName ?: profileRepository.activeProfile.value?.name
                if (!resolvedPcName.isNullOrBlank()) {
                    val pendingRevoked = profileRepository.getPendingRevocations(resolvedPcName)
                    if (pendingRevoked.isNotEmpty()) {
                        val idsJson = pendingRevoked.joinToString(",") { "\"$it\"" }
                        val revokedPayload =
                            """{"pc_name":"${resolvedPcName.replace("\"", "")}","revoked_device_ids":[$idsJson],"active":false,"reason":"deleted_on_mobile"}"""
                        transport.sendFrame(
                            NfcBridgeFrame(
                                type = MessageType.PROFILE_REVOKED,
                                sequenceId = nextSeq(),
                                payload = revokedPayload.toByteArray(Charsets.UTF_8)
                            )
                        )
                        profileRepository.clearPendingRevocations(resolvedPcName, pendingRevoked)
                    }

                    val serverTrustedIds = PairingTokenCodec.parseStringListField(payloadStr, "trusted_device_ids")
                    if (serverTrustedIds != null) {
                        val trustedSet = serverTrustedIds.toHashSet()
                        val activeId = profileRepository.activeProfile.value?.id
                        profileRepository.savedProfiles.value
                            .filter { prof ->
                                prof.id != activeId &&
                                    prof.transportType != TransportType.USB &&
                                    prof.name.equals(resolvedPcName, ignoreCase = true)
                            }
                            .forEach { sibling ->
                                val devTok = PairingTokenCodec.extractDeviceToken(sibling.tokenPin)
                                if (devTok != null && PairingTokenCodec.devicePublicId(devTok) !in trustedSet) {
                                    enqueueInvalidNotice(
                                        InvalidPairingNotice(
                                            profileId = sibling.id,
                                            pcName = sibling.name,
                                            reason = "deleted_on_pc",
                                            transportType = sibling.transportType
                                        )
                                    )
                                }
                            }
                    }
                }
                applyEffectivePauseState(notifyRemote = _isPaused.value)
                context?.let { ctx ->
                    profileRepository.activeProfile.value?.let { active ->
                        com.nfcbridge.bridge.service.BridgeForegroundService.syncConnectedProfileIfRunning(
                            context = ctx,
                            profile = active,
                            isPaused = _isPaused.value,
                            pauseReason = _pauseReason.value
                        )
                    }
                }
                lastRemoteActivityNs = System.nanoTime()
                startLatencyProbeLoop()
            }
            MessageType.HEARTBEAT -> {
                // Responder con HEARTBEAT_ACK reflejando el mismo sequenceId
                val ack = NfcBridgeFrame(
                    type = MessageType.HEARTBEAT_ACK,
                    sequenceId = frame.sequenceId
                )
                transport.sendFrame(ack)
            }
            MessageType.HEARTBEAT_ACK -> {
                if (pendingPingSeq == frame.sequenceId && pendingPingSentNs > 0L) {
                    val rtt = ((System.nanoTime() - pendingPingSentNs) / 1_000_000L).coerceAtLeast(1L)
                    _liveLatencyMs.value = rtt
                    pendingPingSeq = null
                }
            }
            MessageType.DEVICE_STATE -> {
                val remotePaused = parseDeviceStatePaused(frame.payload)
                if (remotePaused != null) {
                    setPaused(remotePaused, notifyRemote = false)
                }
            }
            MessageType.USB_PRIORITY_HINT -> {
                val enabled = parseUsbAutoPriority(frame.payload)
                if (enabled != null) {
                    _usbAutoPriorityHint.tryEmit(enabled)
                }
            }
            MessageType.SWITCH_TRANSPORT -> {
                handleSwitchTransport(frame.payload)
            }
            MessageType.PROFILE_REVOKED -> {
                handleProfileRevoked(frame.payload)
            }
            MessageType.DISCONNECT -> {
                finalizeCleanDisconnect(sendDisconnectFrame = false)
            }
            else -> {
                // Otros mensajes de control
            }
        }
    }

    private fun startLatencyProbeLoop() {
        latencyJob?.cancel()
        latencyJob = scope.launch {
            while (true) {
                kotlinx.coroutines.delay(LATENCY_PROBE_INTERVAL_MS)
                if (_connectionState.value is ConnectionState.Connected) {
                    val lastActivity = lastRemoteActivityNs
                    if (lastActivity > 0L && (System.nanoTime() - lastActivity) > REMOTE_DEAD_TIMEOUT_NS) {
                        finalizeCleanDisconnect(sendDisconnectFrame = false)
                        break
                    }
                    val seq = nextSeq()
                    pendingPingSeq = seq
                    pendingPingSentNs = System.nanoTime()
                    val ok = transport.sendFrame(
                        NfcBridgeFrame(
                            type = MessageType.HEARTBEAT,
                            sequenceId = seq
                        )
                    )
                    if (!ok) {
                        finalizeCleanDisconnect(sendDisconnectFrame = false)
                        break
                    }
                } else {
                    break
                }
            }
        }
    }

    private fun stopLatencyProbe() {
        latencyJob?.cancel()
        latencyJob = null
        pendingPingSeq = null
        helloSentNs = 0L
        lastRemoteActivityNs = 0L
        _liveLatencyMs.value = null
    }

    private suspend fun sendHello() {
        helloSentNs = System.nanoTime()
        val settingsState = context?.let {
            try {
                com.nfcbridge.bridge.settings.SettingsRepository(it).settingsState.value
            } catch (_: Exception) {
                null
            }
        }
        val activeRawToken = if (transport.transportType == TransportType.USB) {
            null
        } else {
            profileRepository.activeProfile.value?.tokenPin
        }
        val helloPayload = PairingTokenCodec.buildHelloPayloadJson(
            deviceName = settingsState?.deviceName,
            rawTokenPin = activeRawToken,
            isPaused = _isPaused.value,
            mobileId = settingsState?.mobileId,
            transport = transport.transportType.name.lowercase(),
            deviceOs = "android"
        )
        val hello = NfcBridgeFrame(
            type = MessageType.HELLO_SYN,
            sequenceId = nextSeq(),
            payload = helloPayload
        )
        transport.sendFrame(hello)
    }

    private fun handleSwitchTransport(payload: ByteArray) {
        val directive = PairingTokenCodec.parseSwitchTransportDirective(payload) ?: return
        val shouldAutoAccept = autoAcceptSyncSwitch || (context?.let {
            try {
                com.nfcbridge.bridge.settings.SettingsRepository(it).settingsState.value.autoAcceptSyncSwitch
            } catch (_: Exception) {
                false
            }
        } ?: false)

        if (shouldAutoAccept) {
            _pendingSwitchRequest.value = null
            executeSwitchTransport(directive)
        } else {
            _pendingSwitchRequest.value = directive
        }
    }

    fun respondToSwitchRequest(accept: Boolean) {
        val directive = _pendingSwitchRequest.value
        _pendingSwitchRequest.value = null
        if (accept && directive != null) {
            executeSwitchTransport(directive)
        }
    }

    fun dismissInvalidPairingNotice(deleteProfile: Boolean) {
        var dismissedNotice: InvalidPairingNotice? = null
        var nextNotice: InvalidPairingNotice? = null
        synchronized(invalidPairingLock) {
            dismissedNotice = _invalidPairingNotice.value
            if (deleteProfile && dismissedNotice != null) {
                profileRepository.removeProfile(dismissedNotice!!.profileId)
            }
            val savedIds = profileRepository.savedProfiles.value.map { it.id }.toHashSet()
            while (invalidPairingQueue.isNotEmpty()) {
                val cand = invalidPairingQueue.removeFirst()
                if (cand.profileId in savedIds || profileRepository.activeProfile.value?.id == cand.profileId) {
                    nextNotice = cand
                    break
                }
            }
            _invalidPairingNotice.value = nextNotice
        }
        if (nextNotice == null &&
            deleteProfile &&
            _connectionState.value !is ConnectionState.Connected &&
            _connectionState.value !is ConnectionState.Connecting
        ) {
            val candidate = profileRepository.activeProfile.value
            if (candidate != null &&
                candidate.transportType != TransportType.USB &&
                candidate.id != dismissedNotice?.profileId
            ) {
                _verifyProfileRequest.tryEmit(candidate)
            }
        }
    }

    fun deleteProfileSyncingPc(profileId: String) {
        val target = profileRepository.savedProfiles.value.find { it.id == profileId }
            ?: profileRepository.activeProfile.value?.takeIf { it.id == profileId }
        val active = profileRepository.activeProfile.value
        val isActive = active?.id == profileId
        val isConnected = _connectionState.value is ConnectionState.Connected
        val devToken = PairingTokenCodec.extractDeviceToken(target?.tokenPin)
        val devId = devToken?.let { PairingTokenCodec.devicePublicId(it) }

        if (target != null && isConnected && (isActive || active?.name.equals(target.name, ignoreCase = true))) {
            scope.launch {
                val trName = when (target.transportType) {
                    TransportType.BLUETOOTH -> "bluetooth"
                    TransportType.RELAY -> "relay"
                    TransportType.USB -> "usb"
                    TransportType.WIFI_DIRECT -> "wifi_direct"
                    TransportType.TCP -> "tcp"
                }
                val ch = PairingTokenCodec.parse(target.tokenPin)["channel"].orEmpty()
                val devIdField = if (devId != null) ""","device_id":"$devId"""" else ""
                val json = """{"pc_name":"${target.name.replace("\"", "")}","transport":"$trName","channel":"$ch"$devIdField,"active":$isActive,"reason":"deleted_on_mobile"}"""
                transport.sendFrame(
                    NfcBridgeFrame(
                        type = MessageType.PROFILE_REVOKED,
                        sequenceId = nextSeq(),
                        payload = json.toByteArray(Charsets.UTF_8)
                    )
                )
                kotlinx.coroutines.delay(80)
                if (isActive) {
                    finalizeCleanDisconnect(sendDisconnectFrame = false)
                }
                profileRepository.removeProfile(profileId)
            }
        } else {
            if (target != null && devId != null && target.transportType != TransportType.USB) {
                profileRepository.queuePendingRevocation(target.name, devId)
            }
            profileRepository.removeProfile(profileId)
        }
    }

    private fun handleProfileRevoked(payload: ByteArray) {
        val directive = PairingTokenCodec.parseProfileRevokedDirective(payload) ?: return
        val targetType = when (directive.transport) {
            "bluetooth", "bt" -> TransportType.BLUETOOTH
            "relay" -> TransportType.RELAY
            "usb" -> TransportType.USB
            "wifi_direct", "wifi-direct" -> TransportType.WIFI_DIRECT
            "tcp" -> TransportType.TCP
            else -> null
        }

        val matching = profileRepository.savedProfiles.value.filter { prof ->
            if (!directive.revokedDeviceId.isNullOrBlank()) {
                val pubId = PairingTokenCodec.extractDeviceToken(prof.tokenPin)
                    ?.let { PairingTokenCodec.devicePublicId(it) }
                if (pubId == directive.revokedDeviceId) {
                    return@filter true
                }
            }
            val typeOk = targetType == null || prof.transportType == targetType
            val chOk = !directive.channel.isNullOrBlank() &&
                PairingTokenCodec.parse(prof.tokenPin)["channel"] == directive.channel
            val epOk = !directive.endpoint.isNullOrBlank() &&
                prof.lastUsedEndpoint.isNotBlank() &&
                directive.endpoint.contains(prof.lastUsedEndpoint, ignoreCase = true)
            val nameOk = prof.name.equals(directive.pcName, ignoreCase = true)
            typeOk && (chOk || epOk || nameOk)
        }

        val extraMissing = directive.remainingDeviceIds?.let { remaining ->
            val remainingSet = remaining.toHashSet()
            profileRepository.savedProfiles.value.filter { prof ->
                prof.transportType != TransportType.USB &&
                    prof.name.equals(directive.pcName, ignoreCase = true) &&
                    matching.none { it.id == prof.id } &&
                    PairingTokenCodec.extractDeviceToken(prof.tokenPin)
                        ?.let { PairingTokenCodec.devicePublicId(it) !in remainingSet } == true
            }
        }.orEmpty()

        val allRevoked = (matching + extraMissing).distinctBy { it.id }
        if (allRevoked.isNotEmpty()) {
            allRevoked.forEach { prof ->
                enqueueInvalidNotice(
                    InvalidPairingNotice(
                        profileId = prof.id,
                        pcName = prof.name,
                        reason = "deleted_on_pc",
                        transportType = prof.transportType
                    )
                )
            }
        } else if (directive.isActive) {
            profileRepository.activeProfile.value
                ?.takeIf { it.transportType != TransportType.USB }
                ?.let { activeProf ->
                    enqueueInvalidNotice(
                        InvalidPairingNotice(
                            profileId = activeProf.id,
                            pcName = activeProf.name,
                            reason = "deleted_on_pc",
                            transportType = activeProf.transportType
                        )
                    )
                }
        }
        if (directive.isActive) {
            previousProfileBeforeSwitch = null
            wasConnectedBeforeSwitch = false
            finalizeCleanDisconnect(sendDisconnectFrame = false)
        }
    }

    private fun executeSwitchTransport(directive: com.nfcbridge.bridge.transport.SwitchTransportDirective) {
        val targetType = when (directive.transport) {
            "bluetooth", "bt" -> TransportType.BLUETOOTH
            "relay" -> TransportType.RELAY
            "usb" -> TransportType.USB
            "wifi_direct", "wifi-direct" -> TransportType.WIFI_DIRECT
            else -> TransportType.TCP
        }

        val tokenParams = linkedMapOf<String, String>()
        directive.pairToken?.let { tokenParams["pair"] = it }
        directive.certSha256?.let { tokenParams["cert"] = it }
        directive.relayChannel?.let { tokenParams["channel"] = it }
        directive.relayUrl?.let { raw ->
            val wsUrl = if (raw.startsWith("https://", ignoreCase = true)) {
                "wss://" + raw.removePrefix("https://")
            } else if (raw.startsWith("http://", ignoreCase = true)) {
                "ws://" + raw.removePrefix("http://")
            } else {
                raw
            }
            tokenParams["relay"] = wsUrl.trimEnd('/')
        }
        directive.wfdSsid?.let { tokenParams["ssid"] = it }
        directive.wfdPass?.let { tokenParams["pass"] = it }
        val incomingTokenPin = PairingTokenCodec.encode(tokenParams)

        val savedList = profileRepository.savedProfiles.value
        val existing = when (targetType) {
            TransportType.BLUETOOTH -> savedList.find {
                it.transportType == TransportType.BLUETOOTH &&
                    (!directive.btMac.isNullOrBlank() &&
                        it.lastUsedEndpoint.equals(directive.btMac, ignoreCase = true) ||
                        it.name.equals(directive.pcName, ignoreCase = true))
            }
            TransportType.RELAY -> savedList.find {
                it.transportType == TransportType.RELAY &&
                    (!directive.relayChannel.isNullOrBlank() &&
                        PairingTokenCodec.parse(it.tokenPin)["channel"] == directive.relayChannel ||
                        it.name.equals(directive.pcName, ignoreCase = true))
            }
            TransportType.WIFI_DIRECT -> savedList.find {
                it.transportType == TransportType.WIFI_DIRECT &&
                    (it.name.equals(directive.pcName, ignoreCase = true) ||
                        !directive.wfdIp.isNullOrBlank() && it.lastUsedEndpoint == directive.wfdIp)
            }
            TransportType.TCP -> savedList.find {
                it.transportType == TransportType.TCP &&
                    ((!directive.tcpIp.isNullOrBlank() &&
                        it.lastUsedEndpoint.equals(directive.tcpIp, ignoreCase = true)) ||
                        it.name.equals(directive.pcName, ignoreCase = true))
            }
            TransportType.USB -> savedList.find { it.transportType == TransportType.USB }
        }

        val resolvedEndpoint = when (targetType) {
            TransportType.BLUETOOTH -> directive.btMac ?: existing?.lastUsedEndpoint.orEmpty()
            TransportType.RELAY -> {
                val base = tokenParams["relay"] ?: existing?.lastUsedEndpoint.orEmpty()
                val ch = directive.relayChannel
                if (!ch.isNullOrBlank() && base.isNotBlank()) {
                    RelayBridgeTransport.buildWsUrl(base, ch)
                } else {
                    existing?.lastUsedEndpoint.orEmpty()
                }
            }
            TransportType.WIFI_DIRECT -> directive.wfdIp ?: existing?.lastUsedEndpoint ?: "192.168.137.1"
            TransportType.TCP -> directive.tcpIp ?: existing?.lastUsedEndpoint.orEmpty()
            TransportType.USB -> "127.0.0.1"
        }

        if (targetType != TransportType.USB && resolvedEndpoint.isBlank()) return

        val targetProfile = if (existing != null) {
            existing.copy(
                name = if (existing.isCustomName) existing.name else directive.pcName,
                lastUsedEndpoint = resolvedEndpoint,
                lastPort = if (targetType == TransportType.TCP || targetType == TransportType.WIFI_DIRECT) {
                    directive.tcpPort
                } else {
                    existing.lastPort
                },
                tokenPin = PairingTokenCodec.mergeUpdating(existing.tokenPin, incomingTokenPin)
            )
        } else {
            PcProfile(
                id = java.util.UUID.randomUUID().toString().take(8).uppercase(),
                name = directive.pcName,
                osType = com.nfcbridge.bridge.model.OsType.WINDOWS,
                lastUsedEndpoint = resolvedEndpoint,
                lastPort = directive.tcpPort,
                transportType = targetType,
                tokenPin = incomingTokenPin,
                status = LedState.PAUSED
            )
        }

        scope.launch {
            cleanDisconnectRequested = false
            transport.disconnect()
            kotlinx.coroutines.delay(140)
            connectToProfile(targetProfile)
        }
    }

    private fun parseDeviceStatePaused(payload: ByteArray): Boolean? {
        if (payload.size == 1 && (payload[0] == 0.toByte() || payload[0] == 1.toByte())) {
            return payload[0] == 1.toByte()
        }
        val str = payload.toString(Charsets.UTF_8)
        return PAUSED_REGEX.find(str)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull()
    }

    private fun parseUsbAutoPriority(payload: ByteArray): Boolean? {
        if (payload.size == 1 && (payload[0] == 0.toByte() || payload[0] == 1.toByte())) {
            return payload[0] == 1.toByte()
        }
        val str = payload.toString(Charsets.UTF_8)
        return AUTO_USB_PRIORITY_REGEX.find(str)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull()
    }

    companion object {
        private const val LATENCY_PROBE_INTERVAL_MS = 3_000L
        private const val REMOTE_DEAD_TIMEOUT_NS = 7_500_000_000L
        private val PC_NAME_REGEX = Regex(""""pc_name"\s*:\s*"([^"]+)"""")
        private val STATUS_REGEX = Regex(""""status"\s*:\s*"([^"]+)"""")
        private val REASON_REGEX = Regex(""""reason"\s*:\s*"([^"]+)"""")
        private val DEVICE_TOKEN_REGEX = Regex(""""device_token"\s*:\s*"([^"]+)"""")
        private val PAUSED_REGEX = Regex(""""paused"\s*:\s*(true|false)""")
        private val AUTO_USB_PRIORITY_REGEX = Regex(""""auto_usb_priority"\s*:\s*(true|false)""")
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

    private fun isWriteCommand(data: ByteArray): Boolean {
        if (data.isEmpty()) return false
        val ins = data.getOrNull(1)?.toInt()?.and(0xFF) ?: 0
        val cmd = data[0].toInt().and(0xFF)
        // ISO 7816 INS: 0xD6 (UPDATE BINARY), 0xD0 (WRITE BINARY), 0xD2 (WRITE RECORD), 0xDC (UPDATE RECORD)
        // Mifare commands: 0xA2 (Ultralight Write), 0xA0 (Classic Write)
        return ins in listOf(0xD6, 0xD0, 0xD2, 0xDC) || cmd in listOf(0xA2, 0xA0)
    }

    private fun nextSeq(): Short = (sequenceGenerator.getAndIncrement() and 0x7FFF).toShort()
}
