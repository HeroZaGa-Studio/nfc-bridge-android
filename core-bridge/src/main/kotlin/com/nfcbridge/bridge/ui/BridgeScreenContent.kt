package com.nfcbridge.bridge.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.BridgeEngine
import com.nfcbridge.bridge.LedStatus
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.BridgePcCard
import com.nfcbridge.ui.components.CustomColorPickerDialog
import com.nfcbridge.ui.components.LedState
import com.nfcbridge.ui.components.NfcRadarSignal
import com.nfcbridge.ui.components.OledSleepCanvas
import com.nfcbridge.ui.theme.CanvasDark
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import com.nfcbridge.ui.theme.RedDisconnectBorder
import com.nfcbridge.ui.theme.RedDisconnectSoft
import com.nfcbridge.ui.theme.SurfaceElevated
import com.nfcbridge.ui.theme.TextMuted
import com.nfcbridge.ui.theme.TextPrimary

/**
 * Pantalla central del puente compartida al 100% entre NFC Bridge Lite y la pestaña Sync de Tools.
 */
@Composable
fun BridgeScreenContent(
    engine: BridgeEngine,
    onOpenPairing: () -> Unit,
    modifier: Modifier = Modifier,
    onAccentColorChanged: ((Color) -> Unit)? = null
) {
    val connectionState by engine.transport.connectionState.collectAsState()
    val ledStatus by engine.ledStatus.collectAsState()
    val isPaused by engine.isPaused.collectAsState()

    var showSleepMode by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }

    val isConnected = connectionState is ConnectionState.Connected
    val pcEndpoint = (connectionState as? ConnectionState.Connected)?.endpoint

    val ledState = when (ledStatus) {
        LedStatus.GREEN -> LedState.CONNECTED
        LedStatus.AMBER -> LedState.PAUSED
        LedStatus.RED -> LedState.DISCONNECTED
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CanvasDark
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. ZONA SUPERIOR: Encabezado y Tarjeta de PC
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.app_name_lite),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        IconButton(onClick = { showColorPicker = true }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.action_settings),
                                tint = TextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    BridgePcCard(
                        pcName = pcEndpoint?.let { "PC Conectada" },
                        transportDesc = pcEndpoint?.let { stringResource(R.string.transport_wifi) },
                        latencyMs = 4L,
                        ledState = ledState,
                        onPairClick = onOpenPairing
                    )
                }

                // 2. ZONA CENTRAL: Radar NFC Interactivo
                NfcRadarSignal(
                    isActive = isConnected,
                    isPaused = isPaused,
                    statusText = when {
                        !isConnected -> stringResource(R.string.bridge_status_disconnected)
                        isPaused -> stringResource(R.string.bridge_status_paused)
                        else -> stringResource(R.string.bridge_status_connected)
                    },
                    subtitleText = when {
                        !isConnected -> stringResource(R.string.bridge_card_link_prompt)
                        isPaused -> "Pulsa Reanudar para continuar transmitiendo"
                        else -> "Listo para capturar y transcepcionar tarjetas"
                    }
                )

                // 3. ZONA INFERIOR: Botones de Acción (Stack ergonómico)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Botón Pausar / Reanudar
                            Button(
                                onClick = { engine.setPaused(!isPaused) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SurfaceElevated,
                                    contentColor = TextPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPaused) stringResource(R.string.action_resume) else stringResource(R.string.action_pause)
                                )
                            }

                            // Botón Modo Reposo
                            Button(
                                onClick = { showSleepMode = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NfcTheme.colors.accent,
                                    contentColor = NfcTheme.colors.onAccent
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bedtime,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.sleep_mode_title))
                            }
                        }

                        // Botón Desconectar
                        OutlinedButton(
                            onClick = {
                                kotlinx.coroutines.MainScope().run {
                                    engine.stop()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RedDisconnectBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = RedDisconnectSoft,
                                contentColor = RedDisconnect
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.action_disconnect))
                        }
                    } else {
                        // Si está desconectado, botón para conectar
                        Button(
                            onClick = onOpenPairing,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NfcTheme.colors.accent,
                                contentColor = NfcTheme.colors.onAccent
                            )
                        ) {
                            Text(text = stringResource(R.string.action_connect))
                        }
                    }
                }
            }

            // Capa de Modo Reposo AMOLED
            AnimatedVisibility(
                visible = showSleepMode,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                OledSleepCanvas(
                    onDismissRequest = { showSleepMode = false }
                )
            }

            // Diálogo de Selección de Color
            if (showColorPicker) {
                CustomColorPickerDialog(
                    initialColor = NfcTheme.colors.accent,
                    onColorSelected = { newColor ->
                        onAccentColorChanged?.invoke(newColor)
                    },
                    onDismissRequest = { showColorPicker = false }
                )
            }
        }
    }
}
