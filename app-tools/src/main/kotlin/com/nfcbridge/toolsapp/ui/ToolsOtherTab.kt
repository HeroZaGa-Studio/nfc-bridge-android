package com.nfcbridge.toolsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.viewmodel.SavedBinDump
import com.nfcbridge.tools.viewmodel.ToolsUiState
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Tools Tab 3 ("Otro"): Host Card Emulation (ISO/IEC 7816-4 Type 4 NDEF HCE),
 * Tag Erase/Format utility, and Local `.bin` Dump Library.
 */
@Composable
fun ToolsOtherTab(
    toolsState: ToolsUiState,
    onUpdateHce: (enabled: Boolean, payload: String) -> Unit,
    onArmEraseTag: () -> Unit,
    onLoadSavedDump: (SavedBinDump) -> Unit,
    onDeleteSavedDump: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors
    var hceDraft by remember(toolsState.hcePayload) { mutableStateOf(toolsState.hcePayload) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // HCE Card Emulation section
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.surfaceCard,
                border = BorderStroke(
                    1.dp,
                    if (toolsState.isHceEnabled) ext.ledGreen else ext.cardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreditCard,
                                contentDescription = "Emulación HCE",
                                tint = if (toolsState.isHceEnabled) ext.ledGreen else ext.accent
                            )
                            Column {
                                Text(
                                    text = "Emulación HCE (ISO 7816-4)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "AID: D2760000850101 • Lecturas: ${toolsState.hceHits}",
                                    style = NfcMonoTextStyle,
                                    color = ext.textMuted
                                )
                            }
                        }
                        Switch(
                            checked = toolsState.isHceEnabled,
                            onCheckedChange = { enabled -> onUpdateHce(enabled, hceDraft) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ext.onAccent,
                                checkedTrackColor = ext.ledGreen
                            ),
                            modifier = Modifier.testTag("other_hce_switch")
                        )
                    }

                    OutlinedTextField(
                        value = hceDraft,
                        onValueChange = { hceDraft = it },
                        label = { Text("Payload NDEF emulado (Texto o URL)") },
                        textStyle = NfcMonoTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("other_hce_payload_input")
                    )

                    Button(
                        onClick = { onUpdateHce(true, hceDraft) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.accentSoft,
                            contentColor = ext.onAccentSoft
                        ),
                        border = BorderStroke(1.dp, ext.accentBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("other_hce_apply_button")
                    ) {
                        Text("Aplicar payload HCE")
                    }
                }
            }
        }

        // Tag Erase / Maintenance section
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.surfaceCard,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "MANTENIMIENTO DE ETIQUETA",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textMuted
                    )
                    Text(
                        text = "Sobrescribe la etiqueta NFC con un registro NDEF vacío manteniendo la capacidad escribible.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted
                    )
                    OutlinedButton(
                        onClick = onArmEraseTag,
                        border = BorderStroke(1.dp, ext.redDisconnectBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.redDisconnect),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("other_erase_tag_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("  Formatear / Borrar etiqueta NFC")
                    }
                }
            }
        }

        // Local Saved .bin Dumps Library
        item {
            Text(
                text = "BIBLIOTECA LOCAL DE VOLCADOS .BIN (${toolsState.savedLocalDumps.size})",
                style = MaterialTheme.typography.labelMedium,
                color = ext.textMuted
            )
        }

        if (toolsState.savedLocalDumps.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceCard,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Los chips NTAG215 leídos en la pestaña Leer se guardan automáticamente aquí como volcados .bin listos para sincronizar o grabar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(toolsState.savedLocalDumps, key = { it.fileName }) { dump ->
                Surface(
                    onClick = { onLoadSavedDump(dump) },
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceCard,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saved_dump_${dump.fileName}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = "Volcado binario",
                                tint = ext.accent
                            )
                            Column {
                                Text(
                                    text = dump.fileName,
                                    style = NfcMonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${dump.sizeBytes} bytes • Toca para inspeccionar/cargar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textMuted
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteSavedDump(dump.fileName) }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Eliminar volcado",
                                tint = ext.redDisconnect
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
