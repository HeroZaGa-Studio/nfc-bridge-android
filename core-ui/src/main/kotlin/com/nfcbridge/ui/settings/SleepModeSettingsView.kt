package com.nfcbridge.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.NfcTheme

@Composable
fun SleepModeSettingsView(
    state: AppSettingsState,
    onBackClick: () -> Unit,
    onActivateOnFaceDownChange: (Boolean) -> Unit,
    onDeactivateOnFaceUpChange: (Boolean) -> Unit = {},
    onStrictPinningChange: (Boolean) -> Unit,
    onPureBlackOledChange: (Boolean) -> Unit,
    showPinningSetupShortcut: Boolean = false,
    onOpenPinningSettingsClick: () -> Unit = {},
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
            title = stringResource(R.string.config_menu_sleep_title),
            onBackClick = onBackClick
        )

        // Banner informativo sobre el Modo Reposo
        Surface(
            color = NfcTheme.colors.accent.copy(alpha = 0.15f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, NfcTheme.colors.accent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = NfcTheme.colors.accent,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(R.string.sleep_settings_banner),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textPrimary,
                    lineHeight = 20.sp
                )
            }
        }

        // 1. Sensores de orientación
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.sleep_section_sensors))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = stringResource(R.string.sleep_activate_face_down),
                        description = stringResource(R.string.sleep_activate_face_down_desc),
                        checked = state.activateOnFaceDown,
                        onCheckedChange = onActivateOnFaceDownChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsSwitchRow(
                        title = stringResource(R.string.sleep_deactivate_face_up),
                        description = stringResource(R.string.sleep_deactivate_face_up_desc),
                        checked = state.deactivateOnFaceUp,
                        onCheckedChange = onDeactivateOnFaceUpChange
                    )
                }
            }
        }

        // 2. Protección y ahorro OLED
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.sleep_section_oled))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = stringResource(R.string.sleep_strict_pinning),
                        description = stringResource(R.string.sleep_strict_pinning_desc),
                        checked = state.strictPinning,
                        onCheckedChange = onStrictPinningChange
                    )
                    if (showPinningSetupShortcut) {
                        HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                        SettingsActionRow(
                            title = stringResource(R.string.sleep_pinning_setup_row_title),
                            subtitle = stringResource(R.string.sleep_pinning_setup_row_desc),
                            onClick = onOpenPinningSettingsClick
                        )
                    }
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsSwitchRow(
                        title = stringResource(R.string.sleep_pure_black_oled),
                        description = stringResource(R.string.sleep_pure_black_oled_desc),
                        checked = state.pureBlackOled,
                        onCheckedChange = onPureBlackOledChange
                    )
                }
            }
        }
    }
}
