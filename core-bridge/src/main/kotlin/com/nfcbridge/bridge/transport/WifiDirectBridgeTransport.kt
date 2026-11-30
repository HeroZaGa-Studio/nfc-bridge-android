package com.nfcbridge.bridge.transport

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.protocol.model.NfcBridgeFrame
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * Credenciales de enlace Wi-Fi Direct almacenadas de forma compacta en [PcProfile.tokenPin].
 */
data class WifiDirectCredentials(
    val p2pAddress: String? = null,
    val ssid: String? = null,
    val passphrase: String? = null
) {
    val hasSoftAp: Boolean get() = !ssid.isNullOrBlank() && !passphrase.isNullOrBlank()
    val hasP2p: Boolean get() = !p2pAddress.isNullOrBlank()

    fun encode(): String {
        val pairs = buildList {
            if (!p2pAddress.isNullOrBlank()) add("p2p=${enc(p2pAddress)}")
            if (!ssid.isNullOrBlank()) add("ssid=${enc(ssid)}")
            if (!passphrase.isNullOrBlank()) add("pass=${enc(passphrase)}")
        }
        return pairs.joinToString("&")
    }

    companion object {
        private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
        private fun dec(value: String): String = URLDecoder.decode(value, "UTF-8")

        fun decode(raw: String?): WifiDirectCredentials {
            if (raw.isNullOrBlank()) return WifiDirectCredentials()
            var p2p: String? = null
            var ssid: String? = null
            var pass: String? = null
            for (part in raw.split('&')) {
                val eq = part.indexOf('=')
                if (eq <= 0) continue
                val key = part.substring(0, eq)
                val value = try {
                    dec(part.substring(eq + 1))
                } catch (_: Exception) {
                    continue
                }.takeIf { it.isNotBlank() } ?: continue
                when (key) {
                    "p2p" -> p2p = value
                    "ssid" -> ssid = value
                    "pass" -> pass = value
                }
            }
            return WifiDirectCredentials(
                p2pAddress = p2p,
                ssid = ssid,
                passphrase = pass
            )
        }
    }
}

/**
 * Transporte Wi-Fi Direct (P2P nativo + Legacy SoftAP automático) sin necesidad de router.
 *
 * Modos soportados:
 * 1. **Legacy SoftAP automático (`WifiNetworkSpecifier`, Android 10+)**: se conecta a la red
 *    `DIRECT-NB-...` publicada por Windows (`WiFiDirectLegacySettings`) y enlaza el socket TCP
 *    directamente al [Network.getSocketFactory] asignado.
 * 2. **P2P nativo (`WifiP2pManager`)**: negocia el grupo Wi-Fi Direct con el adaptador Windows,
 *    resuelve la IP del Group Owner y abre el socket TCP en el puerto 45362.
 * 3. **Fallback IP directa**: si ya hay un grupo activo o se ingresa una IP P2P directa
 *    (p. ej. `192.168.137.1` / `192.168.49.1`), abre TCP directo al puerto indicado.
 */
