package com.nfcbridge.bridge.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.model.BridgeConfig
import com.nfcbridge.bridge.model.BridgeUiState
import com.nfcbridge.bridge.model.TransportType
import com.nfcbridge.ui.components.ColorPickerDialog
import com.nfcbridge.ui.components.colorToHex
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Shared Stitch Configuration screen covering:
 * - Active transport selector (TCP Wi-Fi, USB Priority, Wi-Fi Direct, Bluetooth SPP)
 * - Hardware behaviors (USB auto-priority, face-down AMOLED sleep sensor, haptics)
 * - Appearance customization (Material You dynamic palette, AMOLED #000000 surface, custom hex accent)
 * - NFC hardware diagnostic status
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BridgeSettingsScreen(
    appTitle: String,
    uiState: BridgeUiState,
    onBack: () -> Unit,
    onUpdateConfig: ((BridgeConfig) -> BridgeConfig) -> Unit,
    onSelectTransport: (TransportType) -> Unit,
    onOpenNfcSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors
    var showColorPicker by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Configuración",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Transport selector section
            item {
                SettingsSectionHeader("TRANSPORTE DE BAJA LATENCIA")
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.surfaceCard,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TransportType.entries.forEach { type ->
                                val selected = uiState.activeTransport == type
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectTransport(type) },
                                    label = { Text(type.badge.label) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = type.badge.icon,
                                            contentDescription = type.badge.label,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ext.accentSoft,
                                        selectedLabelColor = ext.onAccentSoft,
                                        selectedLeadingIconColor = ext.accent
                                    ),
                                    modifier = Modifier.testTag("transport_chip_${type.name.lowercase()}")
                                )
                            }
                        }

                        SettingsSwitchRow(
                            icon = Icons.Rounded.Usb,
                            title = "Prioridad automática por USB",
                            subtitle = "Conmuta sin cortar sesión al conectar cable ADB/AOA",
                            checked = uiState.config.usbPriorityAutoSwitch,
                            onCheckedChange = { enabled ->
                                onUpdateConfig { it.copy(usbPriorityAutoSwitch = enabled) }
                            },
                            testTag = "switch_usb_priority"
                        )
                    }
                }
            }

            // Hardware & Sleep Mode section
            item {
                SettingsSectionHeader("HARDWARE NFC Y MODO REPOSO")
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.surfaceCard,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Bedtime,
                            title = "Modo Reposo automático boca abajo",
                            subtitle = "Acelerómetro + proximidad apagan píxeles OLED al apoyar el teléfono",
                            checked = uiState.config.autoSleepFaceDown,
                            onCheckedChange = { enabled ->
                                onUpdateConfig { it.copy(autoSleepFaceDown = enabled) }
                            },
                            testTag = "switch_auto_sleep"
                        )

                        SettingsSwitchRow(
                            icon = Icons.Rounded.Vibration,
                            title = "Vibración háptica al leer etiqueta",
                            subtitle = "Confirmación táctil corta al detectar chip en el campo RF",
                            checked = uiState.config.vibrateOnTag,
                            onCheckedChange = { enabled ->
                                onUpdateConfig { it.copy(vibrateOnTag = enabled) }
                            },
                            testTag = "switch_haptics"
                        )
                    }
                }
            }

            // Visual Theme section
            item {
                SettingsSectionHeader("APARIENCIA GOOGLE STITCH")
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.surfaceCard,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            SettingsSwitchRow(
                                icon = Icons.Rounded.Palette,
                                title = "Paleta dinámica (Material You)",
                                subtitle = "Adapta el acento al fondo de pantalla de Android 12+",
                                checked = uiState.config.useDynamicColor,
                                onCheckedChange = { enabled ->
                                    onUpdateConfig {
                                        it.copy(
                                            useDynamicColor = enabled,
                                            customAccentArgb = if (enabled) null else it.customAccentArgb
                                        )
                                    }
                                },
                                testTag = "switch_dynamic_color"
                            )
                        }

                        SettingsSwitchRow(
                            icon = Icons.Rounded.Contrast,
                            title = "Superficie AMOLED Negro Puro",
                            subtitle = "Usa #000000 como fondo principal para ahorro máximo",
                            checked = uiState.config.useOledBlack,
                            onCheckedChange = { enabled ->
                                onUpdateConfig { it.copy(useOledBlack = enabled) }
                            },
                            testTag = "switch_oled_surface"
                        )

                        // Custom hex color row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showColorPicker = true }
                                .padding(vertical = 4.dp)
                                .testTag("open_color_picker_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = "Color de acento",
                                    tint = ext.accent
                                )
                                Column {
                                    Text(
                                        text = "Color de acento personalizado",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Actual: ${colorToHex(ext.accent)}",
                                        style = NfcMonoTextStyle,
                                        color = ext.textMuted
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(ext.accent)
                                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            )
                        }
                    }
                }
            }

            // Diagnostics Card
            item {
                SettingsSectionHeader("DIAGNÓSTICO DE HARDWARE")
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.surfaceCard,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenNfcSettings() }
                        .testTag("nfc_diagnostics_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Nfc,
                            contentDescription = "Estado NFC",
                            tint = if (uiState.isNfcEnabled) ext.ledGreen else ext.amberPause
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    !uiState.isNfcHardwareAvailable -> "Hardware NFC no detectado"
                                    uiState.isNfcEnabled -> "Antena NFC operativa (ReaderMode <5 ms)"
                                    else -> "NFC desactivado — Toca para abrir ajustes"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$appTitle • Protocolo Binario v1 (CRC-16 CCITT)",
                                style = NfcMonoTextStyle,
                                color = ext.textMuted
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showColorPicker) {
        ColorPickerDialog(
            initialColor = ext.accent,
            onDismiss = { showColorPicker = false },
            onColorSelected = { selected ->
                onUpdateConfig {
                    it.copy(
                        useDynamicColor = false,
                        customAccentArgb = selected.toArgb()
                    )
                }
                showColorPicker = false
            },
            onResetDefault = {
                onUpdateConfig {
                    it.copy(
                        useDynamicColor = false,
                        customAccentArgb = null
                    )
                }
                showColorPicker = false
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = NfcTheme.colors.textMuted
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val ext = NfcTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = ext.accent,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ext.onAccent,
                checkedTrackColor = ext.accent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
