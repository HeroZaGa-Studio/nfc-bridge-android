package com.nfcbridge.bridge.discovery

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface

/**
 * Computadora detectada automáticamente en la red local (Wi-Fi).
 */
data class DiscoveredPc(
    val id: String,
    val name: String,
    val ip: String,
    val port: Int = 45362,
    val osType: OsType = OsType.WINDOWS,
    val latencyMs: Long = 0L,
    val isSaved: Boolean = false,
    val certSha256: String? = null
)

/**
 * Estado observable de la búsqueda en red local.
 */
data class LanDiscoveryState(
    val isSearching: Boolean = false,
    val discoveredPcs: List<DiscoveredPc> = emptyList()
)

/**
 * Servicio de auto-descubrimiento en red local (LAN / Wi-Fi) para NFC Bridge Sync.
 * Emite datagramas de broadcast UDP en el puerto 45362 y escucha las respuestas
 * de las instancias de NFC Bridge Sync que se ejecuten en la misma red.
 */
class LanDiscoveryService(
    private val context: Context? = null,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    companion object {
        private const val TAG = "LanDiscoveryService"
        const val DISCOVERY_PORT = 45362
        private const val PING_PAYLOAD = "NFC_BRIDGE_DISCOVERY_PING"
        private const val SCAN_TIMEOUT_MS = 3200L
    }

    private val _discoveryState = MutableStateFlow(LanDiscoveryState())
    val discoveryState: StateFlow<LanDiscoveryState> = _discoveryState.asStateFlow()

    private var scanJob: Job? = null
    private var activeSocket: DatagramSocket? = null

    /**
     * Inicia una ronda de exploración UDP en la red local.
     * @param savedProfiles Lista de perfiles ya guardados para cruzar estados y hacer ping directo si el router bloquea broadcast.
     */
    fun startDiscovery(savedProfiles: List<PcProfile> = emptyList()) {
        scanJob?.cancel()
        _discoveryState.update { it.copy(isSearching = true) }

        scanJob = scope.launch(Dispatchers.IO) {
            var multicastLock: WifiManager.MulticastLock? = null
            try {
                // Adquirir MulticastLock para evitar que chipsets móviles descarten UDP broadcast
                val wifiManager = context?.applicationContext?.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                multicastLock = wifiManager?.createMulticastLock("NfcBridgeLanDiscovery")?.apply {
                    setReferenceCounted(true)
                    try { acquire() } catch (_: Exception) {}
                }

                val socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 800
                    bind(InetSocketAddress(0))
                }
                activeSocket = socket

                val broadcastAddresses = getBroadcastAddresses()
                val pingBytes = PING_PAYLOAD.toByteArray(Charsets.UTF_8)
                var lastPingSentNs = System.nanoTime()

                // 1. Enviar datagramas de broadcast a todas las subredes detectadas
                for (bcast in broadcastAddresses) {
                    try {
                        val packet = DatagramPacket(pingBytes, pingBytes.size, bcast, DISCOVERY_PORT)
                        socket.send(packet)
                    } catch (e: Exception) {
                        Log.d(TAG, "Error enviando broadcast a $bcast: ${e.message}")
                    }
                }

                // 2. Ping directo a endpoints guardados (útil en redes con AP Isolation / modo invitado)
                for (p in savedProfiles) {
                    if (p.lastUsedEndpoint.isNotBlank() && p.lastUsedEndpoint != "127.0.0.1") {
                        try {
                            val directAddr = InetAddress.getByName(p.lastUsedEndpoint)
                            val directPacket = DatagramPacket(pingBytes, pingBytes.size, directAddr, p.lastPort)
                            socket.send(directPacket)
                        } catch (_: Exception) {}
                    }
                }

                val receiveBuf = ByteArray(2048)
                val discoveredMap = mutableMapOf<String, DiscoveredPc>()

                // Mantener los que ya se hayan descubierto en esta sesión si aún son válidos
                _discoveryState.value.discoveredPcs.forEach { pc ->
                    discoveredMap["${pc.ip}:${pc.port}"] = pc
                }

                val deadline = System.currentTimeMillis() + SCAN_TIMEOUT_MS

                while (isActive && System.currentTimeMillis() < deadline) {
                    val packet = DatagramPacket(receiveBuf, receiveBuf.size)
                    try {
                        socket.receive(packet)
                        val text = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                        val sourceIp = packet.address.hostAddress ?: continue
                        val latency = ((System.nanoTime() - lastPingSentNs) / 1_000_000L)
                            .coerceIn(1L, 9_999L)

                        if (text.startsWith("{") && text.endsWith("}")) {
                            try {
                                val json = JSONObject(text)
                                val id = json.optString("id", "").ifBlank {
                                    sourceIp.replace(".", "").takeLast(8).uppercase()
                                }
                                val name = json.optString("name", "Windows PC")
                                val port = json.optInt("port", DISCOVERY_PORT)
                                val modelStr = json.optString("model", "WINDOWS")
                                val osType = try {
                                    OsType.valueOf(modelStr.uppercase())
                                } catch (_: Exception) {
                                    OsType.WINDOWS
                                }

                                val isSaved = savedProfiles.any {
                                    it.id.equals(id, ignoreCase = true) ||
                                            (it.lastUsedEndpoint == sourceIp && it.lastPort == port)
                                }

                                val certSha256 = json.optString("cert", "").trim().lowercase()
                                    .takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }

                                val discovered = DiscoveredPc(
                                    id = id,
                                    name = name,
                                    ip = sourceIp,
                                    port = port,
                                    osType = osType,
                                    latencyMs = latency,
                                    isSaved = isSaved,
                                    certSha256 = certSha256
                                )

                                val key = "$sourceIp:$port"
                                discoveredMap[key] = discovered

                                _discoveryState.update { state ->
                                    state.copy(discoveredPcs = discoveredMap.values.toList())
                                }
                            } catch (e: Exception) {
                                Log.w(TAG, "Error parseando JSON de respuesta UDP: ${e.message}")
                            }
                        }
                    } catch (_: java.net.SocketTimeoutException) {
                        // Timeout de lectura por ciclo, reintentar broadcast suave con marca de tiempo fresca
                        if (System.currentTimeMillis() + 1000 < deadline) {
                            lastPingSentNs = System.nanoTime()
                            for (bcast in broadcastAddresses) {
                                try {
                                    val packet = DatagramPacket(pingBytes, pingBytes.size, bcast, DISCOVERY_PORT)
                                    socket.send(packet)
                                } catch (_: Exception) {}
                            }
                        }
                    } catch (e: Exception) {
                        if (isActive) Log.w(TAG, "Error en receive socket: ${e.message}")
                        break
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Fallo durante exploración LAN: ${e.message}", e)
            } finally {
                try { activeSocket?.close() } catch (_: Exception) {}
                activeSocket = null
                try {
                    if (multicastLock?.isHeld == true) {
                        multicastLock.release()
                    }
                } catch (_: Exception) {}

                _discoveryState.update { it.copy(isSearching = false) }
            }
        }
    }

    /**
     * Detiene la búsqueda actual si está en curso.
     */
    fun stopDiscovery() {
        scanJob?.cancel()
        try { activeSocket?.close() } catch (_: Exception) {}
        activeSocket = null
        _discoveryState.update { it.copy(isSearching = false) }
    }

    /**
     * Limpia la lista de PCs descubiertas y relanza la búsqueda.
     */
    fun refresh(savedProfiles: List<PcProfile> = emptyList()) {
        _discoveryState.update { it.copy(discoveredPcs = emptyList()) }
        startDiscovery(savedProfiles)
    }

    private fun getBroadcastAddresses(): List<InetAddress> {
        val list = mutableListOf<InetAddress>()
        try {
            list.add(InetAddress.getByName("255.255.255.255"))
        } catch (_: Exception) {}

        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return list
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isLoopback || !iface.isUp) continue

                for (addr in iface.interfaceAddresses) {
                    val bcast = addr.broadcast
                    if (bcast != null && !list.contains(bcast)) {
                        list.add(bcast)
                    }
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Error enumerando interfaces de red: ${e.message}")
        }
        return list
    }
}
