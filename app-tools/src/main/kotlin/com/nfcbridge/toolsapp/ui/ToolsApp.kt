package com.nfcbridge.toolsapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.ui.BridgeSettingsScreen
import com.nfcbridge.bridge.ui.MyComputersScreen
import com.nfcbridge.bridge.viewmodel.BridgeViewModel
import com.nfcbridge.tools.viewmodel.ToolsViewModel
import com.nfcbridge.ui.components.OledSleepCover
import com.nfcbridge.ui.components.PairingQrDialog
import com.nfcbridge.ui.theme.NfcBridgeTheme
import com.nfcbridge.ui.theme.NfcTheme

enum class ToolsTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    READ("Leer", Icons.Rounded.Contactless, "nav_tab_read"),
    WRITE("Escribir", Icons.Rounded.EditNote, "nav_tab_write"),
    OTHER("Otro", Icons.Rounded.Tune, "nav_tab_other"),
    TASKS("Tareas", Icons.Rounded.Bolt, "nav_tab_tasks"),
    SYNC("Sync", Icons.Rounded.Sync, "nav_tab_sync")
}

private enum class ToolsOverlayScreen {
    NONE,
    MY_COMPUTERS,
    SETTINGS
}

@Composable
fun ToolsApp(
    bridgeViewModel: BridgeViewModel,
    toolsViewModel: ToolsViewModel,
    snackbarHostState: SnackbarHostState,
    onRequestExportBin: () -> Unit,
    onRequestImportBin: () -> Unit,
    onSyncBinsWithPcMessage: (String) -> Unit
) {
    val bridgeState by bridgeViewModel.uiState.collectAsState()
    val toolsState by toolsViewModel.uiState.collectAsState()

    var activeTab by remember { mutableStateOf(ToolsTab.SYNC) }
    var overlayScreen by remember { mutableStateOf(ToolsOverlayScreen.NONE) }
    var showPairingDialog by remember { mutableStateOf(false) }

    LaunchedEffect(bridgeState.isBridgeMasterEnabled) {
        toolsViewModel.syncBridgeMasterState(
            isBridgeMasterEnabled = bridgeState.isBridgeMasterEnabled,
            onToggleBridge = {
                bridgeViewModel.setMasterBridgeEnabled(!bridgeState.isBridgeMasterEnabled)
            }
        )
    }

    val customAccent = bridgeState.config.customAccentArgb?.let { Color(it) }

    NfcBridgeTheme(
        useDynamicColor = bridgeState.config.useDynamicColor,
        customAccentColor = customAccent,
        useOledBlack = bridgeState.config.useOledBlack
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (overlayScreen) {
                ToolsOverlayScreen.MY_COMPUTERS -> {
                    BackHandler { overlayScreen = ToolsOverlayScreen.NONE }
                    MyComputersScreen(
                        uiState = bridgeState,
                        onBack = { overlayScreen = ToolsOverlayScreen.NONE },
                        onSelectComputer = { pc ->
                            bridgeViewModel.selectComputer(pc)
                            overlayScreen = ToolsOverlayScreen.NONE
                        },
                        onUnlinkComputer = bridgeViewModel::unlinkComputer,
                        onOpenPairingQr = { showPairingDialog = true }
                    )
                }

                ToolsOverlayScreen.SETTINGS -> {
                    BackHandler { overlayScreen = ToolsOverlayScreen.NONE }
                    BridgeSettingsScreen(
                        appTitle = "NFC Bridge Tools",
                        uiState = bridgeState,
                        onBack = { overlayScreen = ToolsOverlayScreen.NONE },
                        onUpdateConfig = bridgeViewModel::updateConfig,
                        onSelectTransport = bridgeViewModel::switchTransport,
                        onOpenNfcSettings = bridgeViewModel::triggerOpenNfcSettings
                    )
                }

                ToolsOverlayScreen.NONE -> {
                    val ext = NfcTheme.colors
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "NFC Bridge Tools",
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    IconButton(
                                        onClick = { overlayScreen = ToolsOverlayScreen.SETTINGS },
                                        modifier = Modifier.testTag("tools_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = "Configuración",
                                            tint = ext.textMuted
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = 1.dp, color = ext.cardBorder)
                            }
                        },
                        bottomBar = {
                            StitchFiveTabBottomBar(
                                activeTab = activeTab,
                                isBridgeLive = bridgeState.isBridgeMasterEnabled && bridgeState.isConnected,
                                onSelectTab = { activeTab = it }
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 600.dp)
                            ) {
                                when (activeTab) {
                                    ToolsTab.SYNC -> {
                                        ToolsSyncTab(
                                            uiState = bridgeState,
                                            savedDumpCount = toolsState.savedLocalDumps.size,
                                            onOpenComputers = {
                                                if (bridgeState.savedComputers.isEmpty()) {
                                                    showPairingDialog = true
                                                } else {
                                                    overlayScreen = ToolsOverlayScreen.MY_COMPUTERS
                                                }
                                            },
                                            onToggleMasterBridge = bridgeViewModel::setMasterBridgeEnabled,
                                            onSyncBinsWithPc = {
                                                val msg = if (bridgeState.isConnected) {
                                                    "Sincronizados ${toolsState.savedLocalDumps.size} volcados .bin con ${bridgeState.activeComputer?.name ?: "PC"}"
                                                } else {
                                                    "Conecta una PC en Sync para sincronizar tus ${toolsState.savedLocalDumps.size} volcados .bin"
                                                }
                                                onSyncBinsWithPcMessage(msg)
                                            },
                                            onTogglePause = bridgeViewModel::togglePause,
                                            onEnterSleep = bridgeViewModel::enterSleepMode,
                                            onConnectOrDisconnect = {
                                                if (bridgeState.isConnected) {
                                                    bridgeViewModel.disconnect()
                                                } else if (bridgeState.activeComputer != null) {
                                                    bridgeViewModel.reconnectActiveComputer()
                                                } else {
                                                    showPairingDialog = true
                                                }
                                            }
                                        )
                                    }

                                    ToolsTab.READ -> {
                                        ToolsReadTab(
                                            toolsState = toolsState,
                                            isBridgeMasterEnabled = bridgeState.isBridgeMasterEnabled,
                                            onDisableBridgeForLocalRead = {
                                                bridgeViewModel.setMasterBridgeEnabled(false)
                                            },
                                            onReadTagNow = toolsViewModel::readCurrentTagFull,
                                            onRequestExportBin = onRequestExportBin
                                        )
                                    }

                                    ToolsTab.WRITE -> {
                                        ToolsWriteTab(
                                            toolsState = toolsState,
                                            onAddText = toolsViewModel::addPendingTextRecord,
                                            onAddUri = toolsViewModel::addPendingUriRecord,
                                            onAddWifi = toolsViewModel::addPendingWifiRecord,
                                            onAddApp = toolsViewModel::addPendingAppRecord,
                                            onRemoveRecord = toolsViewModel::removePendingRecord,
                                            onClearRecords = toolsViewModel::clearPendingRecords,
                                            onArmWriteNdef = toolsViewModel::armWriteNdef,
                                            onRequestImportBin = onRequestImportBin,
                                            onArmWriteBin = toolsViewModel::armWriteLoadedBin,
                                            onCancelArmed = toolsViewModel::cancelArmedOperation
                                        )
                                    }

                                    ToolsTab.OTHER -> {
                                        ToolsOtherTab(
                                            toolsState = toolsState,
                                            onUpdateHce = toolsViewModel::setHceConfig,
                                            onArmEraseTag = toolsViewModel::armEraseTag,
                                            onLoadSavedDump = { dump ->
                                                toolsViewModel.loadSavedDumpForInspection(dump)
                                                activeTab = ToolsTab.READ
                                            },
                                            onDeleteSavedDump = toolsViewModel::deleteSavedDump
                                        )
                                    }

                                    ToolsTab.TASKS -> {
                                        ToolsTasksTab(
                                            toolsState = toolsState,
                                            onAddRule = toolsViewModel::addAutomationRule,
                                            onToggleRule = toolsViewModel::toggleAutomationRule,
                                            onDeleteRule = toolsViewModel::deleteAutomationRule
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showPairingDialog) {
                PairingQrDialog(
                    onDismiss = { showPairingDialog = false },
                    onPairUri = bridgeViewModel::pairFromQrUri,
                    onPairManual = bridgeViewModel::pairManual
                )
            }

            AnimatedVisibility(
                visible = bridgeState.isSleepCoverVisible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                BackHandler(enabled = bridgeState.isSleepCoverVisible) {
                    bridgeViewModel.wakeFromSleepMode()
                }
                OledSleepCover(
                    activePcName = bridgeState.activeComputer?.name ?: "PC",
                    lastTagUid = bridgeState.currentTag?.uidHex,
                    isFaceDownTriggered = bridgeState.isFaceDownDetected,
                    onWake = bridgeViewModel::wakeFromSleepMode
                )
            }
        }
    }
}

/**
 * Fixed 5-tab Stitch bottom navigation bar (`Leer`, `Escribir`, `Otro`, `Tareas`, `Sync`)
 * with active accent pill, live green dot on Sync when bridge is active, and proper
 * [navigationBarsPadding] safe area handling.
 */
@Composable
private fun StitchFiveTabBottomBar(
    activeTab: ToolsTab,
    isBridgeLive: Boolean,
    onSelectTab: (ToolsTab) -> Unit
) {
    val ext = NfcTheme.colors
    Surface(
        color = ext.surfaceCard,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = ext.cardBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolsTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTab(tab) }
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 4.dp)
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) ext.accentSoft else Color.Transparent)
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) ext.accent else ext.textMuted,
                                modifier = Modifier.size(21.dp)
                            )
                            if (tab == ToolsTab.SYNC && isBridgeLive) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(ext.ledGreen)
                                )
                            }
                        }
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) ext.accent else ext.textMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
