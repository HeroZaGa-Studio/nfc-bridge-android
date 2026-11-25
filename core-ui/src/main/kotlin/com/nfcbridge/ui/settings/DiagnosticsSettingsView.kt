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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect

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

                        val isNfcReady = state.isNfcHardwareAvailable && state.isNfcEnabled
                        val ledColor = if (isNfcReady) LedGreen else RedDisconnect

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
    }
}
