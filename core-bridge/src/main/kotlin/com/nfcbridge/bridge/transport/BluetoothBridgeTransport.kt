package com.nfcbridge.bridge.transport

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.codec.StreamFrameDecoder
import com.nfcbridge.protocol.model.NfcBridgeFrame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Transporte Bluetooth RFCOMM SPP para enlace inalámbrico directo PC <-> Android.
 */
class BluetoothBridgeTransport(
    private val context: Context? = null,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) : BridgeTransport {

    companion object {
        // UUID dedicado de NFC Bridge Driver ("NFCBRIDGE-SPP001") para evitar colisión con puertos COM
        val NFC_BRIDGE_UUID: UUID = UUID.fromString("4e464342-5249-4447-452d-535050303031")

        fun getAdapter(ctx: Context): BluetoothAdapter? {
            val manager = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            return manager?.adapter
        }

        fun hasConnectPermission(ctx: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }
    }

    override val transportType: TransportType = TransportType.BLUETOOTH

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<NfcBridgeFrame>(extraBufferCapacity = 64)
    override val incomingFrames: Flow<NfcBridgeFrame> = _incomingFrames.asSharedFlow()

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private var readJob: Job? = null
    private val sendMutex = Mutex()

    @SuppressLint("MissingPermission")
    suspend fun connectDevice(device: BluetoothDevice): Boolean = withContext(Dispatchers.IO) {
        val ctx = context
        if (ctx != null && !hasConnectPermission(ctx)) {
            _connectionState.value = ConnectionState.Error("Permiso Bluetooth requerido")
            return@withContext false
        }

        val displayName = try {
            device.name ?: device.address
        } catch (_: SecurityException) {
            device.address
        }

        readJob?.cancel()
        readJob = null
        closeSocketSilently()
        _connectionState.value = ConnectionState.Connecting(displayName)

        if (ctx != null) {
            try {
                val adapter = getAdapter(ctx)
                if (adapter?.isDiscovering == true) {
                    adapter.cancelDiscovery()
                    delay(250L)
                }
            } catch (_: SecurityException) {}
        }

        val startNs = System.nanoTime()
        var lastError: Exception? = null
        var connectedSocket: BluetoothSocket? = null

        val strategies: List<Pair<String, () -> BluetoothSocket>> = listOf(
            "secure-sdp" to { device.createRfcommSocketToServiceRecord(NFC_BRIDGE_UUID) },
            "insecure-sdp" to { device.createInsecureRfcommSocketToServiceRecord(NFC_BRIDGE_UUID) }
        )

        for ((label, factory) in strategies) {
            var candidate: BluetoothSocket? = null
            try {
                candidate = factory()
                candidate.connect()
                connectedSocket = candidate
                break
            } catch (e: Exception) {
                lastError = e
                Log.w("BluetoothTransport", "RFCOMM $label falló hacia ${device.address}: ${e.message}")
                try { candidate?.close() } catch (_: Exception) {}
            }
        }

        // Tercer intento tras refrescar SDP remoto (útil si Windows reasignó canal RFCOMM dinámico)
        if (connectedSocket == null) {
            try {
                device.fetchUuidsWithSdp()
                delay(350L)
                val retrySock = device.createInsecureRfcommSocketToServiceRecord(NFC_BRIDGE_UUID)
                try {
                    retrySock.connect()
                    connectedSocket = retrySock
                } catch (e: Exception) {
                    lastError = e
                    Log.w("BluetoothTransport", "RFCOMM post-SDP falló hacia ${device.address}: ${e.message}")
                    try { retrySock.close() } catch (_: Exception) {}
                }
            } catch (e: Exception) {
                lastError = e
            }
        }

        if (connectedSocket == null) {
            _connectionState.value = ConnectionState.Error(
                "Bluetooth error: ${lastError?.message ?: "No se pudo conectar RFCOMM"}"
            )
            closeSocketSilently()
            return@withContext false
        }

        return@withContext try {
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            socket = connectedSocket
            inputStream = connectedSocket.inputStream
            outputStream = connectedSocket.outputStream

            _connectionState.value = ConnectionState.Connected(displayName, latencyMs)
            startReading()
            true
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.Error("Bluetooth error: ${e.message ?: "RFCOMM"}")
            try { connectedSocket.close() } catch (_: Exception) {}
            closeSocketSilently()
            false
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun connect(target: String, port: Int): Boolean = withContext(Dispatchers.IO) {
        val ctx = context ?: run {
            _connectionState.value = ConnectionState.Error("Contexto no disponible para Bluetooth")
            return@withContext false
        }
        val adapter = getAdapter(ctx) ?: run {
            _connectionState.value = ConnectionState.Error("Adaptador Bluetooth no disponible")
            return@withContext false
        }
        if (!adapter.isEnabled) {
            _connectionState.value = ConnectionState.Error("Bluetooth desactivado")
            return@withContext false
        }
        if (!hasConnectPermission(ctx)) {
            _connectionState.value = ConnectionState.Error("Permiso BLUETOOTH_CONNECT faltante")
            return@withContext false
        }

        val normalizedMac = target.trim().uppercase()
        val device = try {
            adapter.getRemoteDevice(normalizedMac)
        } catch (_: IllegalArgumentException) {
            _connectionState.value = ConnectionState.Error("Dirección MAC Bluetooth inválida")
            return@withContext false
        }

        connectDevice(device)
    }

    override suspend fun sendFrame(frame: NfcBridgeFrame): Boolean = withContext(Dispatchers.IO) {
        sendMutex.withLock {
            val out = outputStream ?: return@withContext false
            try {
                val bytes = FrameCodec.encode(frame)
                out.write(bytes)
                out.flush()
                true
            } catch (_: Exception) {
                closeSocketSilently()
                if (_connectionState.value !is ConnectionState.Error) {
                    _connectionState.value = ConnectionState.Disconnected
                }
                false
            }
        }
    }

    override suspend fun disconnect(): Unit = withContext(Dispatchers.IO) {
        readJob?.cancel()
        readJob = null
        closeSocketSilently()
        _connectionState.value = ConnectionState.Disconnected
    }

    private fun closeSocketSilently() {
        try {
            inputStream?.close()
            outputStream?.close()
            socket?.close()
        } catch (_: Exception) {}
        inputStream = null
        outputStream = null
        socket = null
    }

    private fun startReading() {
        val stream = inputStream ?: return
        readJob?.cancel()
        readJob = scope.launch(Dispatchers.IO) {
            val decoder = StreamFrameDecoder()
            val buffer = ByteArray(4096)
            try {
                while (isActive) {
                    val bytesRead = stream.read(buffer)
                    if (bytesRead <= 0) break
                    val frames = decoder.feed(buffer, 0, bytesRead)
                    for (frame in frames) {
                        _incomingFrames.emit(frame)
                    }
                }
            } catch (_: Exception) {
            } finally {
                closeSocketSilently()
                if (_connectionState.value !is ConnectionState.Error) {
                    _connectionState.value = ConnectionState.Disconnected
                }
            }
        }
    }
}
