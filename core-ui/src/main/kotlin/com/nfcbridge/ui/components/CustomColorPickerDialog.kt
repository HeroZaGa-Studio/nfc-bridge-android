package com.nfcbridge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.AccentContrastUtils
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme

private val RecentPresets = listOf(
    Color(0xFF06B6D4), // Cian
    Color(0xFF10B981), // Esmeralda
    Color(0xFF8B5CF6), // Violeta
    Color(0xFFEC4899), // Rosa
    Color(0xFFF59E0B)  // Ámbar
)

/**
 * BottomSheet de Selección de Color Personalizado según el diseño exacto de Google Stitch (Imagen 3).
 * Incluye caja 2D de Saturación/Brillo, Slider de Tono (Rainbow Hue), visualización HEX/RGB,
 * indicador de contraste, paleta de recientes y botones de acción.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomColorPickerDialog(
    initialColor: Color,
    onColorSelected: (Color) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    recentColors: List<String> = emptyList()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val density = LocalDensity.current

    // Descomponer el color inicial en HSV
    val initialHsv = remember(initialColor) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(initialColor.toArgb(), hsv)
        hsv
    }

    var hue by remember(initialColor) { mutableFloatStateOf(if (initialHsv[0] == 0f && initialHsv[1] == 0f) 217f else initialHsv[0]) }
    var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv[1].coerceIn(0f, 1f)) }
    var value by remember(initialColor) { mutableFloatStateOf(initialHsv[2].coerceIn(0f, 1f)) }

    val currentColor = remember(hue, saturation, value) {
        Color.hsv(hue, saturation, value)
    }

    val argb = currentColor.toArgb()
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    val hexString = String.format("#%02X%02X%02X", r, g, b)

    // Cálculo de contraste inteligente WCAG respecto al tema actual
    val surfaceColor = NfcTheme.colors.surfaceCard
    val isDarkThemeSurface = AccentContrastUtils.relativeLuminance(NfcTheme.colors.canvasDark) < 0.5f
    val surfaceContrast = AccentContrastUtils.contrastRatio(currentColor, surfaceColor)
    val goodContrast = surfaceContrast >= 2.2f
    val onCurrentColor = AccentContrastUtils.pickContrastingOnColor(currentColor)

    var satValBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var hueSliderSize by remember { mutableStateOf(IntSize.Zero) }

    val parentConfig = LocalConfiguration.current
    val parentContext = LocalContext.current

    NfcModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = modifier.statusBarsPadding()
    ) {
        CompositionLocalProvider(
            LocalConfiguration provides parentConfig,
            LocalContext provides parentContext
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // 1. Encabezado con Título y Botón Restablecer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.custom_color_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = NfcTheme.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp
                )

                Text(
                    text = stringResource(R.string.custom_color_reset),
                    style = MaterialTheme.typography.labelLarge,
                    color = NfcTheme.colors.accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            hue = 217f
                            saturation = 0.76f
                            value = 0.96f
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            // 2. Caja 2D de Saturación y Valor (Gradiente 2D)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .onSizeChanged { satValBoxSize = it }
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.White, Color.hsv(hue, 1f, 1f))
                        )
                    )
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black)
                        )
                    )
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val w = satValBoxSize.width.toFloat()
                            val h = satValBoxSize.height.toFloat()
                            if (w > 0f && h > 0f) {
                                saturation = (offset.x / w).coerceIn(0f, 1f)
                                value = (1f - (offset.y / h)).coerceIn(0f, 1f)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val w = satValBoxSize.width.toFloat()
                            val h = satValBoxSize.height.toFloat()
                            if (w > 0f && h > 0f) {
                                saturation = (change.position.x / w).coerceIn(0f, 1f)
                                value = (1f - (change.position.y / h)).coerceIn(0f, 1f)
                            }
                        }
                    }
            ) {
                // Selector circular 2D
                if (satValBoxSize.width > 0 && satValBoxSize.height > 0) {
                    val thumbRadiusPx = with(density) { 12.dp.toPx() }
                    val maxXPx = (satValBoxSize.width - 2 * thumbRadiusPx).coerceAtLeast(0f)
                    val maxYPx = (satValBoxSize.height - 2 * thumbRadiusPx).coerceAtLeast(0f)

                    val offsetX = ((saturation * satValBoxSize.width) - thumbRadiusPx).coerceIn(0f, maxXPx)
                    val offsetY = (((1f - value) * satValBoxSize.height) - thumbRadiusPx).coerceIn(0f, maxYPx)

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX.toInt(), offsetY.toInt()) }
                            .size(24.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, Color.White, CircleShape)
                            .background(currentColor)
                    )
                }
            }

            // 3. Slider de Tono (Rainbow Hue)
            val rainbowColors = remember {
                listOf(
                    Color.Red,
                    Color(0xFFFF7F00),
                    Color.Yellow,
                    Color.Green,
                    Color.Cyan,
                    Color.Blue,
                    Color(0xFF8B00FF),
                    Color.Magenta,
                    Color.Red
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .clip(RoundedCornerShape(9999.dp))
                    .onSizeChanged { hueSliderSize = it }
                    .background(Brush.horizontalGradient(rainbowColors))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val w = hueSliderSize.width.toFloat()
                            if (w > 0f) {
                                hue = (offset.x / w * 360f).coerceIn(0f, 360f)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val w = hueSliderSize.width.toFloat()
                            if (w > 0f) {
                                hue = (change.position.x / w * 360f).coerceIn(0f, 360f)
                            }
                        }
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                if (hueSliderSize.width > 0) {
                    val thumbRadiusPx = with(density) { 11.dp.toPx() }
                    val maxXPx = (hueSliderSize.width - 2 * thumbRadiusPx).coerceAtLeast(0f)
                    val offsetX = ((hue / 360f * hueSliderSize.width) - thumbRadiusPx).coerceIn(0f, maxXPx)

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX.toInt(), 0) }
                            .size(22.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color.White, CircleShape)
                            .background(Color.hsv(hue, 1f, 1f))
                    )
                }
            }

            // 4. Valores: Muestra, HEX y RGB
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Muestra
                val sampleLowContrast = AccentContrastUtils.contrastRatio(currentColor, surfaceColor) < 1.8f
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = stringResource(R.string.custom_color_sample), style = MaterialTheme.typography.labelSmall, color = NfcTheme.colors.textMuted)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(currentColor)
                            .border(
                                width = 1.2.dp,
                                color = if (sampleLowContrast) NfcTheme.colors.textMuted.copy(alpha = 0.6f) else NfcTheme.colors.outlineGhost,
                                shape = RoundedCornerShape(8.dp)
                            )
                    )
                }

                // Campo HEX
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "HEX", style = MaterialTheme.typography.labelSmall, color = NfcTheme.colors.textMuted)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(NfcTheme.colors.surfaceElevated)
                            .border(1.dp, NfcTheme.colors.outlineGhost, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(text = hexString, style = MonoSmall, color = NfcTheme.colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Campo RGB
                Column(modifier = Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "RGB", style = MaterialTheme.typography.labelSmall, color = NfcTheme.colors.textMuted)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(NfcTheme.colors.surfaceElevated)
                            .border(1.dp, NfcTheme.colors.outlineGhost, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(text = "$r , $g , $b", style = MonoSmall, color = NfcTheme.colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // 5. Muestra de Botón, Switch y Contraste
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(NfcTheme.colors.surfaceElevated.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val sampleLowContrast = AccentContrastUtils.contrastRatio(currentColor, surfaceColor) < 1.8f
                    val chipBorderColor = if (sampleLowContrast) NfcTheme.colors.textMuted.copy(alpha = 0.55f) else currentColor
                    val chipIconColor = if (sampleLowContrast) NfcTheme.colors.textMuted else currentColor
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(currentColor)
                            .then(
                                if (sampleLowContrast) {
                                    Modifier.border(
                                        1.dp,
                                        NfcTheme.colors.textMuted.copy(alpha = 0.55f),
                                        RoundedCornerShape(6.dp)
                                    )
                                } else Modifier
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = stringResource(R.string.custom_color_button_sample), color = onCurrentColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Switch(
                        checked = true,
                        onCheckedChange = {},
                        modifier = Modifier.size(width = 38.dp, height = 24.dp),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = onCurrentColor,
                            checkedTrackColor = currentColor,
                            checkedBorderColor = if (sampleLowContrast) NfcTheme.colors.textMuted.copy(alpha = 0.55f) else Color.Transparent
                        )
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .background(currentColor.copy(alpha = 0.15f))
                            .border(1.dp, chipBorderColor, RoundedCornerShape(9999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Nfc,
                            contentDescription = null,
                            tint = chipIconColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (goodContrast) NfcTheme.colors.ledGreen else NfcTheme.colors.amberPause)
                    )
                    Text(
                        text = if (goodContrast) stringResource(R.string.custom_color_good_contrast) else stringResource(R.string.custom_color_low_contrast),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (goodContrast) NfcTheme.colors.ledGreen else NfcTheme.colors.amberPause,
                        fontSize = 11.5.sp
                    )
                    if (!goodContrast) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9999.dp))
                                .background(NfcTheme.colors.amberPauseSoft)
                                .border(1.dp, NfcTheme.colors.amberPause.copy(alpha = 0.55f), RoundedCornerShape(9999.dp))
                                .clickable {
                                    val fixed = AccentContrastUtils.resolveAccessibleAccent(
                                        rawAccent = currentColor,
                                        darkTheme = isDarkThemeSurface,
                                        surfaceColor = surfaceColor,
                                        minContrast = 100f,
                                        targetContrast = 4.2f
                                    )
                                    val hsv = FloatArray(3)
                                    android.graphics.Color.colorToHSV(fixed.toArgb(), hsv)
                                    hue = if (hsv[1] <= 0.001f) hue else hsv[0]
                                    saturation = hsv[1]
                                    value = hsv[2]
                                }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.custom_color_fix_contrast),
                                color = NfcTheme.colors.amberPause,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 6. Recientes
            val displayedRecents = remember(recentColors) {
                if (recentColors.isNotEmpty()) {
                    recentColors.mapNotNull { hex ->
                        try {
                            Color(android.graphics.Color.parseColor(hex))
                        } catch (_: Exception) {
                            null
                        }
                    }
                } else {
                    RecentPresets
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = stringResource(R.string.custom_color_recent), style = MaterialTheme.typography.labelSmall, color = NfcTheme.colors.textMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    displayedRecents.forEach { preset ->
                        val isPresetSelected = currentColor.toArgb() == preset.toArgb()
                        val presetLowContrast = AccentContrastUtils.contrastRatio(preset, surfaceColor) < 1.8f
                        val recentBorderColor = when {
                            isPresetSelected -> NfcTheme.colors.textPrimary
                            presetLowContrast -> NfcTheme.colors.textMuted.copy(alpha = 0.65f)
                            else -> NfcTheme.colors.outlineGhost
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(preset)
                                .border(
                                    width = if (isPresetSelected) 2.2.dp else 1.2.dp,
                                    color = recentBorderColor,
                                    shape = CircleShape
                                )
                                .clickable {
                                    val hsv = FloatArray(3)
                                    android.graphics.Color.colorToHSV(preset.toArgb(), hsv)
                                    hue = hsv[0]
                                    saturation = hsv[1]
                                    value = hsv[2]
                                }
                        )
                    }
                }
            }

            // 7. Botones de Acción
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onDismissRequest,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.surfaceElevated,
                        contentColor = NfcTheme.colors.textPrimary
                    )
                ) {
                    Text(text = stringResource(R.string.action_cancel), fontWeight = FontWeight.Medium, fontSize = 15.sp)
                }

                val applyLowContrast = AccentContrastUtils.contrastRatio(NfcTheme.colors.accent, surfaceColor) < 1.8f
                Button(
                    onClick = {
                        onColorSelected(currentColor)
                        onDismissRequest()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = if (applyLowContrast) BorderStroke(1.dp, NfcTheme.colors.outlineGhost) else null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.accent,
                        contentColor = NfcTheme.colors.onAccent
                    )
                ) {
                    Text(text = stringResource(R.string.custom_color_apply), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
        }
        }
    }
}
