package com.nfcbridge.toolsapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.viewmodel.ToolsUiState
import com.nfcbridge.tools.viewmodel.WriteMode
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Tools Tab 2 ("Escribir"): NDEF record composer (Text, URL, Wi-Fi, Android App)
 * and NTAG215 540-byte `.bin` image writer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsWriteTab(
    toolsState: ToolsUiState,
    onAddText: (text: String, lang: String) -> Unit,
    onAddUri: (uri: String) -> Unit,
    onAddWifi: (ssid: String, password: String) -> Unit,
    onAddApp: (pkg: String) -> Unit,
    onRemoveRecord: (Int) -> Unit,
    onClearRecords: () -> Unit,
    onArmWriteNdef: () -> Unit,
    onRequestImportBin: () -> Unit,
    onArmWriteBin: () -> Unit,
    onCancelArmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors
    var recordKind by remember { mutableIntStateOf(0) } // 0=Text, 1=URL, 2=WiFi, 3=App
    var textValue by remember { mutableStateOf("") }
    var langCode by remember { mutableStateOf("es") }
    var urlValue by remember { mutableStateOf("https://") }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPass by remember { mutableStateOf("") }
    var appPkg by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (toolsState.writeMode != WriteMode.IDLE) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.accentSoft,
                    border = BorderStroke(1.5.dp, ext.accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Nfc,
                                contentDescription = "Modo escritura activo",
                                tint = ext.accent,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = when (toolsState.writeMode) {
                                        WriteMode.ARMED_NDEF -> "Acercar etiqueta para escribir NDEF"
                                        WriteMode.ARMED_NTAG215_BIN -> "Acercar NTAG215 para escribir .bin"
                                        WriteMode.ARMED_ERASE -> "Acercar etiqueta para borrar"
                                        WriteMode.IDLE -> ""
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.onAccentSoft
                                )
                                Text(
                                    text = "Mantén el chip quieto sobre la antena trasera",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.onAccentSoft.copy(alpha = 0.8f)
                                )
                            }
                        }
                        IconButton(
                            onClick = onCancelArmed,
                            modifier = Modifier.testTag("write_cancel_armed_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancelar escritura",
                                tint = ext.onAccentSoft
                            )
                        }
                    }
                }
            }
        }

        // NDEF Builder Card
        item {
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
                    Text(
                        text = "CONSTRUCTOR DE REGISTROS NDEF",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textMuted
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Texto", "URL / URI", "Wi-Fi", "App (AAR)").forEachIndexed { idx, label ->
                            FilterChip(
                                selected = recordKind == idx,
                                onClick = { recordKind = idx },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.accentSoft,
                                    selectedLabelColor = ext.onAccentSoft
                                ),
                                modifier = Modifier.testTag("write_kind_chip_$idx")
                            )
                        }
                    }

                    when (recordKind) {
                        0 -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = textValue,
                                    onValueChange = { textValue = it },
                                    label = { Text("Contenido de texto") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("write_text_input")
                                )
                                OutlinedTextField(
                                    value = langCode,
                                    onValueChange = { langCode = it.take(5) },
                                    label = { Text("Idioma") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(0.35f)
                                        .testTag("write_lang_input")
                                )
                            }
                        }

                        1 -> {
                            OutlinedTextField(
                                value = urlValue,
                                onValueChange = { urlValue = it },
                                label = { Text("URL / URI (https://, tel:, mailto:)") },
                                singleLine = true,
                                textStyle = NfcMonoTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("write_url_input")
                            )
                        }

                        2 -> {
                            OutlinedTextField(
                                value = wifiSsid,
                                onValueChange = { wifiSsid = it },
                                label = { Text("Nombre de red (SSID)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("write_wifi_ssid_input")
                            )
                            OutlinedTextField(
                                value = wifiPass,
                                onValueChange = { wifiPass = it },
                                label = { Text("Contraseña WPA2") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("write_wifi_pass_input")
                            )
                        }

                        3 -> {
                            OutlinedTextField(
                                value = appPkg,
                                onValueChange = { appPkg = it.trim() },
                                label = { Text("Package Name (ej. com.nfcbridge.lite)") },
                                singleLine = true,
                                textStyle = NfcMonoTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("write_app_pkg_input")
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            when (recordKind) {
                                0 -> {
                                    onAddText(textValue, langCode)
                                    textValue = ""
                                }

                                1 -> {
                                    onAddUri(urlValue)
                                    urlValue = "https://"
                                }

                                2 -> {
                                    onAddWifi(wifiSsid, wifiPass)
                                    wifiSsid = ""
                                    wifiPass = ""
                                }

                                3 -> {
                                    onAddApp(appPkg)
                                    appPkg = ""
                                }
                            }
                        },
                        border = BorderStroke(1.dp, ext.accentBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("write_add_record_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = ext.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("  Agregar a la cola de escritura", color = ext.onAccentSoft)
                    }
                }
            }
        }

        // Pending NDEF Records Queue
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "COLA NDEF (${toolsState.pendingWriteRecordDescriptions.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textMuted
                        )
                        if (toolsState.pendingWriteRecordDescriptions.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onClearRecords,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("write_clear_queue_button")
                            ) {
                                Text("Limpiar", style = MaterialTheme.typography.labelSmall, color = ext.textMuted)
                            }
                        }
                    }

                    if (toolsState.pendingWriteRecordDescriptions.isEmpty()) {
                        Text(
                            text = "Aún no hay registros preparados para escribir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textMuted
                        )
                    } else {
                        toolsState.pendingWriteRecordDescriptions.forEachIndexed { idx, desc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.surfaceElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onRemoveRecord(idx) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Quitar registro",
                                            tint = ext.redDisconnect,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onArmWriteNdef,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.accent,
                                contentColor = ext.onAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("write_arm_ndef_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("  Escribir en etiqueta NFC", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // NTAG215 .bin Writer Card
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
                        text = "GRABADOR NTAG215 (.BIN 540 BYTES)",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textMuted
                    )
                    Text(
                        text = toolsState.loadedBinName?.let {
                            "Archivo cargado: $it (${toolsState.loadedBinForWrite?.size ?: 0} B)"
                        } ?: "Carga un volcado .bin (páginas 4 a 129) desde almacenamiento del dispositivo.",
                        style = if (toolsState.loadedBinName != null) NfcMonoTextStyle else MaterialTheme.typography.bodySmall,
                        color = if (toolsState.loadedBinName != null) ext.ledGreen else ext.textMuted
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onRequestImportBin,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("write_import_bin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileOpen,
                                contentDescription = null,
                                tint = ext.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("  Importar .bin", color = MaterialTheme.colorScheme.onSurface)
                        }

                        Button(
                            onClick = onArmWriteBin,
                            enabled = toolsState.loadedBinForWrite != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.accentSoft,
                                contentColor = ext.onAccentSoft
                            ),
                            border = BorderStroke(1.dp, ext.accentBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("write_flash_bin_button")
                        ) {
                            Text("Grabar chip")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
