package com.nfcbridge.bridge.transport

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import com.nfcbridge.bridge.model.TransportType
import com.nfcbridge.protocol.ProtocolFrame
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume

/**
 * Wi-Fi Direct (P2P) transport for routerless peer-to-peer connection with Windows PCs.
 * Queries active [WifiP2pManager] group owner address and establishes a low-latency TCP_NODELAY link.
 */
class WifiDirectTransport(
    context: Context
) : BridgeTransport {

    private val appContext = context.applicationContext
    private val wifiP2pManager = appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private val tcpDelegate = TcpTransport(appContext, TransportType.WIFI_DIRECT)

    override val type: TransportType = TransportType.WIFI_DIRECT
    override val linkState: StateFlow<TransportLinkState> = tcpDelegate.linkState
    override val incomingFrames: SharedFlow<ProtocolFrame> = tcpDelegate.incomingFrames

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError.asStateFlow()

    @SuppressLint("MissingPermission")
    override suspend fun connect(endpoint: TransportEndpoint): Result<Unit> {
        val groupHost = resolveGroupOwnerHost() ?: endpoint.host.takeIf { it.isNotBlank() }
        if (groupHost.isNullOrBlank()) {
            val msg = "No se encontró grupo Wi-Fi Direct activo"
            _lastError.value = msg
            return Result.failure(IOException(msg))
        }
        val result = tcpDelegate.connect(endpoint.copy(host = groupHost))
        if (result.isFailure) {
            _lastError.value = result.exceptionOrNull()?.message
        }
        return result
    }

    override suspend fun send(frameBytes: ByteArray): Result<Unit> = tcpDelegate.send(frameBytes)

    override suspend fun disconnect() {
        tcpDelegate.disconnect()
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveGroupOwnerHost(): String? {
        val manager = wifiP2pManager ?: return null
        val channel = runCatching {
            manager.initialize(appContext, appContext.mainLooper, null)
        }.getOrNull() ?: return null

        return suspendCancellableCoroutine { cont ->
            try {
                manager.requestConnectionInfo(channel) { info: WifiP2pInfo? ->
                    val host = if (info?.groupFormed == true) {
                        info.groupOwnerAddress?.hostAddress
                    } else {
                        null
                    }
                    if (cont.isActive) cont.resume(host)
                }
            } catch (_: SecurityException) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }
}
