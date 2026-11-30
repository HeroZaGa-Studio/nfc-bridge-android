package com.nfcbridge.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.LanguageBottomSheet
import com.nfcbridge.ui.theme.AccentContrastUtils
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme

private val presetColors = listOf(
    Color(0xFF3B82F6) to "#3B82F6", // Azul eléctrico
    Color(0xFFEF4444) to "#EF4444", // Rojo coral
    Color(0xFF10B981) to "#10B981", // Esmeralda
    Color(0xFF8B5CF6) to "#8B5CF6", // Violeta
    Color(0xFFEC4899) to "#EC4899", // Rosa
    Color(0xFFF59E0B) to "#F59E0B", // Ámbar
    Color(0xFF06B6D4) to "#06B6D4"  // Cian
)

@Composable
fun AppearanceSettingsView(
    state: AppSettingsState,
    onBackClick: () -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDynamicColorsChange: (Boolean) -> Unit,
    onAccentColorChange: (Color, String) -> Unit,
    onOpenCustomColorPicker: () -> Unit,
    onLanguageChange: (String) -> Unit = {},
    onPureBlackBackgroundChange: (Boolean) -> Unit = {},
    onAdaptiveContrastChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }

    val isLight = MaterialTheme.colorScheme.background.red > 0.5f

    val languageLabel = when (state.language) {
        "es" -> stringResource(R.string.language_spanish)
        "en" -> stringResource(R.string.language_english)
        else -> stringResource(R.string.language_system)
    }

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
            title = stringResource(R.string.appearance_title),
            onBackClick = onBackClick
        )

        // 1. Vista previa en vivo
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.appearance_live_preview))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.appearance_ui_components),
                            style = MaterialTheme.typography.labelMedium,
                            color = NfcTheme.colors.textMuted
                        )
                        val effectiveHex = AccentContrastUtils.toHexRgb(NfcTheme.colors.accent)
                        val hexDisplay = when {
                            state.dynamicColors -> stringResource(R.string.appearance_material_you)
                            state.adaptiveAccentContrast && AccentContrastUtils.colorsDiffer(NfcTheme.colors.accent, state.accentColor) ->
                                "${state.accentHex} → $effectiveHex"
                            else -> state.accentHex
                        }
                        Text(
                            text = hexDisplay,
                            style = MonoSmall,
                            color = NfcTheme.colors.textMuted
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val previewLowContrast = AccentContrastUtils.contrastRatio(
                            NfcTheme.colors.accent,
                            NfcTheme.colors.surfaceCard
                        ) < 1.8f
                        Button(
                            onClick = {},
                            shape = RoundedCornerShape(12.dp),
                            border = if (previewLowContrast) BorderStroke(1.dp, NfcTheme.colors.outlineGhost) else null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NfcTheme.colors.accent,
                                contentColor = NfcTheme.colors.onAccent
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Nfc,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.appearance_preview_button), fontSize = 13.sp)
                        }

                        Surface(
                            shape = RoundedCornerShape(9999.dp),
                            color = NfcTheme.colors.accent.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, NfcTheme.colors.accent)
                        ) {
                            Text(
                                text = stringResource(R.string.appearance_active_badge),
                                color = NfcTheme.colors.accent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        Switch(
                            checked = true,
                            onCheckedChange = {},
                            colors = NfcTheme.switchColors()
                        )
                    }
                }
            }
        }

        // 2. Tema de la aplicación (Sistema, Claro, Oscuro)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.appearance_app_theme))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemeOptionButton(
                    icon = Icons.Outlined.BrightnessAuto,
                    label = stringResource(R.string.theme_system),
                    selected = state.themeMode == AppThemeMode.SYSTEM,
                    onClick = { onThemeModeChange(AppThemeMode.SYSTEM) },
                    modifier = Modifier.weight(1f)
                )
                ThemeOptionButton(
                    icon = Icons.Outlined.LightMode,
                    label = stringResource(R.string.theme_light),
                    selected = state.themeMode == AppThemeMode.LIGHT,
                    onClick = { onThemeModeChange(AppThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f)
                )
                ThemeOptionButton(
                    icon = Icons.Outlined.DarkMode,
                    label = stringResource(R.string.theme_dark),
                    selected = state.themeMode == AppThemeMode.DARK,
                    onClick = { onThemeModeChange(AppThemeMode.DARK) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Opción de Fondo Negro Puro (visible únicamente cuando el modo oscuro está activo)
            val isDarkActive = state.themeMode == AppThemeMode.DARK ||
                (state.themeMode == AppThemeMode.SYSTEM && androidx.compose.foundation.isSystemInDarkTheme())
            AnimatedVisibility(
                visible = isDarkActive,
                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
            ) {
                Surface(
                    color = NfcTheme.colors.surfaceCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.pure_black_title),
                        description = stringResource(R.string.pure_black_desc),
                        checked = state.pureBlackBackground,
                        onCheckedChange = onPureBlackBackgroundChange
                    )
                }
            }
        }

        // 3. Color de acento
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.accent_color_title))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    // Switch de Material You (Colores dinámicos)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Switch) {
                                onDynamicColorsChange(!state.dynamicColors)
                            }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.dynamic_colors_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = NfcTheme.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.dynamic_colors_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = NfcTheme.colors.textMuted,
                                lineHeight = 16.sp
                            )
                        }

                        Switch(
                            checked = state.dynamicColors,
                            onCheckedChange = onDynamicColorsChange,
                            colors = NfcTheme.switchColors()
                        )
                    }

                    AnimatedVisibility(
                        visible = !state.dynamicColors,
                        enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                        exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                    ) {
                        Column {
                            HorizontalDivider(color = NfcTheme.colors.outlineGhost)

                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.preset_or_manual_color),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NfcTheme.colors.textMuted
                                )

                                // Paleta de colores preestablecidos (2 filas de 4)
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        presetColors.take(4).forEach { (color, hex) ->
                                            ColorSwatchCircle(
                                                color = color,
                                                selected = !state.dynamicColors && state.accentHex.equals(hex, ignoreCase = true),
                                                onClick = { onAccentColorChange(color, hex) }
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        presetColors.drop(4).forEach { (color, hex) ->
                                            ColorSwatchCircle(
                                                color = color,
                                                selected = !state.dynamicColors && state.accentHex.equals(hex, ignoreCase = true),
                                                onClick = { onAccentColorChange(color, hex) }
                                            )
                                        }
                                        // Botón selector personalizado (BottomSheet Stitch)
                                        val isCustomSelected = !state.dynamicColors &&
                                            presetColors.none { (_, hex) -> state.accentHex.equals(hex, ignoreCase = true) }
                                        val customColor = NfcTheme.colors.accent
                                        val onCustomColor = AccentContrastUtils.pickContrastingOnColor(customColor)
                                        val customContrast = AccentContrastUtils.contrastRatio(customColor, NfcTheme.colors.surfaceCard)
                                        val customBorderColor = when {
                                            isCustomSelected && customContrast < 1.8f -> NfcTheme.colors.textPrimary
                                            isCustomSelected -> onCustomColor
                                            else -> NfcTheme.colors.outlineGhost
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(if (isCustomSelected) customColor else NfcTheme.colors.surfaceElevated)
                                                .border(
                                                    width = if (isCustomSelected) 2.5.dp else 1.dp,
                                                    color = customBorderColor,
                                                    shape = CircleShape
                                                )
                                                .clickable(onClick = onOpenCustomColorPicker),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Colorize,
                                                contentDescription = stringResource(R.string.custom_color_title),
                                                tint = if (isCustomSelected) onCustomColor else NfcTheme.colors.textPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                            SettingsSwitchRow(
                                title = stringResource(R.string.accent_auto_contrast_title),
                                description = stringResource(R.string.accent_auto_contrast_desc),
                                checked = state.adaptiveAccentContrast,
                                onCheckedChange = onAdaptiveContrastChange
                            )
                        }
                    }
                }
            }
        }

        // 4. Idioma de la aplicación
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.app_language_title))

            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showLanguageSheet = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(NfcTheme.colors.surfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Translate,
                                contentDescription = null,
                                tint = NfcTheme.colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.app_language_item),
                                style = MaterialTheme.typography.titleSmall,
                                color = NfcTheme.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.app_language_item_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = NfcTheme.colors.textMuted
                            )
                        }
                    }

                    Surface(
                        color = NfcTheme.colors.surfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost)
                    ) {
                        Text(
                            text = languageLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = NfcTheme.colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }

    if (showLanguageSheet) {
        LanguageBottomSheet(
            currentLanguageCode = state.language,
            onLanguageSelected = { lang ->
                onLanguageChange(lang)
            },
            onDismissRequest = { showLanguageSheet = false }
        )
    }
}

@Composable
private fun ThemeOptionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = if (selected) NfcTheme.colors.accent.copy(alpha = 0.15f) else NfcTheme.colors.surfaceCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (selected) NfcTheme.colors.accent else NfcTheme.colors.outlineGhost
        )
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) NfcTheme.colors.accent else NfcTheme.colors.textMuted,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) NfcTheme.colors.textPrimary else NfcTheme.colors.textMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun ColorSwatchCircle(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val swatchOnColor = AccentContrastUtils.pickContrastingOnColor(color)
    val swatchContrast = AccentContrastUtils.contrastRatio(color, NfcTheme.colors.surfaceCard)
    val unselectedBorderColor = if (swatchContrast < 1.8f) {
        NfcTheme.colors.textMuted.copy(alpha = 0.55f)
    } else {
        NfcTheme.colors.outlineGhost.copy(alpha = 0.65f)
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) {
                    if (swatchContrast < 1.8f) NfcTheme.colors.textPrimary else swatchOnColor
                } else {
                    unselectedBorderColor
                },
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = swatchOnColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
