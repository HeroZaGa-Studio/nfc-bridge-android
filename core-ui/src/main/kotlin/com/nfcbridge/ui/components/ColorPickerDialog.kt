package com.nfcbridge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.NfcColors
import com.nfcbridge.ui.theme.NfcMonoMediumStyle
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Interactive hexadecimal accent color picker dialog matching the Stitch palette customization flow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onColorSelected: (Color) -> Unit,
    onResetDefault: () -> Unit
) {
    val ext = NfcTheme.colors
    var red by remember(initialColor) { mutableFloatStateOf(initialColor.red) }
    var green by remember(initialColor) { mutableFloatStateOf(initialColor.green) }
    var blue by remember(initialColor) { mutableFloatStateOf(initialColor.blue) }

    val currentColor = Color(red = red, green = green, blue = blue, alpha = 1f)
    var hexInput by remember(initialColor) {
        mutableStateOf(colorToHex(initialColor))
    }
    var hexError by remember { mutableStateOf(false) }

    fun applyColor(color: Color) {
        red = color.red
        green = color.green
        blue = color.blue
        hexInput = colorToHex(color)
        hexError = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceCard,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = ext.textMuted,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Color de acento personalizado",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Live preview bar
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = currentColor,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = colorToHex(currentColor),
                            style = NfcMonoMediumStyle,
                            color = if (luminanceOf(currentColor) > 0.55f) Color.Black else Color.White
                        )
                    }
                }

                // Curated Stitch swatches
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NfcColors.AccentPresets.forEach { swatch ->
                        val selected = colorToHex(swatch) == colorToHex(currentColor)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else ext.cardBorder,
                                    shape = CircleShape
                                )
                                .clickable { applyColor(swatch) }
                                .testTag("color_swatch_${colorToHex(swatch).removePrefix("#")}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Color seleccionado",
                                    tint = if (luminanceOf(swatch) > 0.55f) Color.Black else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Hex input
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val cleaned = raw.uppercase().take(7)
                        hexInput = cleaned
                        val parsed = parseHexColor(cleaned)
                        if (parsed != null) {
                            red = parsed.red
                            green = parsed.green
                            blue = parsed.blue
                            hexError = false
                        } else {
                            hexError = cleaned.length >= 6
                        }
                    },
                    label = { Text("Código Hex (#RRGGBB)") },
                    singleLine = true,
                    isError = hexError,
                    textStyle = NfcMonoMediumStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("color_hex_input")
                )

                // RGB fine-tune sliders
                ChannelSlider(
                    label = "R",
                    value = red,
                    trackColor = Color(0xFFEF4444),
                    onValueChange = {
                        red = it
                        hexInput = colorToHex(Color(it, green, blue, 1f))
                        hexError = false
                    }
                )
                ChannelSlider(
                    label = "G",
                    value = green,
                    trackColor = Color(0xFF22C55E),
                    onValueChange = {
                        green = it
                        hexInput = colorToHex(Color(red, it, blue, 1f))
                        hexError = false
                    }
                )
                ChannelSlider(
                    label = "B",
                    value = blue,
                    trackColor = Color(0xFF3B82F6),
                    onValueChange = {
                        blue = it
                        hexInput = colorToHex(Color(red, green, it, 1f))
                        hexError = false
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onColorSelected(currentColor) },
                colors = ButtonDefaults.buttonColors(containerColor = currentColor),
                modifier = Modifier.testTag("color_picker_apply_button")
            ) {
                Text(
                    text = "Aplicar",
                    color = if (luminanceOf(currentColor) > 0.55f) Color.Black else Color.White
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onResetDefault,
                    modifier = Modifier.testTag("color_picker_reset_button")
                ) {
                    Text("Restablecer", color = ext.textMuted)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("color_picker_cancel_button")
                ) {
                    Text("Cancelar", color = ext.textMuted)
                }
            }
        }
    )
}

@Composable
private fun ChannelSlider(
    label: String,
    value: Float,
    trackColor: Color,
    onValueChange: (Float) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = NfcMonoMediumStyle,
            color = trackColor,
            modifier = Modifier.size(width = 18.dp, height = 20.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = trackColor,
                activeTrackColor = trackColor
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = (value * 255).toInt().toString().padStart(3, ' '),
            style = NfcMonoMediumStyle,
            color = NfcTheme.colors.textMuted
        )
    }
}

fun colorToHex(color: Color): String {
    val rgb = color.toArgb() and 0xFFFFFF
    return "#%06X".format(rgb)
}

private fun parseHexColor(hex: String): Color? {
    val normalized = hex.trim().removePrefix("#")
    if (normalized.length != 6) return null
    val parsed = normalized.toLongOrNull(16) ?: return null
    return Color((0xFF000000L or parsed).toInt())
}

private fun luminanceOf(color: Color): Float =
    0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
