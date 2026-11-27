package com.nfcbridge.tools.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.TagMemoryProtection
import com.nfcbridge.tools.model.TagScanResult
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ToolsReadScreen(
    controller: ToolsController,
    onEditRecordsInWriteTab: (List<NdefRecordSpec>) -> Unit
) {
    val context = LocalContext.current
    val isSyncEnabled by controller.isSyncModeEnabled.collectAsState()
    val isBridgePaused by controller.isBridgePaused.collectAsState()
    val lastScan by controller.lastScan.collectAsState()
    val history by controller.historyRepository.history.collectAsState()
    var selectedScanId by remember { mutableStateOf<String?>(null) }

    val displayedScan = remember(lastScan, history, selectedScanId) {
        selectedScanId?.let { id -> history.firstOrNull { it.id == id } } ?: lastScan ?: history.firstOrNull()
    }
    val showSyncWarning = isSyncEnabled && !isBridgePaused

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = showSyncWarning,
            enter = fadeIn(tween(220)) + expandVertically(tween(240)),
            exit = fadeOut(tween(180)) + shrinkVertically(tween(220))
        ) {
            Column {
                ToolsCard(borderColor = AmberPause.copy(alpha = 0.45f)) {
                    Text(
                        text = stringResource(R.string.tools_read_sync_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberPause
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        if (displayedScan == null && history.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                ToolsCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .background(NfcTheme.colors.accentSoft, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Nfc,
                                contentDescription = null,
                                tint = NfcTheme.colors.accent,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.tools_read_wait_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = NfcTheme.colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.tools_read_wait_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.textMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(top = 0.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (displayedScan == null) {
            item {
                ToolsCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .background(NfcTheme.colors.accentSoft, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Nfc,
                                contentDescription = null,
                                tint = NfcTheme.colors.accent,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.tools_read_wait_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = NfcTheme.colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.tools_read_wait_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.textMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            item {
                TagTechnicalCard(
                    scan = displayedScan,
                    onCopyUid = {
                        copyTextToClipboard(context, "UID", displayedScan.uidColonHex)
                    },
                    onCopyToWrite = {
                        val specs = displayedScan.ndefRecords.mapNotNull { it.editableSpec }
                        if (specs.isNotEmpty()) {
                            onEditRecordsInWriteTab(specs)
                        }
                    }
                )
            }

            val showNdefSection = displayedScan.maxNdefBytes > 0 ||
                displayedScan.totalUserBytes > 0 ||
                displayedScan.isNdefFormatted ||
                displayedScan.ndefRecords.isNotEmpty()
            if (showNdefSection) {
                item {
                    Text(
                        text = stringResource(R.string.tools_ndef_records_title, displayedScan.ndefRecords.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = NfcTheme.colors.textPrimary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            if (showNdefSection && displayedScan.ndefRecords.isEmpty()) {
                item {
                    ToolsCard {
                        Text(
                            text = stringResource(R.string.tools_ndef_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = NfcTheme.colors.textMuted
                        )
                    }
                }
            } else if (displayedScan.ndefRecords.isNotEmpty()) {
                items(displayedScan.ndefRecords, key = { "${displayedScan.id}_${it.index}" }) { rec ->
                    ToolsCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = NfcTheme.colors.accentSoft
                            ) {
                                Text(
                                    text = "#${rec.index + 1} • ${rec.typeLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NfcTheme.colors.accent,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "${rec.totalByteSize} B",
                                style = MonoSmall,
                                color = NfcTheme.colors.textMuted
                            )
                        }
                        Text(
                            text = rec.summary,
                            style = MaterialTheme.typography.titleSmall,
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        rec.detailLines.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = NfcTheme.colors.textMuted
                            )
                        }
                        if (rec.rawPayloadHex.isNotEmpty()) {
                            Text(
                                text = "HEX: ${rec.rawPayloadHex.chunked(2).joinToString(" ").take(96)}",
                                style = MonoSmall,
                                color = NfcTheme.colors.textMuted
                            )
                        }
                    }
                }
            }
        }

        // Historial reciente (oculto si aún está vacío)
        if (history.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = NfcTheme.colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.tools_read_history_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = NfcTheme.colors.textPrimary
                        )
                    }
                    Text(
                        text = stringResource(R.string.tools_read_clear_history),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = NfcTheme.colors.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                selectedScanId = null
                                controller.historyRepository.clear()
                            }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            items(history.take(25), key = { it.id }) { item ->
                val isSelected = displayedScan?.id == item.id
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) NfcTheme.colors.accentSoft else NfcTheme.colors.surfaceCard,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) NfcTheme.colors.accent.copy(alpha = 0.45f) else NfcTheme.colors.outlineGhost
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectedScanId = item.id }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.chipDisplayName} • ${item.uidColonHex}",
                                style = MaterialTheme.typography.labelLarge,
                                color = NfcTheme.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val firstSummary = item.ndefRecords.firstOrNull()?.summary ?: "Sin NDEF"
                            Text(
                                text = "${formatTime(item.timestampMs)} • $firstSummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = NfcTheme.colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { controller.historyRepository.removeScan(item.id) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = NfcTheme.colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
            }
        }
    }
}

@Composable
private fun TagTechnicalCard(
    scan: TagScanResult,
    onCopyUid: () -> Unit,
    onCopyToWrite: () -> Unit
) {
    val protectionLabel = when (scan.protection) {
        TagMemoryProtection.NONE -> "Sin bloqueo (Grabable)"
        TagMemoryProtection.PASSWORD_PROTECTED -> "Protegida por contraseña"
        TagMemoryProtection.READ_ONLY_LOCKED -> "Bloqueada permanente (Solo lectura)"
        TagMemoryProtection.PARTIAL_LOCKED -> "Bloqueo parcial de páginas"
        TagMemoryProtection.UNKNOWN -> if (scan.isWritable) "Grabable" else "Solo lectura"
    }
    val protectionColor = when (scan.protection) {
        TagMemoryProtection.NONE -> LedGreen
        TagMemoryProtection.PASSWORD_PROTECTED, TagMemoryProtection.PARTIAL_LOCKED -> AmberPause
        TagMemoryProtection.READ_ONLY_LOCKED -> RedDisconnect
        TagMemoryProtection.UNKNOWN -> NfcTheme.colors.textPrimary
    }

    val capMax = if (scan.maxNdefBytes > 0) scan.maxNdefBytes else scan.totalUserBytes
    val hasMemoryLayout = capMax > 0 || scan.isNdefFormatted
    val badgeText = if (hasMemoryLayout) {
        if (scan.isWritable) "RW" else "RO"
    } else if (scan.technologies.any { it.contains("IsoDep", ignoreCase = true) }) {
        "ISO-DEP"
    } else {
        "NFC"
    }
    val badgeColor = if (hasMemoryLayout) protectionColor else NfcTheme.colors.accent

    ToolsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = scan.chipDisplayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NfcTheme.colors.textPrimary
                )
                Text(
                    text = scan.uidColonHex,
                    style = MonoSmall,
                    color = NfcTheme.colors.accent
                )
            }
            Surface(
                shape = RoundedCornerShape(9999.dp),
                color = badgeColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (scan.tagStandardLabel.isNotBlank()) {
            ToolsKvRow(stringResource(ToolsR.string.tools_read_tag_type_label), scan.tagStandardLabel)
        }
        ToolsKvRow(stringResource(R.string.tools_tech_label), scan.technologies.joinToString(", "))
        if (scan.atqaHex.isNotEmpty() || scan.sakHex.isNotEmpty()) {
            ToolsKvRow(
                stringResource(R.string.tools_atqa_sak_label),
                "ATQA ${scan.atqaHex.ifBlank { "--" }} • SAK ${scan.sakHex.ifBlank { "--" }}",
                mono = true
            )
        }
        if (scan.historicalHex.isNotEmpty()) {
            val histLabel = if (scan.technologies.any { it.contains("IsoDep", ignoreCase = true) }) "ATS" else "Histórico"
            ToolsKvRow(histLabel, "0x${scan.historicalHex}", mono = true)
        }
        if (hasMemoryLayout) {
            val unitLabel = if (scan.pageSizeBytes == 16) "bloques" else "pág."
            ToolsKvRow(
                stringResource(R.string.tools_capacity_label),
                "${scan.usedNdefBytes} / $capMax B" + if (scan.totalPages > 0) " (${scan.totalPages} $unitLabel)" else ""
            )
            if (scan.memorySummary.isNotBlank()) {
                ToolsKvRow("Memoria", scan.memorySummary)
            }
            if (capMax > 0) {
                val pct = (scan.usedNdefBytes.toFloat() / capMax.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { pct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = NfcTheme.colors.accent,
                    trackColor = NfcTheme.colors.surfaceElevated,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
            }
            ToolsKvRow(stringResource(R.string.tools_protection_label), protectionLabel)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCopyUid,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "UID", maxLines = 1)
            }
            if (scan.ndefRecords.any { it.editableSpec != null }) {
                Button(
                    onClick = onCopyToWrite,
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.accent,
                        contentColor = NfcTheme.colors.onAccent
                    )
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.tools_read_copy_records_to_write),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, value: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cb.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "$label copiado: $value", Toast.LENGTH_SHORT).show()
}

private fun formatTime(ts: Long): String =
    SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault()).format(Date(ts))
