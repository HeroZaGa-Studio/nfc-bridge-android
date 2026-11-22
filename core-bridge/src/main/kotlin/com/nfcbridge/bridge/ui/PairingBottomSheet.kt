package com.nfcbridge.bridge.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.CanvasDark
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.OutlineGhost
import com.nfcbridge.ui.theme.SurfaceCard
import com.nfcbridge.ui.theme.SurfaceElevated
import com.nfcbridge.ui.theme.TextMuted
import com.nfcbridge.ui.theme.TextPrimary

/**
 * BottomSheet de vinculación con la PC según el diseño de Google Stitch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PairingBottomSheet(
    onDismissRequest: () -> Unit,
    onScanQrClick: () -> Unit,
    onSelectTransport: (TransportType) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = CanvasDark,
        tonalElevation = 8.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Encabezado
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Conectar a una computadora",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Usa el lector NFC de tu celular en Windows",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Píldora de estado de hardware NFC
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9999.dp))
                        .background(SurfaceCard)
                        .border(1.dp, OutlineGhost, RoundedCornerShape(9999.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(LedGreen, CircleShape)
                    )
                    Text(
                        text = "NFC del teléfono activado",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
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
                shape = RoundedCornerShape(16.dp)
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
                            .background(NfcTheme.colors.onAccent.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            tint = NfcTheme.colors.onAccent,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.pairing_scan_qr),
                            style = MaterialTheme.typography.titleMedium,
                            color = NfcTheme.colors.onAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Vinculación instantánea con NFC Bridge en tu PC",
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.onAccent.copy(alpha = 0.9f)
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = NfcTheme.colors.onAccent
                    )
                }
            }

            // 3. Separador discreto
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = OutlineGhost)
                Text(
                    text = "O elige otro método",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = OutlineGhost)
            }

            // 4. Lista vertical de 4 métodos de transporte
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TransportMethodCard(
                    icon = Icons.Default.Usb,
                    title = "Cable USB",
                    subtitle = "Conexión automática de prioridad máxima",
                    onClick = { onSelectTransport(TransportType.USB) }
                )

                TransportMethodCard(
                    icon = Icons.Default.Bluetooth,
                    title = "Bluetooth",
                    subtitle = "Empareja sin necesidad de red Wi-Fi",
                    onClick = { onSelectTransport(TransportType.BLUETOOTH) }
                )

                TransportMethodCard(
                    icon = Icons.Default.Wifi,
                    title = "Red Local (TCP)",
                    subtitle = "Buscar PC en la red o ingresar IP manual",
                    onClick = { onSelectTransport(TransportType.TCP) }
                )

                TransportMethodCard(
                    icon = Icons.Default.WifiTethering,
                    title = "Wi-Fi Direct",
                    subtitle = "Conexión inalámbrica directa sin router",
                    onClick = { onSelectTransport(TransportType.WIFI_DIRECT) }
                )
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
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = SurfaceCard,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, OutlineGhost)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(SurfaceElevated, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = NfcTheme.colors.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = TextMuted
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun PairingBottomSheetPreview() {
    com.nfcbridge.ui.theme.NfcBridgeTheme {
        PairingBottomSheet(
            onDismissRequest = {},
            onScanQrClick = {},
            onSelectTransport = {}
        )
    }
}
