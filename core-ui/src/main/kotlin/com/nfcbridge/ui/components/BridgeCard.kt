package com.nfcbridge.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

enum class LinkLedState {
    CONNECTED,
    PAUSED_OR_CONNECTING,
    DISCONNECTED
}

enum class TransportBadgeKind(val label: String, val icon: ImageVector) {
    TCP_WIFI("TCP Red Local", Icons.Rounded.Wifi),
    WIFI_DIRECT("Wi-Fi Direct", Icons.Rounded.WifiTethering),
    BLUETOOTH_SPP("Bluetooth SPP", Icons.Rounded.Bluetooth),
    USB_CABLE("USB Prioridad", Icons.Rounded.Usb)
}

/**
 * Minimalist Windows 4-pane logo rendered crisply on Compose Canvas,
 * matching the Stitch SVG geometry.
 */
@Composable
fun WindowsLogoIcon(
    tint: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier.size(20.dp)
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f

        val topLeft = Path().apply {
            moveTo(3f * sx, 5.5f * sy)
            lineTo(10.5f * sx, 4.4f * sy)
            lineTo(10.5f * sx, 11.5f * sy)
            lineTo(3f * sx, 11.5f * sy)
            close()
        }
        val topRight = Path().apply {
            moveTo(11.5f * sx, 4.25f * sy)
            lineTo(21f * sx, 2.9f * sy)
            lineTo(21f * sx, 11.5f * sy)
            lineTo(11.5f * sx, 11.5f * sy)
            close()
        }
        val bottomLeft = Path().apply {
            moveTo(3f * sx, 12.5f * sy)
            lineTo(10.5f * sx, 12.5f * sy)
            lineTo(10.5f * sx, 19.6f * sy)
            lineTo(3f * sx, 18.5f * sy)
            close()
        }
        val bottomRight = Path().apply {
            moveTo(11.5f * sx, 12.5f * sy)
            lineTo(21f * sx, 12.5f * sy)
            lineTo(21f * sx, 21.1f * sy)
            lineTo(11.5f * sx, 19.75f * sy)
            close()
        }
        drawPath(topLeft, tint)
        drawPath(topRight, tint)
        drawPath(bottomLeft, tint)
        drawPath(bottomRight, tint)
    }
}

/**
 * Animated traffic-light LED dot with subtle glow halo when active.
 */
@Composable
fun StatusLedDot(
    state: LinkLedState,
    isTransceiving: Boolean = false,
    size: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors
    val targetColor = when (state) {
        LinkLedState.CONNECTED -> ext.ledGreen
        LinkLedState.PAUSED_OR_CONNECTING -> ext.amberPause
        LinkLedState.DISCONNECTED -> ext.redDisconnect
    }
    val ledColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(180),
        label = "ledColor"
    )
    val stateLabel = when (state) {
        LinkLedState.CONNECTED -> "Conectado"
        LinkLedState.PAUSED_OR_CONNECTING -> "En pausa o conectando"
        LinkLedState.DISCONNECTED -> "Desconectado"
    }

    val pulse = rememberInfiniteTransition(label = "ledGlow")
    val glowAlpha by pulse.animateFloat(
        initialValue = if (isTransceiving) 0.55f else 0.30f,
        targetValue = if (isTransceiving) 0.12f else 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isTransceiving) 600 else 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    Canvas(
        modifier = modifier
            .size(size + 6.dp)
            .semantics { contentDescription = stateLabel }
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        if (state != LinkLedState.DISCONNECTED) {
            drawCircle(
                color = ledColor.copy(alpha = glowAlpha),
                radius = this.size.minDimension / 2f,
                center = center
            )
        }
        drawCircle(
            color = ledColor,
            radius = size.toPx() / 2f,
            center = center
        )
    }
}

/**
 * Primary Stitch PC connection card showing active Windows computer, LED status,
 * monospace ID, optional transport badge, and navigation chevron.
 */
