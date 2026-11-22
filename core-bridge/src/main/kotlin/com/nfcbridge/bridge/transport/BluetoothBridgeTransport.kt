package com.nfcbridge.bridge.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.codec.StreamFrameDecoder
import com.nfcbridge.protocol.model.NfcBridgeFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Transporte Bluetooth SPP (Serial Port Profile) para enlace inalámbrico directo PC <-> Android.
 */
class BluetoothBridgeTransport : BridgeTransport {

    companion object {
        // UUID estándar SPP (Serial Port Profile)
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    override val transportType: TransportType = TransportType.BLUETOOTH

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<NfcBridgeFrame>(extraBufferCapacity = 64)
    override val incomingFrames: Flow<NfcBridgeFrame> = _incomingFrames.asSharedFlow()

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    @SuppressLint("MissingPermission")
    suspend fun connectDevice(device: BluetoothDevice): Boolean = withContext(Dispatchers.IO) {
        try {
            _connectionState.value = ConnectionState.Connecting(device.name ?: device.address)
            val btSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            btSocket.connect()

            socket = btSocket
            inputStream = btSocket.inputStream
            outputStream = btSocket.outputStream

            _connectionState.value = ConnectionState.Connected(device.name ?: device.address)
            startReading()
            true
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.Error("Error Bluetooth: ${e.message}")
            disconnect()
            false
        }
    }

    override suspend fun connect(target: String, port: Int): Boolean {
        // Para Bluetooth, target representa la dirección MAC del dispositivo PC
        return false // Requiere invocación a connectDevice con permisos
    }

    override suspend fun sendFrame(frame: NfcBridgeFrame): Boolean = withContext(Dispatchers.IO) {
        val out = outputStream ?: return@withContext false
        try {
            val bytes = FrameCodec.encode(frame)
            out.write(bytes)
            out.flush()
            true
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun disconnect(): Unit = withContext(Dispatchers.IO) {
        try {
            inputStream?.close()
            outputStream?.close()
            socket?.close()
        } catch (_: Exception) {}
        inputStream = null
        outputStream = null
        socket = null
        _connectionState.value = ConnectionState.Disconnected
    }

    private fun startReading() {
        val stream = inputStream ?: return
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launchReadLoop(stream)
    }

    private fun kotlinx.coroutines.CoroutineScope.launchReadLoop(stream: InputStream) {
        kotlinx.coroutines.launch(Dispatchers.IO) {
            val decoder = StreamFrameDecoder()
            val buffer = ByteArray(2048)
            try {
                while (true) {
                    val bytesRead = stream.read(buffer)
                    if (bytesRead == -1) break
                    val frames = decoder.feed(buffer, 0, bytesRead)
                    for (frame in frames) {
                        _incomingFrames.tryEmit(frame)
                    }
                }
            } catch (_: Exception) {}
            disconnect()
        }
    }
}
