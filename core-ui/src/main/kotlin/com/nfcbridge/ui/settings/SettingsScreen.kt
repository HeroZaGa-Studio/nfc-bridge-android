package com.nfcbridge.ui.settings

import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.DeviceNameBottomSheet
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import com.nfcbridge.ui.update.AppUpdateManager
import com.nfcbridge.ui.update.AppUpdateUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Contenedor de transición parallax de doble velocidad para Configuración:
 * animaciones 100 % en capa GPU (zero-recomposition) para máxima fluidez.
 */
@Composable
fun ParallaxSettingsHost(
    showSettings: Boolean,
    mainContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit
) {
    val underPushAnim = remember { Animatable(if (showSettings) 1f else 0f) }
    val panelAnim = remember { Animatable(if (showSettings) 1f else 0f) }
    var mountSettings by remember { mutableStateOf(showSettings) }

    LaunchedEffect(showSettings) {
        if (showSettings) {
            mountSettings = true
            // Permite completar la composición inicial antes de arrancar el deslizamiento en GPU
            withFrameNanos { }
            val underJob = launch {
                underPushAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                )
            }
            val panelJob = launch {
                panelAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                )
            }
            underJob.join()
            panelJob.join()
        } else if (mountSettings) {
            val panelJob = launch {
                panelAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
            }
            val underJob = launch {
                underPushAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
            }
            panelJob.join()
            underJob.join()
            mountSettings = false
        } else {
            underPushAnim.snapTo(0f)
            panelAnim.snapTo(0f)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(0f)
                .graphicsLayer {
                    translationX = -size.width * 0.25f * underPushAnim.value
                }
        ) {
            mainContent()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val p = underPushAnim.value
                        if (p > 0.001f) {
                            drawRect(color = Color.Black, alpha = 0.35f * p)
                        }
                    }
            )
        }

        if (mountSettings) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .graphicsLayer {
                        translationX = size.width * (1f - panelAnim.value)
                        clip = false
                    }
                    .drawBehind {
                        val p = panelAnim.value
                        if (p > 0.001f) {
                            val shadowW = 14.dp.toPx()
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f * p)),
                                    startX = -shadowW,
                                    endX = 0f
                                ),
                                topLeft = Offset(-shadowW, 0f),
                                size = Size(shadowW, size.height)
                            )
                        }
                    }
            ) {
                settingsContent()
            }
        }
    }
}

/**
 * Pantalla principal de Configuración de NFC Bridge Lite según los diseños de Google Stitch.
 */
