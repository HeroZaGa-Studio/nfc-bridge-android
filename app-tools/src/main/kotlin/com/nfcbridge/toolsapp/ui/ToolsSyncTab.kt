package com.nfcbridge.toolsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.model.BridgeUiState
import com.nfcbridge.protocol.BridgeConnectionState
import com.nfcbridge.ui.components.BridgeCard
import com.nfcbridge.ui.components.NfcPulseIndicator
import com.nfcbridge.ui.components.TransportLatencyPill
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Stitch Tools Sync Tab (`docs/stitch/tools/nfc_bridge_tools_sync.html`):
 * Active PC card, Master Bridge Switch ("Puente NFC para PC"), remote reader pulse,
 * transport latency pill, Pro `.bin` sync chip, and bottom bridge controls.
 */
@Composable
fun ToolsSyncTab(
    uiState: BridgeUiState,
    savedDumpCount: Int,
    onOpenComputers: () -> Unit,
    onToggleMasterBridge: (Boolean) -> Unit,
    onSyncBinsWithPc: () -> Unit,
    onTogglePause: () -> Unit,
    onEnterSleep: () -> Unit,
    onConnectOrDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top cards: Active PC + Master Switch
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val activePc = uiState.activeComputer
            if (activePc != null) {
                BridgeCard(
                    computerName = activePc.name,
                    computerUuid = activePc.uuid,
                    ledState = uiState.ledState,
                    isTransceiving = uiState.isTransceiving,
                    transportKind = uiState.activeTransport.badge,
                    onClick = onOpenComputers
                )
            } else {
                Surface(
                    onClick = onOpenComputers,
                    shape = RoundedCornerShape(16.dp),
                    color = ext.surfaceCard,
                    border = BorderStroke(1.dp, ext.accentBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tools_pair_pc_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Vincular PC",
                            tint = ext.accent,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Vincular computadora Windows",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Código QR, IP local o cable USB ADB",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textMuted
                            )
                        }
                    }
                }
            }

            // Master Switch Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.surfaceCard,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = "Puente NFC para PC",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (uiState.isBridgeMasterEnabled) {
                                "Activo — Las herramientas locales están pausadas"
                            } else {
                                "Desactivado — Antena libre para Leer / Escribir"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.textMuted
                        )
                    }
                    Switch(
                        checked = uiState.isBridgeMasterEnabled,
                        onCheckedChange = onToggleMasterBridge,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ext.onAccent,
                            checkedTrackColor = ext.accent
                        ),
                        modifier = Modifier.testTag("tools_master_bridge_switch")
                    )
                }
            }
        }

        // Center Status Pulse & Pro Sync Action
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NfcPulseIndicator(
                ledState = uiState.ledState,
                isTagPresent = uiState.currentTag != null,
                compact = true
            )

            val title = when {
                !uiState.isBridgeMasterEnabled -> "Modo herramientas locales"
                uiState.currentTag != null -> "Etiqueta en puente remoto"
                uiState.isPaused -> "Lector remoto en pausa"
                uiState.connectionState == BridgeConnectionState.CONNECTED -> "Lector remoto activo"
                uiState.connectionState == BridgeConnectionState.CONNECTING ||
                    uiState.connectionState == BridgeConnectionState.HANDSHAKING -> "Enlazando con PC..."
                else -> "Puente PC desconectado"
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            if (uiState.currentTag != null) {
                Text(
                    text = "UID: ${uiState.currentTag!!.uidHex} • APDUs: ${uiState.transceiveCount}",
                    style = NfcMonoTextStyle,
                    color = ext.ledGreen
                )
            }

            TransportLatencyPill(
                transport = uiState.activeTransport.badge,
                latencyMs = uiState.latencyMs,
                isConnected = uiState.isConnected
            )

            // Pro chip action: Sync profiles and .bin dumps with PC
            Surface(
                onClick = onSyncBinsWithPc,
                shape = CircleShape,
                color = ext.surfaceCard,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.testTag("tools_sync_profiles_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudSync,
                        contentDescription = "Sincronizar volcados",
                        tint = ext.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (savedDumpCount > 0) {
                            "Sincronizar perfiles y $savedDumpCount .bin con PC"
                        } else {
                            "Sincronizar perfiles y .bin con PC"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textElevated
                    )
                }
            }
        }

        // Bottom Controls
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onTogglePause,
                    enabled = uiState.isBridgeMasterEnabled && (uiState.isConnected || uiState.isPaused),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.isPaused) ext.amberPauseSoft else ext.surfaceCard,
                        contentColor = if (uiState.isPaused) ext.onAmberPauseSoft else MaterialTheme.colorScheme.onSurface,
                        disabledContainerColor = ext.surfaceCard.copy(alpha = 0.45f),
                        disabledContentColor = ext.textMuted.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isPaused) ext.amberPause else ext.cardBorder
                    ),
                    contentPadding = PaddingValues(vertical = 13.dp, horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tools_pause_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = if (uiState.isPaused) ext.amberPause else ext.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (uiState.isPaused) " Reanudar" else " Pausar",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onEnterSleep,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.accentSoft,
                        contentColor = ext.onAccentSoft
                    ),
                    border = BorderStroke(1.dp, ext.accentBorder),
                    contentPadding = PaddingValues(vertical = 13.dp, horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tools_sleep_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = ext.onAccentSoft,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = " Modo Reposo",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            if (uiState.isConnected) {
                OutlinedButton(
                    onClick = onConnectOrDisconnect,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ext.redDisconnectBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.redDisconnect),
                    contentPadding = PaddingValues(vertical = 13.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tools_disconnect_button")
                ) {
                    Text("Desconectar", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Button(
                    onClick = onConnectOrDisconnect,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.accent,
                        contentColor = ext.onAccent
                    ),
                    contentPadding = PaddingValues(vertical = 13.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tools_connect_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    val pc = uiState.activeComputer
                    Text(
                        text = if (pc != null) {
                            "  Conectar con ${pc.name}"
                        } else {
                            "  Vincular computadora"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
