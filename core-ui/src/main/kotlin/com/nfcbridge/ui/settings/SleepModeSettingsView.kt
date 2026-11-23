package com.nfcbridge.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.OutlineGhost
import com.nfcbridge.ui.theme.SurfaceCard

@Composable
fun SleepModeSettingsView(
    state: AppSettingsState,
    onBackClick: () -> Unit,
    onActivateOnFaceDownChange: (Boolean) -> Unit,
    onDeactivateOnFaceUpChange: (Boolean) -> Unit,
    onStrictPinningChange: (Boolean) -> Unit,
    onPureBlackOledChange: (Boolean) -> Unit,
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
            title = "Modo Reposo y Bloqueo táctil",
            onBackClick = onBackClick
        )

        // Banner informativo sobre el Modo Reposo
        Surface(
            color = NfcTheme.colors.accent.copy(alpha = 0.15f),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NfcTheme.colors.accent),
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
                    text = "Android desactiva el lector NFC al bloquear físicamente el teléfono. El Modo Reposo simula una pantalla apagada manteniendo el lector activo y protegiendo contra toques accidentales.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.accent,
                    lineHeight = 20.sp
                )
            }
        }

        // 1. Sensores de orientación
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "Sensores de orientación")

            Surface(
                color = SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, OutlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = "Activar al poner boca abajo",
                        description = "Activa la pantalla negra con bloqueo táctil automáticamente al voltear el celular sobre la mesa",
                        checked = state.activateOnFaceDown,
                        onCheckedChange = onActivateOnFaceDownChange
                    )
                    HorizontalDivider(color = OutlineGhost)
                    SettingsSwitchRow(
                        title = "Desactivar al voltear boca arriba",
                        description = "Sale del modo reposo automáticamente al levantar el teléfono",
                        checked = state.deactivateOnFaceUp,
                        onCheckedChange = onDeactivateOnFaceUpChange
                    )
                }
            }
        }

        // 2. Protección y ahorro OLED
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "Protección y ahorro OLED")

            Surface(
                color = SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, OutlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = "Bloqueo estricto (Fijar pantalla)",
                        description = "Bloquea también gestos del sistema y la barra de notificaciones en modo reposo",
                        checked = state.strictPinning,
                        onCheckedChange = onStrictPinningChange
                    )
                    HorizontalDivider(color = OutlineGhost)
                    SettingsSwitchRow(
                        title = "Pantalla negro absoluto",
                        description = "Oculta todo indicador visual en reposo para máximo ahorro en paneles AMOLED",
                        checked = state.pureBlackOled,
                        onCheckedChange = onPureBlackOledChange
                    )
                }
            }
        }
    }
}
