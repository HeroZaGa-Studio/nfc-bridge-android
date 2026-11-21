package com.nfcbridge.bridge.transport

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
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
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Ultra-low-latency TCP socket transport with `TCP_NODELAY = true` (Nagle disabled)
 * and optional Android NsdManager (mDNS/ZeroConf `_nfcbridge._tcp.`) LAN discovery.
 */
class TcpTransport(
    context: Context,
    override val type: TransportType = TransportType.TCP_WIFI
) : BridgeTransport {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val decoder = StreamFrameDecoder()

    private var socket: Socket? = null
    private var readerJob: Job? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _linkState = MutableStateFlow(TransportLinkState.IDLE)
    override val linkState: StateFlow<TransportLinkState> = _linkState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<ProtocolFrame>(extraBufferCapacity = 64)
    override val incomingFrames: SharedFlow<ProtocolFrame> = _incomingFrames.asSharedFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _discoveredServices = MutableStateFlow<List<String>>(emptyList())
    val discoveredServices: StateFlow<List<String>> = _discoveredServices.asStateFlow()

    override suspend fun connect(endpoint: TransportEndpoint): Result<Unit> = withContext(Dispatchers.IO) {
        disconnect()
        _linkState.value = TransportLinkState.CONNECTING
        _lastError.value = null
        decoder.reset()

        runCatching {
            val newSocket = Socket().apply {
                tcpNoDelay = true
                keepAlive = true
                receiveBufferSize = 32 * 1024
                sendBufferSize = 32 * 1024
                connect(InetSocketAddress(endpoint.host, endpoint.port), CONNECT_TIMEOUT_MS)
            }
            socket = newSocket
            _linkState.value = TransportLinkState.CONNECTED
            startReadLoop(newSocket)
        }.onFailure { err ->
            _lastError.value = err.message ?: "Error de conexión TCP"
            _linkState.value = TransportLinkState.ERROR
            runCatching { socket?.close() }
            socket = null
        }
    }

    override suspend fun send(frameBytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                val activeSocket = socket ?: throw IOException("Socket TCP no conectado")
                val out = activeSocket.getOutputStream()
                out.write(frameBytes)
                out.flush()
            }.onFailure { err ->
                _lastError.value = err.message ?: "Error al enviar trama TCP"
            }
        }
    }

    override suspend fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        withContext(Dispatchers.IO) {
            runCatching { socket?.close() }
            socket = null
        }
        decoder.reset()
        _linkState.value = TransportLinkState.IDLE
    }

    fun startMdnsDiscovery() {
        val nsd = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        stopMdnsDiscovery()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsd.stopServiceDiscovery(this) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsd.stopServiceDiscovery(this) }
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                val name = serviceInfo.serviceName ?: return
                val current = _discoveredServices.value
                if (name !in current) {
                    _discoveredServices.value = current + name
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val name = serviceInfo.serviceName ?: return
                _discoveredServices.value = _discoveredServices.value - name
            }
        }
        discoveryListener = listener
        runCatching {
            nsd.discoverServices(MDNS_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopMdnsDiscovery() {
        val listener = discoveryListener ?: return
        discoveryListener = null
        val nsd = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        runCatching { nsd.stopServiceDiscovery(listener) }
    }

    private fun startReadLoop(activeSocket: Socket) {
        readerJob = scope.launch {
            val buffer = ByteArray(4096)
            try {
                val input = activeSocket.getInputStream()
                while (isActive && !activeSocket.isClosed) {
                    val bytesRead = input.read(buffer)
                    if (bytesRead < 0) {
                        break
                    }
                    val frames = decoder.feed(buffer, bytesRead) { decodeErr ->
                        _lastError.value = decodeErr.message
                    }
                    for (frame in frames) {
                        _incomingFrames.tryEmit(frame)
                    }
                }
            } catch (err: IOException) {
                if (isActive) {
                    _lastError.value = err.message ?: "Conexión TCP interrumpida"
                }
            } finally {
                if (_linkState.value == TransportLinkState.CONNECTED) {
                    _linkState.value = TransportLinkState.IDLE
                }
            }
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 3_500
        const val MDNS_SERVICE_TYPE = "_nfcbridge._tcp."
    }
}
