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
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.SocketFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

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
        connectOnFactory(target, port, SocketFactory.getDefault(), null, null)

    suspend fun connectPinned(
        target: String,
        port: Int,
        expectedCertSha256: String?,
        onCertObserved: ((String) -> Unit)? = null
    ): Boolean = connectOnFactory(
        target = target,
        port = port,
        socketFactory = SocketFactory.getDefault(),
        expectedCertSha256 = expectedCertSha256,
        onCertObserved = onCertObserved
    )

    /**
     * Abre la conexión TCP+TLS usando un [SocketFactory] específico (útil para enlazar sockets
     * directamente a una interfaz de red P2P / Wi-Fi Direct sin router) y verifica pinning SHA-256.
     */
    suspend fun connectOnFactory(
        target: String,
        port: Int,
        socketFactory: SocketFactory,
        expectedCertSha256: String? = null,
        onCertObserved: ((String) -> Unit)? = null
    ): Boolean = withContext(dispatcher) {
        disconnect()

        _connectionState.value = ConnectionState.Connecting("$target:$port")
        val expectedBytes = decodeExpectedSha256(expectedCertSha256)

        return@withContext try {
            val rawSock = socketFactory.createSocket()
            rawSock.tcpNoDelay = true
            rawSock.keepAlive = true
            rawSock.connect(InetSocketAddress(target, port), 5000)

            var observedSha256: String? = null
            val trustManager = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}

                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                    val leaf = chain?.firstOrNull()
                        ?: throw CertificateException("El servidor no presentó certificado TLS")
                    val digestBytes = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)
                    val actualHex = digestBytes.joinToString("") { "%02x".format(it) }
                    if (expectedBytes != null) {
                        if (!MessageDigest.isEqual(digestBytes, expectedBytes)) {
                            throw CertificateException("Huella TLS de la PC no coincide con el QR")
                        }
                    }
                    observedSha256 = actualHex
                }

                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }

            val sslContext = SSLContext.getInstance("TLS")
            sslContext.init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
            val sslSock = sslContext.socketFactory.createSocket(rawSock, target, port, true) as SSLSocket
            sslSock.tcpNoDelay = true
            sslSock.keepAlive = true
            sslSock.soTimeout = 5000
            try {
                sslSock.startHandshake()
            } catch (e: Exception) {
                try { sslSock.close() } catch (_: Exception) {}
                throw e
            }
            sslSock.soTimeout = 0 // Bloqueante hasta que haya bytes

            if (expectedBytes == null) {
                observedSha256?.let { fp -> onCertObserved?.invoke(fp) }
            }

            socket = sslSock
            inputStream = sslSock.getInputStream()
            outputStream = sslSock.getOutputStream()

            frameDecoder.reset()
            _connectionState.value = ConnectionState.Connected("$target:$port")

            // Iniciar bucle de lectura en segundo plano
            readerJob = scope.launch { readLoop() }

            true
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.Error(e.message ?: "Failed to connect TLS/TCP socket")
            false
        }
    }

    private fun decodeExpectedSha256(raw: String?): ByteArray? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (trimmed.length == 64 && trimmed.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            return hexToBytes(trimmed.lowercase())
        }
        return try {
            val decoded = android.util.Base64.decode(
                trimmed,
                android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP
            )
            decoded.takeIf { it.size == 32 }
        } catch (_: Exception) {
            null
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            out[i] = hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return out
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
