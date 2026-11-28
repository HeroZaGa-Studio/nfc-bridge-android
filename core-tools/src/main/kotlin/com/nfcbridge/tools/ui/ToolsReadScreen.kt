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
import androidx.compose.foundation.border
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
import androidx.compose.ui.res.painterResource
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
import com.nfcbridge.ui.settings.SmoothCollapseSlot
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ToolsReadEmptyCard(
    isNfcEnabled: Boolean,
    modifier: Modifier = Modifier,
    isNfcHardwareAvailable: Boolean = true
) {
    val isNfcReady = isNfcHardwareAvailable && isNfcEnabled
    val circleBgColor = when {
        !isNfcHardwareAvailable -> NfcTheme.colors.textMuted.copy(alpha = 0.14f)
        !isNfcEnabled -> RedDisconnect.copy(alpha = 0.14f)
        else -> NfcTheme.colors.accentSoft
    }
    val circleBorderColor = when {
        !isNfcHardwareAvailable -> NfcTheme.colors.textMuted.copy(alpha = 0.45f)
        !isNfcEnabled -> RedDisconnect.copy(alpha = 0.65f)
        else -> null
    }
    val statusTint = when {
        !isNfcHardwareAvailable -> NfcTheme.colors.textMuted
        !isNfcEnabled -> RedDisconnect
        else -> NfcTheme.colors.accent
    }
    ToolsCard(modifier = modifier) {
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
                    .background(circleBgColor, CircleShape)
                    .then(
                        if (circleBorderColor != null) {
                            Modifier.border(1.5.dp, circleBorderColor, CircleShape)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(
                        if (isNfcReady) R.drawable.ic_symbols_nfc else R.drawable.ic_symbols_nfc_off
                    ),
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = stringResource(
                    when {
                        !isNfcHardwareAvailable -> R.string.nfc_unsupported_title
                        !isNfcEnabled -> R.string.nfc_disabled_title
                        else -> R.string.tools_read_wait_title
                    }
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(
                    when {
                        !isNfcHardwareAvailable -> R.string.nfc_unsupported_desc
                        !isNfcEnabled -> R.string.bridge_nfc_disabled_hint
                        else -> R.string.tools_read_wait_desc
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (!isNfcHardwareAvailable || isNfcReady) NfcTheme.colors.textMuted else RedDisconnect,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ToolsReadScreen(
    controller: ToolsController,
    onEditRecordsInWriteTab: (List<NdefRecordSpec>) -> Unit,
    isNfcEnabled: Boolean = true,
    showEmptyCardInline: Boolean = true,
    isNfcHardwareAvailable: Boolean = true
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
    val isEmpty = displayedScan == null && history.isEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        if (isEmpty && showEmptyCardInline) {
            ToolsReadEmptyCard(
                isNfcEnabled = isNfcEnabled,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                isNfcHardwareAvailable = isNfcHardwareAvailable
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            SmoothCollapseSlot(visible = showSyncWarning) {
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

            if (!isEmpty) {
                val recentHistory = remember(history) { history.take(25) }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(top = 0.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (displayedScan == null) {
                    item {
                        ToolsReadEmptyCard(
                            isNfcEnabled = isNfcEnabled,
                            isNfcHardwareAvailable = isNfcHardwareAvailable
                        )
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
                items(
                    items = displayedScan.ndefRecords,
                    key = { "${displayedScan.id}_${it.index}" },
                    contentType = { "ndef_record_card" }
                ) { rec ->
                    val hexPreview = remember(rec.rawPayloadHex) {
                        if (rec.rawPayloadHex.isEmpty()) ""
                        else rec.rawPayloadHex.take(64).chunked(2).joinToString(" ").take(96)
                    }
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
                        if (hexPreview.isNotEmpty()) {
                            Text(
                                text = "HEX: $hexPreview",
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

            items(
                items = recentHistory,
                key = { it.id },
                contentType = { "history_item" }
            ) { item ->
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
                            val firstSummary = item.ndefRecords.firstOrNull()?.summary ?: stringResource(ToolsR.string.tools_read_no_ndef)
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
}

@Composable
private fun TagTechnicalCard(
    scan: TagScanResult,
    onCopyUid: () -> Unit,
    onCopyToWrite: () -> Unit
) {
    val protectionLabel = when (scan.protection) {
        TagMemoryProtection.NONE -> stringResource(ToolsR.string.tools_read_lock_none)
        TagMemoryProtection.PASSWORD_PROTECTED -> stringResource(ToolsR.string.tools_read_lock_pwd)
        TagMemoryProtection.READ_ONLY_LOCKED -> stringResource(ToolsR.string.tools_read_lock_perm)
        TagMemoryProtection.PARTIAL_LOCKED -> stringResource(ToolsR.string.tools_read_lock_partial)
        TagMemoryProtection.UNKNOWN -> stringResource(
            if (scan.isWritable) ToolsR.string.tools_read_writable else ToolsR.string.tools_read_readonly
        )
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
            val histLabel = if (scan.technologies.any { it.contains("IsoDep", ignoreCase = true) }) {
                "ATS"
            } else {
                stringResource(ToolsR.string.tools_read_historical)
            }
            ToolsKvRow(histLabel, "0x${scan.historicalHex}", mono = true)
        }
        if (hasMemoryLayout) {
            val unitLabel = stringResource(
                if (scan.pageSizeBytes == 16) ToolsR.string.tools_read_unit_blocks else ToolsR.string.tools_read_unit_pages
            )
            ToolsKvRow(
                stringResource(R.string.tools_capacity_label),
                "${scan.usedNdefBytes} / $capMax B" + if (scan.totalPages > 0) " (${scan.totalPages} $unitLabel)" else ""
            )
            if (scan.memorySummary.isNotBlank()) {
                ToolsKvRow(stringResource(ToolsR.string.tools_read_memory), scan.memorySummary)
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
    Toast.makeText(context, context.getString(ToolsR.string.tools_read_copied, label, value), Toast.LENGTH_SHORT).show()
}

private val readDateFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())
}

private fun formatTime(ts: Long): String =
    readDateFormatter.get()?.format(Date(ts)).orEmpty()
