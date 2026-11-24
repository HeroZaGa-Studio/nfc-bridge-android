package com.nfcbridge.bridge.transport

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbAccessory
import android.hardware.usb.UsbManager
import android.os.BatteryManager
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.content.ContextCompat
import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.codec.StreamFrameDecoder
import com.nfcbridge.protocol.model.NfcBridgeFrame
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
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
import kotlinx.coroutines.withTimeoutOrNull
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Transporte USB puro mediante AOA (Android Open Accessory).
 *
 * No utiliza red simulada (ni TCP/IP ni USB Tethering) ni Depuración USB (ADB Reverse).
 * Se comunica directamente con el driver de Windows a través de los descriptores USB bulk
 * de UsbManager.openAccessory().
 */
class UsbBridgeTransport(
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scope: CoroutineScope = CoroutineScope(dispatcher)
) : BridgeTransport {

    companion object {
        const val AOA_MANUFACTURER = "NFC Bridge"
        const val AOA_MODEL = "NFC Bridge Host"
        private const val ACTION_USB_ACCESSORY_PERMISSION = "com.nfcbridge.bridge.USB_ACCESSORY_PERMISSION"

        /**
         * Busca el accesorio USB AOA emitido por NFC Bridge Driver en Windows.
         */
        fun findMatchingAccessory(context: Context): UsbAccessory? {
            return try {
                val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return null
                val list = usbManager.accessoryList ?: return null
                list.firstOrNull {
                    it.manufacturer.equals(AOA_MANUFACTURER, ignoreCase = true) ||
                        it.model.equals(AOA_MODEL, ignoreCase = true)
                } ?: list.firstOrNull()
            } catch (_: Exception) {
                null
            }
        }

        /**
         * Determina si el teléfono está conectado físicamente por USB a una computadora
         * (o tiene un accesorio AOA activo).
         */
        fun isUsbConnectedToHost(context: Context): Boolean {
            if (findMatchingAccessory(context) != null) {
                return true
            }

            return try {
                val batteryIntent = context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )
                val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
                if (plugged == BatteryManager.BATTERY_PLUGGED_AC ||
                    plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
                ) {
                    return false
                }

                val usbIntent = context.registerReceiver(
                    null,
                    IntentFilter("android.hardware.usb.action.USB_STATE")
                )
                if (usbIntent != null) {
                    val connected = usbIntent.getBooleanExtra("connected", false)
                    val configured = usbIntent.getBooleanExtra("configured", false)
                    if (!connected) return false
                    if (configured || plugged == BatteryManager.BATTERY_PLUGGED_USB) {
                        return true
                    }
                }

                plugged == BatteryManager.BATTERY_PLUGGED_USB
            } catch (_: Exception) {
                false
            }
        }
    }

    override val transportType: TransportType = TransportType.USB

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<NfcBridgeFrame>(extraBufferCapacity = 64)
    override val incomingFrames: SharedFlow<NfcBridgeFrame> = _incomingFrames.asSharedFlow()

    private val _isUsbBridgeReleased = MutableStateFlow(false)
    val isUsbBridgeReleased: StateFlow<Boolean> = _isUsbBridgeReleased.asStateFlow()

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var inputStream: FileInputStream? = null
    private var outputStream: FileOutputStream? = null
    private var readerJob: Job? = null
    private val sendMutex = Mutex()
    private val frameDecoder = StreamFrameDecoder()

    /**
     * Conecta con el accesorio USB AOA (solicitando permiso al usuario si es necesario).
     */
    suspend fun connectAccessory(
        context: Context,
        explicitAccessory: UsbAccessory? = null
    ): Boolean = withContext(dispatcher) {
        disconnect()
        _isUsbBridgeReleased.value = false

        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        val accessory = explicitAccessory ?: findMatchingAccessory(context)

        if (usbManager == null || accessory == null) {
            _connectionState.value = ConnectionState.Error("No USB AOA accessory detected")
            return@withContext false
        }

        _connectionState.value = ConnectionState.Connecting("USB AOA (${accessory.model})")

        if (!usbManager.hasPermission(accessory)) {
            val granted = requestAccessoryPermission(context, usbManager, accessory)
            if (!granted) {
                _connectionState.value = ConnectionState.Error("USB AOA permission denied")
                return@withContext false
            }
        }

        return@withContext try {
            val pfd = usbManager.openAccessory(accessory)
            if (pfd == null) {
                _connectionState.value = ConnectionState.Error("Failed to open USB AOA descriptor")
                return@withContext false
            }

            val fd = pfd.fileDescriptor
            fileDescriptor = pfd
            inputStream = FileInputStream(fd)
            outputStream = FileOutputStream(fd)
            frameDecoder.reset()

            _connectionState.value = ConnectionState.Connected("USB AOA (${accessory.model})")
            readerJob = scope.launch { readLoop() }
            true
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.Error(e.message ?: "USB AOA error")
            disconnect()
            false
        }
    }

    private suspend fun requestAccessoryPermission(
        context: Context,
        usbManager: UsbManager,
        accessory: UsbAccessory
    ): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == ACTION_USB_ACCESSORY_PERMISSION) {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    deferred.complete(granted)
                }
            }
        }

        val appCtx = context.applicationContext
        val filter = IntentFilter(ACTION_USB_ACCESSORY_PERMISSION)
        ContextCompat.registerReceiver(appCtx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        return try {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val permIntent = Intent(ACTION_USB_ACCESSORY_PERMISSION).apply {
                setPackage(appCtx.packageName)
            }
            val pendingIntent = PendingIntent.getBroadcast(appCtx, 0, permIntent, flags)
            usbManager.requestPermission(accessory, pendingIntent)

            withTimeoutOrNull(30_000L) { deferred.await() } ?: false
        } catch (_: Exception) {
            false
        } finally {
            try {
                appCtx.unregisterReceiver(receiver)
            } catch (_: Exception) {}
        }
    }

    override suspend fun connect(target: String, port: Int): Boolean {
        // El transporte AOA no usa IP/puerto; se conecta vía connectAccessory(context).
        return false
    }

    override suspend fun sendFrame(frame: NfcBridgeFrame): Boolean = withContext(dispatcher) {
        if (_isUsbBridgeReleased.value) return@withContext false
        val out = outputStream ?: return@withContext false
        val bytes = FrameCodec.encode(frame)

        return@withContext try {
            sendMutex.withLock {
                out.write(bytes)
                out.flush()
            }
            true
        } catch (_: Exception) {
            disconnect()
            false
        }
    }

    override suspend fun disconnect() = withContext(dispatcher) {
        readerJob?.cancel()
        readerJob = null

        try { inputStream?.close() } catch (_: Exception) {}
        try { outputStream?.close() } catch (_: Exception) {}
        try { fileDescriptor?.close() } catch (_: Exception) {}
        inputStream = null
        outputStream = null
        fileDescriptor = null
        frameDecoder.reset()

        if (_connectionState.value !is ConnectionState.Disconnected) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    /**
     * Libera el puente USB AOA desde la app móvil.
     */
    suspend fun releaseUsbBridge() {
        _isUsbBridgeReleased.value = true
        disconnect()
    }

    private suspend fun readLoop() {
        val stream = inputStream ?: return
        val buffer = ByteArray(16384)

        try {
            while (scope.isActive) {
                val bytesRead = withContext(dispatcher) { stream.read(buffer) }
                if (bytesRead <= 0) {
                    break
                }
                val frames = frameDecoder.feed(buffer, 0, bytesRead)
                for (frame in frames) {
                    _incomingFrames.emit(frame)
                }
            }
        } catch (_: Exception) {
            // Accesorio desconectado o flujo cerrado
        } finally {
            disconnect()
        }
    }
}
