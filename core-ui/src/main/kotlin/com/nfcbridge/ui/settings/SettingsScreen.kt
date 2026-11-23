package com.nfcbridge.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.CanvasDark
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcBridgeTheme
import com.nfcbridge.ui.theme.TextMuted

/**
 * Pantalla principal de Configuración de NFC Bridge Lite según los diseños de Google Stitch.
 */
@Composable
fun SettingsScreen(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    initialSection: SettingsSection = SettingsSection.MAIN,
    initialSettings: AppSettingsState = AppSettingsState(),
    onAccentColorChanged: ((Color) -> Unit)? = null
) {
    var currentSection by remember { mutableStateOf(initialSection) }
    var settingsState by remember { mutableStateOf(initialSettings) }
    var showColorDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CanvasDark)
    ) {
        AnimatedContent(
            targetState = currentSection,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "SettingsSectionTransition"
        ) { targetSection ->
            when (targetSection) {
                SettingsSection.MAIN -> {
                    MainSettingsMenu(
                        onBackClick = onDismissRequest,
                        state = settingsState,
                        onNavigate = { currentSection = it }
                    )
                }
                SettingsSection.APPEARANCE -> {
                    AppearanceSettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onThemeModeChange = { mode ->
                            settingsState = settingsState.copy(themeMode = mode)
                        },
                        onDynamicColorsChange = { enabled ->
                            settingsState = settingsState.copy(dynamicColors = enabled)
                        },
                        onAccentColorChange = { color, hex ->
                            settingsState = settingsState.copy(accentColor = color, accentHex = hex)
                            onAccentColorChanged?.invoke(color)
                        },
                        onOpenCustomColorPicker = { showColorDialog = true }
                    )
                }
                SettingsSection.SLEEP_MODE -> {
                    SleepModeSettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onActivateOnFaceDownChange = {
                            settingsState = settingsState.copy(activateOnFaceDown = it)
                        },
                        onDeactivateOnFaceUpChange = {
                            settingsState = settingsState.copy(deactivateOnFaceUp = it)
                        },
                        onStrictPinningChange = {
                            settingsState = settingsState.copy(strictPinning = it)
                        },
                        onPureBlackOledChange = {
                            settingsState = settingsState.copy(pureBlackOled = it)
                        }
                    )
                }
                SettingsSection.NFC_SECURITY -> {
                    NfcSecuritySettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onVibrateChange = {
                            settingsState = settingsState.copy(vibrateOnTag = it)
                        },
                        onSoundChange = {
                            settingsState = settingsState.copy(soundConfirmation = it)
                        },
                        onReadWhenMinimizedChange = {
                            settingsState = settingsState.copy(readWhenMinimized = it)
                        },
                        onReadOnlyModeChange = {
                            settingsState = settingsState.copy(readOnlyMode = it)
                        },
                        onLocateAntennaClick = {}
                    )
                }
                SettingsSection.CONNECTION -> {
                    ConnectionSettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onAutoReconnectChange = {
                            settingsState = settingsState.copy(autoReconnect = it)
                        },
                        onAutoUsbPriorityChange = {
                            settingsState = settingsState.copy(autoUsbPriority = it)
                        },
                        onDeviceNameClick = {},
                        onQuickTileClick = {},
                        onBatteryOptimizationClick = {}
                    )
                }
                SettingsSection.DIAGNOSTICS -> {
                    DiagnosticsSettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onLogsClick = {},
                        onExportReportClick = {},
                        onCopyMobileId = {}
                    )
                }
            }
        }

        // Diálogo de color de acento personalizado
        if (showColorDialog) {
            com.nfcbridge.ui.components.CustomColorPickerDialog(
                initialColor = settingsState.accentColor,
                onColorSelected = { color ->
                    val hex = String.format("#%06X", (0xFFFFFF and color.value.toInt()))
                    settingsState = settingsState.copy(accentColor = color, accentHex = hex)
                    onAccentColorChanged?.invoke(color)
                },
                onDismissRequest = { showColorDialog = false }
            )
        }
    }
}

@Composable
private fun MainSettingsMenu(
    onBackClick: () -> Unit,
    state: AppSettingsState,
    onNavigate: (SettingsSection) -> Unit,
    modifier: Modifier = Modifier
) {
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
                title = "Configuración",
                onBackClick = onBackClick
            )

            // 1. Apariencia
            SettingsMenuCard(
                icon = Icons.Default.Palette,
                title = "Apariencia",
                subtitle = "Tema oscuro/claro, colores dinámicos y color de acento",
                onClick = { onNavigate(SettingsSection.APPEARANCE) }
            )

            // 2. Modo Reposo y Bloqueo táctil
            SettingsMenuCard(
                icon = Icons.Default.Bedtime,
                title = "Modo Reposo y Bloqueo táctil",
                subtitle = "Voltear boca abajo, pantalla negra OLED y bloqueo estricto",
                onClick = { onNavigate(SettingsSection.SLEEP_MODE) }
            )

            // 3. Lector NFC y Seguridad
            SettingsMenuCard(
                icon = Icons.Default.Nfc,
                title = "Lector NFC y Seguridad",
                subtitle = "Vibración, sonido, solo lectura y antena",
                onClick = { onNavigate(SettingsSection.NFC_SECURITY) }
            )

            // 4. Conexión y Sistema
            SettingsMenuCard(
                icon = Icons.Default.Sync,
                title = "Conexión y Sistema",
                subtitle = "Reconexión automática, botón rápido (Quick Tile) y batería",
                onClick = { onNavigate(SettingsSection.CONNECTION) }
            )

            // 5. Diagnóstico y Acerca de
            SettingsMenuCard(
                icon = Icons.Default.Terminal,
                title = "Diagnóstico y Acerca de",
                subtitle = "Registro técnico (Logs), ID móvil y versión",
                onClick = { onNavigate(SettingsSection.DIAGNOSTICS) }
            )
        }

        // Pie de página de Stitch
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "NFC Bridge Lite ${state.appVersion.substringBefore(" ")} • ID móvil: ${state.mobileId.take(9)}",
                style = MonoSmall,
                color = TextMuted
            )
        }
    }
}

@Preview(name = "SettingsScreen - Menú Principal", showBackground = true, backgroundColor = 0xFF121212)
@Composable
fun SettingsScreenPreview() {
    NfcBridgeTheme {
        SettingsScreen(onDismissRequest = {})
    }
}

@Preview(name = "SettingsScreen - Apariencia", showBackground = true, backgroundColor = 0xFF121212)
@Composable
fun SettingsAppearancePreview() {
    NfcBridgeTheme {
        SettingsScreen(
            onDismissRequest = {},
            initialSection = SettingsSection.APPEARANCE
        )
    }
}

@Preview(name = "SettingsScreen - Modo Reposo", showBackground = true, backgroundColor = 0xFF121212)
@Composable
fun SettingsSleepModePreview() {
    NfcBridgeTheme {
        SettingsScreen(
            onDismissRequest = {},
            initialSection = SettingsSection.SLEEP_MODE
        )
    }
}