@Composable
fun SettingsScreen(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    initialSection: SettingsSection = SettingsSection.MAIN,
    settingsState: AppSettingsState = AppSettingsState(),
    onSettingsChanged: (AppSettingsState) -> Unit = {},
    antennaProbeEvents: Flow<String>? = null,
    onAntennaProbeActiveChange: (Boolean) -> Unit = {},
    proMenuTitle: String? = null,
    proMenuSubtitle: String? = null,
    proSettingsView: (@Composable (onBackClick: () -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val updateUiState by AppUpdateManager.state.collectAsState()
    var currentSection by rememberSaveable { mutableStateOf(initialSection) }
    var showColorDialog by rememberSaveable { mutableStateOf(false) }
    var showDeviceNameDialog by rememberSaveable { mutableStateOf(false) }
    var editedDeviceName by rememberSaveable { mutableStateOf(settingsState.deviceName) }
    var showAntennaDialog by rememberSaveable { mutableStateOf(false) }
    var showLogsDialog by rememberSaveable { mutableStateOf(false) }
    var showQuickTileDialog by rememberSaveable { mutableStateOf(false) }
    var showDeviceNameDebugDialog by rememberSaveable { mutableStateOf(false) }
    var isScreenPinningEnabled by remember {
        mutableStateOf(ScreenPinningHelper.isScreenPinningEnabled(context))
    }

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                isScreenPinningEnabled = ScreenPinningHelper.isScreenPinningEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Manejo de gestos táctiles de retroceso (Back gesture)
    BackHandler(enabled = true) {
        if (currentSection != SettingsSection.MAIN) {
            currentSection = SettingsSection.MAIN
        } else {
            onDismissRequest()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NfcTheme.colors.canvasDark)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AnimatedContent(
            targetState = currentSection,
            transitionSpec = {
                if (targetState != SettingsSection.MAIN) {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 6 }) togetherWith
                        (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -it / 6 })
                } else {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { -it / 6 }) togetherWith
                        (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 6 })
                }
            },
            label = "SettingsSectionTransition"
        ) { targetSection ->
            when (targetSection) {
                SettingsSection.MAIN -> {
                    MainSettingsMenu(
                        onBackClick = onDismissRequest,
                        state = settingsState,
                        updateUiState = updateUiState,
                        proMenuTitle = proMenuTitle,
                        proMenuSubtitle = proMenuSubtitle,
                        hasProSection = proSettingsView != null,
                        onNavigate = { currentSection = it }
                    )
                }
                SettingsSection.APPEARANCE -> {
                    AppearanceSettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onThemeModeChange = { mode ->
                            onSettingsChanged(settingsState.copy(themeMode = mode))
                        },
                        onDynamicColorsChange = { enabled ->
                            onSettingsChanged(settingsState.copy(dynamicColors = enabled))
                        },
                        onAccentColorChange = { color, hex ->
                            val updatedRecents = (listOf(hex) + settingsState.recentColors.filterNot { it.equals(hex, ignoreCase = true) }).take(5)
                            onSettingsChanged(settingsState.copy(accentColor = color, accentHex = hex, dynamicColors = false, recentColors = updatedRecents))
                        },
                        onOpenCustomColorPicker = { showColorDialog = true },
                        onLanguageChange = { lang ->
                            onSettingsChanged(settingsState.copy(language = lang))
                        },
                        onPureBlackBackgroundChange = { pure ->
                            onSettingsChanged(settingsState.copy(pureBlackBackground = pure))
                        },
                        onAdaptiveContrastChange = { adaptive ->
                            onSettingsChanged(settingsState.copy(adaptiveAccentContrast = adaptive))
                        }
                    )
                }
                SettingsSection.SLEEP_MODE -> {
                    SleepModeSettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onActivateOnFaceDownChange = {
                            onSettingsChanged(settingsState.copy(activateOnFaceDown = it))
                        },
                        onDeactivateOnFaceUpChange = {
                            onSettingsChanged(settingsState.copy(deactivateOnFaceUp = it))
                        },
                        onStrictPinningChange = {
                            onSettingsChanged(settingsState.copy(strictPinning = it))
                        },
                        onPureBlackOledChange = {
                            onSettingsChanged(settingsState.copy(pureBlackOled = it))
                        },
                        showPinningSetupShortcut = !isScreenPinningEnabled,
                        onOpenPinningSettingsClick = {
                            ScreenPinningHelper.openScreenPinningSettings(context)
                        }
                    )
                }
                SettingsSection.NFC_SECURITY -> {
                    NfcSecuritySettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onVibrateChange = {
                            onSettingsChanged(settingsState.copy(vibrateOnTag = it))
                        },
                        onSoundChange = {
                            onSettingsChanged(settingsState.copy(soundConfirmation = it))
                        },
                        onReadOnlyModeChange = {
                            onSettingsChanged(settingsState.copy(readOnlyMode = it))
                        },
                        onLocateAntennaClick = { showAntennaDialog = true }
                    )
                }
                SettingsSection.CONNECTION -> {
                    ConnectionSettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onAutoReconnectChange = {
                            onSettingsChanged(settingsState.copy(autoReconnect = it))
                        },
                        onAutoUsbPriorityChange = {
                            onSettingsChanged(settingsState.copy(autoUsbPriority = it))
                        },
                        onAutoAcceptSyncSwitchChange = {
                            onSettingsChanged(settingsState.copy(autoAcceptSyncSwitch = it))
                        },
                        onKeepNotificationOnDisconnectChange = {
                            onSettingsChanged(settingsState.copy(keepNotificationOnDisconnect = it))
                        },
                        onDeviceNameClick = {
                            editedDeviceName = settingsState.deviceName
                            showDeviceNameDialog = true
                        },
                        onQuickTileClick = {
                            showQuickTileDialog = true
                        },
                        onBatteryOptimizationClick = {
                            var launched = false
                            try {
                                val intent = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = android.net.Uri.parse("package:${context.packageName}")
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(intent)
                                launched = true
                            } catch (_: Exception) {}

                            if (!launched) {
                                try {
                                    val intent = Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(intent)
                                    launched = true
                                } catch (_: Exception) {}
                            }

                            if (!launched) {
                                try {
                                    val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = android.net.Uri.parse("package:${context.packageName}")
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, e.message ?: "Error", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
                SettingsSection.DIAGNOSTICS -> {
                    DiagnosticsSettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onLogsClick = { showLogsDialog = true },
                        onExportReportClick = {
                            try {
                                NfcBridgeLog.log("Diagnostics", "Exported diagnostic report")
                                val report = NfcBridgeLog.buildDiagnosticText(context, settingsState)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "NFC Bridge Diagnostic Report")
                                    putExtra(Intent.EXTRA_TEXT, report)
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                val chooser = Intent.createChooser(sendIntent, context.getString(R.string.diag_export_report)).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(chooser)
                            } catch (e: Exception) {
                                NfcBridgeLog.logError("Diagnostics", "Failed to export diagnostic report", e)
                                Toast.makeText(context, e.message ?: "Error", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onCopyMobileId = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            val clip = android.content.ClipData.newPlainText("Mobile ID", settingsState.mobileId)
                            clipboard?.setPrimaryClip(clip)
                            Toast.makeText(context, context.getString(R.string.diag_id_copied), Toast.LENGTH_SHORT).show()
                        },
                        onDebugDeviceNameClick = {
                            showDeviceNameDebugDialog = true
                        }
                    )
                }
                SettingsSection.PRO_TOOLS -> {
                    proSettingsView?.invoke { currentSection = SettingsSection.MAIN }
                }
            }
        }

        // Diálogo de color de acento personalizado (BottomSheet de Stitch)
        if (showColorDialog) {
            com.nfcbridge.ui.components.CustomColorPickerDialog(
                initialColor = settingsState.accentColor,
                recentColors = settingsState.recentColors,
                onColorSelected = { color ->
                    val argb = color.toArgb()
                    val r = (argb shr 16) and 0xFF
                    val g = (argb shr 8) and 0xFF
                    val b = argb and 0xFF
                    val hex = String.format("#%02X%02X%02X", r, g, b)
                    val updatedRecents = (listOf(hex) + settingsState.recentColors.filterNot { it.equals(hex, ignoreCase = true) }).take(5)
                    onSettingsChanged(
                        settingsState.copy(
                            accentColor = color,
                            accentHex = hex,
                            dynamicColors = false,
                            recentColors = updatedRecents
                        )
                    )
                    showColorDialog = false
                },
                onDismissRequest = { showColorDialog = false }
            )
        }

        // Diálogo para cambiar el nombre de este dispositivo (BottomSheet deslizante)
        if (showDeviceNameDialog) {
            DeviceNameBottomSheet(
                initialName = editedDeviceName,
                onSaveName = { newName ->
                    onSettingsChanged(settingsState.copy(deviceName = newName))
                    showDeviceNameDialog = false
                },
                onDismissRequest = { showDeviceNameDialog = false }
            )
        }

        // Asistente interactivo de ubicación de la antena NFC (10 s)
        if (showAntennaDialog) {
            var probeSessionId by remember { mutableIntStateOf(0) }
            var secondsLeft by remember(probeSessionId) { mutableIntStateOf(10) }
            var detectedUid by remember(probeSessionId) { mutableStateOf<String?>(null) }
            val hapticFeedback = LocalHapticFeedback.current

            val isNfcReady = settingsState.isNfcHardwareAvailable && settingsState.isNfcEnabled
            DisposableEffect(probeSessionId, isNfcReady) {
                onAntennaProbeActiveChange(isNfcReady)
                onDispose {
                    onAntennaProbeActiveChange(false)
                }
            }

            LaunchedEffect(probeSessionId, isNfcReady, detectedUid) {
                if (!isNfcReady || detectedUid != null) return@LaunchedEffect
                while (secondsLeft > 0) {
                    delay(1_000L)
                    secondsLeft -= 1
                }
                onAntennaProbeActiveChange(false)
            }

            LaunchedEffect(probeSessionId, antennaProbeEvents, isNfcReady) {
                if (!isNfcReady || antennaProbeEvents == null) return@LaunchedEffect
                antennaProbeEvents.collect { uid ->
                    if (detectedUid == null && secondsLeft > 0) {
                        detectedUid = uid
                        onAntennaProbeActiveChange(false)
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
            }

            AlertDialog(
                onDismissRequest = {
                    onAntennaProbeActiveChange(false)
                    showAntennaDialog = false
                },
                title = {
                    Text(
                        text = stringResource(R.string.antenna_loc_title),
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        when {
                            !isNfcReady -> {
                                Icon(
                                    imageVector = Icons.Default.Nfc,
                                    contentDescription = null,
                                    tint = NfcTheme.colors.textMuted,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (!settingsState.isNfcHardwareAvailable) {
                                            R.string.nfc_unsupported_desc
                                        } else {
                                            R.string.antenna_wizard_nfc_off
                                        }
                                    ),
                                    color = NfcTheme.colors.textMuted,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                            detectedUid != null -> {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = NfcTheme.colors.ledGreen,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = stringResource(R.string.antenna_wizard_detected_title),
                                    color = NfcTheme.colors.ledGreen,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = stringResource(R.string.antenna_wizard_detected_desc, detectedUid ?: ""),
                                    color = NfcTheme.colors.textMuted,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                            secondsLeft <= 0 -> {
                                Icon(
                                    imageVector = Icons.Default.Nfc,
                                    contentDescription = null,
                                    tint = NfcTheme.colors.textMuted,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = stringResource(R.string.antenna_wizard_timeout_title),
                                    color = NfcTheme.colors.textPrimary,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = stringResource(R.string.antenna_wizard_timeout_desc),
                                    color = NfcTheme.colors.textMuted,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Default.Nfc,
                                    contentDescription = null,
                                    tint = NfcTheme.colors.accent,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = stringResource(R.string.antenna_wizard_subtitle),
                                    color = NfcTheme.colors.textMuted,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                                LinearProgressIndicator(
                                    progress = { (secondsLeft / 10f).coerceIn(0f, 1f) },
                                    color = NfcTheme.colors.accent,
                                    trackColor = NfcTheme.colors.surfaceElevated,
                                    gapSize = 0.dp,
                                    drawStopIndicator = {},
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = stringResource(R.string.antenna_wizard_countdown, secondsLeft),
                                    color = NfcTheme.colors.accent,
                                    style = MonoSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                },
                dismissButton = if (settingsState.isNfcEnabled && (detectedUid != null || secondsLeft <= 0)) {
                    {
                        TextButton(onClick = { probeSessionId += 1 }) {
                            Text(stringResource(R.string.antenna_wizard_retry), color = NfcTheme.colors.accent)
                        }
                    }
                } else null,
                confirmButton = {
                    TextButton(
                        onClick = {
                            onAntennaProbeActiveChange(false)
                            showAntennaDialog = false
                        }
                    ) {
                        Text(stringResource(R.string.action_close), color = NfcTheme.colors.accent)
                    }
                },
                containerColor = NfcTheme.colors.surfaceCard,
                tonalElevation = 0.dp
            )
        }

        // Diálogo de logs de actividad
        if (showLogsDialog) {
            var errorsOnly by rememberSaveable { mutableStateOf(false) }
            var logRevision by remember { mutableIntStateOf(0) }
            val totalLogs = remember(showLogsDialog, logRevision) { NfcBridgeLog.totalCount() }
            val errorLogs = remember(showLogsDialog, logRevision) { NfcBridgeLog.errorCount() }
            val hasCrash = remember(showLogsDialog, logRevision) { NfcBridgeLog.hasRecordedCrash() }
            val reportText = remember(showLogsDialog, settingsState, errorsOnly, logRevision) {
                NfcBridgeLog.buildDiagnosticText(context, settingsState, errorsOnly = errorsOnly)
            }
            val logsScrollState = rememberScrollState()
            LaunchedEffect(showLogsDialog, errorsOnly, logRevision) {
                logsScrollState.scrollTo(logsScrollState.maxValue)
            }
            AlertDialog(
                onDismissRequest = { showLogsDialog = false },
                title = {
                    Text(
                        text = stringResource(R.string.logs_dialog_title),
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (hasCrash) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = RedDisconnect.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, RedDisconnect.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.logs_crash_detected_banner),
                                    color = RedDisconnect,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (!errorsOnly) NfcTheme.colors.accent.copy(alpha = 0.16f) else NfcTheme.colors.surfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (!errorsOnly) NfcTheme.colors.accent else NfcTheme.colors.outlineGhost
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { errorsOnly = false }
                            ) {
                                Text(
                                    text = stringResource(R.string.logs_filter_all, totalLogs),
                                    color = if (!errorsOnly) NfcTheme.colors.accent else NfcTheme.colors.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (errorsOnly) RedDisconnect.copy(alpha = 0.16f) else NfcTheme.colors.surfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (errorsOnly) RedDisconnect else NfcTheme.colors.outlineGhost
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { errorsOnly = true }
                            ) {
                                Text(
                                    text = stringResource(R.string.logs_filter_errors, errorLogs),
                                    color = if (errorsOnly) RedDisconnect else NfcTheme.colors.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(logsScrollState),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = reportText,
                                style = MonoSmall,
                                color = NfcTheme.colors.textPrimary
                            )
                        }
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                NfcBridgeLog.clear(context)
                                logRevision++
                                Toast.makeText(context, context.getString(R.string.logs_cleared_toast), Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text(stringResource(R.string.logs_clear_action), color = RedDisconnect)
                        }
                        TextButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                val clip = android.content.ClipData.newPlainText("NFC Bridge Logs", reportText)
                                clipboard?.setPrimaryClip(clip)
                                Toast.makeText(context, context.getString(R.string.diag_debug_copied), Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text(stringResource(R.string.diag_debug_copy_all), color = NfcTheme.colors.accent)
                        }
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                try {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "NFC Bridge Logs")
                                        putExtra(Intent.EXTRA_TEXT, reportText)
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    val chooser = Intent.createChooser(sendIntent, context.getString(R.string.logs_share_action)).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                    context.startActivity(chooser)
                                } catch (e: Exception) {
                                    Toast.makeText(context, e.message ?: "Error", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Text(stringResource(R.string.logs_share_action), color = NfcTheme.colors.accent)
                        }
                        TextButton(onClick = { showLogsDialog = false }) {
                            Text(stringResource(R.string.action_close), color = NfcTheme.colors.accent)
                        }
                    }
                },
                containerColor = NfcTheme.colors.surfaceCard,
                tonalElevation = 0.dp
            )
        }

        // Diálogo de Depuración de Nombre de Dispositivo
        if (showDeviceNameDebugDialog) {
            val probes = remember(showDeviceNameDebugDialog) {
                DeviceNameDebugHelper.collectAllProbes(context)
            }
            AlertDialog(
                onDismissRequest = { showDeviceNameDebugDialog = false },
                title = {
                    Text(
                        text = stringResource(R.string.diag_debug_device_name_title),
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        probes.forEachIndexed { index, item ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.source,
                                    style = MonoSmall,
                                    color = NfcTheme.colors.accent
                                )
                                Text(
                                    text = item.value,
                                    style = MonoSmall,
                                    color = if (item.value == "<null/empty>") NfcTheme.colors.textMuted else NfcTheme.colors.textPrimary
                                )
                            }
                            if (index < probes.lastIndex) {
                                HorizontalDivider(color = NfcTheme.colors.outlineGhost.copy(alpha = 0.5f))
                            }
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            val report = DeviceNameDebugHelper.formatReport(probes)
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            val clip = android.content.ClipData.newPlainText("Device Name Debug", report)
                            clipboard?.setPrimaryClip(clip)
                            Toast.makeText(context, context.getString(R.string.diag_debug_copied), Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text(stringResource(R.string.diag_debug_copy_all), color = NfcTheme.colors.accent)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showDeviceNameDebugDialog = false }) {
                        Text(stringResource(R.string.action_close), color = NfcTheme.colors.accent)
                    }
                },
                containerColor = NfcTheme.colors.surfaceCard,
                tonalElevation = 0.dp
            )
        }

        // Diálogo informativo y de configuración para el Quick Tile
        if (showQuickTileDialog) {
            AlertDialog(
                onDismissRequest = { showQuickTileDialog = false },
                title = {
                    Text(
                        text = stringResource(R.string.quick_tile_dialog_title),
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        // Tarjeta de vista previa con diseño oscuro nativo de la app
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = NfcTheme.colors.surfaceElevated,
                            border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(NfcTheme.colors.accentSoft, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_symbols_nfc),
                                        contentDescription = null,
                                        tint = NfcTheme.colors.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "NFC Bridge",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NfcTheme.colors.textPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.quick_tile_preview_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NfcTheme.colors.textMuted
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.quick_tile_dialog_desc),
                            color = NfcTheme.colors.textMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                confirmButton = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Button(
                            onClick = {
                                showQuickTileDialog = false
                                try {
                                    val statusBarManager = context.getSystemService(android.app.StatusBarManager::class.java)
                                    val component = android.content.ComponentName(context, "com.nfcbridge.bridge.service.BridgeTileService")
                                    statusBarManager?.requestAddTileService(
                                        component,
                                        "NFC Bridge",
                                        android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_symbols_nfc),
                                        context.mainExecutor
                                    ) {}
                                } catch (_: Exception) {}
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NfcTheme.colors.accent,
                                contentColor = NfcTheme.colors.onAccent
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(stringResource(R.string.quick_tile_btn_request))
                        }
                    } else {
                        Button(
                            onClick = { showQuickTileDialog = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NfcTheme.colors.accent,
                                contentColor = NfcTheme.colors.onAccent
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(stringResource(R.string.action_accept))
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showQuickTileDialog = false }) {
                        Text(
                            text = stringResource(R.string.action_close),
                            color = NfcTheme.colors.textMuted
                        )
                    }
                },
                containerColor = NfcTheme.colors.surfaceCard,
                tonalElevation = 0.dp
            )
        }

        // Diálogo para conceder permiso de instalación de APKs desde la app
        if (updateUiState.needsInstallPermission) {
            AlertDialog(
                onDismissRequest = { AppUpdateManager.clearInstallPermissionPrompt() },
                title = {
                    Text(
                        text = stringResource(R.string.update_perm_dialog_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.update_perm_dialog_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = NfcTheme.colors.textMuted
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            AppUpdateManager.clearInstallPermissionPrompt()
                            AppUpdateManager.openInstallUnknownAppsSettings(context)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NfcTheme.colors.accent,
                            contentColor = NfcTheme.colors.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.update_perm_dialog_btn))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { AppUpdateManager.clearInstallPermissionPrompt() }) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = NfcTheme.colors.textMuted
                        )
                    }
                },
                containerColor = NfcTheme.colors.surfaceCard,
                tonalElevation = 0.dp
            )
        }
    }
}

@Composable
private fun MainSettingsMenu(
    onBackClick: () -> Unit,
    state: AppSettingsState,
    updateUiState: AppUpdateUiState,
    proMenuTitle: String? = null,
    proMenuSubtitle: String? = null,
    hasProSection: Boolean = false,
    onNavigate: (SettingsSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val availableRelease = updateUiState.availableRelease
    val appDisplayName = remember(context) { AppUpdateManager.getVariantDisplayName(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SettingsTopBar(
                title = stringResource(R.string.config_topbar_title),
                onBackClick = onBackClick
            )

            if (availableRelease != null) {
                Surface(
                    color = NfcTheme.colors.accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NfcTheme.colors.accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigate(SettingsSection.DIAGNOSTICS) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(NfcTheme.colors.accent.copy(alpha = 0.2f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = NfcTheme.colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.update_banner_title, "v${availableRelease.version}"),
                                style = MaterialTheme.typography.titleSmall,
                                color = NfcTheme.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.update_banner_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = NfcTheme.colors.textMuted
                            )
                        }
                    }
                }
            }

            // 1. Apariencia
            SettingsMenuCard(
                iconDrawableRes = R.drawable.ic_symbols_palette,
                title = stringResource(R.string.config_menu_appearance_title),
                subtitle = stringResource(R.string.config_menu_appearance_subtitle),
                onClick = { onNavigate(SettingsSection.APPEARANCE) }
            )

            // 2. Modo Reposo y Bloqueo táctil
            SettingsMenuCard(
                iconDrawableRes = R.drawable.ic_symbols_bedtime,
                title = stringResource(R.string.config_menu_sleep_title),
                subtitle = stringResource(R.string.config_menu_sleep_subtitle),
                onClick = { onNavigate(SettingsSection.SLEEP_MODE) }
            )

            // 3. Lector NFC y Seguridad
            SettingsMenuCard(
                iconDrawableRes = R.drawable.ic_symbols_nfc,
                title = stringResource(R.string.config_menu_nfc_title),
                subtitle = stringResource(R.string.config_menu_nfc_subtitle),
                onClick = { onNavigate(SettingsSection.NFC_SECURITY) }
            )

            // 4. Conexión y Sistema
            SettingsMenuCard(
                iconDrawableRes = R.drawable.ic_symbols_sync,
                title = stringResource(R.string.config_menu_connection_title),
                subtitle = stringResource(R.string.config_menu_connection_subtitle),
                onClick = { onNavigate(SettingsSection.CONNECTION) }
            )

            // 5. Diagnóstico y Acerca de
            SettingsMenuCard(
                iconDrawableRes = R.drawable.ic_symbols_terminal,
                title = stringResource(R.string.config_menu_diagnostics_title),
                subtitle = if (availableRelease != null) {
                    stringResource(R.string.update_badge_subtitle, availableRelease.version)
                } else {
                    stringResource(R.string.config_menu_diagnostics_subtitle)
                },
                onClick = { onNavigate(SettingsSection.DIAGNOSTICS) }
            )

            if (hasProSection && !proMenuTitle.isNullOrBlank()) {
                SettingsMenuCard(
                    iconDrawableRes = R.drawable.ic_symbols_settings,
                    title = proMenuTitle,
                    subtitle = proMenuSubtitle.orEmpty(),
                    onClick = { onNavigate(SettingsSection.PRO_TOOLS) }
                )
            }
        }

        // Pie de página de Stitch
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center
        ) {
                val baseVer = state.appVersion.removePrefix("v").substringBefore(" ")
                val versionWithBuild = if (state.buildId.isNotBlank()) "$baseVer · ${state.buildId}" else baseVer
                Text(
                    text = stringResource(
                        R.string.config_footer_info,
                        appDisplayName,
                        versionWithBuild,
                        state.mobileId.take(9)
                    ),
                    style = MonoSmall,
                    color = NfcTheme.colors.textMuted,
                    textAlign = TextAlign.Center
                )
        }
    }
}
