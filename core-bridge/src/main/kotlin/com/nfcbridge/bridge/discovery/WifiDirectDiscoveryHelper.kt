package com.nfcbridge.bridge.discovery

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.nfcbridge.bridge.transport.WifiDirectBridgeTransport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Par Wi-Fi Direct (P2P) detectado cerca del teléfono mediante [WifiP2pManager].
 */
data class WifiDirectPeer(
    val name: String,
    val address: String,
    val isComputer: Boolean,
    val status: Int
)

/**
 * Estado observable del descubrimiento P2P de Wi-Fi Direct.
 */
data class WifiDirectDiscoveryState(
    val isP2pEnabled: Boolean = true,
    val isSupported: Boolean = true,
    val isScanning: Boolean = false,
    val peers: List<WifiDirectPeer> = emptyList(),
    val errorReason: String? = null
)

/**
 * Descubridor ligero de dispositivos Wi-Fi Direct cercanos vía [WifiP2pManager].
 */
class WifiDirectDiscoveryHelper(
    context: Context
) {
    private val appContext = context.applicationContext
    private val manager: WifiP2pManager? =
        appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var receiverRegistered = false

    private val _state = MutableStateFlow(
        WifiDirectDiscoveryState(isSupported = manager != null)
    )
    val state: StateFlow<WifiDirectDiscoveryState> = _state.asStateFlow()

    private val p2pReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val p2pState = intent.getIntExtra(
                        WifiP2pManager.EXTRA_WIFI_STATE,
                        WifiP2pManager.WIFI_P2P_STATE_DISABLED
                    )
                    _state.update {
                        it.copy(isP2pEnabled = (p2pState == WifiP2pManager.WIFI_P2P_STATE_ENABLED))
                    }
                }
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    requestPeersSnapshot()
                }
                WifiP2pManager.WIFI_P2P_DISCOVERY_CHANGED_ACTION -> {
                    val discState = intent.getIntExtra(
                        WifiP2pManager.EXTRA_DISCOVERY_STATE,
                        WifiP2pManager.WIFI_P2P_DISCOVERY_STOPPED
                    )
                    _state.update {
                        it.copy(isScanning = (discState == WifiP2pManager.WIFI_P2P_DISCOVERY_STARTED))
                    }
                }
            }
        }
    }

    fun start() {
        val mgr = manager ?: run {
            _state.update { it.copy(isSupported = false, isScanning = false) }
            return
        }

        if (channel == null) {
            channel = mgr.initialize(appContext, Looper.getMainLooper(), null)
        }

        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_DISCOVERY_CHANGED_ACTION)
            }
            ContextCompat.registerReceiver(
                appContext,
                p2pReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }

        discoverPeers()
    }

    @SuppressLint("MissingPermission")
    fun discoverPeers() {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!WifiDirectBridgeTransport.hasRequiredPermissions(appContext)) return

        _state.update { it.copy(isScanning = true, errorReason = null) }
        try {
            mgr.discoverPeers(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    requestPeersSnapshot()
                }

                override fun onFailure(reason: Int) {
                    _state.update {
                        it.copy(
                            isScanning = false,
                            errorReason = "Error P2P ($reason)"
                        )
                    }
                }
            })
        } catch (_: SecurityException) {
            _state.update { it.copy(isScanning = false) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestPeersSnapshot() {
        val mgr = manager ?: return
        val ch = channel ?: return
        if (!WifiDirectBridgeTransport.hasRequiredPermissions(appContext)) return

        try {
            mgr.requestPeers(ch) { peerList ->
                val mapped = peerList.deviceList
                    .orEmpty()
                    .map { dev ->
                        val name = dev.deviceName?.ifBlank { null } ?: dev.deviceAddress
                        val primary = dev.primaryDeviceType.orEmpty()
                        val isComputer = primary.startsWith("1-") ||
                            name.contains("DIRECT-", ignoreCase = true) ||
                            name.contains("DESKTOP", ignoreCase = true) ||
                            name.contains("LAPTOP", ignoreCase = true) ||
                            name.contains("PC", ignoreCase = true)
                        WifiDirectPeer(
                            name = name,
                            address = dev.deviceAddress,
                            isComputer = isComputer,
                            status = dev.status
                        )
                    }
                    .sortedWith(
                        compareByDescending<WifiDirectPeer> { it.isComputer }
                            .thenByDescending { it.status == WifiP2pDevice.CONNECTED || it.status == WifiP2pDevice.AVAILABLE }
                            .thenBy { it.name.lowercase() }
                    )

                _state.update { it.copy(peers = mapped) }
            }
        } catch (_: SecurityException) {}
    }

    fun stop() {
        val mgr = manager
        val ch = channel
        if (mgr != null && ch != null) {
            try {
                mgr.stopPeerDiscovery(ch, null)
            } catch (_: Exception) {}
        }
        if (receiverRegistered) {
            receiverRegistered = false
            try {
                appContext.unregisterReceiver(p2pReceiver)
            } catch (_: Exception) {}
        }
    }
}
