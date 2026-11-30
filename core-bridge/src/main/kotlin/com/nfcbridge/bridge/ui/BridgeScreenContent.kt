package com.nfcbridge.bridge.ui

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.bridge.BridgeEngine
import com.nfcbridge.bridge.LedStatus
import com.nfcbridge.bridge.PauseReason
import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.bridge.transport.TransportType
import kotlinx.coroutines.launch
import java.util.UUID
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.BridgePcCard
import com.nfcbridge.ui.components.LedState
import com.nfcbridge.ui.components.NfcRadarSignal
import com.nfcbridge.ui.components.OledSleepCanvas
import com.nfcbridge.ui.components.SettingsUpdateIcon
import com.nfcbridge.ui.settings.AppSettingsState
import com.nfcbridge.ui.update.AppUpdateManager
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.AmberPauseSoft
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import com.nfcbridge.ui.theme.RedDisconnectBorder
import com.nfcbridge.ui.theme.RedDisconnectSoft

@Composable
fun BridgeTopHeader(
    title: String,
    hasUpdateAvailable: Boolean,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    extraActions: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontSize = 24.sp,
            color = NfcTheme.colors.textPrimary,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (extraActions != null) {
                extraActions()
            }
            IconButton(
                onClick = onSettingsClick,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = NfcTheme.colors.textMuted
                )
            ) {
                SettingsUpdateIcon(
                    hasUpdate = hasUpdateAvailable,
                    contentDescription = stringResource(R.string.action_settings),
                    tint = NfcTheme.colors.textMuted,
                    badgeColor = NfcTheme.colors.accent,
                    cutoutColor = NfcTheme.colors.canvasDark,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/**
 * Pantalla central del puente compartida entre NFC Bridge Lite y la pestaña Sync de Tools.
 * Diseñada siguiendo estrictamente las maquetas de Google Stitch (Fase L1, L2 y L4).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BridgeScreenContent(
    engine: BridgeEngine,
    onOpenPairing: () -> Unit = {},
    modifier: Modifier = Modifier,
    settingsState: AppSettingsState = AppSettingsState(),
    onSettingsChanged: (AppSettingsState) -> Unit = {},
    appTitle: String? = null,
    showHeader: Boolean = true,
    useOuterScaffold: Boolean = true,
    externalShowSettings: Boolean? = null,
    onExternalShowSettingsChange: ((Boolean) -> Unit)? = null,
    externalOpenSleepMode: Boolean = false,
    onExternalOpenSleepModeConsumed: () -> Unit = {},
    externalOpenPairing: Boolean = false,
    onExternalOpenPairingConsumed: () -> Unit = {},
    syncOffBanner: (@Composable () -> Unit)? = null
) {
    val connectionState by engine.connectionState.collectAsState()
    val ledStatus by engine.ledStatus.collectAsState()
    val isPaused by engine.isPaused.collectAsState()
    val pauseReason by engine.pauseReason.collectAsState()
    val liveLatencyMs by engine.liveLatencyMs.collectAsState()

    val activeProfile by engine.profileRepository.activeProfile.collectAsState()
    val lastUsbPcName by engine.profileRepository.lastUsbPcName.collectAsState()
    val updateUiState by AppUpdateManager.state.collectAsState()
    val savedProfiles by engine.profileRepository.savedProfiles.collectAsState()
    val pendingSwitchRequest by engine.pendingSwitchRequest.collectAsState()
    val invalidPairingNotice by engine.invalidPairingNotice.collectAsState()

    var showSleepMode by rememberSaveable { mutableStateOf(false) }
    var internalShowSettings by rememberSaveable { mutableStateOf(false) }
    val showSettings = externalShowSettings ?: internalShowSettings
    val setShowSettings: (Boolean) -> Unit = onExternalShowSettingsChange ?: { internalShowSettings = it }
    val isSleepActive = showSleepMode && !showSettings
    var showPairingSheet by rememberSaveable { mutableStateOf(false) }
    var showComputersSheet by rememberSaveable { mutableStateOf(false) }
    var showTcpPairingSheet by rememberSaveable { mutableStateOf(false) }
    var showBluetoothPairingSheet by rememberSaveable { mutableStateOf(false) }
    var showWifiDirectPairingSheet by rememberSaveable { mutableStateOf(false) }
    var showRelayPairingSheet by rememberSaveable { mutableStateOf(false) }
    var showUsbWarningDialog by rememberSaveable { mutableStateOf(false) }
    var usbWarningTitle by rememberSaveable { mutableStateOf("") }
    var usbWarningMessage by rememberSaveable { mutableStateOf("") }
    var pendingBluetoothProfile by remember { mutableStateOf<PcProfile?>(null) }

    val scope = rememberCoroutineScope()
    val isInspection = androidx.compose.ui.platform.LocalInspectionMode.current
    val context = androidx.compose.ui.platform.LocalContext.current

    val btPermissionLauncher = if (LocalActivityResultRegistryOwner.current != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            val granted = com.nfcbridge.bridge.transport.BluetoothBridgeTransport.hasConnectPermission(context) ||
                results[Manifest.permission.BLUETOOTH_CONNECT] == true
            val pending = pendingBluetoothProfile
            pendingBluetoothProfile = null
            if (granted && pending != null) {
                engine.connectToProfile(pending)
            } else if (!granted && pending != null) {
                Toast.makeText(
                    context,
                    context.getString(R.string.bt_permission_missing),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    } else {
        null
    }

    fun connectWithPermissionGate(profile: PcProfile) {
        if (profile.transportType == TransportType.BLUETOOTH &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !com.nfcbridge.bridge.transport.BluetoothBridgeTransport.hasConnectPermission(context) &&
            btPermissionLauncher != null
        ) {
            pendingBluetoothProfile = profile
            btPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            )
            return
        }
        engine.connectToProfile(profile)
    }

    // En Modo Reposo, bloquear el botón/gesto atrás del sistema para exigir desbloqueo hasta el objetivo
    BackHandler(enabled = isSleepActive) { }

    // Control de gestos de retroceso en la pantalla principal (Doble tap para salir)
    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    BackHandler(enabled = !showSettings && !isSleepActive && !showPairingSheet && !showComputersSheet && !showTcpPairingSheet && !showBluetoothPairingSheet && !showWifiDirectPairingSheet && !showRelayPairingSheet) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastBackPressTime < 2000) {
            (context as? Activity)?.finish()
        } else {
            lastBackPressTime = currentTime
            Toast.makeText(context, context.getString(R.string.bridge_press_back_again_to_exit), Toast.LENGTH_SHORT).show()
        }
    }

    val hasActiveSession = ((connectionState is ConnectionState.Connected || activeProfile?.status == LedState.CONNECTED || (isPaused && activeProfile?.status == LedState.PAUSED)) && activeProfile != null && (ledStatus == LedStatus.GREEN || (isPaused && ledStatus == LedStatus.AMBER))) || isInspection
    val canUseSleepMode = !isInspection && activeProfile != null && connectionState is ConnectionState.Connected && ledStatus == LedStatus.GREEN && settingsState.isNfcEnabled
    val canAutoSleepWithSensor = canUseSleepMode && !showSettings && (settingsState.activateOnFaceDown || settingsState.deactivateOnFaceUp)
    val isUsbPrioritized = activeProfile?.isUsbPrioritized == true

    var isUsbCableAttached by remember {
        mutableStateOf(
            if (isInspection) false else com.nfcbridge.bridge.transport.UsbBridgeTransport.isUsbConnectedToHost(context)
        )
    }

    if (!isInspection) {
        androidx.compose.runtime.DisposableEffect(context) {
            isUsbCableAttached = com.nfcbridge.bridge.transport.UsbBridgeTransport.isUsbConnectedToHost(context)
            val receiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                    isUsbCableAttached = com.nfcbridge.bridge.transport.UsbBridgeTransport.isUsbConnectedToHost(context)
                }
            }
            val filter = android.content.IntentFilter().apply {
                addAction(android.hardware.usb.UsbManager.ACTION_USB_ACCESSORY_ATTACHED)
                addAction(android.hardware.usb.UsbManager.ACTION_USB_ACCESSORY_DETACHED)
                addAction("android.hardware.usb.action.USB_STATE")
                addAction(android.content.Intent.ACTION_POWER_CONNECTED)
                addAction(android.content.Intent.ACTION_POWER_DISCONNECTED)
            }
            androidx.core.content.ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED
            )
            onDispose {
                try {
                    context.unregisterReceiver(receiver)
                } catch (_: Exception) {}
            }
        }
    }

    if (!isInspection) {
        val haptics = remember(context) { com.nfcbridge.bridge.sensor.HapticFeedbackHelper(context) }

        val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current

        androidx.compose.runtime.LaunchedEffect(canUseSleepMode, showSettings) {
            if (!canUseSleepMode || showSettings) {
                showSleepMode = false
            }
        }

        androidx.compose.runtime.LaunchedEffect(externalOpenSleepMode, canUseSleepMode) {
            if (externalOpenSleepMode) {
                if (canUseSleepMode) {
                    setShowSettings(false)
                    showSleepMode = true
                }
                onExternalOpenSleepModeConsumed()
            }
        }

        androidx.compose.runtime.LaunchedEffect(externalOpenPairing) {
            if (externalOpenPairing) {
                setShowSettings(false)
                showSleepMode = false
                showPairingSheet = true
                onExternalOpenPairingConsumed()
            }
        }

        // Detección automática al poner el teléfono boca abajo y desactivación al voltear boca arriba
        // (SOLO activo fuera de Ajustes, si hay PC conectada, NFC encendido, app en primer plano y desbloqueado)
        if (canAutoSleepWithSensor) {
            androidx.compose.runtime.DisposableEffect(
                lifecycleOwner,
                context,
                canAutoSleepWithSensor,
                settingsState.activateOnFaceDown,
                settingsState.deactivateOnFaceUp
            ) {
                val detector = com.nfcbridge.bridge.sensor.FaceDownDetector(context) { isFaceDown ->
                    if (!showSettings) {
                        if (isFaceDown) {
                            if (settingsState.activateOnFaceDown && !showSleepMode) {
                                haptics.performSleepToggle()
                                showSleepMode = true
                            }
                        } else if (settingsState.deactivateOnFaceUp && showSleepMode) {
                            haptics.performSleepToggle()
                            showSleepMode = false
                        }
                    }
                }

                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    when (event) {
                        androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                            val keyguardManager = context.getSystemService(android.app.KeyguardManager::class.java)
                            if (keyguardManager?.isKeyguardLocked != true) {
                                detector.startListening()
                            }
                        }
                        androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                        androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                            detector.stopListening(notify = false)
                            showSleepMode = false
                        }
                        else -> {}
                    }
                }

                lifecycleOwner.lifecycle.addObserver(observer)

                if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                    val keyguardManager = context.getSystemService(android.app.KeyguardManager::class.java)
                    if (keyguardManager?.isKeyguardLocked != true) {
                        detector.startListening()
                    }
                }

                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    detector.stopListening(notify = false)
                }
            }
        }

        // Sincronización del Modo Solo Lectura, Vibración, Sonido y Auto-aceptar cambios desde PC
        androidx.compose.runtime.LaunchedEffect(settingsState.appVersion) {
            AppUpdateManager.checkForUpdatesIfNeeded(context, settingsState.appVersion)
        }

        androidx.compose.runtime.LaunchedEffect(
            settingsState.readOnlyMode,
            settingsState.vibrateOnTag,
            settingsState.soundConfirmation,
            settingsState.autoAcceptSyncSwitch
        ) {
            engine.isReadOnlyMode = settingsState.readOnlyMode
            engine.vibrateOnTag = settingsState.vibrateOnTag
            engine.soundConfirmation = settingsState.soundConfirmation
            engine.autoAcceptSyncSwitch = settingsState.autoAcceptSyncSwitch
        }

        // Mostrar error real de conexión si Bluetooth / TCP / USB / Relay falla
        androidx.compose.runtime.LaunchedEffect(connectionState) {
            val err = connectionState as? ConnectionState.Error ?: return@LaunchedEffect
            val isBtMissingPerm = err.message.contains("BLUETOOTH_CONNECT", ignoreCase = true) ||
                err.message.contains("Permiso Bluetooth requerido", ignoreCase = true)
            val cur = activeProfile
            if (isBtMissingPerm &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !com.nfcbridge.bridge.transport.BluetoothBridgeTransport.hasConnectPermission(context) &&
                btPermissionLauncher != null &&
                cur?.transportType == TransportType.BLUETOOTH &&
                pendingBluetoothProfile == null
            ) {
                pendingBluetoothProfile = cur
                btPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_SCAN
                    )
                )
                return@LaunchedEffect
            }
            Toast.makeText(context, err.message, Toast.LENGTH_LONG).show()
        }

        androidx.compose.runtime.LaunchedEffect(engine) {
            engine.pairingRejectedEvent.collect { reason ->
                val msg = if (reason == "switch_declined_by_pc") {
                    context.getString(R.string.pairing_error_switch_declined)
                } else {
                    context.getString(R.string.pairing_error_rejected)
                }
                Toast.makeText(
                    context,
                    msg,
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        androidx.compose.runtime.LaunchedEffect(engine) {
            engine.profileRevokedEvent.collect { revokedPc ->
                Toast.makeText(
                    context,
                    context.getString(R.string.profile_revoked_removed_toast, revokedPc),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        androidx.compose.runtime.LaunchedEffect(engine) {
            engine.verifyProfileRequest.collect { candidate ->
                kotlinx.coroutines.delay(250L)
                val stillValid = engine.invalidPairingNotice.value == null &&
                    engine.profileRepository.activeProfile.value?.id == candidate.id &&
                    engine.connectionState.value !is ConnectionState.Connected &&
                    engine.connectionState.value !is ConnectionState.Connecting
                if (stillValid) {
                    connectWithPermissionGate(candidate)
                }
            }
        }

        // Permiso POST_NOTIFICATIONS en tiempo de ejecución (Android 13+) para mostrar la notificación de sesión activa
        var hasNotificationPermission by remember {
            mutableStateOf(
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            )
        }
        var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
        val notificationPermissionLauncher = if (LocalActivityResultRegistryOwner.current != null) {
            rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasNotificationPermission = granted || (
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED
                    )
            }
        } else {
            null
        }

        // Sincronización con ForegroundService en segundo plano
        val currentAccentArgb = NfcTheme.colors.accent.toArgb()
        androidx.compose.runtime.LaunchedEffect(
            connectionState,
            activeProfile?.id,
            activeProfile?.name,
            activeProfile?.osType,
            activeProfile?.transportType,
            activeProfile?.lastUsedEndpoint,
            activeProfile?.lastPort,
            isPaused,
            pauseReason,
            currentAccentArgb,
            settingsState.keepNotificationOnDisconnect,
            hasNotificationPermission
        ) {
            val currentProfile = activeProfile
            if (connectionState is ConnectionState.Connected && currentProfile != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !hasNotificationPermission &&
                    !askedNotificationPermission
                ) {
                    askedNotificationPermission = true
                    notificationPermissionLauncher?.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                val endpointSummary = when (currentProfile.transportType) {
                    TransportType.USB -> "USB-AOA"
                    TransportType.TCP -> "${currentProfile.lastUsedEndpoint}:${currentProfile.lastPort}"
                    TransportType.BLUETOOTH -> currentProfile.lastUsedEndpoint
                    TransportType.WIFI_DIRECT -> "${currentProfile.lastUsedEndpoint}:${currentProfile.lastPort}"
                    TransportType.RELAY -> currentProfile.lastUsedEndpoint
                }
                com.nfcbridge.bridge.service.BridgeForegroundService.startService(
                    context = context,
                    pcName = currentProfile.name,
                    isPaused = isPaused,
                    pauseReason = pauseReason,
                    transportType = currentProfile.transportType,
                    endpoint = endpointSummary,
                    accentColor = currentAccentArgb,
                    osType = currentProfile.osType,
                    profileId = currentProfile.id,
                    isConnected = true
                )
            } else if (
                connectionState !is ConnectionState.Connecting &&
                settingsState.keepNotificationOnDisconnect &&
                currentProfile != null
            ) {
                com.nfcbridge.bridge.service.BridgeForegroundService.handleDisconnectedEvent(context)
            } else if (connectionState !is ConnectionState.Connecting) {
                com.nfcbridge.bridge.service.BridgeForegroundService.stopService(context)
            }
        }
    }

    val ledState = when (ledStatus) {
        LedStatus.GREEN -> LedState.CONNECTED
        LedStatus.AMBER -> LedState.PAUSED
        LedStatus.RED -> LedState.DISCONNECTED
    }

    val activity = context as? Activity
    androidx.compose.runtime.DisposableEffect(isSleepActive) {
        val window = activity?.window
        if (window != null && isSleepActive) {
            val savedState = applySleepWindowImmersiveState(window, coverFullScreen = false)
            onDispose {
                restoreSleepWindowState(window, savedState)
            }
        } else {
            onDispose {}
        }
    }

    val mainBody: @Composable (Modifier) -> Unit = { contentContainerModifier ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = contentContainerModifier.fillMaxSize()) {
                Column(
                modifier = if (useOuterScaffold) {
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                } else {
                    Modifier.fillMaxSize()
                },
                verticalArrangement = if (activeProfile == null) Arrangement.Top else Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. ZONA SUPERIOR: Encabezado (Común a todos los estados cuando está habilitado)
                if (showHeader) {
                    BridgeTopHeader(
                        title = appTitle ?: stringResource(R.string.app_name_lite),
                        hasUpdateAvailable = updateUiState.hasUpdateAvailable,
                        onSettingsClick = { setShowSettings(true) }
                    )
                }

                if (activeProfile == null) {
                    if (!settingsState.isNfcHardwareAvailable) {
                        if (syncOffBanner != null) {
                            Spacer(modifier = Modifier.height(16.dp))
                            syncOffBanner()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = NfcTheme.colors.surfaceCard,
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                                tonalElevation = 0.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(68.dp)
                                            .background(NfcTheme.colors.textMuted.copy(alpha = 0.14f), CircleShape)
                                            .border(1.5.dp, NfcTheme.colors.textMuted.copy(alpha = 0.45f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_symbols_nfc_off),
                                            contentDescription = null,
                                            tint = NfcTheme.colors.textMuted,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.nfc_unsupported_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = NfcTheme.colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = stringResource(R.string.nfc_unsupported_desc),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = NfcTheme.colors.textMuted,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Estado Vacío (Stitch 1:1: sync_sin_dispositivos): Tarjeta única centrada verticalmente sin radar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            BridgePcCard(
                                pcName = null,
                                pcId = null,
                                osName = "WINDOWS",
                                transportDesc = null,
                                latencyMs = null,
                                ledState = LedState.DISCONNECTED,
                                isUsbPrioritized = false,
                                onPairClick = { showPairingSheet = true },
                                onOpenComputersSheet = null
                            )
                        }
                    }
                } else {
                    // Estado con PC vinculada (Conectada, Pausada o Desconectada)
                    Spacer(modifier = Modifier.height(16.dp))

                    val pauseReasonText = if (ledState == LedState.PAUSED) {
                        when (pauseReason) {
                            PauseReason.MINIMIZED -> stringResource(R.string.notification_state_paused_minimized)
                            PauseReason.SCREEN_LOCKED -> stringResource(R.string.notification_state_paused_locked)
                            PauseReason.NFC_DISABLED -> stringResource(R.string.notification_state_paused_nfc)
                            PauseReason.MANUAL, PauseReason.NONE -> stringResource(R.string.notification_state_paused)
                        }
                    } else {
                        null
                    }

                    AnimatedContent(
                        targetState = syncOffBanner != null,
                        transitionSpec = {
                            fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                        },
                        label = "SyncTopCardSwap"
                    ) { showOffBanner ->
                        if (showOffBanner && syncOffBanner != null) {
                            syncOffBanner()
                        } else {
                            BridgePcCard(
                                pcName = activeProfile?.name,
                                pcId = activeProfile?.id?.takeUnless {
                                    it == com.nfcbridge.bridge.model.PcProfileRepository.EPHEMERAL_USB_PROFILE_ID
                                },
                                osName = activeProfile?.osType?.name ?: "WINDOWS",
                                transportDesc = when (activeProfile?.transportType) {
                                    TransportType.USB -> stringResource(R.string.transport_desc_usb)
                                    TransportType.BLUETOOTH -> stringResource(R.string.transport_desc_bluetooth)
                                    TransportType.WIFI_DIRECT -> stringResource(R.string.transport_desc_wifi_direct)
                                    TransportType.RELAY -> stringResource(R.string.transport_desc_relay)
                                    TransportType.TCP, null -> stringResource(R.string.transport_wifi)
                                },
                                latencyMs = liveLatencyMs,
                                ledState = ledState,
                                pauseReasonText = pauseReasonText,
                                isUsbPrioritized = isUsbPrioritized,
                                onPairClick = { showPairingSheet = true },
                                onOpenComputersSheet = { showComputersSheet = true }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // 2. ZONA CENTRAL: Radar NFC Interactivo + Píldora de Transporte
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val isTagPresent by engine.isTagPresent.collectAsState()

                        val isNfcReady = settingsState.isNfcHardwareAvailable && settingsState.isNfcEnabled
                        val statusText = when {
                            !settingsState.isNfcHardwareAvailable -> stringResource(R.string.nfc_unsupported_title)
                            !settingsState.isNfcEnabled -> stringResource(R.string.bridge_nfc_disabled)
                            connectionState is ConnectionState.Connecting -> stringResource(R.string.bridge_status_connecting)
                            !hasActiveSession -> stringResource(R.string.bridge_status_disconnected)
                            isPaused -> stringResource(R.string.nfc_reader_paused)
                            isTagPresent -> stringResource(R.string.nfc_tag_detected_title)
                            else -> stringResource(R.string.nfc_reader_active)
                        }

                        val subtitleText = when {
                            !settingsState.isNfcHardwareAvailable -> stringResource(R.string.nfc_unsupported_desc)
                            !settingsState.isNfcEnabled -> stringResource(R.string.bridge_nfc_disabled_hint)
                            !hasActiveSession -> stringResource(R.string.no_computer_desc)
                            isPaused -> stringResource(R.string.nfc_reader_paused_hint)
                            isTagPresent -> stringResource(R.string.nfc_tag_detected_hint)
                            else -> stringResource(R.string.nfc_reader_ready_hint)
                        }

                        NfcRadarSignal(
                            isActive = hasActiveSession && isNfcReady,
                            isPaused = isPaused,
                            isNfcEnabled = settingsState.isNfcEnabled,
                            isNfcHardwareAvailable = settingsState.isNfcHardwareAvailable,
                            isTagPresent = isTagPresent,
                            statusText = statusText,
                            subtitleText = subtitleText
                        )

                        // Contenedor de altura fija para la píldora de transporte.
                        // Mantiene la geometría vertical idéntica tanto si está conectado como desconectado,
                        // asegurando que el círculo central del radar no sufra ningún desplazamiento.
                        Box(
                            modifier = Modifier.height(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasActiveSession) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9999.dp))
                                        .background(NfcTheme.colors.surfaceCard)
                                        .border(1.dp, NfcTheme.colors.outlineGhost, RoundedCornerShape(9999.dp))
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = when (activeProfile?.transportType) {
                                            TransportType.USB -> Icons.Default.Usb
                                            TransportType.BLUETOOTH -> Icons.Default.Bluetooth
                                            TransportType.WIFI_DIRECT -> Icons.Default.WifiTethering
                                            TransportType.RELAY -> Icons.Default.Link
                                            TransportType.TCP, null -> Icons.Default.Wifi
                                        },
                                        contentDescription = null,
                                        tint = NfcTheme.colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    val transportLabel = when (activeProfile?.transportType) {
                                        TransportType.USB -> stringResource(R.string.usb_cable_latency)
                                        TransportType.BLUETOOTH -> stringResource(R.string.transport_status_bluetooth)
                                        TransportType.WIFI_DIRECT -> stringResource(R.string.transport_status_wifi_direct)
                                        TransportType.RELAY -> stringResource(R.string.transport_status_relay)
                                        TransportType.TCP, null -> stringResource(R.string.transport_status_tcp)
                                    }
                                    val pillText = if (liveLatencyMs != null) {
                                        "$transportLabel • $liveLatencyMs ms"
                                    } else {
                                        transportLabel
                                    }
                                    Text(
                                        text = pillText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NfcTheme.colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // 3. ZONA INFERIOR: Botones de Acción Ergonómicos
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (hasActiveSession) {
                            // Fila de botones Pausar / Modo Reposo (Stitch: sync_conectado / sync_prioridad_usb)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Botón Pausar / Reanudar
                                Button(
                                    onClick = { engine.setPaused(!isPaused) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isPaused) NfcTheme.colors.amberPauseSoft else NfcTheme.colors.surfaceCard,
                                        contentColor = if (isPaused) NfcTheme.colors.amberPause else NfcTheme.colors.textPrimary
                                    ),
                                    border = BorderStroke(1.dp, if (isPaused) NfcTheme.colors.amberPause else NfcTheme.colors.outlineGhost)
                                ) {
                                    Icon(
                                        painter = painterResource(if (isPaused) R.drawable.ic_symbols_play_arrow else R.drawable.ic_symbols_pause),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isPaused) stringResource(R.string.action_resume) else stringResource(R.string.action_pause),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 15.sp
                                    )
                                }

                                // Botón Modo Reposo
                                Button(
                                    onClick = { if (canUseSleepMode) showSleepMode = true },
                                    enabled = canUseSleepMode,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NfcTheme.colors.accent.copy(alpha = 0.15f),
                                        contentColor = NfcTheme.colors.accent,
                                        disabledContainerColor = NfcTheme.colors.surfaceCard.copy(alpha = 0.45f),
                                        disabledContentColor = NfcTheme.colors.textMuted.copy(alpha = 0.5f)
                                    ),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (canUseSleepMode) NfcTheme.colors.accent else NfcTheme.colors.outlineGhost.copy(alpha = 0.4f)
                                    )
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_symbols_bedtime),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.sleep_mode_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 15.sp
                                    )
                                }
                            }

                            // Botón de liberación USB o Desconectar estándar
                            if (isUsbPrioritized) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { engine.releaseUsbBridge() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.Transparent,
                                            contentColor = Color(0xFFF59E0B)
                                        )
                                    ) {
                                        Text(
                                            text = stringResource(R.string.usb_priority_release_action),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        )
                                    }

                                    Text(
                                        text = stringResource(R.string.usb_priority_release_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NfcTheme.colors.textMuted,
                                        textAlign = TextAlign.Center,
                                        fontSize = 12.5.sp
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { engine.disconnect() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, NfcTheme.colors.redDisconnectBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = NfcTheme.colors.redDisconnectSoft,
                                        contentColor = NfcTheme.colors.redDisconnect
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PowerSettingsNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.action_disconnect),
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        } else {
                            // Estado Desconectado o interrumpido
                            if (activeProfile != null) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Arriba: Botón Reconectar al estilo de "desconectar" (borde de acento, fondo sutil, icono refresh)
                                    OutlinedButton(
                                        onClick = {
                                            val profile = activeProfile ?: return@OutlinedButton
                                            connectWithPermissionGate(profile)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, NfcTheme.colors.accent.copy(alpha = 0.5f)),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = NfcTheme.colors.accent.copy(alpha = 0.08f),
                                            contentColor = NfcTheme.colors.accent
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.action_reconnect),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        )
                                    }

                                    // Abajo: Botón Vincular computadora con icono de escáner QR
                                    Button(
                                        onClick = { showPairingSheet = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NfcTheme.colors.accent,
                                            contentColor = NfcTheme.colors.onAccent
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.QrCodeScanner,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.pair_computer_button),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        )
                                    }
                                }
                            } else {
                                Button(
                                    onClick = { showPairingSheet = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NfcTheme.colors.accent,
                                        contentColor = NfcTheme.colors.onAccent
                                    )
                                ) {
                                    Text(
                                        text = stringResource(R.string.pair_computer_button),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fijación estricta de pantalla (App Pinning) en Modo Reposo
        androidx.compose.runtime.LaunchedEffect(isSleepActive, settingsState.strictPinning) {
            val hostActivity = context as? Activity ?: return@LaunchedEffect
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val inLockTask = am?.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
            try {
                if (isSleepActive && settingsState.strictPinning) {
                    if (!inLockTask) {
                        hostActivity.startLockTask()
                    }
                } else if (inLockTask) {
                    hostActivity.stopLockTask()
                }
            } catch (_: Exception) {}
        }

            // BottomSheet de Vinculación y Métodos
            if (showPairingSheet) {
                PairingBottomSheet(
                    onDismissRequest = { showPairingSheet = false },
                    onScanQrClick = {
                        // Mantener el panel "Conectar a una computadora" abierto debajo del escáner
                        // para que al cancelar / pulsar X / retroceder con gesto regrese al mismo panel.
                        launchQrCodeScanner(
                            context = context,
                            onProfileScanned = { profile ->
                                showPairingSheet = false
                                connectWithPermissionGate(profile)
                            },
                            onInvalidQr = {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.qr_scan_invalid),
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            onCanceled = {
                                // El panel "Conectar a una computadora" permanece abierto tal como estaba
                            },
                            onError = {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.qr_scanner_error),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    },
                    onSelectTransport = { transportType ->
                        showPairingSheet = false
                        when (transportType) {
                            TransportType.USB -> {
                                val isPluggedToHost = com.nfcbridge.bridge.transport.UsbBridgeTransport.isUsbConnectedToHost(context)

                                if (!isPluggedToHost) {
                                    usbWarningTitle = context.getString(R.string.pairing_usb_cable)
                                    usbWarningMessage = context.getString(R.string.warn_connect_usb_cable)
                                    showUsbWarningDialog = true
                                } else {
                                    scope.launch {
                                        val connected = engine.connectUsbAoa(context)
                                        if (!connected) {
                                            usbWarningTitle = context.getString(R.string.warn_no_sync_pc_title)
                                            usbWarningMessage = context.getString(R.string.warn_no_sync_pc_desc)
                                            showUsbWarningDialog = true
                                        }
                                    }
                                }
                            }
                            TransportType.BLUETOOTH -> {
                                showBluetoothPairingSheet = true
                            }
                            TransportType.WIFI_DIRECT -> {
                                showWifiDirectPairingSheet = true
                            }
                            TransportType.RELAY -> {
                                showRelayPairingSheet = true
                            }
                            TransportType.TCP -> {
                                showTcpPairingSheet = true
                            }
                        }
                    },
                    isNfcEnabled = settingsState.isNfcEnabled,
                    isNfcHardwareAvailable = settingsState.isNfcHardwareAvailable
                )
            }

            // Panel dedicado de Vinculación por Link único (Relay)
            if (showRelayPairingSheet) {
                RelayPairingBottomSheet(
                    savedProfiles = savedProfiles,
                    onConnectProfile = { profile ->
                        showRelayPairingSheet = false
                        engine.connectToProfile(profile)
                    },
                    onDismissRequest = { showRelayPairingSheet = false }
                )
            }

            // Panel dedicado de Vinculación Wi-Fi Direct (P2P + SoftAP automático)
            if (showWifiDirectPairingSheet) {
                WifiDirectPairingBottomSheet(
                    onConnectProfile = { profile ->
                        engine.connectToProfile(profile)
                        showWifiDirectPairingSheet = false
                    },
                    onDismissRequest = { showWifiDirectPairingSheet = false }
                )
            }

            // Panel dedicado de Vinculación Bluetooth RFCOMM
            if (showBluetoothPairingSheet) {
                BluetoothPairingBottomSheet(
                    onConnectProfile = { profile ->
                        engine.connectToProfile(profile)
                        showBluetoothPairingSheet = false
                    },
                    onDismissRequest = { showBluetoothPairingSheet = false }
                )
            }

            // Panel BottomSheet Unificado de Búsqueda y Vinculación TCP/Wi-Fi
            if (showTcpPairingSheet) {
                TcpPairingBottomSheet(
                    discoveryService = engine.discoveryService,
                    savedProfiles = savedProfiles,
                    onConnectToProfile = { profile ->
                        engine.connectToProfile(profile)
                        showTcpPairingSheet = false
                    },
                    onConnectManual = { name, ip, port ->
                        val newProfile = PcProfile(
                            id = UUID.randomUUID().toString().take(8).uppercase(),
                            name = name,
                            osType = OsType.WINDOWS,
                            transportType = TransportType.TCP,
                            lastUsedEndpoint = ip,
                            lastPort = port,
                            isUsbPrioritized = false,
                            status = LedState.DISCONNECTED
                        )
                        scope.launch {
                            engine.switchTransport(engine.tcpTransport)
                            engine.profileRepository.addOrUpdateProfile(newProfile)
                            engine.profileRepository.selectProfile(newProfile.id)
                            engine.connect(newProfile.lastUsedEndpoint, newProfile.lastPort)
                        }
                        showTcpPairingSheet = false
                    },
                    onDismissRequest = { showTcpPairingSheet = false }
                )
            }

            // Diálogo de Advertencia USB
            if (showUsbWarningDialog) {
                AlertDialog(
                    onDismissRequest = { showUsbWarningDialog = false },
                    title = {
                        Text(
                            text = usbWarningTitle,
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    text = {
                        Text(
                            text = usbWarningMessage,
                            color = NfcTheme.colors.textMuted
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = { showUsbWarningDialog = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NfcTheme.colors.accent,
                                contentColor = NfcTheme.colors.onAccent
                            )
                        ) {
                            Text(stringResource(R.string.action_accept))
                        }
                    },
                    containerColor = NfcTheme.colors.surfaceCard,
                    tonalElevation = 0.dp
                )
            }

            // Solicitud de cambio de perfil / transporte enviada desde Sync o Tools Desktop
            pendingSwitchRequest?.let { req ->
                val targetLabel = when (req.transport) {
                    "bluetooth", "bt" -> stringResource(R.string.transport_desc_bluetooth)
                    "relay" -> stringResource(R.string.transport_desc_relay)
                    "usb" -> stringResource(R.string.transport_desc_usb)
                    "wifi_direct", "wifi-direct" -> stringResource(R.string.transport_desc_wifi_direct)
                    else -> stringResource(R.string.transport_wifi)
                }
                AlertDialog(
                    onDismissRequest = { engine.respondToSwitchRequest(accept = false) },
                    title = {
                        Text(
                            text = stringResource(R.string.sync_switch_dialog_title),
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.sync_switch_dialog_message, req.pcName, targetLabel),
                            color = NfcTheme.colors.textMuted
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = { engine.respondToSwitchRequest(accept = true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NfcTheme.colors.accent,
                                contentColor = NfcTheme.colors.onAccent
                            )
                        ) {
                            Text(stringResource(R.string.sync_switch_dialog_accept))
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(
                            onClick = { engine.respondToSwitchRequest(accept = false) }
                        ) {
                            Text(
                                text = stringResource(R.string.sync_switch_dialog_reject),
                                color = NfcTheme.colors.textMuted
                            )
                        }
                    },
                    containerColor = NfcTheme.colors.surfaceCard,
                    tonalElevation = 0.dp
                )
            }

            // Aviso explícito cuando un perfil fue eliminado en Sync / la PC o sus credenciales ya no son válidas
            invalidPairingNotice?.let { notice ->
                val displayPcName = when (notice.transportType) {
                    TransportType.TCP -> "${notice.pcName} (Wi-Fi)"
                    TransportType.WIFI_DIRECT -> "${notice.pcName} (Wi-Fi Direct)"
                    TransportType.BLUETOOTH -> "${notice.pcName} (Bluetooth)"
                    TransportType.RELAY -> "${notice.pcName} (Cloud Relay)"
                    TransportType.USB -> "${notice.pcName} (USB)"
                    null -> notice.pcName
                }
                AlertDialog(
                    onDismissRequest = { engine.dismissInvalidPairingNotice(deleteProfile = false) },
                    title = {
                        Text(
                            text = stringResource(R.string.invalid_pairing_dialog_title),
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.invalid_pairing_dialog_message, displayPcName),
                            color = NfcTheme.colors.textMuted
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = { engine.dismissInvalidPairingNotice(deleteProfile = true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RedDisconnect,
                                contentColor = Color.White
                            )
                        ) {
                            Text(stringResource(R.string.invalid_pairing_dialog_delete))
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(
                            onClick = { engine.dismissInvalidPairingNotice(deleteProfile = false) }
                        ) {
                            Text(
                                text = stringResource(R.string.invalid_pairing_dialog_keep),
                                color = NfcTheme.colors.textMuted
                            )
                        }
                    },
                    containerColor = NfcTheme.colors.surfaceCard,
                    tonalElevation = 0.dp
                )
            }

            // BottomSheet "Mis Computadoras"
            if (showComputersSheet) {
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    if (!isInspection) {
                        isUsbCableAttached = com.nfcbridge.bridge.transport.UsbBridgeTransport.isUsbConnectedToHost(context)
                    }
                }
                val isUsbActiveNow = activeProfile?.transportType == TransportType.USB &&
                    (connectionState is ConnectionState.Connected || isPaused)
                val showEphemeralUsbInSheet = !isInspection &&
                    (isUsbActiveNow || isUsbCableAttached)
                val sheetProfiles = remember(
                    savedProfiles,
                    showEphemeralUsbInSheet,
                    isUsbActiveNow,
                    activeProfile,
                    lastUsbPcName,
                    ledState
                ) {
                    val persisted = savedProfiles.filter { it.transportType != TransportType.USB }
                    if (showEphemeralUsbInSheet) {
                        val usbName = lastUsbPcName
                            ?: activeProfile?.takeIf { it.transportType == TransportType.USB }?.name
                            ?: activeProfile?.name
                            ?: persisted.firstOrNull()?.name
                            ?: "PC (USB)"
                        val usbLed = if (isUsbActiveNow) ledState else LedState.CONNECTED
                        val usbItem = PcProfile(
                            id = com.nfcbridge.bridge.model.PcProfileRepository.EPHEMERAL_USB_PROFILE_ID,
                            name = usbName,
                            osType = activeProfile?.osType ?: OsType.WINDOWS,
                            lastUsedEndpoint = "USB-AOA",
                            lastPort = 0,
                            transportType = TransportType.USB,
                            isUsbPrioritized = isUsbActiveNow,
                            status = usbLed
                        )
                        listOf(usbItem) + persisted
                    } else {
                        persisted
                    }
                }
                val effectiveActiveId = if (activeProfile?.transportType == TransportType.USB) {
                    com.nfcbridge.bridge.model.PcProfileRepository.EPHEMERAL_USB_PROFILE_ID
                } else {
                    activeProfile?.id
                }
                ComputersBottomSheet(
                    profiles = sheetProfiles,
                    activeProfileId = effectiveActiveId,
                    onSelectProfile = { id ->
                        if (id == com.nfcbridge.bridge.model.PcProfileRepository.EPHEMERAL_USB_PROFILE_ID) {
                            showComputersSheet = false
                            scope.launch {
                                val connected = engine.connectUsbAoa(context)
                                if (!connected) {
                                    usbWarningTitle = context.getString(R.string.warn_no_sync_pc_title)
                                    usbWarningMessage = context.getString(R.string.warn_no_sync_pc_desc)
                                    showUsbWarningDialog = true
                                }
                            }
                        } else {
                            val target = savedProfiles.find { it.id == id }
                            if (target != null) {
                                connectWithPermissionGate(target)
                            } else {
                                engine.profileRepository.selectProfile(id)
                            }
                            showComputersSheet = false
                        }
                    },
                    onRenameProfile = { id, newName ->
                        engine.profileRepository.renameProfile(id, newName)
                    },
                    onDeleteProfile = { id ->
                        engine.deleteProfileSyncingPc(id)
                    },
                    onAddPcClick = {
                        showComputersSheet = false
                        showPairingSheet = true
                    },
                    onDismissRequest = { showComputersSheet = false }
                )
            }

            // Banner flotante de Sync apagado cuando aún no hay ninguna computadora guardada
            if (activeProfile == null) {
                AnimatedVisibility(
                    visible = syncOffBanner != null,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 16.dp),
                    enter = fadeIn(tween(220)) + expandVertically(tween(240)),
                    exit = fadeOut(tween(180)) + shrinkVertically(tween(220))
                ) {
                    syncOffBanner?.invoke()
                }
            }

            // Modo Reposo en Dialog de pantalla completa para cubrir cualquier panel abierto (Mis Computadoras, Vincular, etc.)
            if (isSleepActive) {
                SleepModeDialogOverlay(
                    pcName = activeProfile?.name ?: stringResource(R.string.bridge_no_pc),
                    pureBlackOled = settingsState.pureBlackOled,
                    onDismissRequest = { showSleepMode = false }
                )
            }
        }
    }

    val coreScaffoldContent: @Composable () -> Unit = {
        if (useOuterScaffold) {
            Scaffold(
                modifier = modifier.fillMaxSize(),
                containerColor = if (isSleepActive) Color.Black else NfcTheme.colors.canvasDark
            ) { innerPadding ->
                mainBody(Modifier.padding(innerPadding))
            }
        } else {
            mainBody(modifier)
        }
    }

    if (onExternalShowSettingsChange == null) {
        com.nfcbridge.ui.settings.ParallaxSettingsHost(
            showSettings = showSettings,
            mainContent = coreScaffoldContent,
            settingsContent = {
                com.nfcbridge.ui.settings.SettingsScreen(
                    onDismissRequest = { setShowSettings(false) },
                    settingsState = settingsState,
                    onSettingsChanged = onSettingsChanged,
                    antennaProbeEvents = engine.nfcManager.antennaProbeHits,
                    onAntennaProbeActiveChange = { active ->
                        engine.nfcManager.isAntennaProbeActive = active
                    }
                )
            }
        )
    } else {
        coreScaffoldContent()
    }
}

private data class SleepWindowSnapshot(
    val statusBarColor: Int,
    val navigationBarColor: Int,
    val screenBrightness: Float,
    val hadKeepScreenOn: Boolean,
    val hadLayoutInScreen: Boolean,
    val cutoutMode: Int,
    val systemBarsBehavior: Int
)

private fun applySleepWindowImmersiveState(
    window: Window,
    coverFullScreen: Boolean
): SleepWindowSnapshot {
    val attrs = window.attributes
    val hadKeepScreenOn = (attrs.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
    val hadLayoutInScreen = (attrs.flags and WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN) != 0
    val cutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        attrs.layoutInDisplayCutoutMode
    } else {
        0
    }
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    val saved = SleepWindowSnapshot(
        statusBarColor = window.statusBarColor,
        navigationBarColor = window.navigationBarColor,
        screenBrightness = attrs.screenBrightness,
        hadKeepScreenOn = hadKeepScreenOn,
        hadLayoutInScreen = hadLayoutInScreen,
        cutoutMode = cutoutMode,
        systemBarsBehavior = controller.systemBarsBehavior
    )

    window.statusBarColor = android.graphics.Color.BLACK
    window.navigationBarColor = android.graphics.Color.BLACK
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    if (coverFullScreen) {
        window.addFlags(
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        )
    }
    window.attributes = window.attributes.apply {
        screenBrightness = 0.01f
        if (coverFullScreen) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }
    controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
    return saved
}

private fun restoreSleepWindowState(window: Window, saved: SleepWindowSnapshot) {
    window.statusBarColor = saved.statusBarColor
    window.navigationBarColor = saved.navigationBarColor
    if (!saved.hadKeepScreenOn) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    if (!saved.hadLayoutInScreen) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
    }
    window.attributes = window.attributes.apply {
        screenBrightness = saved.screenBrightness
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = saved.cutoutMode
        }
    }
    WindowInsetsControllerCompat(window, window.decorView).apply {
        systemBarsBehavior = saved.systemBarsBehavior
        show(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun SleepModeDialogOverlay(
    pcName: String,
    pureBlackOled: Boolean,
    onDismissRequest: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window

        androidx.compose.runtime.DisposableEffect(dialogWindow) {
            if (dialogWindow != null) {
                dialogWindow.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                dialogWindow.setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
                dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                applySleepWindowImmersiveState(dialogWindow, coverFullScreen = true)
            }
            onDispose {}
        }

        OledSleepCanvas(
            onDismissRequest = onDismissRequest,
            pcName = pcName,
            pureBlackOled = pureBlackOled
        )
    }
}
