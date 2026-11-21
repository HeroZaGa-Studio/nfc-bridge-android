package com.nfcbridge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.NfcMonoMediumStyle
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Pairing modal dialog (Stitch Screen 02: Vinculación QR / Enlace Manual / ADB USB).
 * Allows pairing via pasted/scanned `nfcbridge://pair?...` URI, direct LAN IP + port,
 * or 1-tap USB ADB reverse tunnel (`127.0.0.1:45362`).
 */
@Composable
fun PairingQrDialog(
    onDismiss: () -> Unit,
    onPairUri: (String) -> String?,
    onPairManual: (name: String, host: String, port: Int, preferUsb: Boolean) -> Unit
) {
    val ext = NfcTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = QR URI, 1 = Manual IP
    var qrUriInput by remember { mutableStateOf("") }
    var qrError by remember { mutableStateOf<String?>(null) }

    var pcName by remember { mutableStateOf("Master PC Race") }
    var hostIp by remember { mutableStateOf("192.168.1.100") }
    var portText by remember { mutableStateOf("45362") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceCard,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = "Vincular computadora",
                    tint = ext.accent
                )
                Text(
                    text = "Vincular PC",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Código QR / URI") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.accentSoft,
                            selectedLabelColor = ext.onAccentSoft
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pairing_tab_qr")
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("IP Manual") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.accentSoft,
                            selectedLabelColor = ext.onAccentSoft
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pairing_tab_manual")
                    )
                }

                if (selectedTab == 0) {
                    // Stylised viewfinder frame representing QR scan target
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(128.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = ext.surfaceElevated,
                        border = BorderStroke(1.dp, ext.accentBorder.copy(alpha = 0.6f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            QrViewfinderOverlay(
                                accentColor = ext.accent,
                                modifier = Modifier.size(92.dp)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = "Visor QR",
                                    tint = ext.accent,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = "Abre NFC Bridge en Windows",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.textMuted
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = qrUriInput,
                        onValueChange = {
                            qrUriInput = it
                            qrError = null
                        },
                        label = { Text("URI de emparejamiento QR") },
                        placeholder = {
                            Text(
                                "nfcbridge://pair?host=192.168.1.42&port=45362&name=PC",
                                style = NfcMonoTextStyle
                            )
                        },
                        isError = qrError != null,
                        supportingText = qrError?.let { err -> { Text(err) } },
                        textStyle = NfcMonoTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pairing_qr_uri_input")
                    )

                    OutlinedButton(
                        onClick = {
                            onPairManual("USB Bridge PC", "127.0.0.1", 45362, true)
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pairing_usb_quick_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Usb,
                            contentDescription = "USB ADB Reverse",
                            tint = ext.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "  Conexión directa USB (127.0.0.1:45362)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = pcName,
                        onValueChange = { pcName = it },
                        label = { Text("Nombre de la PC") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pairing_manual_name_input")
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = hostIp,
                            onValueChange = { hostIp = it.trim() },
                            label = { Text("IP Local") },
                            singleLine = true,
                            textStyle = NfcMonoMediumStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier
                                .weight(1.7f)
                                .testTag("pairing_manual_ip_input")
                        )
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter { ch -> ch.isDigit() }.take(5) },
                            label = { Text("Puerto") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = NfcMonoMediumStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pairing_manual_port_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedTab == 0) {
                        val error = onPairUri(qrUriInput)
                        if (error == null) {
                            onDismiss()
                        } else {
                            qrError = error
                        }
                    } else {
                        val port = portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: 45362
                        if (hostIp.isNotBlank()) {
                            onPairManual(
                                pcName.ifBlank { "Windows PC" },
                                hostIp,
                                port,
                                hostIp == "127.0.0.1"
                            )
                            onDismiss()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.accent,
                    contentColor = ext.onAccent
                ),
                modifier = Modifier.testTag("pairing_confirm_button")
            ) {
                Text("Conectar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("pairing_cancel_button")
            ) {
                Text("Cancelar", color = ext.textMuted)
            }
        }
    )
}

@Composable
private fun QrViewfinderOverlay(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = 3.dp.toPx()
        val corner = 18.dp.toPx()
        val w = size.width
        val h = size.height

        // Top-left
        drawRect(accentColor, Offset(0f, 0f), Size(corner, stroke))
        drawRect(accentColor, Offset(0f, 0f), Size(stroke, corner))
        // Top-right
        drawRect(accentColor, Offset(w - corner, 0f), Size(corner, stroke))
        drawRect(accentColor, Offset(w - stroke, 0f), Size(stroke, corner))
        // Bottom-left
        drawRect(accentColor, Offset(0f, h - stroke), Size(corner, stroke))
        drawRect(accentColor, Offset(0f, h - corner), Size(stroke, corner))
        // Bottom-right
        drawRect(accentColor, Offset(w - corner, h - stroke), Size(corner, stroke))
        drawRect(accentColor, Offset(w - stroke, h - corner), Size(stroke, corner))
    }
}
