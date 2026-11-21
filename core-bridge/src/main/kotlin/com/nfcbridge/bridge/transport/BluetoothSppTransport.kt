package com.nfcbridge.bridge.transport

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.nfcbridge.bridge.model.TransportType
import com.nfcbridge.protocol.ProtocolFrame
import com.nfcbridge.protocol.StreamFrameDecoder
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
import java.io.IOException
import java.util.UUID

/**
 * Bluetooth Serial Port Profile (RFCOMM SPP) transport for direct wireless PC bridging
 * without Wi-Fi infrastructure.
 */
class BluetoothSppTransport(
    context: Context
) : BridgeTransport {

    private val appContext = context.applicationContext
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val decoder = StreamFrameDecoder()

    private var btSocket: BluetoothSocket? = null
    private var readerJob: Job? = null

    override val type: TransportType = TransportType.BLUETOOTH_SPP

    private val _linkState = MutableStateFlow(TransportLinkState.IDLE)
    override val linkState: StateFlow<TransportLinkState> = _linkState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<ProtocolFrame>(extraBufferCapacity = 64)
    override val incomingFrames: SharedFlow<ProtocolFrame> = _incomingFrames.asSharedFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun connect(endpoint: TransportEndpoint): Result<Unit> = withContext(Dispatchers.IO) {
        disconnect()
        if (!hasBluetoothPermission()) {
            val err = "Se requiere permiso BLUETOOTH_CONNECT"
            _lastError.value = err
            _linkState.value = TransportLinkState.ERROR
            return@withContext Result.failure(SecurityException(err))
        }

        val adapter = bluetoothManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            val err = "Bluetooth desactivado o no disponible"
            _lastError.value = err
            _linkState.value = TransportLinkState.ERROR
            return@withContext Result.failure(IOException(err))
        }

        val mac = endpoint.bluetoothAddress.ifBlank {
            adapter.bondedDevices?.firstOrNull()?.address.orEmpty()
        }
        if (mac.isBlank()) {
            val err = "No hay ninguna PC emparejada por Bluetooth"
            _lastError.value = err
            _linkState.value = TransportLinkState.ERROR
            return@withContext Result.failure(IOException(err))
        }

        _linkState.value = TransportLinkState.CONNECTING
        _lastError.value = null
        decoder.reset()

        runCatching {
            val device = adapter.getRemoteDevice(mac)
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            btSocket = socket
            _linkState.value = TransportLinkState.CONNECTED
            startReadLoop(socket)
        }.onFailure { err ->
            _lastError.value = err.message ?: "Error al abrir canal RFCOMM SPP"
            _linkState.value = TransportLinkState.ERROR
            runCatching { btSocket?.close() }
            btSocket = null
        }
    }

    override suspend fun send(frameBytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                val active = btSocket ?: throw IOException("Socket Bluetooth SPP cerrado")
                active.outputStream.write(frameBytes)
                active.outputStream.flush()
            }
        }
    }

    override suspend fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        withContext(Dispatchers.IO) {
            runCatching { btSocket?.close() }
            btSocket = null
        }
        decoder.reset()
        _linkState.value = TransportLinkState.IDLE
    }

    private fun startReadLoop(socket: BluetoothSocket) {
        readerJob = scope.launch {
            val buffer = ByteArray(4096)
            try {
                val input = socket.inputStream
                while (isActive && socket.isConnected) {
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
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
