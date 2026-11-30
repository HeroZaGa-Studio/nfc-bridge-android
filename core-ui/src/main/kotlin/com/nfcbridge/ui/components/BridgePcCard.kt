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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect

/**
 * Logotipo del sistema operativo según el diseño exacto de Google Stitch.
 */
@Composable
fun OsLogoIcon(
    osName: String = "WINDOWS",
    tint: Color = NfcTheme.colors.textPrimary,
    modifier: Modifier = Modifier
) {
    when (osName.uppercase()) {
        "WINDOWS", "WIN", "WIN32" -> {
            Icon(
                painter = painterResource(id = R.drawable.ic_brand_windows),
                contentDescription = "Windows",
                tint = tint,
                modifier = modifier
            )
        }
        "MACOS", "MAC", "APPLE", "IOS", "IPADOS", "DARWIN" -> {
            Icon(
                painter = painterResource(id = R.drawable.ic_brand_apple),
                contentDescription = "Apple",
                tint = tint,
                modifier = modifier
            )
        }
        "ANDROID" -> {
            Icon(
                painter = painterResource(id = R.drawable.ic_brand_android),
                contentDescription = "Android",
                tint = tint,
                modifier = modifier
            )
        }
        "LINUX" -> {
            BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
                val iconSize = if (maxWidth.value.isFinite() && maxHeight.value.isFinite()) minOf(maxWidth, maxHeight) else 20.dp
                SymbolIcon(
                    symbol = Symbols.TERMINAL,
                    contentDescription = "Linux",
                    tint = tint,
                    size = iconSize
                )
            }
        }
        else -> {
            BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
                val iconSize = if (maxWidth.value.isFinite() && maxHeight.value.isFinite()) minOf(maxWidth, maxHeight) else 20.dp
                SymbolIcon(
                    symbol = Symbols.COMPUTER,
                    contentDescription = "PC",
                    tint = tint,
                    size = iconSize
                )
            }
        }
    }
}

/**
 * Tarjeta rectangular superior de presentación de la PC según los diseños de Google Stitch.
 */
@Composable
fun BridgePcCard(
    pcName: String?,
    pcId: String? = null,
    osName: String = "WINDOWS",
    transportDesc: String? = null,
    ledState: LedState = LedState.CONNECTED,
    pauseReasonText: String? = null,
    isUsbPrioritized: Boolean = false,
    onPairClick: () -> Unit,
    onOpenComputersSheet: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NfcTheme.colors.surfaceCard),
        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost)
    ) {
        if (pcName != null) {
            // Estado con PC vinculada (Stitch: sync_conectado / sync_prioridad_usb)
            val ledColor = when (ledState) {
                LedState.CONNECTED -> LedGreen
                LedState.PAUSED -> AmberPause
                LedState.DISCONNECTED -> RedDisconnect
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 78.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = onOpenComputersSheet != null) {
                        onOpenComputersSheet?.invoke()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Contenedor de Logo del Sistema Operativo
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NfcTheme.colors.surfaceElevated,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            OsLogoIcon(
                                osName = osName,
                                tint = NfcTheme.colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        // Línea 1: Nombre de la PC + Punto LED semafórico al lado
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = pcName,
                                style = MaterialTheme.typography.titleMedium,
                                color = NfcTheme.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(ledColor, CircleShape)
                            )
                        }

                        // Línea 2: Motivo de pausa (en ámbar) o ID + Píldora del método de vinculación
                        if (ledState == LedState.PAUSED && !pauseReasonText.isNullOrBlank()) {
                            Text(
                                text = pauseReasonText,
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberPause,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!pcId.isNullOrBlank()) {
                                    Text(
                                        text = "ID: $pcId",
                                        style = MonoSmall,
                                        color = NfcTheme.colors.textMuted
                                    )
                                }

                                if (isUsbPrioritized) {
                                    Surface(
                                        color = NfcTheme.colors.accent,
                                        border = NfcTheme.filledButtonBorder(),
                                        shape = RoundedCornerShape(9999.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.transport_badge_usb),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NfcTheme.colors.onAccent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                } else if (!transportDesc.isNullOrBlank()) {
                                    Surface(
                                        color = NfcTheme.colors.accentSoft,
                                        shape = RoundedCornerShape(9999.dp),
                                        border = BorderStroke(1.dp, NfcTheme.colors.accentOutline.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = transportDesc,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NfcTheme.colors.accentContent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Extremo derecho: Chevron '>' (para abrir lista de PCs / cambiar de modo)
                SymbolIcon(
                    symbol = Symbols.CHEVRON_RIGHT,
                    contentDescription = stringResource(R.string.computers_sheet_title),
                    tint = NfcTheme.colors.textMuted,
                    size = 22.dp
                )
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
                // Icono circular de computadora y celular juntos
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .background(NfcTheme.colors.accentSoft, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    SymbolIcon(
                        symbol = Symbols.DEVICES,
                        contentDescription = null,
                        tint = NfcTheme.colors.accentContent,
                        size = 34.dp
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.no_computer_connected),
                        style = MaterialTheme.typography.titleMedium,
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.no_computer_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = NfcTheme.colors.textMuted,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Botón principal hacia vinculación
                Button(
                    onClick = onPairClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = NfcTheme.filledButtonBorder(),
                    colors = NfcTheme.filledButtonColors()
                ) {
                    SymbolIcon(
                        symbol = Symbols.QR_CODE_SCANNER,
                        contentDescription = null,
                        size = 20.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.pair_computer_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
