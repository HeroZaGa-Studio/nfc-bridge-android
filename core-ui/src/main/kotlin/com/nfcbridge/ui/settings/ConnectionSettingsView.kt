package com.nfcbridge.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.NfcTheme

@Composable
fun ConnectionSettingsView(
    state: AppSettingsState,
    onBackClick: () -> Unit,
    onAutoReconnectChange: (Boolean) -> Unit,
    onAutoUsbPriorityChange: (Boolean) -> Unit,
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
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SettingsTopBar(
            title = "Conexión y Sistema",
            onBackClick = onBackClick
        )

        // 1. Comportamiento del puente
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "Comportamiento del puente")

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = "Reconexión automática",
                        description = "Conectar automáticamente con la última PC utilizada al abrir la aplicación",
                        checked = state.autoReconnect,
                        onCheckedChange = onAutoReconnectChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsSwitchRow(
                        title = "Prioridad automática al conectar USB",
                        description = "Activa el puente por cable automáticamente con latencia <1 ms al enchufar el celular a la PC",
                        checked = state.autoUsbPriority,
                        onCheckedChange = onAutoUsbPriorityChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsActionRow(
                        title = "Nombre de este dispositivo",
                        subtitle = "ID móvil: ${state.mobileId}",
                        trailingText = state.deviceName,
                        onClick = onDeviceNameClick
                    )
                }
            }
        }

        // 2. Integración con Android
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "Integración con Android")

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsActionRow(
                        title = "Botón en Centro de Notificaciones",
                        subtitle = "Añadir acceso rápido (Quick Tile) al panel de ajustes rápidos de Android",
                        onClick = onQuickTileClick
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsActionRow(
                        title = "Optimización de batería",
                        subtitle = "Excluir la app del ahorro agresivo del sistema para evitar suspensiones en segundo plano",
                        onClick = onBatteryOptimizationClick
                    )
                }
            }
        }
    }
}
