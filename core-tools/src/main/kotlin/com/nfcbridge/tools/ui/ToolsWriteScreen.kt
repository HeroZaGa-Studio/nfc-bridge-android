package com.nfcbridge.tools.ui

import androidx.annotation.StringRes
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Money
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.ToolsOperationMode
import com.nfcbridge.tools.hce.NfcBridgeHceRepository
import com.nfcbridge.ui.components.CustomColorPickerDialog
import com.nfcbridge.ui.components.DismissKeyboardOnSheetHide
import com.nfcbridge.ui.components.NfcModalBottomSheet
import com.nfcbridge.ui.components.guardedVerticalScroll
import com.nfcbridge.tools.model.NdefRecordCategory
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.model.TagProfile
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.tools.storage.WriteProfilesRepository
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.AmberPause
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
    onSubViewHeaderChange: (title: String?, onBack: (() -> Unit)?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by controller.writeRecords.collectAsState()
    val lastScan by controller.lastScan.collectAsState()
    val verifyAfterWrite by controller.verifyAfterWrite.collectAsState()
    val profiles by controller.profilesRepository.profiles.collectAsState()
    val hceEnabled by NfcBridgeHceRepository.isEnabled.collectAsState()
    val hceServed by NfcBridgeHceRepository.serveCount.collectAsState()
    val hceBytes by NfcBridgeHceRepository.ndefBytes.collectAsState()

    var subView by rememberSaveable { mutableStateOf(WriteSubView.MAIN) }
    var editingMeta by remember { mutableStateOf<RecordTypeMeta?>(null) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editingInitialFields by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val addRecordTitle = stringResource(R.string.tools_write_add_record)
    val moreOptionsTitle = stringResource(R.string.tools_write_more_options)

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

    BackHandler(enabled = subView != WriteSubView.MAIN) {
        subView = WriteSubView.MAIN
    }

    var showSaveProfileDialog by remember { mutableStateOf(false) }
    var showProfilesDialog by remember { mutableStateOf(false) }
    var showClearRecordsDialog by remember { mutableStateOf(false) }

    val totalBytes = remember(records) { NdefCodec.calculateMessageByteSize(records) }
    val knownMaxBytes = lastScan?.let { if (it.maxNdefBytes > 0) it.maxNdefBytes else it.totalUserBytes } ?: 0
    val overCapacity = knownMaxBytes > 0 && totalBytes > knownMaxBytes

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val bytes = controller.profilesRepository.exportProfilesJson().toByteArray()
                    context.contentResolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_write_profiles_exported), Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_write_export_error, e.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                    val imported = controller.profilesRepository.importProfilesJson(raw)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_write_profiles_imported, imported), Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_write_invalid_json, e.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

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
        AnimatedVisibility(
            visible = hceEnabled,
            enter = fadeIn(tween(220)) + expandVertically(tween(240)),
            exit = fadeOut(tween(180)) + shrinkVertically(tween(220))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ToolsCard(borderColor = NfcTheme.colors.accent.copy(alpha = 0.5f)) {
                    Text(
                        text = stringResource(R.string.tools_write_hce_active, hceBytes.size, hceServed),
                        style = MaterialTheme.typography.bodySmall,
                        color = NfcTheme.colors.textPrimary
                    )
                    OutlinedButton(
                        onClick = { NfcBridgeHceRepository.stopEmulation() },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(text = stringResource(R.string.tools_write_hce_stop))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 0.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Tarjetas superiores estilo Stitch (máximo 2 líneas por opción)
            item {
                ToolsStitchActionCard(
                    icon = Icons.Default.Add,
                    title = stringResource(R.string.tools_write_add_record),
                    subtitle = stringResource(ToolsR.string.tools_write_add_subtitle),
                    accentBadge = true,
                    onClick = { subView = WriteSubView.ADD_RECORD }
                )
            }

            item {
                ToolsStitchActionCard(
                    icon = Icons.Default.Build,
                    title = stringResource(R.string.tools_write_more_options),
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
                            text = stringResource(R.string.tools_read_clear_history),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = NfcTheme.colors.accent,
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
                            text = stringResource(R.string.tools_write_empty_hint),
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
                            if (isDragging) NfcTheme.colors.accent.copy(alpha = 0.7f) else NfcTheme.colors.outlineGhost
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
                                                val cur = list.indexOfFirst {
                                                    it.id.ifBlank { "${list.indexOf(it)}_${it.type}" } == itemKey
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
                                    tint = if (isDragging) NfcTheme.colors.accent else NfcTheme.colors.textMuted,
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
                                    tint = NfcTheme.colors.accent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${meta.localizedTitle()} • $bytes B",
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

        // Pie anclado inferior: Botón Escribir / X bytes + barra de capacidad estimada
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (records.isEmpty()) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_write_add_at_least_one), Toast.LENGTH_SHORT).show()
                    } else {
                        controller.setOperationMode(ToolsOperationMode.WRITE_NDEF)
                    }
                },
                enabled = records.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (overCapacity) MaterialTheme.colorScheme.error else NfcTheme.colors.accent,
                    contentColor = NfcTheme.colors.onAccent
                )
            ) {
                Icon(Icons.Default.Nfc, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.tools_write_btn, totalBytes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            val refCapBytes = if (knownMaxBytes > 0) knownMaxBytes else 504
            val pct = (totalBytes.toFloat() / refCapBytes.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { pct },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (overCapacity) MaterialTheme.colorScheme.error else NfcTheme.colors.accent,
                trackColor = NfcTheme.colors.surfaceElevated,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(ToolsR.string.tools_write_est_capacity),
                        style = MaterialTheme.typography.bodySmall,
                        color = NfcTheme.colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (verifyAfterWrite) {
                        Text(
                            text = "• ${stringResource(R.string.tools_write_verify_badge)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NfcTheme.colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = "$totalBytes / $refCapBytes bytes",
                    style = MonoSmall,
                    color = if (overCapacity) MaterialTheme.colorScheme.error else NfcTheme.colors.textMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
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
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.accent,
                        contentColor = NfcTheme.colors.onAccent
                    ),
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
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        DismissKeyboardOnSheetHide(sheetState)
        var profileName by remember { mutableStateOf("") }
        NfcModalBottomSheet(
            onDismissRequest = { showSaveProfileDialog = false },
            sheetState = sheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
            modifier = Modifier.statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(NfcTheme.colors.accentSoft, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkAdd,
                            contentDescription = null,
                            tint = NfcTheme.colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(ToolsR.string.tools_write_save_profile_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary
                    )
                }

                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = { Text(stringResource(ToolsR.string.tools_write_profile_name_label)) },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = NfcTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showSaveProfileDialog = false },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(ToolsR.string.tools_action_cancel))
                    }
                    Button(
                        onClick = {
                            controller.profilesRepository.saveProfile(profileName, records)
                            showSaveProfileDialog = false
                            Toast.makeText(context, context.getString(ToolsR.string.tools_write_profile_saved), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NfcTheme.colors.accent,
                            contentColor = NfcTheme.colors.onAccent
                        )
                    ) {
                        Text(stringResource(ToolsR.string.tools_action_save), fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showProfilesDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        NfcModalBottomSheet(
            onDismissRequest = { showProfilesDialog = false },
            sheetState = sheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            modifier = Modifier.statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
                    .navigationBarsPadding()
                    .guardedVerticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(NfcTheme.colors.accentSoft, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = NfcTheme.colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(ToolsR.string.tools_write_saved_profiles_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary
                    )
                }

                if (profiles.isEmpty()) {
                    Text(
                        text = stringResource(ToolsR.string.tools_write_no_saved_profiles),
                        style = MaterialTheme.typography.bodyMedium,
                        color = NfcTheme.colors.textMuted,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    profiles.forEach { prof: TagProfile ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NfcTheme.colors.surfaceElevated,
                            border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    controller.updateWriteRecords(prof.records)
                                    showProfilesDialog = false
                                    subView = WriteSubView.MAIN
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prof.name, fontWeight = FontWeight.SemiBold, color = NfcTheme.colors.textPrimary)
                                    Text(
                                        stringResource(ToolsR.string.tools_write_profile_record_count, prof.records.size),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NfcTheme.colors.textMuted
                                    )
                                }
                                IconButton(onClick = { controller.profilesRepository.deleteProfile(prof.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = NfcTheme.colors.textMuted)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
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
                    itemsIndexed(
                        items = itemsInCat,
                        key = { _, meta -> meta.type.name },
                        contentType = { _, _ -> "record_row" }
                    ) { idx, meta ->
                        val isFirst = idx == 0
                        val isLast = idx == itemsInCat.lastIndex
                        val rowShape = when {
                            isFirst && isLast -> RoundedCornerShape(16.dp)
                            isFirst -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                            isLast -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                            else -> RoundedCornerShape(0.dp)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(cardColor)
                                .drawBehind {
                                    val strokePx = 1.dp.toPx()
                                    val r = 16.dp.toPx()
                                    val c = outlineColor
                                    if (isFirst && isLast) {
                                        drawRoundRect(
                                            color = c,
                                            topLeft = Offset(strokePx / 2f, strokePx / 2f),
                                            size = Size(size.width - strokePx, size.height - strokePx),
                                            cornerRadius = CornerRadius(r, r),
                                            style = Stroke(width = strokePx)
                                        )
                                    } else {
                                        drawLine(c, Offset(strokePx / 2f, if (isFirst) r else 0f), Offset(strokePx / 2f, if (isLast) size.height - r else size.height), strokePx)
                                        drawLine(c, Offset(size.width - strokePx / 2f, if (isFirst) r else 0f), Offset(size.width - strokePx / 2f, if (isLast) size.height - r else size.height), strokePx)
                                        if (isFirst) {
                                            drawLine(c, Offset(r, strokePx / 2f), Offset(size.width - r, strokePx / 2f), strokePx)
                                            drawArc(c, 180f, 90f, false, Offset(strokePx / 2f, strokePx / 2f), Size(r * 2f, r * 2f), style = Stroke(strokePx))
                                            drawArc(c, 270f, 90f, false, Offset(size.width - r * 2f - strokePx / 2f, strokePx / 2f), Size(r * 2f, r * 2f), style = Stroke(strokePx))
                                        }
                                        if (isLast) {
                                            drawLine(c, Offset(r, size.height - strokePx / 2f), Offset(size.width - r, size.height - strokePx / 2f), strokePx)
                                            drawArc(c, 90f, 90f, false, Offset(strokePx / 2f, size.height - r * 2f - strokePx / 2f), Size(r * 2f, r * 2f), style = Stroke(strokePx))
                                            drawArc(c, 0f, 90f, false, Offset(size.width - r * 2f - strokePx / 2f, size.height - r * 2f - strokePx / 2f), Size(r * 2f, r * 2f), style = Stroke(strokePx))
                                        }
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                WriteGroupedRow(
                                    icon = meta.icon,
                                    title = meta.localizedTitle(),
                                    subtitle = meta.localizedDescription(),
                                    onClick = { onPickMeta(meta) }
                                )
                                if (!isLast) {
                                    HorizontalDivider(color = outlineColor)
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
    tint: Color = NfcTheme.colors.accent,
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

private data class RecordFormPickerSpec(
    val mode: RecordPickerMode,
    val icon: ImageVector,
    @StringRes val contentDescriptionRes: Int
)

private fun pickerSpecForRecordType(type: NdefRecordType): RecordFormPickerSpec? = when (type) {
    NdefRecordType.LOCATION,
    NdefRecordType.CUSTOM_LOCATION,
    NdefRecordType.PROXIMITY_SEARCH,
    NdefRecordType.STREET_VIEW -> RecordFormPickerSpec(
        mode = RecordPickerMode.LOCATION,
        icon = Icons.Default.MyLocation,
        contentDescriptionRes = ToolsR.string.tools_write_cd_location
    )
    NdefRecordType.WIFI_WSC -> RecordFormPickerSpec(
        mode = RecordPickerMode.WIFI,
        icon = NfcRecordSymbolIcons.WifiFind,
        contentDescriptionRes = ToolsR.string.tools_write_cd_wifi
    )
    NdefRecordType.BLUETOOTH_OOB -> RecordFormPickerSpec(
        mode = RecordPickerMode.BLUETOOTH,
        icon = Icons.AutoMirrored.Filled.BluetoothSearching,
        contentDescriptionRes = ToolsR.string.tools_write_cd_bt
    )
    NdefRecordType.APPLICATION -> RecordFormPickerSpec(
        mode = RecordPickerMode.APP,
        icon = Icons.Default.Search,
        contentDescriptionRes = ToolsR.string.tools_write_cd_app
    )
    NdefRecordType.PHONE,
    NdefRecordType.SMS -> RecordFormPickerSpec(
        mode = RecordPickerMode.PHONE_CONTACT,
        icon = Icons.Default.PersonSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_phone
    )
    NdefRecordType.VCARD -> RecordFormPickerSpec(
        mode = RecordPickerMode.VCARD_CONTACT,
        icon = Icons.Default.PersonSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_vcard
    )
    NdefRecordType.EMERGENCY -> RecordFormPickerSpec(
        mode = RecordPickerMode.EMERGENCY_CONTACT,
        icon = Icons.Default.PersonSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_emergency
    )
    NdefRecordType.FILE_LINK -> RecordFormPickerSpec(
        mode = RecordPickerMode.FILE,
        icon = NfcRecordSymbolIcons.DocumentSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_file
    )
    NdefRecordType.SEARCH -> RecordFormPickerSpec(
        mode = RecordPickerMode.SEARCH_ENGINE,
        icon = NfcRecordSymbolIcons.TravelExplore,
        contentDescriptionRes = ToolsR.string.tools_write_cd_search
    )
    NdefRecordType.SOCIAL -> RecordFormPickerSpec(
        mode = RecordPickerMode.SOCIAL_NETWORK,
        icon = NfcRecordSymbolIcons.GroupSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_social
    )
    NdefRecordType.VIDEO -> RecordFormPickerSpec(
        mode = RecordPickerMode.VIDEO_PLATFORM,
        icon = NfcRecordSymbolIcons.VideoSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_video
    )
    NdefRecordType.PAYMENT_LINK -> RecordFormPickerSpec(
        mode = RecordPickerMode.PAYMENT_PROVIDER,
        icon = NfcRecordSymbolIcons.DatabaseSearch,
        contentDescriptionRes = ToolsR.string.tools_write_cd_payment
    )
    else -> null
}

@Composable
private fun lockedRecordTextFieldColors() = OutlinedTextFieldDefaults.colors(
    disabledContainerColor = Color.Transparent,
    disabledTextColor = NfcTheme.colors.textMuted,
    disabledBorderColor = NfcTheme.colors.outlineGhost.copy(alpha = 0.65f),
    disabledLabelColor = NfcTheme.colors.textMuted
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordFormDialog(
    meta: RecordTypeMeta,
    initialFields: Map<String, String>,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit
) {
    val fieldState = remember(meta, initialFields) {
        mutableStateMapOf<String, String>().apply {
            meta.fields.forEach { def ->
                put(def.key, initialFields[def.key] ?: def.defaultValue)
            }
        }
    }
    var isSocialPresetLocked by remember(meta, initialFields) {
        val initNet = initialFields["network"].orEmpty().trim()
        val matchesPreset = meta.type == NdefRecordType.SOCIAL &&
            socialNetworkPresets().any { !it.isCustom && it.prefixUrl.equals(initNet, ignoreCase = true) }
        mutableStateOf(matchesPreset)
    }
    var isSearchPresetLocked by remember(meta, initialFields) {
        val initEngine = initialFields["engine"].orEmpty().trim()
        val matchesPreset = meta.type == NdefRecordType.SEARCH &&
            searchEnginePresets().any {
                !it.isCustom && (
                    it.domain.equals(initEngine, ignoreCase = true) ||
                        it.id.equals(initEngine, ignoreCase = true) ||
                        it.name.equals(initEngine, ignoreCase = true)
                    )
            }
        mutableStateOf(matchesPreset)
    }
    var isPaymentPresetLocked by remember(meta, initialFields) {
        val initProv = (initialFields["provider"] ?: if (meta.type == NdefRecordType.PAYMENT_LINK) "PayPal" else "").trim()
        val matchesPreset = meta.type == NdefRecordType.PAYMENT_LINK &&
            paymentProviderPresets().any { !it.isCustom && (it.name.equals(initProv, ignoreCase = true) || it.id.equals(initProv, ignoreCase = true)) }
        mutableStateOf(matchesPreset)
    }
    var isCurrencyPresetLocked by remember(meta, initialFields) {
        val initCurrency = initialFields["currency"].orEmpty().trim()
        val matchesPreset = meta.type == NdefRecordType.PAYMENT_LINK &&
            currencyPresets().any { !it.isCustom && it.code.equals(initCurrency, ignoreCase = true) }
        mutableStateOf(matchesPreset)
    }
    var activeDatePickerKey by remember(meta) { mutableStateOf<String?>(null) }
    var activeColorPickerKey by remember(meta) { mutableStateOf<String?>(null) }
    var showAdvanced3dFields by remember(meta, initialFields) {
        val hasAdvancedPopulated = meta.type == NdefRecordType.PRINT_3D_FILAMENT &&
            PRINT_3D_ADVANCED_KEYS.any { !initialFields[it].isNullOrBlank() }
        mutableStateOf(hasAdvancedPopulated)
    }

    var videoBasePrefix by remember(meta, initialFields) {
        val rawUrl = initialFields["url"].orEmpty().trim()
        val matched = if (meta.type == NdefRecordType.VIDEO && rawUrl.isNotEmpty()) {
            when {
                rawUrl.startsWith("https://youtu.be/", ignoreCase = true) -> "https://youtu.be/"
                rawUrl.startsWith("http://youtu.be/", ignoreCase = true) -> "https://youtu.be/"
                rawUrl.startsWith("https://vimeo.com/", ignoreCase = true) -> "vimeo.com/"
                rawUrl.startsWith("vimeo.com/", ignoreCase = true) -> "vimeo.com/"
                rawUrl.startsWith("https://dai.ly/", ignoreCase = true) -> "dai.ly/"
                rawUrl.startsWith("dai.ly/", ignoreCase = true) -> "dai.ly/"
                else -> ""
            }
        } else ""
        mutableStateOf(matched)
    }
    var videoSuffix by remember(meta, initialFields) {
        val rawUrl = initialFields["url"].orEmpty().trim()
        val suffix = when {
            videoBasePrefix == "https://youtu.be/" -> rawUrl.replaceFirst(Regex("^https?://youtu\\.be/", RegexOption.IGNORE_CASE), "")
            videoBasePrefix == "vimeo.com/" -> rawUrl.replaceFirst(Regex("^(https?://)?vimeo\\.com/", RegexOption.IGNORE_CASE), "")
            videoBasePrefix == "dai.ly/" -> rawUrl.replaceFirst(Regex("^(https?://)?dai\\.ly/", RegexOption.IGNORE_CASE), "")
            else -> ""
        }
        mutableStateOf(suffix)
    }

    var activePicker by remember(meta) { mutableStateOf<RecordPickerMode?>(null) }
    val pickerSpec = remember(meta.type) { pickerSpecForRecordType(meta.type) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    DismissKeyboardOnSheetHide(sheetState)
    val standardFieldColors = NfcTheme.outlinedTextFieldColors()
    val lockedFieldColors = lockedRecordTextFieldColors()

    NfcModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.surfaceCard,
        contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
                .guardedVerticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(NfcTheme.colors.accentSoft, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = meta.icon,
                            contentDescription = null,
                            tint = NfcTheme.colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = meta.localizedTitle(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (pickerSpec != null && meta.type != NdefRecordType.EMERGENCY) {
                    IconButton(
                        onClick = { activePicker = pickerSpec.mode }
                    ) {
                        Icon(
                            imageVector = pickerSpec.icon,
                            contentDescription = stringResource(pickerSpec.contentDescriptionRes),
                            tint = NfcTheme.colors.textPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            if (meta.type == NdefRecordType.VIDEO && videoBasePrefix.isNotEmpty()) {
                OutlinedTextField(
                    value = videoBasePrefix,
                    onValueChange = {},
                    enabled = false,
                    label = { Text(stringResource(ToolsR.string.rec_field_video_platform)) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = NfcTheme.colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = lockedFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = videoSuffix,
                    onValueChange = { videoSuffix = it },
                    label = { Text(stringResource(ToolsR.string.rec_field_video_url)) },
                    placeholder = { Text(stringResource(ToolsR.string.rec_field_video_id)) },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = standardFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                meta.fields.forEach { def ->
                    if (meta.type == NdefRecordType.PRINT_3D_FILAMENT) {
                        if (def.key == "color2Hex") {
                            OutlinedButton(
                                onClick = { showAdvanced3dFields = !showAdvanced3dFields },
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost)
                            ) {
                                Text(
                                    text = stringResource(
                                        if (showAdvanced3dFields) {
                                            ToolsR.string.tools_write_hide_advanced
                                        } else {
                                            ToolsR.string.tools_write_show_advanced
                                        }
                                    ),
                                    color = NfcTheme.colors.textPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (showAdvanced3dFields) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = NfcTheme.colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (def.key in PRINT_3D_ADVANCED_KEYS && !showAdvanced3dFields) {
                            return@forEach
                        }
                        print3dSectionTitleRes(def.key)?.let { secRes ->
                            FilamentFormSectionHeader(stringResource(secRes))
                        }
                    }

                    if (meta.type == NdefRecordType.EMERGENCY && def.key == "contactName") {
                        FilamentFormSectionHeader(
                            title = stringResource(ToolsR.string.rec_field_emg_contact_section),
                            emphasizeTitle = true,
                            actionIcon = pickerSpec?.icon ?: Icons.Default.PersonSearch,
                            actionContentDescription = pickerSpec?.let { stringResource(it.contentDescriptionRes) },
                            onActionClick = { activePicker = RecordPickerMode.EMERGENCY_CONTACT }
                        )
                    }

                    val is3dColorField = meta.type == NdefRecordType.PRINT_3D_FILAMENT &&
                        def.key in PRINT_3D_COLOR_KEYS
                    val is3dTagsField = meta.type == NdefRecordType.PRINT_3D_FILAMENT && def.key == "tags"
                    val is3dCertsField = meta.type == NdefRecordType.PRINT_3D_FILAMENT && def.key == "certifications"
                    val isPaymentCurrencyField = meta.type == NdefRecordType.PAYMENT_LINK && def.key == "currency"

                    if (def.options.isNotEmpty()) {
                        var expandedMenu by remember(def.key) { mutableStateOf(false) }
                        var menuWidthPx by remember(def.key) { mutableIntStateOf(0) }
                        val currentOpt = fieldState[def.key].orEmpty().ifBlank { def.defaultValue }
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .fillMaxWidth()
                                .onGloballyPositioned { menuWidthPx = it.size.width }
                        ) {
                            Surface(
                                shape = NfcTheme.inputShape,
                                color = NfcTheme.colors.surfaceElevated,
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clip(NfcTheme.inputShape)
                                    .clickable { expandedMenu = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = def.localizedLabel(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NfcTheme.colors.textMuted
                                        )
                                        Text(
                                            text = localizedOptionLabel(currentOpt),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = NfcTheme.colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = NfcTheme.colors.textMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            ToolsStyledDropdownMenu(
                                expanded = expandedMenu,
                                onDismissRequest = { expandedMenu = false },
                                matchWidthPx = menuWidthPx
                            ) {
                                def.options.forEach { option ->
                                    ToolsStyledDropdownItem(
                                        text = localizedOptionLabel(option),
                                        selected = option == currentOpt,
                                        onClick = {
                                            fieldState[def.key] = option
                                            expandedMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    } else if (is3dColorField) {
                        FilamentHexColorFieldRow(
                            label = def.localizedLabel(),
                            placeholder = def.localizedPlaceholder(),
                            value = fieldState[def.key].orEmpty(),
                            onValueChange = { raw ->
                                fieldState[def.key] = raw.removePrefix("#").uppercase(Locale.ROOT).take(8)
                            },
                            onOpenColorPicker = { activeColorPickerKey = def.key },
                            colors = standardFieldColors
                        )
                    } else if (isPaymentCurrencyField) {
                        val phText = def.localizedPlaceholder()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = fieldState[def.key].orEmpty(),
                                onValueChange = { if (!isCurrencyPresetLocked) fieldState[def.key] = it.uppercase(Locale.ROOT) },
                                enabled = !isCurrencyPresetLocked,
                                label = { Text(def.localizedLabel()) },
                                placeholder = { if (phText.isNotEmpty()) Text(phText) },
                                trailingIcon = if (isCurrencyPresetLocked) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = NfcTheme.colors.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                singleLine = true,
                                shape = NfcTheme.inputShape,
                                colors = if (isCurrencyPresetLocked) lockedFieldColors else standardFieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = NfcTheme.colors.surfaceElevated,
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activePicker = RecordPickerMode.CURRENCY }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Money,
                                        contentDescription = stringResource(ToolsR.string.tools_write_cd_currency),
                                        tint = NfcTheme.colors.accent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    } else if (is3dTagsField || is3dCertsField) {
                        FilamentPickerActionRow(
                            label = def.localizedLabel(),
                            summaryText = fieldState[def.key].orEmpty().ifBlank {
                                stringResource(ToolsR.string.rec_opt_none)
                            },
                            icon = if (is3dTagsField) Icons.Default.Sell else Icons.Default.Verified,
                            onClick = {
                                activePicker = if (is3dTagsField) {
                                    RecordPickerMode.FILAMENT_TAGS
                                } else {
                                    RecordPickerMode.FILAMENT_CERTIFICATIONS
                                }
                            }
                        )
                    } else {
                        val isLockedSocialNetwork =
                            meta.type == NdefRecordType.SOCIAL && def.key == "network" && isSocialPresetLocked
                        val isLockedSearchEngine =
                            meta.type == NdefRecordType.SEARCH && def.key == "engine" && isSearchPresetLocked
                        val isLockedPaymentProvider =
                            meta.type == NdefRecordType.PAYMENT_LINK && def.key == "provider" && isPaymentPresetLocked
                        val isLockedField = isLockedSocialNetwork || isLockedSearchEngine || isLockedPaymentProvider
                        val isDatePickerField =
                            (meta.type == NdefRecordType.EMERGENCY && def.key == "birthDate") ||
                                (meta.type == NdefRecordType.PRINT_3D_FILAMENT && (def.key == "manufactureDate" || def.key == "expirationDate"))
                        val phText = def.localizedPlaceholder()
                        OutlinedTextField(
                            value = fieldState[def.key].orEmpty(),
                            onValueChange = { if (!isLockedField) fieldState[def.key] = it },
                            enabled = !isLockedField,
                            label = {
                                Text(
                                    text = def.localizedLabel(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            placeholder = {
                                if (phText.isNotEmpty()) {
                                    Text(
                                        text = phText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            trailingIcon = when {
                                isLockedField -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = NfcTheme.colors.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                isDatePickerField -> {
                                    {
                                        IconButton(onClick = { activeDatePickerKey = def.key }) {
                                            Icon(
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = stringResource(ToolsR.string.tools_write_pick_date),
                                                tint = NfcTheme.colors.textMuted,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                else -> null
                            },
                            singleLine = def.singleLine,
                            shape = NfcTheme.inputShape,
                            colors = if (isLockedField) lockedFieldColors else standardFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_cancel))
                }
                Button(
                    onClick = {
                        val out = fieldState.toMutableMap()
                        if (meta.type == NdefRecordType.VIDEO && videoBasePrefix.isNotEmpty()) {
                            out["url"] = videoBasePrefix + videoSuffix.trim().trimStart('/')
                        }
                        onSave(out)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.accent,
                        contentColor = NfcTheme.colors.onAccent
                    )
                ) {
                    Text(stringResource(ToolsR.string.tools_action_accept), fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    val dateFieldKey = activeDatePickerKey
    if (dateFieldKey != null) {
        val datePickerState = rememberDatePickerState()
        val pattern = if (dateFieldKey == "birthDate") "dd/MM/yyyy" else "yyyy-MM-dd"
        val datePickerColors = DatePickerDefaults.colors(
            containerColor = NfcTheme.colors.surfaceCard,
            titleContentColor = NfcTheme.colors.textMuted,
            headlineContentColor = NfcTheme.colors.textPrimary,
            weekdayContentColor = NfcTheme.colors.textMuted,
            subheadContentColor = NfcTheme.colors.textPrimary,
            navigationContentColor = NfcTheme.colors.textPrimary,
            yearContentColor = NfcTheme.colors.textPrimary,
            currentYearContentColor = NfcTheme.colors.accent,
            selectedYearContentColor = NfcTheme.colors.onAccent,
            selectedYearContainerColor = NfcTheme.colors.accent,
            dayContentColor = NfcTheme.colors.textPrimary,
            selectedDayContentColor = NfcTheme.colors.onAccent,
            selectedDayContainerColor = NfcTheme.colors.accent,
            todayContentColor = NfcTheme.colors.accent,
            todayDateBorderColor = NfcTheme.colors.accent,
            dividerColor = NfcTheme.colors.outlineGhost
        )
        DatePickerDialog(
            onDismissRequest = { activeDatePickerKey = null },
            colors = datePickerColors,
            tonalElevation = 0.dp,
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            fieldState[dateFieldKey] = fmt.format(Date(millis))
                        }
                        activeDatePickerKey = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = NfcTheme.colors.accent)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_accept), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { activeDatePickerKey = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = NfcTheme.colors.textMuted)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState, colors = datePickerColors)
        }
    }

    val colorFieldKey = activeColorPickerKey
    if (colorFieldKey != null) {
        val initialParsedColor = parseHexColorOrNull(fieldState[colorFieldKey].orEmpty()) ?: NfcTheme.colors.accent
        CustomColorPickerDialog(
            initialColor = initialParsedColor,
            onColorSelected = { pickedColor ->
                fieldState[colorFieldKey] = String.format(Locale.US, "%06X", pickedColor.toArgb() and 0xFFFFFF)
            },
            onDismissRequest = { activeColorPickerKey = null }
        )
    }

    val currentPicker = activePicker
    if (currentPicker != null) {
        RecordPickerOverlayDialog(
            mode = currentPicker,
            initialFields = fieldState.toMap(),
            onDismiss = { activePicker = null },
            onApplyFields = { updates ->
                if (updates.containsKey("__social_custom")) {
                    val custom = updates["__social_custom"] == "true"
                    isSocialPresetLocked = !custom
                    if (!custom) {
                        fieldState["network"] = updates["network"].orEmpty()
                    }
                } else if (updates.containsKey("__search_custom")) {
                    val wasLocked = isSearchPresetLocked
                    val custom = updates["__search_custom"] == "true"
                    isSearchPresetLocked = !custom
                    if (!custom) {
                        fieldState["engine"] = updates["engine"].orEmpty()
                    } else if (wasLocked) {
                        fieldState["engine"] = ""
                    }
                } else if (updates.containsKey("__payment_custom")) {
                    val wasLocked = isPaymentPresetLocked
                    val custom = updates["__payment_custom"] == "true"
                    isPaymentPresetLocked = !custom
                    if (!custom) {
                        fieldState["provider"] = updates["provider"].orEmpty()
                    } else if (wasLocked) {
                        fieldState["provider"] = ""
                    }
                } else if (updates.containsKey("__currency_custom")) {
                    val wasLocked = isCurrencyPresetLocked
                    val custom = updates["__currency_custom"] == "true"
                    isCurrencyPresetLocked = !custom
                    if (!custom) {
                        fieldState["currency"] = updates["currency"].orEmpty()
                    } else if (wasLocked) {
                        fieldState["currency"] = ""
                    }
                } else if (updates.containsKey("__video_base")) {
                    val newBase = updates["__video_base"].orEmpty()
                    videoBasePrefix = newBase
                    if (newBase.isEmpty()) {
                        // vuelve a modo Personalizado con 1 input
                        videoSuffix = ""
                    } else {
                        videoSuffix = ""
                    }
                } else {
                    updates.forEach { (k, v) ->
                        fieldState[k] = v
                    }
                }
            }
        )
    }
}

private val PRINT_3D_COLOR_KEYS = setOf("colorHex", "color2Hex", "color3Hex", "color4Hex")

private val PRINT_3D_ADVANCED_KEYS = setOf(
    "color2Hex", "color3Hex", "color4Hex", "ral",
    "preheatTemp", "chamberTemp", "chamberTempMin", "chamberTempMax", "dryingTemp", "dryingTime",
    "minNozzleDiameter", "tdHueForge", "shoreA", "shoreD",
    "measuredWeight", "emptySpoolWeight", "nominalLength", "measuredLength",
    "coreDiameter", "spoolWidth", "outerDiameter", "hubDiameter",
    "tags", "certifications", "abbreviation", "country",
    "gtin", "unitId", "productId", "materialId", "manufactureDate", "expirationDate"
)

@StringRes
private fun print3dSectionTitleRes(fieldKey: String): Int? = when (fieldKey) {
    "color2Hex" -> ToolsR.string.rec_sec_3d_colors
    "preheatTemp" -> ToolsR.string.rec_sec_3d_temps
    "minNozzleDiameter" -> ToolsR.string.rec_sec_3d_print
    "measuredWeight" -> ToolsR.string.rec_sec_3d_spool
    "tags" -> ToolsR.string.rec_sec_3d_props
    "gtin" -> ToolsR.string.rec_sec_3d_trace
    else -> null
}

private fun parseHexColorOrNull(raw: String): Color? {
    val clean = raw.trim().removePrefix("#")
    if (clean.length != 6 || !clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
        return null
    }
    return try {
        Color(android.graphics.Color.parseColor("#$clean"))
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun FilamentFormSectionHeader(
    title: String,
    emphasizeTitle: Boolean = false,
    actionIcon: ImageVector? = null,
    actionContentDescription: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HorizontalDivider(color = NfcTheme.colors.outlineGhost)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = if (emphasizeTitle) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                fontSize = if (emphasizeTitle) 16.sp else MaterialTheme.typography.titleSmall.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (actionIcon != null && onActionClick != null) {
                IconButton(
                    onClick = onActionClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = actionContentDescription,
                        tint = NfcTheme.colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FilamentHexColorFieldRow(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    onOpenColorPicker: () -> Unit,
    colors: androidx.compose.material3.TextFieldColors
) {
    val parsedColor = remember(value) { parseHexColorOrNull(value) }
    val iconTint = if (parsedColor != null) {
        val luminance = 0.299f * parsedColor.red + 0.587f * parsedColor.green + 0.114f * parsedColor.blue
        if (luminance > 0.55f) Color(0xFF101211) else Color.White
    } else {
        NfcTheme.colors.textPrimary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = { if (placeholder.isNotEmpty()) Text(placeholder) },
            prefix = { Text("#", color = NfcTheme.colors.textMuted) },
            singleLine = true,
            shape = NfcTheme.inputShape,
            colors = colors,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(parsedColor ?: NfcTheme.colors.surfaceElevated)
                .border(
                    width = if (parsedColor != null) 2.dp else 1.dp,
                    color = if (parsedColor != null) iconTint else NfcTheme.colors.outlineGhost,
                    shape = CircleShape
                )
                .clickable(onClick = onOpenColorPicker),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Colorize,
                contentDescription = stringResource(ToolsR.string.tools_write_pick_color),
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun FilamentPickerActionRow(
    label: String,
    summaryText: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = NfcTheme.inputShape,
        color = NfcTheme.colors.surfaceElevated,
        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(NfcTheme.inputShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = NfcTheme.colors.textMuted
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = NfcTheme.colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = NfcTheme.colors.accent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
