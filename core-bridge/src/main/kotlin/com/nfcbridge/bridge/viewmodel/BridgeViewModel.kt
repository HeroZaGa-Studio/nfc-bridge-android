package com.nfcbridge.bridge.viewmodel

import android.app.Activity
import android.content.Context
import android.os.BatteryManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nfcbridge.bridge.data.BridgePreferencesRepository
import com.nfcbridge.bridge.model.BridgeConfig
import com.nfcbridge.bridge.model.BridgeUiEffect
import com.nfcbridge.bridge.model.BridgeUiState
import com.nfcbridge.bridge.model.PairedComputer
import com.nfcbridge.bridge.model.TransportType
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.service.BridgeForegroundService
import com.nfcbridge.bridge.service.BridgeQuickSettingsTileService
import com.nfcbridge.bridge.sleep.SleepSensorManager
import com.nfcbridge.bridge.transport.TransportManager
import com.nfcbridge.protocol.BridgeConnectionState
import com.nfcbridge.protocol.SecurityPinning
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Shared UDF ViewModel powering both NFC Bridge Lite and the Sync tab of NFC Bridge Tools.
 * Coordinates [NfcReaderManager], [TransportManager], [SleepSensorManager],
 * [BridgeForegroundService], and [BridgePreferencesRepository].
 */
