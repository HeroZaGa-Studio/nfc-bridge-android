package com.nfcbridge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.OutlineGhost
import com.nfcbridge.ui.theme.RedDisconnect
import com.nfcbridge.ui.theme.SurfaceCard
import com.nfcbridge.ui.theme.SurfaceElevated
import com.nfcbridge.ui.theme.TextMuted
import com.nfcbridge.ui.theme.TextPrimary

/**
 * Tarjeta rectangular superior de presentación de la PC según los diseños de Google Stitch.
 */
@Composable
fun BridgePcCard(
    pcName: String?,
    pcId: String? = "8F4A-29C1-E07B",
    transportDesc: String? = null,
    latencyMs: Long? = null,
    ledState: LedState = LedState.CONNECTED,
    isUsbPrioritized: Boolean = false,
    onPairClick: () -> Unit,
    onOpenComputersSheet: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, OutlineGhost)
    ) {
        if (pcName != null) {
            // Estado con PC vinculada
            val ledColor = when (ledState) {
                LedState.CONNECTED -> LedGreen
                LedState.PAUSED -> AmberPause
                LedState.DISCONNECTED -> RedDisconnect
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !isUsbPrioritized && onOpenComputersSheet != null) {
                        onOpenComputersSheet?.invoke()
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Logo/Icono SO
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceElevated,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Computer,
                                contentDescription = null,
                                tint = NfcTheme.colors.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        // Línea 1: Nombre + Punto LED semafórico al lado
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = pcName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(ledColor, CircleShape)
                            )
                        }

                        // Línea 2: ID + Badge Prioridad USB o detalles de latencia
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "ID: ${pcId ?: "8F4A-29C1-E07B"}",
                                style = MonoSmall,
                                color = TextMuted
                            )

                            if (isUsbPrioritized) {
                                Surface(
                                    color = NfcTheme.colors.accent,
                                    shape = RoundedCornerShape(9999.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.usb_priority_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NfcTheme.colors.onAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else if (transportDesc != null) {
                                Text(
                                    text = "• $transportDesc",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                if (latencyMs != null && latencyMs >= 0) {
                                    Text(
                                        text = "• ${latencyMs} ms",
                                        style = MonoSmall,
                                        color = NfcTheme.colors.accent
                                    )
                                }
                            }
                        }
                    }
                }

                // Extremo derecho: Candado (si USB bloquea perfiles) o Chevron '>' (para abrir lista de PCs)
                if (isUsbPrioritized) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Cambio de perfil inalámbrico bloqueado por USB",
                        tint = TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Mis computadoras",
                        tint = TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        } else {
            // Estado Vacío (Stitch: sync_sin_dispositivos)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Icono circular sutil de dispositivos
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(NfcTheme.colors.accent.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Devices,
                        contentDescription = null,
                        tint = NfcTheme.colors.accent,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.no_computer_connected),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.no_computer_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Botón principal hacia vinculación
                Button(
                    onClick = onPairClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.accent,
                        contentColor = NfcTheme.colors.onAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.pair_computer_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                TextButton(
                    onClick = onPairClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.view_connection_methods),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun BridgePcCardUsbPriorityPreview() {
    com.nfcbridge.ui.theme.NfcBridgeTheme {
        BridgePcCard(
            pcName = "Master PC Race",
            pcId = "8F4A-29C1-E07B",
            transportDesc = "Cable USB",
            latencyMs = 1L,
            ledState = LedState.CONNECTED,
            isUsbPrioritized = true,
            onPairClick = {}
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun BridgePcCardEmptyPreview() {
    com.nfcbridge.ui.theme.NfcBridgeTheme {
        BridgePcCard(
            pcName = null,
            onPairClick = {}
        )
    }
}
