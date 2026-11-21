package com.nfcbridge.lite.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.model.BridgeUiState
import com.nfcbridge.bridge.ui.BridgeSettingsScreen
import com.nfcbridge.bridge.ui.MyComputersScreen
import com.nfcbridge.bridge.viewmodel.BridgeViewModel
import com.nfcbridge.protocol.BridgeConnectionState
import com.nfcbridge.ui.components.BridgeCard
import com.nfcbridge.ui.components.NfcPulseIndicator
import com.nfcbridge.ui.components.OledSleepCover
import com.nfcbridge.ui.components.PairingQrDialog
import com.nfcbridge.ui.components.TransportLatencyPill
import com.nfcbridge.ui.theme.NfcBridgeTheme
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

private enum class LiteRoute {
    PRINCIPAL,
    MY_COMPUTERS,
    SETTINGS
}

@Composable
fun LiteApp(
    viewModel: BridgeViewModel,
    snackbarHostState: SnackbarHostState
) {
    val uiState by viewModel.uiState.collectAsState()
    var currentRoute by remember { mutableStateOf(LiteRoute.PRINCIPAL) }
    var showPairingDialog by remember { mutableStateOf(false) }

    val customAccent = uiState.config.customAccentArgb?.let { Color(it) }

    NfcBridgeTheme(
        useDynamicColor = uiState.config.useDynamicColor,
        customAccentColor = customAccent,
        useOledBlack = uiState.config.useOledBlack
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (currentRoute) {
                LiteRoute.PRINCIPAL -> {
                    LitePrincipalScreen(
                        uiState = uiState,
                        snackbarHostState = snackbarHostState,
                        onOpenSettings = { currentRoute = LiteRoute.SETTINGS },
                        onOpenComputers = {
                            if (uiState.savedComputers.isEmpty()) {
                                showPairingDialog = true
                            } else {
                                currentRoute = LiteRoute.MY_COMPUTERS
                            }
                        },
                        onTogglePause = viewModel::togglePause,
                        onEnterSleep = viewModel::enterSleepMode,
                        onConnectOrDisconnect = {
                            if (uiState.isConnected) {
                                viewModel.disconnect()
                            } else if (uiState.activeComputer != null) {
                                viewModel.reconnectActiveComputer()
                            } else {
                                showPairingDialog = true
                            }
                        }
                    )
                }

                LiteRoute.MY_COMPUTERS -> {
                    BackHandler { currentRoute = LiteRoute.PRINCIPAL }
                    MyComputersScreen(
                        uiState = uiState,
                        onBack = { currentRoute = LiteRoute.PRINCIPAL },
                        onSelectComputer = { pc ->
                            viewModel.selectComputer(pc)
                            currentRoute = LiteRoute.PRINCIPAL
                        },
                        onUnlinkComputer = viewModel::unlinkComputer,
                        onOpenPairingQr = { showPairingDialog = true }
                    )
                }

                LiteRoute.SETTINGS -> {
                    BackHandler { currentRoute = LiteRoute.PRINCIPAL }
                    BridgeSettingsScreen(
                        appTitle = "NFC Bridge Lite",
                        uiState = uiState,
                        onBack = { currentRoute = LiteRoute.PRINCIPAL },
                        onUpdateConfig = viewModel::updateConfig,
                        onSelectTransport = viewModel::switchTransport,
                        onOpenNfcSettings = viewModel::triggerOpenNfcSettings
                    )
                }
            }

            if (showPairingDialog) {
                PairingQrDialog(
                    onDismiss = { showPairingDialog = false },
                    onPairUri = viewModel::pairFromQrUri,
                    onPairManual = viewModel::pairManual
                )
            }

            AnimatedVisibility(
                visible = uiState.isSleepCoverVisible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                BackHandler(enabled = uiState.isSleepCoverVisible) {
                    viewModel.wakeFromSleepMode()
                }
                OledSleepCover(
                    activePcName = uiState.activeComputer?.name ?: "PC",
                    lastTagUid = uiState.currentTag?.uidHex,
                    isFaceDownTriggered = uiState.isFaceDownDetected,
                    onWake = viewModel::wakeFromSleepMode
                )
            }
        }
    }
}

/**
 * Stitch Screen 01 ("NFC Bridge Lite — Principal"):
 * Minimal, zero-nav-bar dedicated NFC bridge console.
 */