class BridgeViewModel(
    context: Context,
    val nfcReaderManager: NfcReaderManager,
    private val isToolsSuite: Boolean = false
) : ViewModel() {

    private val appContext = context.applicationContext
    private val repository = BridgePreferencesRepository(appContext)
    val transportManager = TransportManager(appContext, nfcReaderManager, isToolsSuite)
    val sleepSensorManager = SleepSensorManager(appContext)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<BridgeUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<BridgeUiEffect>(extraBufferCapacity = 16)
    val effects: SharedFlow<BridgeUiEffect> = _effects.asSharedFlow()

    init {
        transportManager.setUsbPriorityAutoSwitch(_uiState.value.config.usbPriorityAutoSwitch)
        observeEngineFlows()
    }

    private fun loadInitialState(): BridgeUiState {
        val config = repository.loadConfig()
        val computers = repository.loadComputers()
        val activeUuid = repository.loadActiveComputerUuid()
        val active = computers.firstOrNull { it.uuid == activeUuid } ?: computers.firstOrNull()
        return BridgeUiState(
            activeTransport = active?.preferredTransport ?: config.preferredTransport,
            isNfcHardwareAvailable = nfcReaderManager.isHardwareSupported,
            isNfcEnabled = nfcReaderManager.isNfcEnabled,
            activeComputer = active,
            savedComputers = computers,
            config = config,
            statusDetail = if (active == null) {
                "Vincula una PC con código QR o IP local"
            } else {
                "Toca la tarjeta de PC o conecta para iniciar el puente"
            }
        )
    }

    private fun observeEngineFlows() {
        viewModelScope.launch {
            transportManager.connectionState.collect { connState ->
                _uiState.update { state ->
                    state.copy(
                        connectionState = connState,
                        isPaused = connState == BridgeConnectionState.PAUSED
                    )
                }
                syncForegroundServiceAndTile()
            }
        }

        viewModelScope.launch {
            transportManager.activeTransportType.collect { transport ->
                _uiState.update { it.copy(activeTransport = transport) }
                syncForegroundServiceAndTile()
            }
        }

        viewModelScope.launch {
            transportManager.latencyMs.collect { rtt ->
                _uiState.update { it.copy(latencyMs = rtt) }
            }
        }

        viewModelScope.launch {
            transportManager.isTransceiving.collect { active ->
                _uiState.update { it.copy(isTransceiving = active) }
            }
        }

        viewModelScope.launch {
            transportManager.transceiveCount.collect { count ->
                _uiState.update { it.copy(transceiveCount = count) }
            }
        }

        viewModelScope.launch {
            transportManager.statusMessage.collect { detail ->
                _uiState.update { it.copy(statusDetail = detail) }
            }
        }

        viewModelScope.launch {
            transportManager.isUsbCableAttached.collect { attached ->
                _uiState.update { it.copy(isUsbCableAttached = attached) }
            }
        }

        viewModelScope.launch {
            transportManager.discoveredMdnsHosts.collect { hosts ->
                _uiState.update { it.copy(discoveredHosts = hosts) }
            }
        }

        viewModelScope.launch {
            transportManager.events.collect { msg ->
                _effects.tryEmit(BridgeUiEffect.ShowMessage(msg))
            }
        }

        viewModelScope.launch {
            nfcReaderManager.tagSnapshot.collect { tag ->
                val hadTag = _uiState.value.currentTag != null
                _uiState.update { it.copy(currentTag = tag) }
                if (tag != null && !hadTag && _uiState.value.config.vibrateOnTag) {
                    _effects.tryEmit(BridgeUiEffect.VibrateTagDetected)
                }
            }
        }

        viewModelScope.launch {
            sleepSensorManager.isFaceDown.collect { faceDown ->
                val current = _uiState.value
                val shouldAutoSleep = current.config.autoSleepFaceDown &&
                    current.isBridgeMasterEnabled &&
                    !current.isPaused
                _uiState.update { state ->
                    state.copy(
                        isFaceDownDetected = faceDown,
                        isSleepCoverVisible = if (shouldAutoSleep) {
                            faceDown || (state.isSleepCoverVisible && !faceDown)
                        } else {
                            state.isSleepCoverVisible
                        }
                    )
                }
                if (faceDown && shouldAutoSleep) {
                    pushDeviceStateToPc(isSleepActive = true, isFaceDown = true)
                }
            }
        }

        viewModelScope.launch {
            BridgeForegroundService.notificationActions.collect { action ->
                when (action) {
                    BridgeForegroundService.NotificationAction.TOGGLE_PAUSE -> togglePause()
                    BridgeForegroundService.NotificationAction.DISCONNECT -> disconnect()
                }
            }
        }
    }

    fun onActivityResumed(activity: Activity) {
        _uiState.update {
            it.copy(
                isNfcHardwareAvailable = nfcReaderManager.isHardwareSupported,
                isNfcEnabled = nfcReaderManager.isNfcEnabled
            )
        }
        nfcReaderManager.enable(activity)
        sleepSensorManager.start()
        transportManager.startDiscovery()
    }

    fun onActivityPaused(activity: Activity) {
        nfcReaderManager.disable(activity)
        sleepSensorManager.stop()
        transportManager.stopDiscovery()
    }

    fun setMasterBridgeEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isBridgeMasterEnabled = enabled) }
        if (!enabled) {
            viewModelScope.launch {
                transportManager.pauseBridge()
                nfcReaderManager.setPaused(false) // Keep NFC reader free for local Tools tabs
            }
        } else {
            val active = _uiState.value.activeComputer
            if (active != null && _uiState.value.connectionState == BridgeConnectionState.DISCONNECTED) {
                connectToComputer(active)
            } else {
                viewModelScope.launch { transportManager.resumeBridge() }
            }
        }
    }

    fun connectToComputer(
        computer: PairedComputer,
        overrideTransport: TransportType? = null
    ) {
        val updated = computer.copy(lastSeenEpochMs = System.currentTimeMillis())
        upsertComputer(updated, makeActive = true)
        viewModelScope.launch {
            nfcReaderManager.setPaused(false)
            transportManager.connect(updated, overrideTransport)
        }
    }

    fun reconnectActiveComputer() {
        val active = _uiState.value.activeComputer
        if (active == null) {
            _effects.tryEmit(BridgeUiEffect.ShowMessage("Vincula una computadora primero"))
            return
        }
        connectToComputer(active, _uiState.value.config.preferredTransport)
    }

    fun togglePause() {
        val currentlyPaused = _uiState.value.isPaused
        val nextPaused = !currentlyPaused
        _uiState.update { it.copy(isPaused = nextPaused) }
        nfcReaderManager.setPaused(nextPaused)
        viewModelScope.launch {
            if (nextPaused) {
                transportManager.pauseBridge()
            } else {
                transportManager.resumeBridge()
            }
        }
    }

    fun disconnect() {
        _uiState.update { it.copy(isPaused = false, isSleepCoverVisible = false) }
        viewModelScope.launch {
            transportManager.disconnect()
            BridgeForegroundService.stop(appContext)
            BridgeQuickSettingsTileService.syncExternalState(false)
        }
    }

    fun enterSleepMode() {
        _uiState.update { it.copy(isSleepCoverVisible = true) }
        viewModelScope.launch {
            pushDeviceStateToPc(isSleepActive = true, isFaceDown = _uiState.value.isFaceDownDetected)
        }
    }

    fun wakeFromSleepMode() {
        _uiState.update { it.copy(isSleepCoverVisible = false) }
        viewModelScope.launch {
            pushDeviceStateToPc(isSleepActive = false, isFaceDown = false)
        }
    }

    /**
     * Parses a QR pairing URI (`nfcbridge://pair?...`) and immediately pairs & connects.
     * Returns an error message string if parsing fails, or null on success.
     */
    fun pairFromQrUri(rawUri: String): String? {
        val parsed = SecurityPinning.parseQrUri(rawUri)
        if (parsed.isFailure) {
            return parsed.exceptionOrNull()?.message ?: "Código QR inválido"
        }
        val qr = parsed.getOrThrow()
        val pc = PairedComputer(
            uuid = qr.computerUuid,
            name = qr.computerName,
            host = qr.host,
            port = qr.port,
            preferredTransport = if (qr.host == "127.0.0.1") TransportType.USB_CABLE else TransportType.TCP_WIFI,
            certFingerprint = qr.certFingerprint
        )
        connectToComputer(pc)
        return null
    }

    fun pairManual(name: String, host: String, port: Int, preferUsb: Boolean) {
        val uuid = SecurityPinning.computeShortUuid(host, port)
        val pc = PairedComputer(
            uuid = uuid,
            name = name.trim().ifBlank { "Windows PC" },
            host = host.trim(),
            port = port,
            preferredTransport = if (preferUsb) TransportType.USB_CABLE else TransportType.TCP_WIFI
        )
        connectToComputer(pc)
    }

    fun selectComputer(computer: PairedComputer) {
        connectToComputer(computer)
    }

    fun unlinkComputer(uuid: String) {
        val currentList = _uiState.value.savedComputers.filterNot { it.uuid == uuid }
        val wasActive = _uiState.value.activeComputer?.uuid == uuid
        val nextActive = if (wasActive) currentList.firstOrNull() else _uiState.value.activeComputer

        repository.saveComputers(currentList)
        repository.saveActiveComputerUuid(nextActive?.uuid)

        _uiState.update { state ->
            state.copy(
                savedComputers = currentList,
                activeComputer = nextActive
            )
        }
        if (wasActive) {
            disconnect()
        }
        _effects.tryEmit(BridgeUiEffect.ShowMessage("Computadora desvinculada"))
    }

    fun updateConfig(transform: (BridgeConfig) -> BridgeConfig) {
        val next = transform(_uiState.value.config)
        repository.saveConfig(next)
        transportManager.setUsbPriorityAutoSwitch(next.usbPriorityAutoSwitch)
        _uiState.update { state ->
            state.copy(
                config = next,
                activeTransport = if (!state.isConnected) next.preferredTransport else state.activeTransport
            )
        }
    }

    fun switchTransport(type: TransportType) {
        updateConfig { it.copy(preferredTransport = type) }
        val active = _uiState.value.activeComputer ?: return
        connectToComputer(active.copy(preferredTransport = type), overrideTransport = type)
    }

    fun triggerOpenNfcSettings() {
        _effects.tryEmit(BridgeUiEffect.OpenNfcSettings)
    }

    private fun upsertComputer(pc: PairedComputer, makeActive: Boolean) {
        val filtered = _uiState.value.savedComputers.filterNot { it.uuid == pc.uuid }
        val updatedList = listOf(pc) + filtered
        repository.saveComputers(updatedList)
        if (makeActive) {
            repository.saveActiveComputerUuid(pc.uuid)
        }
        _uiState.update { state ->
            state.copy(
                savedComputers = updatedList,
                activeComputer = if (makeActive) pc else state.activeComputer
            )
        }
    }

    private suspend fun pushDeviceStateToPc(isSleepActive: Boolean, isFaceDown: Boolean) {
        val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val battery = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 100
        transportManager.sendDeviceState(
            batteryPercent = battery,
            isScreenOn = !isSleepActive,
            isSleepModeActive = isSleepActive,
            isFaceDown = isFaceDown
        )
    }

    private fun syncForegroundServiceAndTile() {
        val state = _uiState.value
        val active = state.connectionState == BridgeConnectionState.CONNECTED ||
            state.connectionState == BridgeConnectionState.PAUSED
        BridgeQuickSettingsTileService.syncExternalState(active)
        if (active) {
            val pcName = state.activeComputer?.name ?: "PC"
            val rttSuffix = state.latencyMs?.let { " • ${it} ms" }.orEmpty()
            val subtitle = if (state.isPaused) {
                "En pausa • $pcName"
            } else {
                "${state.activeTransport.badge.label}$rttSuffix • $pcName"
            }
            BridgeForegroundService.startOrUpdate(
                context = appContext,
                title = if (isToolsSuite) "NFC Bridge Tools" else "NFC Bridge Lite",
                subtitle = subtitle,
                isPaused = state.isPaused
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        sleepSensorManager.stop()
        transportManager.release()
    }

    class Factory(
        private val context: Context,
        private val nfcReaderManager: NfcReaderManager,
        private val isToolsSuite: Boolean
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BridgeViewModel(context, nfcReaderManager, isToolsSuite) as T
        }
    }
}