class WifiDirectBridgeTransport(
    private val context: Context? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scope: CoroutineScope = CoroutineScope(dispatcher),
    private val underlyingTcp: TcpBridgeTransport = TcpBridgeTransport(dispatcher = dispatcher, scope = scope)
) : BridgeTransport {

    companion object {
        const val DEFAULT_SOFTAP_HOST = "192.168.137.1"
        const val DEFAULT_PORT = 45362
        private const val LINK_SETUP_TIMEOUT_MS = 22_000L
        private val IPV4_REGEX = Regex("""^\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}$""")
        private val MAC_REGEX = Regex("""^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$""")

        fun hasRequiredPermissions(ctx: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.NEARBY_WIFI_DEVICES) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
            }
        }
    }

    override val transportType: TransportType = TransportType.WIFI_DIRECT

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()
    override val incomingFrames: Flow<NfcBridgeFrame> = underlyingTcp.incomingFrames

    private val isNegotiating = AtomicBoolean(false)

    @Volatile
    private var activeNetworkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    private var activeP2pChannel: WifiP2pManager.Channel? = null

    private var tcpStateForwardJob: Job? = null

    private fun ensureTcpStateForwarding() {
        if (tcpStateForwardJob?.isActive == true) return
        tcpStateForwardJob = scope.launch {
            underlyingTcp.connectionState.collect { tcpState ->
                if (!isNegotiating.get()) {
                    _connectionState.value = tcpState
                }
            }
        }
    }

    suspend fun connectProfile(
        profile: PcProfile,
        onCertObserved: ((String) -> Unit)? = null
    ): Boolean {
        val creds = WifiDirectCredentials.decode(profile.tokenPin)
        val expectedCert = PairingTokenCodec.extractCertSha256(profile.tokenPin)
        val endpoint = profile.lastUsedEndpoint.trim()
        val port = profile.lastPort.takeIf { it > 0 } ?: DEFAULT_PORT
        return connectWithCredentials(endpoint, port, creds, expectedCert, onCertObserved)
    }

    override suspend fun connect(target: String, port: Int): Boolean {
        val trimmed = target.trim()
        val resolvedCreds = if (MAC_REGEX.matches(trimmed)) {
            WifiDirectCredentials(p2pAddress = trimmed)
        } else {
            WifiDirectCredentials()
        }
        return connectWithCredentials(trimmed, port, resolvedCreds, null, null)
    }

    private suspend fun connectWithCredentials(
        target: String,
        port: Int,
        creds: WifiDirectCredentials,
        expectedCertSha256: String?,
        onCertObserved: ((String) -> Unit)?
    ): Boolean {
        disconnect()
        ensureTcpStateForwarding()
        isNegotiating.set(true)
        _connectionState.value = ConnectionState.Connecting("Wi-Fi Direct")

        return try {
            val targetPort = port.takeIf { it > 0 } ?: DEFAULT_PORT
            var connected = false

            // 1. Priorizar Legacy SoftAP automático si hay credenciales SSID/Passphrase (Android 10+)
            if (creds.hasSoftAp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val hostCandidate = target.takeIf { IPV4_REGEX.matches(it) } ?: DEFAULT_SOFTAP_HOST
                connected = connectViaSoftApSpecifier(
                    ssid = creds.ssid.orEmpty(),
                    passphrase = creds.passphrase.orEmpty(),
                    preferredHost = hostCandidate,
                    port = targetPort,
                    expectedCertSha256 = expectedCertSha256,
                    onCertObserved = onCertObserved
                )
            }

            // 2. Enlace Wi-Fi Direct P2P nativo (WifiP2pManager) si tenemos MAC P2P y aún no conectó
            if (!connected && creds.hasP2p) {
                connected = connectViaNativeP2p(
                    creds.p2pAddress.orEmpty(),
                    targetPort,
                    expectedCertSha256,
                    onCertObserved
                )
            }

            // 3. Fallback TCP directo sobre IP ya activa (p. ej. grupo P2P existente o entrada manual)
            if (!connected && IPV4_REGEX.matches(target)) {
                isNegotiating.set(false)
                connected = underlyingTcp.connectPinned(target, targetPort, expectedCertSha256, onCertObserved)
            }

            if (!connected && _connectionState.value !is ConnectionState.Error) {
                _connectionState.value = ConnectionState.Error(
                    "No se pudo establecer el enlace Wi-Fi Direct con la PC"
                )
            }
            connected
        } finally {
            isNegotiating.set(false)
        }
    }

    private suspend fun connectViaSoftApSpecifier(
        ssid: String,
        passphrase: String,
        preferredHost: String,
        port: Int,
        expectedCertSha256: String?,
        onCertObserved: ((String) -> Unit)?
    ): Boolean {
        val appCtx = context?.applicationContext ?: return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false

        val connectivityManager = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false

        _connectionState.value = ConnectionState.Connecting(ssid)

        val specifier = try {
            WifiNetworkSpecifier.Builder()
                .setSsid(ssid)
                .setWpa2Passphrase(passphrase)
                .build()
        } catch (_: Exception) {
            _connectionState.value = ConnectionState.Error(
                "Credenciales Wi-Fi Direct SoftAP ($ssid) inválidas"
            )
            return false
        }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(specifier)
            .build()

        val boundNetwork = withTimeoutOrNull(LINK_SETUP_TIMEOUT_MS) {
            suspendCancellableCoroutine<Network?> { cont ->
                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        if (cont.isActive) cont.resume(network)
                    }

                    override fun onUnavailable() {
                        if (cont.isActive) cont.resume(null)
                    }

                    override fun onLost(network: Network) {
                        if (activeNetworkCallback === this) {
                            scope.launch { disconnect() }
                        }
                    }
                }
                activeNetworkCallback = callback
                try {
                    connectivityManager.requestNetwork(request, callback)
                } catch (_: Exception) {
                    activeNetworkCallback = null
                    if (cont.isActive) cont.resume(null)
                }

                cont.invokeOnCancellation {
                    releaseSoftApNetwork()
                }
            }
        }

        if (boundNetwork == null) {
            releaseSoftApNetwork()
            _connectionState.value = ConnectionState.Error(
                "Wi-Fi Direct SoftAP ($ssid) no disponible o rechazado"
            )
            return false
        }

        // Dar margen a DHCP en el adaptador virtual de Windows antes de abrir TCP
        delay(300L)

        val candidates = buildList {
            if (IPV4_REGEX.matches(preferredHost)) add(preferredHost)
            val dhcpIp = connectivityManager.getLinkProperties(boundNetwork)
                ?.let { lp ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        lp.dhcpServerAddress?.hostAddress
                    } else {
                        null
                    }
                }
            if (!dhcpIp.isNullOrBlank() && IPV4_REGEX.matches(dhcpIp) && !contains(dhcpIp)) {
                add(dhcpIp)
            }
            if (!contains(DEFAULT_SOFTAP_HOST)) add(DEFAULT_SOFTAP_HOST)
        }

        for (candidateIp in candidates) {
            isNegotiating.set(false)
            if (underlyingTcp.connectOnFactory(
                    candidateIp,
                    port,
                    boundNetwork.socketFactory,
                    expectedCertSha256,
                    onCertObserved
                )
            ) {
                return true
            }
            isNegotiating.set(true)
        }

        releaseSoftApNetwork()
        return false
    }

    @SuppressLint("MissingPermission")
    private suspend fun connectViaNativeP2p(
        deviceAddress: String,
        port: Int,
        expectedCertSha256: String?,
        onCertObserved: ((String) -> Unit)?
    ): Boolean {
        val appCtx = context?.applicationContext ?: return false
        if (!hasRequiredPermissions(appCtx)) {
            _connectionState.value = ConnectionState.Error(
                "Falta permiso de dispositivos Wi-Fi cercanos para Wi-Fi Direct"
            )
            return false
        }

        val manager = appCtx.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager ?: run {
            _connectionState.value = ConnectionState.Error("Este dispositivo no soporta Wi-Fi Direct")
            return false
        }
        closeP2pChannel(activeP2pChannel)
        activeP2pChannel = null
        val channel = manager.initialize(appCtx, Looper.getMainLooper(), null) ?: return false
        activeP2pChannel = channel

        _connectionState.value = ConnectionState.Connecting("P2P $deviceAddress")

        val groupOwnerIp = withTimeoutOrNull(LINK_SETUP_TIMEOUT_MS) {
            suspendCancellableCoroutine<String?> { cont ->
                var receiverRegistered = true
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        if (intent?.action == WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION) {
                            try {
                                manager.requestConnectionInfo(channel) { info ->
                                    val goIp = info?.groupOwnerAddress?.takeIf { it is Inet4Address }?.hostAddress
                                        ?: info?.groupOwnerAddress?.hostAddress
                                    if (info?.groupFormed == true && !goIp.isNullOrBlank() && cont.isActive) {
                                        cont.resume(goIp)
                                    }
                                }
                            } catch (_: Exception) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    }
                }

                ContextCompat.registerReceiver(
                    appCtx,
                    receiver,
                    IntentFilter(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION),
                    ContextCompat.RECEIVER_EXPORTED
                )

                fun cleanupReceiver() {
                    if (receiverRegistered) {
                        receiverRegistered = false
                        try {
                            appCtx.unregisterReceiver(receiver)
                        } catch (_: Exception) {}
                    }
                }

                cont.invokeOnCancellation {
                    cleanupReceiver()
                }

                val config = WifiP2pConfig().apply {
                    this.deviceAddress = deviceAddress
                    wps.setup = WpsInfo.PBC
                }

                try {
                    manager.connect(channel, config, object : WifiP2pManager.ActionListener {
                        override fun onSuccess() {
                            // Revisar también si el grupo ya estaba formado de inmediato
                            try {
                                manager.requestConnectionInfo(channel) { info ->
                                    val goIp = info?.groupOwnerAddress?.takeIf { it is Inet4Address }?.hostAddress
                                        ?: info?.groupOwnerAddress?.hostAddress
                                    if (info?.groupFormed == true && !goIp.isNullOrBlank() && cont.isActive) {
                                        cleanupReceiver()
                                        cont.resume(goIp)
                                    }
                                }
                            } catch (_: Exception) {
                                cleanupReceiver()
                                if (cont.isActive) cont.resume(null)
                            }
                        }

                        override fun onFailure(reason: Int) {
                            cleanupReceiver()
                            if (cont.isActive) cont.resume(null)
                        }
                    })
                } catch (_: Exception) {
                    cleanupReceiver()
                    if (cont.isActive) cont.resume(null)
                }
            }
        }

        if (groupOwnerIp.isNullOrBlank()) {
            _connectionState.value = ConnectionState.Error(
                "No se recibió respuesta del grupo Wi-Fi Direct ($deviceAddress)"
            )
            return false
        }

        delay(250L)
        isNegotiating.set(false)
        return underlyingTcp.connectPinned(groupOwnerIp, port, expectedCertSha256, onCertObserved)
    }

    private fun releaseSoftApNetwork() {
        val cb = activeNetworkCallback ?: return
        activeNetworkCallback = null
        val appCtx = context?.applicationContext ?: return
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        try {
            cm.unregisterNetworkCallback(cb)
        } catch (_: Exception) {}
    }

    override suspend fun sendFrame(frame: NfcBridgeFrame): Boolean {
        return underlyingTcp.sendFrame(frame)
    }

    private fun closeP2pChannel(channel: WifiP2pManager.Channel?) {
        if (channel != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            try {
                channel.close()
            } catch (_: Exception) {}
        }
    }

    override suspend fun disconnect() {
        isNegotiating.set(false)
        tcpStateForwardJob?.cancel()
        tcpStateForwardJob = null
        underlyingTcp.disconnect()
        releaseSoftApNetwork()

        val appCtx = context?.applicationContext
        val channel = activeP2pChannel
        activeP2pChannel = null
        if (appCtx != null && channel != null && hasRequiredPermissions(appCtx)) {
            val manager = appCtx.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
            try {
                manager?.removeGroup(channel, null)
            } catch (_: Exception) {}
        }
        closeP2pChannel(channel)

        if (_connectionState.value !is ConnectionState.Disconnected) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }
}
