package com.nfcbridge.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
fun ConnectionSettingsView(
    state: AppSettingsState,
    onBackClick: () -> Unit,
    onAutoReconnectChange: (Boolean) -> Unit,
    onAutoUsbPriorityChange: (Boolean) -> Unit,
    onAutoAcceptSyncSwitchChange: (Boolean) -> Unit = {},
    onKeepNotificationOnDisconnectChange: (Boolean) -> Unit = {},
    showSyncDisabledNotificationOption: Boolean = false,
    onKeepNotificationWhenSyncDisabledChange: (Boolean) -> Unit = {},
    onDeviceNameClick: () -> Unit,
    onQuickTileClick: () -> Unit,
    onBatteryOptimizationClick: () -> Unit,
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
            title = stringResource(R.string.config_menu_connection_title),
            onBackClick = onBackClick
        )

        // 1. Comportamiento del puente
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.conn_section_behavior))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = stringResource(R.string.conn_auto_reconnect),
                        description = stringResource(R.string.conn_auto_reconnect_desc),
                        checked = state.autoReconnect,
                        onCheckedChange = onAutoReconnectChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsSwitchRow(
                        title = stringResource(R.string.conn_auto_usb_priority),
                        description = stringResource(R.string.conn_auto_usb_priority_desc),
                        checked = state.autoUsbPriority,
                        onCheckedChange = onAutoUsbPriorityChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsSwitchRow(
                        title = stringResource(R.string.conn_auto_accept_sync_switch),
                        description = stringResource(R.string.conn_auto_accept_sync_switch_desc),
                        checked = state.autoAcceptSyncSwitch,
                        onCheckedChange = onAutoAcceptSyncSwitchChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsActionRow(
                        title = stringResource(R.string.conn_device_name),
                        subtitle = stringResource(R.string.conn_mobile_id_prefix, state.mobileId),
                        trailingText = state.deviceName,
                        onClick = onDeviceNameClick
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsActionRow(
                        title = stringResource(R.string.conn_device_model),
                        subtitle = stringResource(R.string.conn_device_model_desc),
                        trailingText = state.deviceModel,
                        showChevron = false,
                        onClick = {}
                    )
                }
            }
        }

        // 2. Integración con Android
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.conn_section_android))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = stringResource(R.string.conn_keep_notification),
                        description = stringResource(R.string.conn_keep_notification_desc),
                        checked = state.keepNotificationOnDisconnect,
                        onCheckedChange = onKeepNotificationOnDisconnectChange
                    )
                    AnimatedVisibility(
                        visible = showSyncDisabledNotificationOption && state.keepNotificationOnDisconnect,
                        enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                        exit = shrinkVertically(tween(200)) + fadeOut(tween(200))
                    ) {
                        Column {
                            HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                            SettingsSwitchRow(
                                title = stringResource(R.string.conn_keep_notification_sync_off),
                                description = stringResource(R.string.conn_keep_notification_sync_off_desc),
                                checked = state.keepNotificationWhenSyncDisabled,
                                onCheckedChange = onKeepNotificationWhenSyncDisabledChange
                            )
                        }
                    }
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsActionRow(
                        title = stringResource(R.string.conn_quick_tile),
                        subtitle = stringResource(R.string.conn_quick_tile_desc),
                        onClick = onQuickTileClick
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsActionRow(
                        title = stringResource(R.string.conn_battery_opt),
                        subtitle = stringResource(R.string.conn_battery_opt_desc),
                        onClick = onBatteryOptimizationClick
                    )
                }
            }
        }
    }
}
