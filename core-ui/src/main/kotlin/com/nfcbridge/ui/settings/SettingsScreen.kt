package com.nfcbridge.ui.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Pantalla principal de Configuración de NFC Bridge Lite según los diseños de Google Stitch.
 */
@Composable
fun SettingsScreen(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    initialSection: SettingsSection = SettingsSection.MAIN,
    settingsState: AppSettingsState = AppSettingsState(),
    onSettingsChanged: (AppSettingsState) -> Unit = {}
) {
    var currentSection by rememberSaveable { mutableStateOf(initialSection) }
    var showColorDialog by rememberSaveable { mutableStateOf(false) }

    // Manejo de gestos táctiles de retroceso (Back gesture)
    BackHandler(enabled = true) {
        if (currentSection != SettingsSection.MAIN) {
            currentSection = SettingsSection.MAIN
        } else {
            onDismissRequest()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NfcTheme.colors.canvasDark)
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
                            onSettingsChanged(settingsState.copy(themeMode = mode))
                        },
                        onDynamicColorsChange = { enabled ->
                            onSettingsChanged(settingsState.copy(dynamicColors = enabled))
                        },
                        onAccentColorChange = { color, hex ->
                            onSettingsChanged(settingsState.copy(accentColor = color, accentHex = hex, dynamicColors = false))
                        },
                        onOpenCustomColorPicker = { showColorDialog = true },
                        onLanguageChange = { lang ->
                            onSettingsChanged(settingsState.copy(language = lang))
                        },
                        onPureBlackBackgroundChange = { pure ->
                            onSettingsChanged(settingsState.copy(pureBlackBackground = pure))
                        }
                    )
                }
                SettingsSection.SLEEP_MODE -> {
                    SleepModeSettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onActivateOnFaceDownChange = {
                            onSettingsChanged(settingsState.copy(activateOnFaceDown = it))
                        },
                        onDeactivateOnFaceUpChange = {
                            onSettingsChanged(settingsState.copy(deactivateOnFaceUp = it))
                        },
                        onStrictPinningChange = {
                            onSettingsChanged(settingsState.copy(strictPinning = it))
                        },
                        onPureBlackOledChange = {
                            onSettingsChanged(settingsState.copy(pureBlackOled = it))
                        }
                    )
                }
                SettingsSection.NFC_SECURITY -> {
                    NfcSecuritySettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onVibrateChange = {
                            onSettingsChanged(settingsState.copy(vibrateOnTag = it))
                        },
                        onSoundChange = {
                            onSettingsChanged(settingsState.copy(soundConfirmation = it))
                        },
                        onReadWhenMinimizedChange = {
                            onSettingsChanged(settingsState.copy(readWhenMinimized = it))
                        },
                        onReadOnlyModeChange = {
                            onSettingsChanged(settingsState.copy(readOnlyMode = it))
                        },
                        onLocateAntennaClick = {}
                    )
                }
                SettingsSection.CONNECTION -> {
                    ConnectionSettingsView(
                        state = settingsState,
                        onBackClick = { currentSection = SettingsSection.MAIN },
                        onAutoReconnectChange = {
                            onSettingsChanged(settingsState.copy(autoReconnect = it))
                        },
                        onAutoUsbPriorityChange = {
                            onSettingsChanged(settingsState.copy(autoUsbPriority = it))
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

        // Diálogo de color de acento personalizado (BottomSheet de Stitch)
        if (showColorDialog) {
            com.nfcbridge.ui.components.CustomColorPickerDialog(
                initialColor = settingsState.accentColor,
                onColorSelected = { color ->
                    val argb = color.toArgb()
                    val r = (argb shr 16) and 0xFF
                    val g = (argb shr 8) and 0xFF
                    val b = argb and 0xFF
                    val hex = String.format("#%02X%02X%02X", r, g, b)
                    onSettingsChanged(settingsState.copy(accentColor = color, accentHex = hex, dynamicColors = false))
                    showColorDialog = false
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
                title = stringResource(R.string.config_topbar_title),
                onBackClick = onBackClick
            )

            // 1. Apariencia
            SettingsMenuCard(
                iconDrawableRes = R.drawable.ic_symbols_palette,
                title = stringResource(R.string.config_menu_appearance_title),
                subtitle = stringResource(R.string.config_menu_appearance_subtitle),
                onClick = { onNavigate(SettingsSection.APPEARANCE) }
            )

            // 2. Modo Reposo y Bloqueo táctil
            SettingsMenuCard(
                iconDrawableRes = R.drawable.ic_symbols_bedtime,
                title = stringResource(R.string.config_menu_sleep_title),
                subtitle = stringResource(R.string.config_menu_sleep_subtitle),
                onClick = { onNavigate(SettingsSection.SLEEP_MODE) }
            )

            // 3. Lector NFC y Seguridad
            SettingsMenuCard(
                iconDrawableRes = R.drawable.ic_symbols_nfc,
                title = stringResource(R.string.config_menu_nfc_title),
                subtitle = stringResource(R.string.config_menu_nfc_subtitle),
                onClick = { onNavigate(SettingsSection.NFC_SECURITY) }
            )

            // 4. Conexión y Sistema
            SettingsMenuCard(
                iconDrawableRes = R.drawable.ic_symbols_sync,
                title = stringResource(R.string.config_menu_connection_title),
                subtitle = stringResource(R.string.config_menu_connection_subtitle),
                onClick = { onNavigate(SettingsSection.CONNECTION) }
            )

            // 5. Diagnóstico y Acerca de
            SettingsMenuCard(
                iconDrawableRes = R.drawable.ic_symbols_terminal,
                title = stringResource(R.string.config_menu_diagnostics_title),
                subtitle = stringResource(R.string.config_menu_diagnostics_subtitle),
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
                text = stringResource(
                    R.string.config_footer_info,
                    "NFC Bridge Lite",
                    state.appVersion.substringBefore(" "),
                    state.mobileId.take(9)
                ),
                style = MonoSmall,
                color = NfcTheme.colors.textMuted
            )
        }
    }
}
