package com.nfcbridge.bridge.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.ui.graphics.vector.ImageVector
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R

fun TransportType.uiIcon(): ImageVector = when (this) {
    TransportType.USB -> Icons.Default.Usb
    TransportType.BLUETOOTH -> Icons.Default.Bluetooth
    TransportType.WIFI_DIRECT -> Icons.Default.WifiTethering
    TransportType.RELAY -> Icons.Default.Link
    TransportType.TCP -> Icons.Default.Wifi
}

fun TransportType.statusLabelRes(): Int = when (this) {
    TransportType.USB -> R.string.usb_cable_latency
    TransportType.BLUETOOTH -> R.string.transport_status_bluetooth
    TransportType.WIFI_DIRECT -> R.string.transport_status_wifi_direct
    TransportType.RELAY -> R.string.transport_status_relay
    TransportType.TCP -> R.string.transport_status_tcp
}

fun TransportType.descriptorRes(): Int = when (this) {
    TransportType.USB -> R.string.transport_desc_usb
    TransportType.BLUETOOTH -> R.string.transport_desc_bluetooth
    TransportType.WIFI_DIRECT -> R.string.transport_desc_wifi_direct
    TransportType.RELAY -> R.string.transport_desc_relay
    TransportType.TCP -> R.string.transport_status_tcp
}
