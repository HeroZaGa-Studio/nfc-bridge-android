package com.nfcbridge.bridge.transport

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbAccessory
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.ParcelFileDescriptor
import com.nfcbridge.bridge.model.TransportType
import com.nfcbridge.protocol.ProtocolConstants
import com.nfcbridge.protocol.ProtocolFrame
import com.nfcbridge.protocol.StreamFrameDecoder
import com.nfcbridge.protocol.UsbLinkMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/**
 * High-priority wired USB transport supporting both:
 * 1. Android Open Accessory (AOA) direct bulk stream when an NFC Bridge accessory is attached.
 * 2. ADB Reverse Port Forwarding (`adb reverse tcp:45362 tcp:45362` -> `127.0.0.1:45362`).
 */
class UsbTransport(
    context: Context
) : BridgeTransport {

    private val appContext = context.applicationContext
    private val usbManager = appContext.getSystemService(Context.USB_SERVICE) as? UsbManager
    private val adbReverseDelegate = TcpTransport(appContext, TransportType.USB_CABLE)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val decoder = StreamFrameDecoder()

    private var aoaDescriptor: ParcelFileDescriptor? = null
    private var aoaOutput: FileOutputStream? = null
    private var aoaReaderJob: Job? = null
    private var activeUsbMode: UsbLinkMode = UsbLinkMode.NONE

    override val type: TransportType = TransportType.USB_CABLE

    private val _linkState = MutableStateFlow(TransportLinkState.IDLE)
    override val linkState: StateFlow<TransportLinkState> = _linkState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<ProtocolFrame>(extraBufferCapacity = 64)
    override val incomingFrames: SharedFlow<ProtocolFrame> = _incomingFrames.asSharedFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _isUsbCableConnected = MutableStateFlow(false)
    val isUsbCableConnected: StateFlow<Boolean> = _isUsbCableConnected.asStateFlow()

    val currentUsbMode: UsbLinkMode
        get() = activeUsbMode

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_USB_STATE -> {
                    val connected = intent.getBooleanExtra("connected", false)
                    _isUsbCableConnected.value = connected
                }

                UsbManager.ACTION_USB_ACCESSORY_ATTACHED -> {
                    _isUsbCableConnected.value = true
                }

                UsbManager.ACTION_USB_ACCESSORY_DETACHED -> {
                    _isUsbCableConnected.value = false
                    scope.launch { disconnect() }
                }
            }
        }
    }

    init {
        scope.launch {
            adbReverseDelegate.incomingFrames.collect { frame ->
                _incomingFrames.tryEmit(frame)
            }
        }
        scope.launch {
            adbReverseDelegate.linkState.collect { state ->
                if (activeUsbMode == UsbLinkMode.ADB_REVERSE) {
                    _linkState.value = state
                }
            }
        }
    }

    fun registerCableMonitor() {
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_STATE)
            addAction(UsbManager.ACTION_USB_ACCESSORY_ATTACHED)
            addAction(UsbManager.ACTION_USB_ACCESSORY_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            appContext.registerReceiver(usbReceiver, filter)
        }
        if (findMatchingAccessory() != null) {
            _isUsbCableConnected.value = true
        }
    }

    fun unregisterCableMonitor() {
        runCatching { appContext.unregisterReceiver(usbReceiver) }
    }

    /**
     * Attempts AOA first when a permitted accessory is attached; otherwise connects over
     * ADB reverse loopback (`127.0.0.1:<port>`).
     */
    override suspend fun connect(endpoint: TransportEndpoint): Result<Unit> = withContext(Dispatchers.IO) {
        disconnect()
        _linkState.value = TransportLinkState.CONNECTING
        _lastError.value = null

        val accessory = findMatchingAccessory()
        if (accessory != null && usbManager?.hasPermission(accessory) == true) {
            val opened = openAoaAccessory(accessory)
            if (opened.isSuccess) {
                return@withContext opened
            }
        }

        // Fallback to ADB Reverse loopback tunnel (127.0.0.1:45362)
        activeUsbMode = UsbLinkMode.ADB_REVERSE
        val loopbackEndpoint = TransportEndpoint(
            host = ProtocolConstants.DEFAULT_USB_REVERSE_HOST,
            port = endpoint.port
        )
        val result = adbReverseDelegate.connect(loopbackEndpoint)
        if (result.isFailure) {
            activeUsbMode = UsbLinkMode.NONE
            _lastError.value = result.exceptionOrNull()?.message
                ?: "Ejecuta 'adb reverse tcp:${endpoint.port} tcp:${endpoint.port}' en PC"
            _linkState.value = TransportLinkState.ERROR
        } else {
            _isUsbCableConnected.value = true
            _linkState.value = TransportLinkState.CONNECTED
        }
        result
    }

    override suspend fun send(frameBytes: ByteArray): Result<Unit> = when (activeUsbMode) {
        UsbLinkMode.AOA -> withContext(Dispatchers.IO) {
            writeMutex.withLock {
                runCatching {
                    val out = aoaOutput ?: throw IOException("Canal USB AOA no abierto")
                    out.write(frameBytes)
                    out.flush()
                }
            }
        }

        UsbLinkMode.ADB_REVERSE -> adbReverseDelegate.send(frameBytes)
        UsbLinkMode.NONE -> Result.failure(IOException("Transporte USB inactivo"))
    }

    override suspend fun disconnect() {
        aoaReaderJob?.cancel()
        aoaReaderJob = null
        withContext(Dispatchers.IO) {
            runCatching { aoaOutput?.close() }
            runCatching { aoaDescriptor?.close() }
            aoaOutput = null
            aoaDescriptor = null
        }
        adbReverseDelegate.disconnect()
        activeUsbMode = UsbLinkMode.NONE
        decoder.reset()
        _linkState.value = TransportLinkState.IDLE
    }

    private fun findMatchingAccessory(): UsbAccessory? {
        val accessories = usbManager?.accessoryList ?: return null
        return accessories.firstOrNull { acc ->
            acc.model?.contains("NFC", ignoreCase = true) == true ||
                acc.manufacturer?.contains("NFC", ignoreCase = true) == true
        } ?: accessories.firstOrNull()
    }

    private fun openAoaAccessory(accessory: UsbAccessory): Result<Unit> = runCatching {
        val pfd = usbManager?.openAccessory(accessory)
            ?: throw IOException("No se pudo abrir el accesorio USB AOA")
        aoaDescriptor = pfd
        val fd = pfd.fileDescriptor
        aoaOutput = FileOutputStream(fd)
        val input = FileInputStream(fd)
        activeUsbMode = UsbLinkMode.AOA
        _linkState.value = TransportLinkState.CONNECTED

        aoaReaderJob = scope.launch {
            val buffer = ByteArray(4096)
            try {
                while (isActive) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    decoder.feed(buffer, read).forEach { _incomingFrames.tryEmit(it) }
                }
            } catch (err: IOException) {
                if (isActive) _lastError.value = err.message
            } finally {
                if (_linkState.value == TransportLinkState.CONNECTED) {
                    _linkState.value = TransportLinkState.IDLE
                }
            }
        }
    }

    companion object {
        private const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"
    }
}
