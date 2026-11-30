package com.nfcbridge.tools.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.ToolsOperationMode
import com.nfcbridge.tools.hce.NfcBridgeHceRepository
import com.nfcbridge.tools.model.NdefRecordCategory
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.model.TagProfile
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.tools.storage.WriteProfilesRepository
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import java.util.UUID

private enum class WriteSubView {
    MAIN,
    ADD_RECORD,
    MORE_OPTIONS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsWriteScreen(
    controller: ToolsController,
    onSubViewHeaderChange: (title: String?, onBack: (() -> Unit)?) -> Unit = { _, _ -> },
    isTabActive: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by controller.writeRecords.collectAsState()
    val lastScan by controller.lastScan.collectAsState()
    val verifyAfterWrite by controller.verifyAfterWrite.collectAsState()
    val profiles by controller.profilesRepository.profiles.collectAsState()

    var subView by rememberSaveable { mutableStateOf(WriteSubView.MAIN) }
    var editingMeta by remember { mutableStateOf<RecordTypeMeta?>(null) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editingInitialFields by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val addRecordTitle = stringResource(ToolsR.string.tools_write_add_record)
    val moreOptionsTitle = stringResource(ToolsR.string.tools_write_more_options)

    LaunchedEffect(subView, addRecordTitle, moreOptionsTitle) {
        when (subView) {
            WriteSubView.ADD_RECORD -> onSubViewHeaderChange(addRecordTitle) { subView = WriteSubView.MAIN }
            WriteSubView.MORE_OPTIONS -> onSubViewHeaderChange(moreOptionsTitle) { subView = WriteSubView.MAIN }
            WriteSubView.MAIN -> onSubViewHeaderChange(null, null)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onSubViewHeaderChange(null, null) }
    }

    BackHandler(enabled = isTabActive && subView != WriteSubView.MAIN) {
        subView = WriteSubView.MAIN
    }

    var showSaveProfileDialog by remember { mutableStateOf(false) }
    var showProfilesDialog by remember { mutableStateOf(false) }
    var showClearRecordsDialog by remember { mutableStateOf(false) }

    val totalBytes = remember(records) { NdefCodec.calculateMessageByteSize(records) }
    val knownMaxBytes = lastScan?.let { if (it.maxNdefBytes > 0) it.maxNdefBytes else it.totalUserBytes } ?: 0
    val overCapacity = knownMaxBytes > 0 && totalBytes > knownMaxBytes

    val exportJsonLauncher = rememberJsonExportLauncher(
        exportContentProvider = { controller.profilesRepository.exportProfilesJson() },
        successToastMessage = context.getString(ToolsR.string.tools_write_profiles_exported),
        errorToastFormatter = { msg -> context.getString(ToolsR.string.tools_write_export_error, msg) }
    )

    val importJsonLauncher = rememberJsonImportLauncher(
        onJsonLoaded = { raw ->
            val imported = controller.profilesRepository.importProfilesJson(raw)
            context.getString(ToolsR.string.tools_write_profiles_imported, imported)
        },
        errorToastFormatter = { msg -> context.getString(ToolsR.string.tools_write_invalid_json, msg) }
    )

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                    val batches = WriteProfilesRepository.parseCsvToBatches(raw)
                    withContext(Dispatchers.Main) {
                        if (batches.isEmpty()) {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_write_csv_empty), Toast.LENGTH_SHORT).show()
                        } else {
                            controller.loadCsvBatches(batches)
                            Toast.makeText(context, context.getString(ToolsR.string.tools_write_csv_loaded, batches.size), Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_write_csv_error, e.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val listState = rememberLazyListState()
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }
    val latestRecords by rememberUpdatedState(records)

    AnimatedContent(
        targetState = subView,
        transitionSpec = {
            if (targetState != WriteSubView.MAIN) {
                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 8 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { -it / 8 })
            } else {
                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 8 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { it / 8 })
            }
        },
        label = "WriteSubViewTransition"
    ) { activeView ->
        when (activeView) {
            WriteSubView.ADD_RECORD -> {
                WriteAddRecordView(
                    onPickMeta = { meta ->
                        editingMeta = meta
                        editingIndex = null
                        editingInitialFields = meta.fields.associate { it.key to it.defaultValue }
                    }
                )
            }
            WriteSubView.MORE_OPTIONS -> {
                WriteMoreOptionsView(
                    profilesCount = profiles.size,
                    onClearList = {
                        if (records.isEmpty()) {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_write_list_already_empty), Toast.LENGTH_SHORT).show()
                        } else {
                            showClearRecordsDialog = true
                        }
                    },
                    onSaveProfile = {
                        if (records.isEmpty()) {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_write_list_empty), Toast.LENGTH_SHORT).show()
                        } else {
                            showSaveProfileDialog = true
                        }
                    },
                    onManageProfiles = { showProfilesDialog = true },
                    onExportProfiles = { exportJsonLauncher.launch("nfc-bridge-profiles.json") },
                    onImportProfiles = { importJsonLauncher.launch(arrayOf("application/json", "text/json")) },
                    onImportFromLastTag = {
                        val specs = lastScan?.ndefRecords?.mapNotNull { it.editableSpec }.orEmpty()
                        if (specs.isEmpty()) {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_write_no_last_ndef), Toast.LENGTH_SHORT).show()
                        } else {
                            controller.updateWriteRecords(specs)
                            subView = WriteSubView.MAIN
                        }
                    },
                    onImportCsv = {
                        importCsvLauncher.launch(
                            arrayOf(
                                "text/csv",
                                "text/comma-separated-values",
                                "application/csv",
                                "application/vnd.ms-excel"
                            )
                        )
                    },
                    onEmulateHce = {
                        if (records.isEmpty()) {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_write_add_before_hce), Toast.LENGTH_SHORT).show()
                        } else {
                            val bytes = NdefCodec.encodeMessageBytes(records)
                            val summary = records.joinToString(", ") { summarizeSpec(it) }
                            NfcBridgeHceRepository.startEmulation(bytes, summary)
                            subView = WriteSubView.MAIN
                        }
                    }
                )
            }
            WriteSubView.MAIN -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    HceActiveBannerCard()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 0.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Tarjetas superiores estilo Stitch (mÃ¡ximo 2 lÃ­neas por opciÃ³n)
            item {
                ToolsStitchActionCard(
                    icon = Icons.Default.Add,
                    title = stringResource(ToolsR.string.tools_write_add_record),
                    subtitle = stringResource(ToolsR.string.tools_write_add_subtitle),
                    accentBadge = true,
                    onClick = { subView = WriteSubView.ADD_RECORD }
                )
            }

            item {
                ToolsStitchActionCard(
                    icon = Icons.Default.Build,
                    title = stringResource(ToolsR.string.tools_write_more_options),
                    subtitle = stringResource(ToolsR.string.tools_write_more_subtitle),
                    accentBadge = false,
                    onClick = { subView = WriteSubView.MORE_OPTIONS }
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(ToolsR.string.tools_write_records_header, records.size),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = NfcTheme.colors.textPrimary
                    )
                    if (records.isNotEmpty()) {
                        Text(
                            text = stringResource(ToolsR.string.tools_read_clear_history),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = NfcTheme.colors.accentContent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showClearRecordsDialog = true }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (records.isEmpty()) {
                item {
                    ToolsCard {
                        Text(
                            text = stringResource(ToolsR.string.tools_write_empty_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = NfcTheme.colors.textMuted
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = records,
                    key = { idx, item -> item.id.ifBlank { "${idx}_${item.type}" } },
                    contentType = { _, _ -> "write_record_row" }
                ) { idx, spec ->
                    val meta = metaForRecordType(spec.type)
                    val bytes = remember(spec) { NdefCodec.specToRawRecord(spec).serializedLength() }
                    val itemKey = remember(spec.id, idx, spec.type) { spec.id.ifBlank { "${idx}_${spec.type}" } }
                    val currentIdx by rememberUpdatedState(idx)
                    val isDragging = draggingKey == itemKey

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) draggingOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                editingMeta = meta
                                editingIndex = currentIdx
                                editingInitialFields = spec.fields
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = NfcTheme.colors.surfaceCard,
                        border = BorderStroke(
                            1.dp,
                            if (isDragging) NfcTheme.colors.accentOutline.copy(alpha = 0.75f) else NfcTheme.colors.outlineGhost
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 28.dp, height = 38.dp)
                                    .pointerInput(itemKey) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingKey = itemKey
                                                draggingOffsetY = 0f
                                            },
                                            onDragEnd = {
                                                draggingKey = null
                                                draggingOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingKey = null
                                                draggingOffsetY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val list = latestRecords
                                                val cur = list.withIndex().indexOfFirst { (idx, it) ->
                                                    it.id.ifBlank { "${idx}_${it.type}" } == itemKey
                                                }
                                                if (cur < 0) return@detectDragGestures
                                                val visible = listState.layoutInfo.visibleItemsInfo
                                                val curInfo = visible.firstOrNull { it.key == itemKey } ?: return@detectDragGestures

                                                val firstSpec = list.firstOrNull()
                                                val firstKey = firstSpec?.let { it.id.ifBlank { "0_${it.type}" } }
                                                val firstInfo = firstKey?.let { fk -> visible.firstOrNull { it.key == fk } }
                                                val minY = when {
                                                    cur == 0 -> 0f
                                                    firstInfo != null -> (firstInfo.offset - curInfo.offset).toFloat().coerceAtMost(0f)
                                                    else -> Float.NEGATIVE_INFINITY
                                                }

                                                val lastSpec = list.lastOrNull()
                                                val lastKey = lastSpec?.let { it.id.ifBlank { "${list.lastIndex}_${it.type}" } }
                                                val lastInfo = lastKey?.let { lk -> visible.firstOrNull { it.key == lk } }
                                                val maxY = when {
                                                    cur == list.lastIndex -> 0f
                                                    lastInfo != null -> ((lastInfo.offset + lastInfo.size) - (curInfo.offset + curInfo.size)).toFloat().coerceAtLeast(0f)
                                                    else -> Float.POSITIVE_INFINITY
                                                }

                                                draggingOffsetY = (draggingOffsetY + dragAmount.y).coerceIn(minY, maxY)
                                                val curTopY = curInfo.offset + draggingOffsetY
                                                val curBottomY = curInfo.offset + curInfo.size + draggingOffsetY

                                                if (cur > 0) {
                                                    val prevSpec = list[cur - 1]
                                                    val prevKey = prevSpec.id.ifBlank { "${cur - 1}_${prevSpec.type}" }
                                                    val prevInfo = visible.firstOrNull { it.key == prevKey }
                                                    if (prevInfo != null && prevInfo.offset < curInfo.offset && curTopY <= prevInfo.offset + prevInfo.size * 0.55f) {
                                                        val mutable = list.toMutableList()
                                                        val moved = mutable.removeAt(cur)
                                                        mutable.add(cur - 1, moved)
                                                        controller.updateWriteRecords(mutable)
                                                        draggingOffsetY += (curInfo.offset - prevInfo.offset)
                                                        return@detectDragGestures
                                                    }
                                                }

                                                if (cur < list.lastIndex) {
                                                    val nextSpec = list[cur + 1]
                                                    val nextKey = nextSpec.id.ifBlank { "${cur + 1}_${nextSpec.type}" }
                                                    val nextInfo = visible.firstOrNull { it.key == nextKey }
                                                    if (nextInfo != null && nextInfo.offset > curInfo.offset && curBottomY >= nextInfo.offset + nextInfo.size * 0.45f) {
                                                        val mutable = list.toMutableList()
                                                        val moved = mutable.removeAt(cur)
                                                        mutable.add(cur + 1, moved)
                                                        controller.updateWriteRecords(mutable)
                                                        draggingOffsetY -= ((nextInfo.offset + nextInfo.size) - (curInfo.offset + curInfo.size))
                                                    }
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragIndicator,
                                    contentDescription = null,
                                    tint = if (isDragging) NfcTheme.colors.accentContent else NfcTheme.colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(NfcTheme.colors.surfaceElevated, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = meta.icon,
                                    contentDescription = null,
                                    tint = NfcTheme.colors.accentContent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${meta.localizedTitle()} â€¢ $bytes B",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NfcTheme.colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val rawSummary = summarizeSpec(spec)
                                Text(
                                    text = if (rawSummary == meta.title) meta.localizedTitle() else rawSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = NfcTheme.colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    controller.updateWriteRecords(records.filterIndexed { i, _ -> i != currentIdx })
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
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

        // Pie anclado inferior: BotÃ³n Escribir / X bytes + barra de capacidad estimada
        TagCapacityWriteFooter(
            buttonText = stringResource(ToolsR.string.tools_write_btn, totalBytes),
            buttonEnabled = records.isNotEmpty(),
            totalBytes = totalBytes,
            knownMaxBytes = knownMaxBytes,
            overCapacity = overCapacity,
            verifyAfterWrite = verifyAfterWrite,
            onWriteClick = {
                if (records.isEmpty()) {
                    Toast.makeText(context, context.getString(ToolsR.string.tools_write_add_at_least_one), Toast.LENGTH_SHORT).show()
                } else {
                    controller.setOperationMode(ToolsOperationMode.WRITE_NDEF)
                }
            }
        )
                }
            }
        }
    }

    editingMeta?.let { meta ->
        RecordFormDialog(
            meta = meta,
            initialFields = editingInitialFields,
            onDismiss = { editingMeta = null },
            onSave = { fieldMap ->
                val updated = NdefRecordSpec(
                    id = UUID.randomUUID().toString(),
                    type = meta.type,
                    fields = fieldMap
                )
                val list = records.toMutableList()
                val idx = editingIndex
                if (idx != null && idx in list.indices) {
                    list[idx] = updated
                } else {
                    list.add(updated)
                }
                controller.updateWriteRecords(list)
                editingMeta = null
                subView = WriteSubView.MAIN
            }
        )
    }

    if (showClearRecordsDialog) {
        AlertDialog(
            onDismissRequest = { showClearRecordsDialog = false },
            containerColor = NfcTheme.colors.surfaceCard,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(ToolsR.string.tools_write_clear_title),
                    fontWeight = FontWeight.SemiBold,
                    color = NfcTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(ToolsR.string.tools_write_clear_msg),
                    color = NfcTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        controller.updateWriteRecords(emptyList())
                        showClearRecordsDialog = false
                        subView = WriteSubView.MAIN
                    },
                    border = NfcTheme.filledButtonBorder(),
                    colors = NfcTheme.filledButtonColors(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearRecordsDialog = false }) {
                    Text(stringResource(ToolsR.string.tools_action_cancel), color = NfcTheme.colors.textMuted)
                }
            }
        )
    }

    if (showSaveProfileDialog) {
        SaveProfileBottomSheet(
            onSave = { profileName ->
                controller.profilesRepository.saveProfile(profileName, records)
                showSaveProfileDialog = false
                Toast.makeText(context, context.getString(ToolsR.string.tools_write_profile_saved), Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showSaveProfileDialog = false }
        )
    }

    if (showProfilesDialog) {
        SavedProfilesBottomSheet(
            items = profiles,
            itemTitle = { it.name },
            itemSubtitle = { prof -> stringResource(ToolsR.string.tools_write_profile_record_count, prof.records.size) },
            onSelect = { prof ->
                controller.updateWriteRecords(prof.records)
                showProfilesDialog = false
                subView = WriteSubView.MAIN
            },
            onDelete = { prof -> controller.profilesRepository.deleteProfile(prof.id) },
            onDismiss = { showProfilesDialog = false }
        )
    }
}

@Composable
private fun WriteAddRecordView(
    onPickMeta: (RecordTypeMeta) -> Unit
) {
    val context = LocalContext.current
    val all = remember { editableRecordCatalog() }
    var searchQuery by remember { mutableStateOf("") }
    val normalizedQuery = remember(searchQuery) { normalizeForSearch(searchQuery.trim()) }
    val filteredByCat = remember(normalizedQuery, all, context.resources.configuration) {
        NdefRecordCategory.entries.mapNotNull { cat ->
            val catTitle = context.getString(categoryLabelRes(cat))
            val itemsInCat = all.filter { meta ->
                if (meta.category != cat) return@filter false
                if (normalizedQuery.isEmpty()) return@filter true
                val locTitle = if (meta.titleRes != 0) context.getString(meta.titleRes) else meta.title
                val locDesc = if (meta.descriptionRes != 0) context.getString(meta.descriptionRes) else meta.description
                normalizedContains(locTitle, normalizedQuery) ||
                    normalizedContains(locDesc, normalizedQuery) ||
                    normalizedContains(meta.title, normalizedQuery)
            }
            if (itemsInCat.isEmpty()) null else Triple(cat, catTitle, itemsInCat)
        }
    }
    val searchFieldColors = NfcTheme.outlinedTextFieldColors()
    val cardColor = NfcTheme.colors.surfaceCard
    val outlineColor = NfcTheme.colors.outlineGhost

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    stringResource(ToolsR.string.tools_write_search_records),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(ToolsR.string.tools_action_clear))
                    }
                }
            },
            singleLine = true,
            shape = NfcTheme.inputShape,
            colors = searchFieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        )

        if (filteredByCat.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(ToolsR.string.tools_write_search_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 0.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                filteredByCat.forEachIndexed { catIndex, (cat, title, itemsInCat) ->
                    item(key = "hdr_${cat.name}", contentType = "header") {
                        Box(
                            modifier = Modifier.padding(
                                top = if (catIndex == 0) 2.dp else 14.dp,
                                bottom = 8.dp
                            )
                        ) {
                            WriteSectionLabel(title)
                        }
                    }
                    groupedCardItems(
                        items = itemsInCat,
                        keyPrefix = cat.name,
                        keySelector = { _, meta -> meta.type.name },
                        contentType = "record_row",
                        cardColor = cardColor,
                        outlineColor = outlineColor
                    ) { meta ->
                        WriteGroupedRow(
                            icon = meta.icon,
                            title = meta.localizedTitle(),
                            subtitle = meta.localizedDescription(),
                            onClick = { onPickMeta(meta) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WriteMoreOptionsView(
    profilesCount: Int,
    onClearList: () -> Unit,
    onSaveProfile: () -> Unit,
    onManageProfiles: () -> Unit,
    onExportProfiles: () -> Unit,
    onImportProfiles: () -> Unit,
    onImportFromLastTag: () -> Unit,
    onImportCsv: () -> Unit,
    onEmulateHce: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 0.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            WriteSectionLabel(stringResource(ToolsR.string.tools_write_section_list))
        }
        item {
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                WriteGroupedRow(
                    icon = Icons.Default.DeleteSweep,
                    title = stringResource(ToolsR.string.tools_write_opt_clear),
                    subtitle = stringResource(ToolsR.string.tools_write_opt_clear_sub),
                    onClick = onClearList
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                WriteGroupedRow(
                    icon = Icons.Default.BookmarkAdd,
                    title = stringResource(ToolsR.string.tools_write_opt_save_profile),
                    subtitle = stringResource(ToolsR.string.tools_write_opt_save_profile_sub),
                    onClick = onSaveProfile
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                WriteGroupedRow(
                    icon = Icons.Default.Bookmarks,
                    title = stringResource(ToolsR.string.tools_write_opt_manage_profiles),
                    subtitle = if (profilesCount > 0) {
                        stringResource(ToolsR.string.tools_write_opt_manage_profiles_sub, profilesCount)
                    } else {
                        stringResource(ToolsR.string.tools_write_no_saved_profiles)
                    },
                    onClick = onManageProfiles
                )
            }
        }

        item {
            WriteSectionLabel(stringResource(ToolsR.string.tools_write_section_io))
        }
        item {
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                WriteGroupedRow(
                    icon = Icons.Default.Download,
                    title = stringResource(ToolsR.string.tools_write_opt_export_json),
                    subtitle = stringResource(ToolsR.string.tools_write_opt_export_json_sub),
                    onClick = onExportProfiles
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                WriteGroupedRow(
                    painter = painterResource(ToolsR.drawable.ic_symbols_upload_2),
                    title = stringResource(ToolsR.string.tools_write_opt_import_json),
                    subtitle = stringResource(ToolsR.string.tools_write_opt_import_json_sub),
                    onClick = onImportProfiles
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                WriteGroupedRow(
                    icon = Icons.Default.Nfc,
                    title = stringResource(ToolsR.string.tools_write_opt_import_tag),
                    subtitle = stringResource(ToolsR.string.tools_write_opt_import_tag_sub),
                    onClick = onImportFromLastTag
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                WriteGroupedRow(
                    icon = Icons.Default.TableChart,
                    title = stringResource(ToolsR.string.tools_write_opt_import_csv),
                    subtitle = stringResource(ToolsR.string.tools_write_opt_import_csv_sub),
                    onClick = onImportCsv
                )
            }
        }

        item {
            WriteSectionLabel(stringResource(ToolsR.string.tools_write_section_emulation))
        }
        item {
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                WriteGroupedRow(
                    icon = Icons.Default.Contactless,
                    title = stringResource(ToolsR.string.tools_write_opt_emulate_hce),
                    subtitle = stringResource(ToolsR.string.tools_write_opt_emulate_hce_sub),
                    onClick = onEmulateHce
                )
            }
        }
    }
}

@Composable
private fun WriteSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = NfcTheme.colors.textPrimary
    )
}

@Composable
private fun WriteGroupedRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String,
    tint: Color = NfcTheme.colors.accentContent,
    painter: Painter? = null,
    onClick: () -> Unit
) = ToolsGroupedActionRow(
    title = title,
    subtitle = subtitle,
    icon = icon,
    painter = painter,
    tint = tint,
    showChevron = false,
    onClick = onClick
)

