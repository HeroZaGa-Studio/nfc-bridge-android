package com.nfcbridge.bridge.ui

import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.Symbols

fun TransportType.uiSymbol(): Char = when (this) {
    TransportType.USB -> Symbols.USB
    TransportType.BLUETOOTH -> Symbols.BLUETOOTH
    TransportType.WIFI_DIRECT -> Symbols.WIFI_TETHERING
    TransportType.RELAY -> Symbols.LINK
    TransportType.TCP -> Symbols.WIFI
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
