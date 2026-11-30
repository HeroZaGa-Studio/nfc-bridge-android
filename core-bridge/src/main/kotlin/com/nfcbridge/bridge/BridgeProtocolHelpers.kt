package com.nfcbridge.bridge

import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.PairingTokenCodec
import com.nfcbridge.bridge.transport.ProfileRevokedDirective
import com.nfcbridge.bridge.transport.RelayBridgeTransport
import com.nfcbridge.bridge.transport.SwitchTransportDirective
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.components.LedState
import java.util.UUID

internal object BridgeProtocolHelpers {

    fun transportWireName(type: TransportType): String = when (type) {
        TransportType.BLUETOOTH -> "bluetooth"
        TransportType.RELAY -> "relay"
        TransportType.USB -> "usb"
        TransportType.WIFI_DIRECT -> "wifi_direct"
        TransportType.TCP -> "tcp"
    }

    fun parseTransportTypeOrNull(raw: String?): TransportType? = when (raw) {
        "bluetooth", "bt" -> TransportType.BLUETOOTH
        "relay" -> TransportType.RELAY
        "usb" -> TransportType.USB
        "wifi_direct", "wifi-direct" -> TransportType.WIFI_DIRECT
        "tcp" -> TransportType.TCP
        else -> null
    }

    fun resolveSwitchTargetProfile(
        directive: SwitchTransportDirective,
        savedProfiles: List<PcProfile>
    ): PcProfile? {
        val targetType = parseTransportTypeOrNull(directive.transport) ?: TransportType.TCP

        val tokenParams = linkedMapOf<String, String>()
        directive.pairToken?.let { tokenParams["pair"] = it }
        directive.certSha256?.let { tokenParams["cert"] = it }
        directive.relayChannel?.let { tokenParams["channel"] = it }
        directive.relayUrl?.let { raw ->
            val wsUrl = when {
                raw.startsWith("https://", ignoreCase = true) -> "wss://" + raw.removePrefix("https://")
                raw.startsWith("http://", ignoreCase = true) -> "ws://" + raw.removePrefix("http://")
                else -> raw
            }
            tokenParams["relay"] = wsUrl.trimEnd('/')
        }
        directive.wfdSsid?.let { tokenParams["ssid"] = it }
        directive.wfdPass?.let { tokenParams["pass"] = it }
        val incomingTokenPin = PairingTokenCodec.encode(tokenParams)

        val existing = when (targetType) {
            TransportType.BLUETOOTH -> savedProfiles.find {
                it.transportType == TransportType.BLUETOOTH &&
                    (!directive.btMac.isNullOrBlank() &&
                        it.lastUsedEndpoint.equals(directive.btMac, ignoreCase = true) ||
                        it.name.equals(directive.pcName, ignoreCase = true))
            }
            TransportType.RELAY -> savedProfiles.find {
                it.transportType == TransportType.RELAY &&
                    (!directive.relayChannel.isNullOrBlank() &&
                        PairingTokenCodec.parse(it.tokenPin)["channel"] == directive.relayChannel ||
                        it.name.equals(directive.pcName, ignoreCase = true))
            }
            TransportType.WIFI_DIRECT -> savedProfiles.find {
                it.transportType == TransportType.WIFI_DIRECT &&
                    (it.name.equals(directive.pcName, ignoreCase = true) ||
                        !directive.wfdIp.isNullOrBlank() && it.lastUsedEndpoint == directive.wfdIp)
            }
            TransportType.TCP -> savedProfiles.find {
                it.transportType == TransportType.TCP &&
                    ((!directive.tcpIp.isNullOrBlank() &&
                        it.lastUsedEndpoint.equals(directive.tcpIp, ignoreCase = true)) ||
                        it.name.equals(directive.pcName, ignoreCase = true))
            }
            TransportType.USB -> savedProfiles.find { it.transportType == TransportType.USB }
        }

        val resolvedEndpoint = when (targetType) {
            TransportType.BLUETOOTH -> directive.btMac ?: existing?.lastUsedEndpoint.orEmpty()
            TransportType.RELAY -> {
                val base = tokenParams["relay"]?.takeIf { it.isNotBlank() }
                    ?: existing?.lastUsedEndpoint?.takeIf { it.isNotBlank() }
                    ?: BuildConfig.DEFAULT_RELAY_URL
                val ch = directive.relayChannel
                if (!ch.isNullOrBlank()) {
                    RelayBridgeTransport.buildWsUrl(base, ch)
                } else {
                    existing?.lastUsedEndpoint.orEmpty()
                }
            }
            TransportType.WIFI_DIRECT -> directive.wfdIp ?: existing?.lastUsedEndpoint ?: "192.168.137.1"
            TransportType.TCP -> directive.tcpIp ?: existing?.lastUsedEndpoint.orEmpty()
            TransportType.USB -> "127.0.0.1"
        }

        if (targetType != TransportType.USB && resolvedEndpoint.isBlank()) return null

        return if (existing != null) {
            existing.copy(
                name = if (existing.isCustomName) existing.name else directive.pcName,
                lastUsedEndpoint = resolvedEndpoint,
                lastPort = if (targetType == TransportType.TCP || targetType == TransportType.WIFI_DIRECT) {
                    directive.tcpPort
                } else {
                    existing.lastPort
                },
                tokenPin = PairingTokenCodec.mergeUpdating(existing.tokenPin, incomingTokenPin)
            )
        } else {
            PcProfile(
                id = UUID.randomUUID().toString().take(8).uppercase(),
                name = directive.pcName,
                osType = OsType.WINDOWS,
                lastUsedEndpoint = resolvedEndpoint,
                lastPort = directive.tcpPort,
                transportType = targetType,
                tokenPin = incomingTokenPin,
                status = LedState.PAUSED
            )
        }
    }

    fun findRevokedProfiles(
        directive: ProfileRevokedDirective,
        savedProfiles: List<PcProfile>
    ): List<PcProfile> {
        val targetType = parseTransportTypeOrNull(directive.transport)

        val matching = savedProfiles.filter { prof ->
            if (!directive.revokedDeviceId.isNullOrBlank()) {
                val pubId = PairingTokenCodec.extractDeviceToken(prof.tokenPin)
                    ?.let { PairingTokenCodec.devicePublicId(it) }
                if (pubId == directive.revokedDeviceId) return@filter true
            }
            val typeOk = targetType == null || prof.transportType == targetType
            val chOk = !directive.channel.isNullOrBlank() &&
                PairingTokenCodec.parse(prof.tokenPin)["channel"] == directive.channel
            val epOk = !directive.endpoint.isNullOrBlank() &&
                prof.lastUsedEndpoint.isNotBlank() &&
                directive.endpoint.contains(prof.lastUsedEndpoint, ignoreCase = true)
            val nameOk = prof.name.equals(directive.pcName, ignoreCase = true)
            typeOk && (chOk || epOk || nameOk)
        }

        val extraMissing = directive.remainingDeviceIds?.let { remaining ->
            val remainingSet = remaining.toHashSet()
            savedProfiles.filter { prof ->
                prof.transportType != TransportType.USB &&
                    prof.name.equals(directive.pcName, ignoreCase = true) &&
                    matching.none { it.id == prof.id } &&
                    PairingTokenCodec.extractDeviceToken(prof.tokenPin)
                        ?.let { PairingTokenCodec.devicePublicId(it) !in remainingSet } == true
            }
        }.orEmpty()

        return (matching + extraMissing).distinctBy { it.id }
    }
}
