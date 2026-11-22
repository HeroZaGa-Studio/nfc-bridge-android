package com.nfcbridge.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.ElectricBlue
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.OutlineGhost
import com.nfcbridge.ui.theme.SurfaceCard
import com.nfcbridge.ui.theme.TextMuted
import com.nfcbridge.ui.theme.TextPrimary

private val ColorPresets = listOf(
    Color(0xFF3B82F6), // Electric Blue (Default)
    Color(0xFF06B6D4), // Cyan
    Color(0xFF10B981), // Emerald
    Color(0xFFA855F7), // Purple
    Color(0xFFF59E0B), // Amber
    Color(0xFFF43F5E), // Rose
    Color(0xFF6366F1)  // Indigo
)

/**
 * Diálogo modal para selección de color de acento personalizado de Google Stitch.
 */
@Composable
fun CustomColorPickerDialog(
    initialColor: Color,
    onColorSelected: (Color) -> Unit,
    onDismissRequest: () -> Unit
) {
    var selectedColor by remember { mutableStateOf(initialColor) }
    var hexInput by remember {
        mutableStateOf(
            "%06X".format(initialColor.value.toLong() and 0xFFFFFF)
        )
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = SurfaceCard,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = stringResource(R.string.color_picker_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Vista previa circular del color
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(selectedColor)
                            .border(2.dp, OutlineGhost, CircleShape)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Presets populares de Stitch
                Text(
                    text = "Paleta Recomendada",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(ColorPresets) { presetColor ->
                        val isCurrent = presetColor == selectedColor
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(presetColor)
                                .border(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = if (isCurrent) TextPrimary else OutlineGhost,
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedColor = presetColor
                                    hexInput = "%06X".format(presetColor.value.toLong() and 0xFFFFFF)
                                }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Campo Hexadecimal
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { input ->
                        val filtered = input.take(6).filter { it.isLetterOrDigit() }.uppercase()
                        hexInput = filtered
                        if (filtered.length == 6) {
                            try {
                                val colorInt = filtered.toLong(16)
                                selectedColor = Color(0xFF000000 or colorInt)
                            } catch (_: Exception) {}
                        }
                    },
                    label = { Text(text = "Código Hexadecimal") },
                    prefix = { Text(text = "#", style = MonoSmall, color = TextMuted) },
                    textStyle = MonoSmall,
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = NfcTheme.colors.accent,
                        unfocusedBorderColor = OutlineGhost
                    ),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onColorSelected(selectedColor)
                    onDismissRequest()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NfcTheme.colors.accent,
                    contentColor = NfcTheme.colors.onAccent
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(text = stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(R.string.action_cancel), color = TextMuted)
            }
        }
    )
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun CustomColorPickerDialogPreview() {
    com.nfcbridge.ui.theme.NfcBridgeTheme {
        CustomColorPickerDialog(
            initialColor = ElectricBlue,
            onColorSelected = {},
            onDismissRequest = {}
        )
    }
}
