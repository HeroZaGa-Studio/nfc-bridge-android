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
fun NfcSecuritySettingsView(
    state: AppSettingsState,
    onBackClick: () -> Unit,
    onVibrateChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onReadWhenMinimizedChange: (Boolean) -> Unit,
    onReadOnlyModeChange: (Boolean) -> Unit,
    onLocateAntennaClick: () -> Unit,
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
            title = "Lector NFC y Seguridad",
            onBackClick = onBackClick
        )

        // 1. Respuesta y comportamiento
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "Respuesta y comportamiento")

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = "Vibrar al leer o escribir",
                        description = "Confirmación táctil háptica al detectar una etiqueta (útil cuando el celular está boca abajo)",
                        checked = state.vibrateOnTag,
                        onCheckedChange = onVibrateChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsSwitchRow(
                        title = "Sonido de confirmación propio",
                        description = "Tono sutil al detectar una etiqueta (silenciando el sonido estándar del sistema)",
                        checked = state.soundConfirmation,
                        onCheckedChange = onSoundChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsSwitchRow(
                        title = "Leer con la app minimizada",
                        description = "Permite lecturas en segundo plano mientras usas otras apps (con pantalla desbloqueada)",
                        checked = state.readWhenMinimized,
                        onCheckedChange = onReadWhenMinimizedChange
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsActionRow(
                        title = "Ubicar antena NFC",
                        subtitle = "Asistente rápido para encontrar el punto óptimo atrás de tu celular",
                        onClick = onLocateAntennaClick
                    )
                }
            }
        }

        // 2. Seguridad de etiquetas
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "Seguridad de etiquetas")

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = "Modo Solo Lectura",
                        description = "Bloquea cualquier comando de escritura desde la PC para proteger tus etiquetas físicas o figuras Amiibo",
                        checked = state.readOnlyMode,
                        onCheckedChange = onReadOnlyModeChange
                    )
                }
            }
        }
    }
}
