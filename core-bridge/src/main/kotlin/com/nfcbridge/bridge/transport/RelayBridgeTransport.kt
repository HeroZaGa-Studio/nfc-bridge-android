package com.nfcbridge.bridge.transport

import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.codec.StreamFrameDecoder
import com.nfcbridge.protocol.model.NfcBridgeFrame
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
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Transporte cliente WebSocket binario (RFC 6455) sobre `wss://` / `ws://`
 * para conectar Android con el Driver Windows a través de `nfc-bridge-relay`
 * cuando ambos dispositivos están en redes distintas (ej. 4G/5G <-> PC).
 */
class RelayBridgeTransport(
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scope: CoroutineScope = CoroutineScope(dispatcher)
) : BridgeTransport {

    override val transportType: TransportType = TransportType.RELAY

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<NfcBridgeFrame>(extraBufferCapacity = 64)
    override val incomingFrames: SharedFlow<NfcBridgeFrame> = _incomingFrames.asSharedFlow()

    private var socket: Socket? = null
    private var inputStream: BufferedInputStream? = null
    private var outputStream: OutputStream? = null

    private val sendMutex = Mutex()
    private val frameDecoder = StreamFrameDecoder()
    private val secureRandom = SecureRandom()
    private var readerJob: Job? = null

    suspend fun connectProfile(profile: PcProfile): Boolean {
        val params = PairingTokenCodec.parse(profile.tokenPin)
        val relayBase = params["relay"]?.takeIf { it.isNotBlank() }
            ?: profile.lastUsedEndpoint.takeIf { it.isNotBlank() }
            ?: com.nfcbridge.bridge.BuildConfig.DEFAULT_RELAY_URL
        val channel = params["channel"]?.takeIf { it.isNotBlank() } ?: ""
        val target = buildWsUrl(relayBase, channel)
        return connect(target, 0)
    }

    override suspend fun connect(target: String, port: Int): Boolean = withContext(dispatcher) {
        disconnect()
        _connectionState.value = ConnectionState.Connecting(target)

        return@withContext try {
            val uri = URI(target.trim())
            val isTls = uri.scheme.equals("wss", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)
            val host = uri.host ?: throw IllegalArgumentException("URL de Relay inválida")
            val isLoopback = host.equals("127.0.0.1") || host.equals("localhost", ignoreCase = true)
            if (!isTls && !isLoopback) {
                throw SecurityException("El Cloud Relay remoto requiere conexión cifrada wss://")
            }
            val resolvedPort = if (uri.port > 0) uri.port else if (isTls) 443 else 80
            val pathAndQuery = buildString {
                append(uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/")
                if (!uri.rawQuery.isNullOrBlank()) {
                    append("?").append(uri.rawQuery)
                }
            }

            val rawSocket: Socket = if (isTls) {
                val base = Socket()
                base.tcpNoDelay = true
                base.connect(InetSocketAddress(host, resolvedPort), 8000)
                val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                val ssl = factory.createSocket(base, host, resolvedPort, true) as SSLSocket
                ssl.sslParameters = ssl.sslParameters.apply {
                    endpointIdentificationAlgorithm = "HTTPS"
                }
                ssl.startHandshake()
                if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host, ssl.session)) {
                    ssl.close()
                    throw SSLHandshakeException("Hostname TLS no coincide con el certificado del Relay")
                }
                ssl
            } else {
                Socket().apply {
                    tcpNoDelay = true
                    connect(InetSocketAddress(host, resolvedPort), 8000)
                }
            }

            val bis = BufferedInputStream(rawSocket.getInputStream())
            val os = rawSocket.getOutputStream()

            val keyBytes = ByteArray(16).also { secureRandom.nextBytes(it) }
            val wsKey = Base64.getEncoder().encodeToString(keyBytes)
            val hostHeader = if ((isTls && resolvedPort == 443) || (!isTls && resolvedPort == 80)) {
                host
            } else {
                "$host:$resolvedPort"
            }

            val handshakeReq = buildString {
                append("GET ").append(pathAndQuery).append(" HTTP/1.1\r\n")
                append("Host: ").append(hostHeader).append("\r\n")
                append("Upgrade: websocket\r\n")
                append("Connection: Upgrade\r\n")
                append("Sec-WebSocket-Key: ").append(wsKey).append("\r\n")
                append("Sec-WebSocket-Version: 13\r\n")
                append("\r\n")
            }
            os.write(handshakeReq.toByteArray(Charsets.US_ASCII))
            os.flush()

            val statusLine = readHttpLine(bis) ?: throw EOFException("Sin respuesta HTTP del Relay")
            if (!statusLine.contains("101")) {
                rawSocket.close()
                throw IllegalStateException("Relay rechazó WebSocket: $statusLine")
            }

            var acceptHeader: String? = null
            while (true) {
                val line = readHttpLine(bis) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0 && line.substring(0, colon).trim().equals("Sec-WebSocket-Accept", ignoreCase = true)) {
                    acceptHeader = line.substring(colon + 1).trim()
                }
            }

            val expectedAccept = computeWsAccept(wsKey)
            if (acceptHeader != expectedAccept) {
                rawSocket.close()
                throw IllegalStateException("Handshake Sec-WebSocket-Accept inválido")
            }

            socket = rawSocket
            inputStream = bis
            outputStream = os
            frameDecoder.reset()
            _connectionState.value = ConnectionState.Connected(host)
            readerJob = scope.launch { readLoop() }
            true
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.Error(e.message ?: "Error al conectar Cloud Relay")
            false
        }
    }

    override suspend fun sendFrame(frame: NfcBridgeFrame): Boolean = withContext(dispatcher) {
        val bytes = FrameCodec.encode(frame)
        writeWsFrame(opcode = 0x02, payload = bytes)
    }

    private suspend fun writeWsFrame(opcode: Int, payload: ByteArray): Boolean = withContext(dispatcher) {
        val out = outputStream ?: return@withContext false
        return@withContext try {
            val mask = ByteArray(4).also { secureRandom.nextBytes(it) }
            val len = payload.size
            val headerSize = when {
                len < 126 -> 2 + 4
                len <= 65535 -> 4 + 4
                else -> 10 + 4
            }
            val packet = ByteArray(headerSize + len)
            packet[0] = (0x80 or (opcode and 0x0F)).toByte()
            var offset = 2
            when {
                len < 126 -> {
                    packet[1] = (0x80 or len).toByte()
                }
                len <= 65535 -> {
                    packet[1] = (0x80 or 126).toByte()
                    packet[2] = ((len ushr 8) and 0xFF).toByte()
                    packet[3] = (len and 0xFF).toByte()
                    offset = 4
                }
                else -> {
                    packet[1] = (0x80 or 127).toByte()
                    val longLen = len.toLong()
                    for (i in 0..7) {
                        packet[2 + i] = ((longLen ushr ((7 - i) * 8)) and 0xFF).toByte()
                    }
                    offset = 10
                }
            }
            System.arraycopy(mask, 0, packet, offset, 4)
            offset += 4
            for (i in 0 until len) {
                packet[offset + i] = (payload[i].toInt() xor mask[i and 3].toInt()).toByte()
            }
            sendMutex.withLock {
                out.write(packet)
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
        val bis = inputStream ?: return
        try {
            while (scope.isActive) {
                val b0 = bis.read()
                if (b0 == -1) break
                val b1 = bis.read()
                if (b1 == -1) break

                val opcode = b0 and 0x0F
                val masked = (b1 and 0x80) != 0
                var len = (b1 and 0x7F).toLong()

                if (len == 126L) {
                    val hi = bis.read()
                    val lo = bis.read()
                    if (hi == -1 || lo == -1) break
                    len = (((hi and 0xFF) shl 8) or (lo and 0xFF)).toLong()
                } else if (len == 127L) {
                    var l = 0L
                    for (i in 0..7) {
                        val b = bis.read()
                        if (b == -1) throw EOFException()
                        l = (l shl 8) or (b and 0xFF).toLong()
                    }
                    len = l
                }

                val maskKey = if (masked) readExact(bis, 4) else null
                if (len < 0 || len > 1024 * 1024) break
                val payload = readExact(bis, len.toInt())
                if (maskKey != null) {
                    for (i in payload.indices) {
                        payload[i] = (payload[i].toInt() xor maskKey[i and 3].toInt()).toByte()
                    }
                }

                when (opcode) {
                    0x01, 0x02, 0x00 -> {
                        val frames = frameDecoder.feed(payload, 0, payload.size)
                        for (f in frames) {
                            _incomingFrames.emit(f)
                        }
                    }
                    0x08 -> break // Close
                    0x09 -> writeWsFrame(opcode = 0x0A, payload = payload) // Ping -> Pong
                }
            }
        } catch (_: Exception) {
        } finally {
            disconnect()
        }
    }

    private fun readExact(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var read = 0
        while (read < count) {
            val n = input.read(buf, read, count - read)
            if (n == -1) throw EOFException("Unexpected EOF in WebSocket frame")
            read += n
        }
        return buf
    }

    private fun readHttpLine(input: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val ch = input.read()
            if (ch == -1) return if (sb.isEmpty()) null else sb.toString()
            if (ch == '\n'.code) break
            if (ch != '\r'.code) sb.append(ch.toChar())
        }
        return sb.toString()
    }

    private fun computeWsAccept(wsKey: String): String {
        val digest = MessageDigest.getInstance("SHA-1")
            .digest((wsKey + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray(Charsets.US_ASCII))
        return Base64.getEncoder().encodeToString(digest)
    }

    companion object {
        fun buildWsUrl(baseUrl: String, channelId: String): String {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val wsBase = when {
                cleanBase.startsWith("https://", ignoreCase = true) -> "wss://${cleanBase.substring(8)}"
                cleanBase.startsWith("http://", ignoreCase = true) -> "ws://${cleanBase.substring(7)}"
                cleanBase.startsWith("ws://", ignoreCase = true) || cleanBase.startsWith("wss://", ignoreCase = true) -> cleanBase
                else -> "wss://$cleanBase"
            }
            if (wsBase.contains("/ws/")) {
                return if (wsBase.contains("role=")) wsBase else "$wsBase?role=mobile"
            }
            val cleanChannel = channelId.trim()
            return "$wsBase/ws/$cleanChannel?role=mobile"
        }
    }
}