@Composable
private fun LitePrincipalScreen(
    uiState: BridgeUiState,
    snackbarHostState: SnackbarHostState,
    onOpenSettings: () -> Unit,
    onOpenComputers: () -> Unit,
    onTogglePause: () -> Unit,
    onEnterSleep: () -> Unit,
    onConnectOrDisconnect: () -> Unit
) {
    val ext = NfcTheme.colors

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header + Active Computer Card
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "NFC Bridge Lite",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("lite_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Configuración",
                                tint = ext.textMuted
                            )
                        }
                    }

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
                                .testTag("lite_pair_first_pc_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = "Vincular computadora",
                                    tint = ext.accent,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Vincular computadora Windows",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Escanea el código QR o conecta por IP / USB",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // Center NFC Pulse & Status
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    NfcPulseIndicator(
                        ledState = uiState.ledState,
                        isTagPresent = uiState.currentTag != null
                    )

                    Spacer(Modifier.height(24.dp))

                    val statusTitle = when {
                        !uiState.isNfcHardwareAvailable -> "Hardware NFC no disponible"
                        !uiState.isNfcEnabled -> "NFC desactivado"
                        uiState.currentTag != null -> "Etiqueta NFC en campo"
                        uiState.isPaused -> "Lector NFC en pausa"
                        uiState.connectionState == BridgeConnectionState.CONNECTED -> "Lector NFC activo"
                        uiState.connectionState == BridgeConnectionState.CONNECTING ||
                            uiState.connectionState == BridgeConnectionState.HANDSHAKING -> "Enlazando con PC..."
                        else -> "Puente en espera"
                    }
                    val statusSubtitle = when {
                        uiState.currentTag != null -> "UID: ${uiState.currentTag!!.uidHex}"
                        uiState.isPaused -> "Toca Reanudar para volver a leer etiquetas"
                        uiState.connectionState == BridgeConnectionState.CONNECTED ->
                            "Acerca una etiqueta o pon el celular boca abajo"
                        else -> uiState.statusDetail
                    }

                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = statusSubtitle,
                        style = if (uiState.currentTag != null) NfcMonoTextStyle else MaterialTheme.typography.bodyMedium,
                        color = if (uiState.currentTag != null) ext.ledGreen else ext.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    Spacer(Modifier.height(20.dp))

                    TransportLatencyPill(
                        transport = uiState.activeTransport.badge,
                        latencyMs = uiState.latencyMs,
                        isConnected = uiState.isConnected
                    )
                }

                // Footer Controls (Stitch Lite: Pausar + Modo Reposo + Desconectar/Conectar)
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Pause / Resume button
                        Button(
                            onClick = onTogglePause,
                            enabled = uiState.isConnected || uiState.isPaused,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isPaused) ext.amberPauseSoft else ext.surfaceCard,
                                contentColor = if (uiState.isPaused) ext.onAmberPauseSoft else MaterialTheme.colorScheme.onSurface,
                                disabledContainerColor = ext.surfaceCard.copy(alpha = 0.5f),
                                disabledContentColor = ext.textMuted.copy(alpha = 0.5f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (uiState.isPaused) ext.amberPause else ext.cardBorder
                            ),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lite_pause_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                tint = if (uiState.isPaused) ext.amberPause else ext.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (uiState.isPaused) "  Reanudar" else "  Pausar",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        // OLED Sleep Mode button
                        Button(
                            onClick = onEnterSleep,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.accentSoft,
                                contentColor = ext.onAccentSoft
                            ),
                            border = BorderStroke(1.dp, ext.accentBorder),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lite_sleep_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = null,
                                tint = ext.onAccentSoft,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "  Modo Reposo",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // Disconnect (outlined red) or Connect (electric blue) full-width button
                    if (uiState.isConnected) {
                        OutlinedButton(
                            onClick = onConnectOrDisconnect,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ext.redDisconnectBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = ext.redDisconnect
                            ),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lite_disconnect_button")
                        ) {
                            Text(
                                text = "Desconectar",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        Button(
                            onClick = onConnectOrDisconnect,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.accent,
                                contentColor = ext.onAccent
                            ),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lite_connect_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            val pc = uiState.activeComputer
                            Text(
                                text = if (pc != null) {
                                    "  Conectar a ${pc.name}"
                                } else {
                                    "  Vincular computadora"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
