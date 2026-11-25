package com.nfcbridge.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.NfcTheme

@Composable
fun NfcSecuritySettingsView(
    state: AppSettingsState,
    onBackClick: () -> Unit,
    onVibrateChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onReadWhenMinimizedChange: (Boolean) -> Unit,
    onReadOnlyModeChange: (Boolean) -> Unit,
    onLocateAntennaClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBackgroundPopupWarning: Boolean = false,
    onOpenBackgroundPopupClick: () -> Unit = {}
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
            title = stringResource(R.string.config_menu_nfc_title),
            onBackClick = onBackClick
        )

        // 1. Respuesta y comportamiento
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.nfc_sec_section_response))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = stringResource(R.string.nfc_sec_vibrate),
                        description = stringResource(R.string.nfc_sec_vibrate_desc),
                        checked = state.vibrateOnTag,
                        onCheckedChange = onVibrateChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsSwitchRow(
                        title = stringResource(R.string.nfc_sec_sound),
                        description = stringResource(R.string.nfc_sec_sound_desc),
                        checked = state.soundConfirmation,
                        onCheckedChange = onSoundChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsSwitchRow(
                        title = stringResource(R.string.nfc_sec_minimized),
                        description = stringResource(R.string.nfc_sec_minimized_desc),
                        checked = state.readWhenMinimized,
                        onCheckedChange = onReadWhenMinimizedChange
                    )
                    if (showBackgroundPopupWarning && state.readWhenMinimized) {
                        HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                        SettingsActionRow(
                            title = stringResource(R.string.nfc_sec_bg_popup_row_title),
                            subtitle = stringResource(R.string.nfc_sec_bg_popup_row_desc),
                            onClick = onOpenBackgroundPopupClick
                        )
                    }
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsActionRow(
                        title = stringResource(R.string.nfc_sec_locate_antenna),
                        subtitle = stringResource(R.string.nfc_sec_locate_antenna_desc),
                        onClick = onLocateAntennaClick
                    )
                }
            }
        }

        // 2. Seguridad de etiquetas
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.nfc_sec_section_security))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = stringResource(R.string.nfc_sec_readonly),
                        description = stringResource(R.string.nfc_sec_readonly_desc),
                        checked = state.readOnlyMode,
                        onCheckedChange = onReadOnlyModeChange
                    )
                }
            }
        }
    }
}
