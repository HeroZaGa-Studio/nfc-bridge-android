package com.nfcbridge.bridge.ui

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.bridge.transport.UsbBridgeTransport
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.NfcModalBottomSheet
import com.nfcbridge.ui.components.guardedVerticalScroll
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect

/**
 * BottomSheet de vinculación con la PC según el diseño exacto de Google Stitch (sync_vincular_computadora).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PairingBottomSheet(
    onDismissRequest: () -> Unit,
    onScanQrClick: () -> Unit,
    onSelectTransport: (TransportType) -> Unit,
    modifier: Modifier = Modifier,
    isNfcEnabled: Boolean = true,
    isNfcHardwareAvailable: Boolean = true
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val parentConfig = LocalConfiguration.current
    val parentContext = LocalContext.current

    var isUsbHostConnected by remember {
        mutableStateOf(UsbBridgeTransport.isUsbConnectedToHost(parentContext))
    }
    var isBluetoothEnabled by remember {
        mutableStateOf(
            try {
                val btMgr = parentContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                btMgr?.adapter?.isEnabled == true
            } catch (_: Exception) {
                false
            }
        )
    }
    var isWifiEnabled by remember {
        mutableStateOf(
            try {
                val wifiMgr = parentContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                wifiMgr?.isWifiEnabled == true
            } catch (_: Exception) {
                false
            }
        )
    }
    var hasInternetAccess by remember {
        mutableStateOf(hasInternetConnectivity(parentContext.applicationContext))
    }

    DisposableEffect(parentContext) {
        val appCtx = parentContext.applicationContext
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                hasInternetAccess = hasInternetConnectivity(appCtx)
            }

            override fun onLost(network: Network) {
                hasInternetAccess = hasInternetConnectivity(appCtx)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                hasInternetAccess = hasInternetConnectivity(appCtx)
            }
        }
        try {
            cm?.registerDefaultNetworkCallback(networkCallback)
        } catch (_: Exception) {}

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothAdapter.ACTION_STATE_CHANGED -> {
                        val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                        isBluetoothEnabled = (btState == BluetoothAdapter.STATE_ON)
                    }
                    WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                        val wifiState = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)
                        isWifiEnabled = (wifiState == WifiManager.WIFI_STATE_ENABLED)
                        hasInternetAccess = hasInternetConnectivity(appCtx)
                    }
                    else -> {
                        isUsbHostConnected = UsbBridgeTransport.isUsbConnectedToHost(appCtx)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction("android.hardware.usb.action.USB_STATE")
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            appCtx,
            receiver,
            filter,
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            try {
                appCtx.unregisterReceiver(receiver)
            } catch (_: Exception) {}
            try {
                cm?.unregisterNetworkCallback(networkCallback)
            } catch (_: Exception) {}
        }
    }

    NfcModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = modifier.statusBarsPadding()
    ) {
        CompositionLocalProvider(
            LocalConfiguration provides parentConfig,
            LocalContext provides parentContext
        ) {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .guardedVerticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
            // 1. Encabezado
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.pairing_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = NfcTheme.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp
                )
                Text(
                    text = stringResource(R.string.pairing_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textMuted,
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Píldora de estado de hardware NFC
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NfcTheme.colors.surfaceCard)
                        .border(1.dp, NfcTheme.colors.outlineGhost, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isNfcReady = isNfcHardwareAvailable && isNfcEnabled
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                when {
                                    !isNfcHardwareAvailable -> NfcTheme.colors.textMuted
                                    isNfcEnabled -> LedGreen
                                    else -> RedDisconnect
                                },
                                CircleShape
                            )
                    )
                    Text(
                        text = when {
                            !isNfcHardwareAvailable -> stringResource(R.string.pairing_nfc_unavailable)
                            isNfcEnabled -> stringResource(R.string.pairing_nfc_active)
                            else -> stringResource(R.string.pairing_nfc_inactive)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = NfcTheme.colors.textPrimary,
                        fontSize = 12.sp
                    )
                }
            }

            // 2. Acción Principal: Escanear Código QR
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onScanQrClick() },
                color = NfcTheme.colors.accent,
                border = NfcTheme.filledButtonBorder(),
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NfcTheme.colors.onAccent.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCodeScanner,
                            contentDescription = null,
                            tint = NfcTheme.colors.onAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.pairing_scan_qr),
                            style = MaterialTheme.typography.titleMedium,
                            color = NfcTheme.colors.onAccent,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = stringResource(R.string.pairing_scan_qr_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.onAccent.copy(alpha = 0.85f),
                            fontSize = 13.sp
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = NfcTheme.colors.onAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // 3. Separador discreto "O elige otro método"
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = NfcTheme.colors.outlineGhost)
                Text(
                    text = stringResource(R.string.pairing_or_choose_method),
                    style = MaterialTheme.typography.labelSmall,
                    color = NfcTheme.colors.textMuted,
                    fontSize = 12.sp
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = NfcTheme.colors.outlineGhost)
            }

            // 4. Lista vertical de los 5 métodos de transporte (USB, TCP, Bluetooth, Link único, Wi-Fi Direct)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TransportMethodCard(
                    icon = Icons.Default.Usb,
                    title = stringResource(R.string.pairing_usb_cable),
                    subtitle = if (isUsbHostConnected) {
                        stringResource(R.string.pairing_usb_desc)
                    } else {
                        stringResource(R.string.pairing_usb_requires_pc)
                    },
                    enabled = isUsbHostConnected,
                    onClick = { onSelectTransport(TransportType.USB) }
                )

                TransportMethodCard(
                    icon = Icons.Default.Wifi,
                    title = stringResource(R.string.pairing_tcp),
                    subtitle = if (isWifiEnabled) {
                        stringResource(R.string.pairing_tcp_desc)
                    } else {
                        stringResource(R.string.pairing_wifi_requires_wifi)
                    },
                    enabled = isWifiEnabled,
                    onClick = { onSelectTransport(TransportType.TCP) }
                )

                TransportMethodCard(
                    icon = Icons.Default.Bluetooth,
                    title = stringResource(R.string.pairing_bluetooth),
                    subtitle = if (isBluetoothEnabled) {
                        stringResource(R.string.pairing_bluetooth_desc)
                    } else {
                        stringResource(R.string.pairing_bluetooth_requires_bt)
                    },
                    enabled = isBluetoothEnabled,
                    onClick = { onSelectTransport(TransportType.BLUETOOTH) }
                )

                TransportMethodCard(
                    icon = Icons.Default.Link,
                    title = stringResource(R.string.pairing_relay),
                    subtitle = if (hasInternetAccess) {
                        stringResource(R.string.pairing_relay_desc)
                    } else {
                        stringResource(R.string.pairing_relay_requires_internet)
                    },
                    enabled = hasInternetAccess,
                    onClick = { onSelectTransport(TransportType.RELAY) }
                )

                TransportMethodCard(
                    icon = Icons.Default.WifiTethering,
                    title = stringResource(R.string.pairing_wifi_direct),
                    subtitle = if (isWifiEnabled) {
                        stringResource(R.string.pairing_wifi_direct_desc)
                    } else {
                        stringResource(R.string.pairing_wifi_requires_wifi)
                    },
                    enabled = isWifiEnabled,
                    onClick = { onSelectTransport(TransportType.WIFI_DIRECT) }
                )
            }
        }
        }
    }
}

@Composable
private fun TransportMethodCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick),
        color = if (enabled) NfcTheme.colors.surfaceCard else NfcTheme.colors.surfaceCard.copy(alpha = 0.45f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (enabled) NfcTheme.colors.outlineGhost else NfcTheme.colors.outlineGhost.copy(alpha = 0.3f)
        ),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (enabled) NfcTheme.colors.surfaceElevated else NfcTheme.colors.surfaceElevated.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (enabled) NfcTheme.colors.accentContent else NfcTheme.colors.textMuted.copy(alpha = 0.4f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (enabled) NfcTheme.colors.textPrimary else NfcTheme.colors.textMuted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) NfcTheme.colors.textMuted else NfcTheme.colors.textMuted.copy(alpha = 0.5f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = if (enabled) NfcTheme.colors.textMuted else NfcTheme.colors.textMuted.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun hasInternetConnectivity(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        val hasTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        hasTransport && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Exception) {
        false
    }
}