@Composable
fun BridgeCard(
    computerName: String,
    computerUuid: String,
    ledState: LinkLedState,
    isTransceiving: Boolean = false,
    transportKind: TransportBadgeKind? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("active_computer_card"),
        shape = RoundedCornerShape(16.dp),
        color = ext.surfaceCard,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ext.surfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    WindowsLogoIcon(tint = MaterialTheme.colorScheme.onSurface)
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = computerName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusLedDot(
                            state = ledState,
                            isTransceiving = isTransceiving
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ID: $computerUuid",
                            style = NfcMonoTextStyle,
                            color = ext.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (transportKind != null) {
                            Surface(
                                shape = CircleShape,
                                color = ext.surfaceElevated
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = transportKind.icon,
                                        contentDescription = transportKind.label,
                                        tint = ext.accent,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = when (transportKind) {
                                            TransportBadgeKind.TCP_WIFI -> "TCP"
                                            TransportBadgeKind.WIFI_DIRECT -> "P2P"
                                            TransportBadgeKind.BLUETOOTH_SPP -> "SPP"
                                            TransportBadgeKind.USB_CABLE -> "USB"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textElevated
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Abrir lista de computadoras",
                tint = ext.textMuted
            )
        }
    }
}

/**
 * Central pulsing NFC antenna emblem with animated ripple ring matching Stitch Lite & Tools.
 */
@Composable
fun NfcPulseIndicator(
    ledState: LinkLedState,
    isTagPresent: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors
    val isActive = ledState == LinkLedState.CONNECTED

    val ringColor by animateColorAsState(
        targetValue = when {
            isTagPresent -> ext.ledGreen
            ledState == LinkLedState.CONNECTED -> ext.accentBorder
            ledState == LinkLedState.PAUSED_OR_CONNECTING -> ext.amberPause
            else -> ext.redDisconnectBorder
        },
        animationSpec = tween(200),
        label = "ringColor"
    )
    val innerBg by animateColorAsState(
        targetValue = when {
            isTagPresent -> ext.ledGreenSoft
            ledState == LinkLedState.CONNECTED -> ext.accentSoft
            ledState == LinkLedState.PAUSED_OR_CONNECTING -> ext.amberPauseSoft
            else -> ext.redDisconnectSoft
        },
        animationSpec = tween(200),
        label = "innerBg"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isTagPresent -> ext.ledGreen
            ledState == LinkLedState.CONNECTED -> ext.accent
            ledState == LinkLedState.PAUSED_OR_CONNECTING -> ext.amberPause
            else -> ext.redDisconnect
        },
        animationSpec = tween(200),
        label = "iconTint"
    )

    val transition = rememberInfiniteTransition(label = "nfcPulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isActive || isTagPresent) 1.09f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isTagPresent) 900 else 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = if (isActive || isTagPresent) 0.50f else 0.25f,
        targetValue = if (isActive || isTagPresent) 0.16f else 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isTagPresent) 900 else 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val outerSize = if (compact) 112.dp else 156.dp
    val innerSize = if (compact) 80.dp else 112.dp
    val iconSize = if (compact) 34.dp else 44.dp

    Box(
        modifier = modifier.size(outerSize),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(outerSize)
                .scale(pulseScale)
                .clip(CircleShape)
                .border(1.5.dp, ringColor.copy(alpha = pulseAlpha), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(CircleShape)
                .background(innerBg)
                .border(1.5.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Contactless,
                contentDescription = "Estado de antena NFC",
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Transport & latency chip displayed under NFC status (e.g., "TCP Red Local • 4 ms").
 */
@Composable
fun TransportLatencyPill(
    transport: TransportBadgeKind,
    latencyMs: Int?,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors
    val label = buildString {
        append(transport.label)
        if (isConnected && latencyMs != null) {
            append(" • ")
            append(latencyMs)
            append(" ms")
        } else if (!isConnected) {
            append(" • Sin enlace")
        }
    }
    Surface(
        modifier = modifier.testTag("transport_latency_pill"),
        shape = CircleShape,
        color = ext.surfaceCard,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = transport.icon,
                contentDescription = transport.label,
                tint = if (isConnected) ext.accent else ext.textMuted,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = NfcMonoTextStyle,
                color = if (isConnected) ext.textElevated else ext.textMuted
            )
        }
    }
}
