package com.nfcbridge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Panel inferior (BottomSheet) para editar el nombre de este dispositivo móvil.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceNameBottomSheet(
    initialName: String,
    onSaveName: (String) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val parentConfig = LocalConfiguration.current
    val parentContext = LocalContext.current
    var currentName by remember(initialName) { mutableStateOf(initialName) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.canvasDark,
        tonalElevation = 0.dp,
        modifier = modifier
    ) {
        CompositionLocalProvider(
            LocalConfiguration provides parentConfig,
            LocalContext provides parentContext
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Encabezado
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_device_name_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = stringResource(R.string.dialog_device_name_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = NfcTheme.colors.textMuted,
                            fontSize = 14.sp
                        )
                    }
                    TextButton(
                        onClick = {
                            onSaveName("")
                            onDismissRequest()
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.custom_color_reset),
                            color = NfcTheme.colors.accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Campo de texto para el nombre
                OutlinedTextField(
                    value = currentName,
                    onValueChange = { currentName = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.dialog_device_name_hint),
                            color = NfcTheme.colors.textMuted
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = NfcTheme.colors.surfaceCard,
                        unfocusedContainerColor = NfcTheme.colors.surfaceCard,
                        focusedTextColor = NfcTheme.colors.textPrimary,
                        unfocusedTextColor = NfcTheme.colors.textPrimary,
                        focusedBorderColor = NfcTheme.colors.accent,
                        unfocusedBorderColor = NfcTheme.colors.outlineGhost,
                        cursorColor = NfcTheme.colors.accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Botones de acción
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismissRequest,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = NfcTheme.colors.textMuted
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp
                        )
                    }

                    Button(
                        onClick = {
                            if (currentName.isNotBlank()) {
                                onSaveName(currentName.trim())
                            }
                            onDismissRequest()
                        },
                        enabled = currentName.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NfcTheme.colors.accent,
                            contentColor = NfcTheme.colors.onAccent,
                            disabledContainerColor = NfcTheme.colors.surfaceElevated,
                            disabledContentColor = NfcTheme.colors.textMuted
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_save),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}
