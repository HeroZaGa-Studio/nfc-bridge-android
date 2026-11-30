package com.nfcbridge.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

@Composable
internal fun AntennaProbeDialog(
    settingsState: AppSettingsState,
    antennaProbeEvents: Flow<String>?,
    onAntennaProbeActiveChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var probeSessionId by remember { mutableIntStateOf(0) }
    var secondsLeft by remember(probeSessionId) { mutableIntStateOf(10) }
    var detectedUid by remember(probeSessionId) { mutableStateOf<String?>(null) }
    val hapticFeedback = LocalHapticFeedback.current

    val isNfcReady = settingsState.isNfcHardwareAvailable && settingsState.isNfcEnabled
    DisposableEffect(probeSessionId, isNfcReady) {
        onAntennaProbeActiveChange(isNfcReady)
        onDispose { onAntennaProbeActiveChange(false) }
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
            onDismiss()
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
                                if (!settingsState.isNfcHardwareAvailable) R.string.nfc_unsupported_desc
                                else R.string.antenna_wizard_nfc_off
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
                            tint = NfcTheme.colors.accentContent,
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
                            color = NfcTheme.colors.accentContent,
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
                            color = NfcTheme.colors.accentContent,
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
                    Text(stringResource(R.string.antenna_wizard_retry), color = NfcTheme.colors.accentContent)
                }
            }
        } else null,
        confirmButton = {
            TextButton(
                onClick = {
                    onAntennaProbeActiveChange(false)
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.action_close), color = NfcTheme.colors.accentContent)
            }
        },
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp
    )
}

@Composable
internal fun LogsViewerDialog(
    settingsState: AppSettingsState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var errorsOnly by rememberSaveable { mutableStateOf(false) }
    var logRevision by remember { mutableIntStateOf(0) }
    val totalLogs = remember(logRevision) { NfcBridgeLog.totalCount() }
    val errorLogs = remember(logRevision) { NfcBridgeLog.errorCount() }
    val hasCrash = remember(logRevision) { NfcBridgeLog.hasRecordedCrash() }
    val reportText = remember(settingsState, errorsOnly, logRevision) {
        NfcBridgeLog.buildDiagnosticText(context, settingsState, errorsOnly = errorsOnly)
    }
    val logsScrollState = rememberScrollState()
    LaunchedEffect(errorsOnly, logRevision) {
        logsScrollState.scrollTo(logsScrollState.maxValue)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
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
                        color = if (!errorsOnly) NfcTheme.colors.accentSoft else NfcTheme.colors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (!errorsOnly) NfcTheme.colors.accentOutline else NfcTheme.colors.outlineGhost
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { errorsOnly = false }
                    ) {
                        Text(
                            text = stringResource(R.string.logs_filter_all, totalLogs),
                            color = if (!errorsOnly) NfcTheme.colors.accentContent else NfcTheme.colors.textMuted,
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
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = ClipData.newPlainText("NFC Bridge Logs", reportText)
                        clipboard?.setPrimaryClip(clip)
                        Toast.makeText(context, context.getString(R.string.diag_debug_copied), Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(stringResource(R.string.diag_debug_copy_all), color = NfcTheme.colors.accentContent)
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
                    Text(stringResource(R.string.logs_share_action), color = NfcTheme.colors.accentContent)
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close), color = NfcTheme.colors.accentContent)
                }
            }
        },
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp
    )
}

@Composable
internal fun DeviceNameDebugDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var probes by remember { mutableStateOf<List<DeviceNameProbeResult>>(emptyList()) }
    LaunchedEffect(Unit) {
        probes = withContext(Dispatchers.IO) {
            DeviceNameDebugHelper.collectAllProbes(context)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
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
                            color = NfcTheme.colors.accentContent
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
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clip = ClipData.newPlainText("Device Name Debug", report)
                    clipboard?.setPrimaryClip(clip)
                    Toast.makeText(context, context.getString(R.string.diag_debug_copied), Toast.LENGTH_SHORT).show()
                }
            ) {
                Text(stringResource(R.string.diag_debug_copy_all), color = NfcTheme.colors.accentContent)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = NfcTheme.colors.accentContent)
            }
        },
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp
    )
}

@Composable
internal fun QuickTileInfoDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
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
                                tint = NfcTheme.colors.accentContent,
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
                        onDismiss()
                        try {
                            val statusBarManager = context.getSystemService(android.app.StatusBarManager::class.java)
                            val component = ComponentName(context, "com.nfcbridge.bridge.service.BridgeTileService")
                            statusBarManager?.requestAddTileService(
                                component,
                                "NFC Bridge",
                                Icon.createWithResource(context, R.drawable.ic_symbols_nfc),
                                context.mainExecutor
                            ) {}
                        } catch (e: Exception) {
                            NfcBridgeLog.logError("QuickTile", "requestAddTileService failed: ${e.message}")
                        }
                    },
                    border = NfcTheme.filledButtonBorder(),
                    colors = NfcTheme.filledButtonColors(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.quick_tile_btn_request))
                }
            } else {
                Button(
                    onClick = onDismiss,
                    border = NfcTheme.filledButtonBorder(),
                    colors = NfcTheme.filledButtonColors(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.action_accept))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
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
