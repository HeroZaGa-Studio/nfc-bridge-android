package com.nfcbridge.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import com.nfcbridge.ui.update.AppUpdateManager
import com.nfcbridge.ui.update.AppUpdateStatus
import kotlinx.coroutines.launch

@Composable
fun DiagnosticsSettingsView(
    state: AppSettingsState,
    onBackClick: () -> Unit,
    onLogsClick: () -> Unit,
    onExportReportClick: () -> Unit,
    onCopyMobileId: () -> Unit,
    onDebugDeviceNameClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateUiState by AppUpdateManager.state.collectAsState()
    val appDisplayName = remember(context) { AppUpdateManager.getVariantDisplayName(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .padding(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SettingsTopBar(
            title = stringResource(R.string.config_menu_diagnostics_title),
            onBackClick = onBackClick
        )

        // 1. Sección: Diagnóstico
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.diag_section_diagnostics))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsActionRow(
                        title = stringResource(R.string.diag_activity_logs),
                        subtitle = stringResource(R.string.diag_activity_logs_desc),
                        onClick = onLogsClick
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsActionRow(
                        title = stringResource(R.string.diag_export_report),
                        subtitle = stringResource(R.string.diag_export_report_desc),
                        onClick = onExportReportClick
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsActionRow(
                        title = stringResource(R.string.diag_debug_device_name),
                        subtitle = stringResource(R.string.diag_debug_device_name_desc),
                        onClick = onDebugDeviceNameClick
                    )
                }
            }
        }

        // 2. Sección: Información del dispositivo y app
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.diag_section_device_info))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Versión
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.diag_version),
                            style = MaterialTheme.typography.titleSmall,
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (state.buildId.isNotBlank()) {
                                "${state.appVersion} (${state.buildId})"
                            } else {
                                state.appVersion
                            },
                            style = MonoSmall,
                            color = NfcTheme.colors.textMuted
                        )
                    }

                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)

                    // Protocolo NFC Bridge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.diag_protocol),
                            style = MaterialTheme.typography.titleSmall,
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = state.protocolVersion,
                            style = MonoSmall,
                            color = NfcTheme.colors.textMuted
                        )
                    }

                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)

                    // ID móvil único (con botón de copiar)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.diag_unique_mobile_id),
                            style = MaterialTheme.typography.titleSmall,
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = state.mobileId,
                                style = MonoSmall,
                                color = NfcTheme.colors.textMuted
                            )
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(NfcTheme.colors.surfaceElevated)
                                    .clickable(onClick = onCopyMobileId),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = stringResource(R.string.diag_copy_mobile_id_desc),
                                    tint = NfcTheme.colors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)

                    // Estado del hardware NFC
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.diag_nfc_hw_status),
                            style = MaterialTheme.typography.titleSmall,
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )

                        val ledColor = when {
                            !state.isNfcHardwareAvailable -> NfcTheme.colors.textMuted
                            state.isNfcEnabled -> LedGreen
                            else -> RedDisconnect
                        }

                        Surface(
                            shape = RoundedCornerShape(9999.dp),
                            color = NfcTheme.colors.surfaceElevated,
                            border = BorderStroke(1.dp, ledColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(ledColor, CircleShape)
                                )
                                Text(
                                    text = if (!state.isNfcHardwareAvailable) stringResource(R.string.diag_hw_not_available)
                                    else if (state.isNfcEnabled) stringResource(R.string.diag_hw_available_active)
                                    else stringResource(R.string.diag_hw_disabled_settings),
                                    color = ledColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Sección: Actualizaciones desde GitHub Releases
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.update_section_title))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = appDisplayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )

                    val status = updateUiState.status
                    val statusText = when (status) {
                        is AppUpdateStatus.Idle -> stringResource(R.string.update_status_uptodate, state.appVersion)
                        is AppUpdateStatus.Checking -> stringResource(R.string.update_status_checking)
                        is AppUpdateStatus.UpToDate -> stringResource(R.string.update_status_uptodate, status.checkedVersion)
                        is AppUpdateStatus.UpdateAvailable -> stringResource(
                            R.string.update_status_available,
                            status.release.version,
                            status.release.assetName
                        )
                        is AppUpdateStatus.Downloading -> stringResource(
                            R.string.update_status_downloading,
                            (status.progress * 100f).toInt().coerceIn(0, 100)
                        )
                        is AppUpdateStatus.ReadyToInstall -> stringResource(R.string.update_status_ready)
                        is AppUpdateStatus.NoReleasesYet -> stringResource(R.string.update_status_none, status.variantName)
                        is AppUpdateStatus.Error -> stringResource(R.string.update_status_error, status.message)
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status is AppUpdateStatus.UpdateAvailable || status is AppUpdateStatus.ReadyToInstall) {
                            NfcTheme.colors.accent
                        } else {
                            NfcTheme.colors.textMuted
                        }
                    )

                    if (status is AppUpdateStatus.Downloading) {
                        LinearProgressIndicator(
                            progress = { status.progress.coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = NfcTheme.colors.accent,
                            trackColor = NfcTheme.colors.surfaceElevated,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    AppUpdateManager.checkForUpdates(context, state.appVersion)
                                }
                            },
                            enabled = status !is AppUpdateStatus.Checking && status !is AppUpdateStatus.Downloading,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.update_btn_check),
                                color = NfcTheme.colors.textPrimary,
                                fontSize = 12.sp
                            )
                        }

                        when (status) {
                            is AppUpdateStatus.UpdateAvailable -> {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            AppUpdateManager.downloadAndInstall(context, status.release)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NfcTheme.colors.accent,
                                        contentColor = NfcTheme.colors.onAccent
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.update_btn_download_install),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            is AppUpdateStatus.ReadyToInstall -> {
                                Button(
                                    onClick = {
                                        AppUpdateManager.launchApkInstaller(context, status.apkFile)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NfcTheme.colors.accent,
                                        contentColor = NfcTheme.colors.onAccent
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.update_btn_install_now),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            else -> {}
                        }
                    }
                }
            }
        }
    }
}
