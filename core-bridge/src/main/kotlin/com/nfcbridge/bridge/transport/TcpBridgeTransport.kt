package com.nfcbridge.bridge.transport

import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.codec.StreamFrameDecoder
import com.nfcbridge.protocol.model.NfcBridgeFrame
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.SocketFactory

/**
 * Transporte cliente TCP de ultra baja latencia con StreamFrameDecoder integrado.
 */
class TcpBridgeTransport(
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scope: CoroutineScope = CoroutineScope(dispatcher)
) : BridgeTransport {

    override val transportType: TransportType = TransportType.TCP

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<NfcBridgeFrame>(extraBufferCapacity = 64)
    override val incomingFrames: SharedFlow<NfcBridgeFrame> = _incomingFrames.asSharedFlow()

    private var socket: Socket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    private val sendMutex = Mutex()
    private val frameDecoder = StreamFrameDecoder()
    private var readerJob: Job? = null

    override suspend fun connect(target: String, port: Int): Boolean =
        connectOnFactory(target, port, SocketFactory.getDefault())

    /**
     * Abre la conexión TCP usando un [SocketFactory] específico (útil para enlazar sockets
     * directamente a una interfaz de red P2P / Wi-Fi Direct sin router).
     */
    suspend fun connectOnFactory(
        target: String,
        port: Int,
        socketFactory: SocketFactory
    ): Boolean = withContext(dispatcher) {
        disconnect()

        _connectionState.value = ConnectionState.Connecting("$target:$port")

        return@withContext try {
            val sock = socketFactory.createSocket()
            sock.tcpNoDelay = true
            sock.keepAlive = true
            sock.soTimeout = 0 // Bloqueante hasta que haya bytes
            sock.connect(InetSocketAddress(target, port), 5000)

            socket = sock
            inputStream = sock.getInputStream()
            outputStream = sock.getOutputStream()

            frameDecoder.reset()
            _connectionState.value = ConnectionState.Connected("$target:$port")

            // Iniciar bucle de lectura en segundo plano
            readerJob = scope.launch { readLoop() }

            true
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.Error(e.message ?: "Failed to connect TCP socket")
            false
        }
    }

    override suspend fun sendFrame(frame: NfcBridgeFrame): Boolean = withContext(dispatcher) {
        val out = outputStream ?: return@withContext false
        val bytes = FrameCodec.encode(frame)

        return@withContext try {
            sendMutex.withLock {
                out.write(bytes)
                out.flush()
            }
            true
        } catch (e: Exception) {
            disconnect()
            false
        }
    }

    override suspend fun disconnect() = withContext(dispatcher) {
        readerJob?.cancel()
        readerJob = null

        try { socket?.close() } catch (_: Exception) {}
        socket = null
        inputStream = null
        outputStream = null
        frameDecoder.reset()

        if (_connectionState.value !is ConnectionState.Disconnected) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    private suspend fun readLoop() {
        val inStream = inputStream ?: return
        val buffer = ByteArray(2048)

        try {
            while (scope.isActive) {
                val bytesRead = withContext(dispatcher) { inStream.read(buffer) }
                if (bytesRead == -1) {
                    break // Conexión cerrada por el host
                }
                if (bytesRead > 0) {
                    val frames = frameDecoder.feed(buffer, 0, bytesRead)
                    for (frame in frames) {
                        _incomingFrames.emit(frame)
                    }
                }
            }
        } catch (_: Exception) {
            // Error de conexión o socket cerrado
        } finally {
            disconnect()
        }
    }
}
