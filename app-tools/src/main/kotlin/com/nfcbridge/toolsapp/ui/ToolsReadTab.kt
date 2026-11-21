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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.viewmodel.ToolsUiState
import com.nfcbridge.ui.theme.NfcMonoMediumStyle
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Tools Tab 1 ("Leer"): Live NFC Tag inspector displaying UID, technologies,
 * parsed NDEF records, and full 135-page NTAG215 hex + ASCII memory viewer with `.bin` export.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsReadTab(
    toolsState: ToolsUiState,
    isBridgeMasterEnabled: Boolean,
    onDisableBridgeForLocalRead: () -> Unit,
    onReadTagNow: () -> Unit,
    onRequestExportBin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isBridgeMasterEnabled) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.amberPauseSoft,
                    border = BorderStroke(1.dp, ext.amberPause),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Puente PC activo",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.onAmberPauseSoft
                            )
                            Text(
                                text = "Pausa el puente maestro para leer chips localmente sin enviarlos a Windows.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.onAmberPauseSoft.copy(alpha = 0.85f)
                            )
                        }
                        OutlinedButton(
                            onClick = onDisableBridgeForLocalRead,
                            border = BorderStroke(1.dp, ext.amberPause),
                            modifier = Modifier.testTag("read_pause_bridge_button")
                        ) {
                            Text("Usar local", color = ext.onAmberPauseSoft)
                        }
                    }
                }
            }
        }

        // Action bar
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onReadTagNow,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.accent,
                        contentColor = ext.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("read_scan_now_button")
                ) {
                    if (toolsState.isReadingChip) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = ext.onAccent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text("  Leer etiqueta", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onRequestExportBin,
                    enabled = toolsState.lastNtagDump != null,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("read_export_bin_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = if (toolsState.lastNtagDump != null) ext.accent else ext.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "  Exportar .bin",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (toolsState.lastNtagDump != null) MaterialTheme.colorScheme.onSurface else ext.textMuted
                    )
                }
            }
        }

        // Tag Summary Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.surfaceCard,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (toolsState.lastReadUid == null && toolsState.lastNtagDump == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contactless,
                            contentDescription = "Esperando etiqueta NFC",
                            tint = ext.accent,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "Acerca una etiqueta NFC",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Soporta NDEF (Texto, URL, Wi-Fi, vCard) y volcado completo de 540 bytes NTAG215 (páginas 0 a 134).",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textMuted
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "INFORMACIÓN DEL CHIP",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textMuted
                        )
                        Text(
                            text = "UID: ${toolsState.lastReadUid ?: toolsState.lastNtagDump?.uidHex}",
                            style = NfcMonoMediumStyle,
                            color = ext.ledGreen
                        )
                        toolsState.lastNtagDump?.let { dump ->
                            Text(
                                text = "${dump.chipLabel} • CC: ${dump.capabilityContainerHex} • Lock: ${dump.staticLockHex}",
                                style = NfcMonoTextStyle,
                                color = ext.textMuted
                            )
                        }
                        if (toolsState.lastReadTechs.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                toolsState.lastReadTechs.forEach { tech ->
                                    Surface(
                                        shape = CircleShape,
                                        color = ext.accentSoft,
                                        border = BorderStroke(1.dp, ext.accentBorder.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = tech,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.onAccentSoft,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Parsed NDEF records
        val ndef = toolsState.lastNdefResult
        if (ndef != null) {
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
                                text = "REGISTROS NDEF (${ndef.records.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textMuted
                            )
                            Text(
                                text = "${ndef.usedByteSize} / ${ndef.maxByteSize} B",
                                style = NfcMonoTextStyle,
                                color = ext.accent
                            )
                        }

                        if (ndef.records.isEmpty()) {
                            Text(
                                text = "Etiqueta NDEF vacía (${if (ndef.isWritable) "Escribible" else "Solo lectura"})",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textMuted
                            )
                        } else {
                            ndef.records.forEachIndexed { idx, record ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.surfaceElevated,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "#${idx + 1} • ${record.typeLabel} (${record.rawBytesSize} B)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ext.accent
                                        )
                                        Text(
                                            text = record.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // NTAG215 Hex Memory Inspector (Pages 0..134)
        val dump = toolsState.lastNtagDump
        if (dump != null) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = "Memoria Hex",
                        tint = ext.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "MEMORIA RAW HEX (${dump.totalPages} PÁGINAS • ${dump.rawBytes.size} B)",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textMuted
                    )
                }
            }

            items(dump.totalPages) { page ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (page in 4..129) ext.surfaceCard else ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "P%03d".format(page),
                            style = NfcMonoTextStyle,
                            color = ext.accent
                        )
                        Text(
                            text = dump.formatPageHex(page),
                            style = NfcMonoMediumStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = dump.formatPageAscii(page),
                            style = NfcMonoTextStyle,
                            color = ext.ledGreen
                        )
                        Text(
                            text = dump.pageRegionLabel(page),
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
