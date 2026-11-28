package com.nfcbridge.tools.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.ime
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.ToolsOperationMode
import com.nfcbridge.tools.hce.NfcBridgeHceRepository
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.tools.tasks.SavedTaskProfile
import com.nfcbridge.tools.tasks.TagTaskRule
import com.nfcbridge.tools.tasks.TaskActionType
import com.nfcbridge.tools.tasks.TaskTriggerType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class TasksSubView {
    MAIN,
    ADD_TASK,
    MORE_OPTIONS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsTasksScreen(
    controller: ToolsController,
    onSubViewHeaderChange: (title: String?, onBack: (() -> Unit)?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = controller.tasksEngine
    val masterEnabled by engine.tasksMasterEnabled.collectAsState()
    val rules by engine.rules.collectAsState()
    val profiles by engine.profiles.collectAsState()
    val logs by engine.logs.collectAsState()
    val lastScan by controller.lastScan.collectAsState()
    val verifyAfterWrite by controller.verifyAfterWrite.collectAsState()
    val hceEnabled by NfcBridgeHceRepository.isEnabled.collectAsState()
    val hceBytes by NfcBridgeHceRepository.ndefBytes.collectAsState()
    val hceServed by NfcBridgeHceRepository.serveCount.collectAsState()

    val taskBytes = remember(rules) {
        if (rules.none { it.enabled }) 0
        else NdefCodec.calculateMessageByteSize(controller.buildTaskTriggerNdefSpecs())
    }
    val knownMaxBytes = lastScan?.let { if (it.maxNdefBytes > 0) it.maxNdefBytes else it.totalUserBytes } ?: 0
    val overCapacity = knownMaxBytes > 0 && taskBytes > knownMaxBytes

    var subView by remember { mutableStateOf(TasksSubView.MAIN) }
    var showClearTasksDialog by remember { mutableStateOf(false) }
    var showSaveProfileDialog by remember { mutableStateOf(false) }
    var showProfilesDialog by remember { mutableStateOf(false) }

    val addTaskTitle = stringResource(ToolsR.string.tools_tasks_add_title)
    val moreOptionsTitle = stringResource(R.string.tools_write_more_options)

    LaunchedEffect(subView, addTaskTitle, moreOptionsTitle) {
        when (subView) {
            TasksSubView.ADD_TASK -> onSubViewHeaderChange(addTaskTitle) { subView = TasksSubView.MAIN }
            TasksSubView.MORE_OPTIONS -> onSubViewHeaderChange(moreOptionsTitle) { subView = TasksSubView.MAIN }
            TasksSubView.MAIN -> onSubViewHeaderChange(null, null)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onSubViewHeaderChange(null, null) }
    }

    BackHandler(enabled = subView != TasksSubView.MAIN) {
        subView = TasksSubView.MAIN
    }

    val exportTasksLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val bytes = engine.exportRulesJson().toByteArray()
                    context.contentResolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_tasks_exported), Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val importTasksLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                    val count = engine.importRulesJson(raw)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_tasks_imported, count), Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_write_invalid_json, e.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    AnimatedContent(
        targetState = subView,
        transitionSpec = {
            if (targetState != TasksSubView.MAIN) {
                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 8 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { -it / 8 })
            } else {
                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 8 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { it / 8 })
            }
        },
        label = "TasksSubViewTransition"
    ) { activeView ->
        when (activeView) {
            TasksSubView.ADD_TASK -> {
                TasksAddCategoryView(
                    onCategoryClick = { label ->
                        Toast.makeText(context, context.getString(ToolsR.string.tools_tasks_coming_soon, label), Toast.LENGTH_SHORT).show()
                    }
                )
            }
            TasksSubView.MORE_OPTIONS -> {
                TasksMoreOptionsView(
                    masterEnabled = masterEnabled,
                    onToggleMaster = { engine.setMasterEnabled(it) },
                    profilesCount = profiles.size,
                    onClearList = { showClearTasksDialog = true },
                    onSaveProfile = {
                        if (rules.isEmpty()) {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_tasks_empty_save_profile), Toast.LENGTH_SHORT).show()
                        } else {
                            showSaveProfileDialog = true
                        }
                    },
                    onManageProfiles = { showProfilesDialog = true },
                    onExportProfiles = { exportTasksLauncher.launch("nfc_bridge_tasks.json") },
                    onImportProfiles = { importTasksLauncher.launch(arrayOf("application/json", "*/*")) },
                    onImportFromTag = {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_tasks_import_tag_soon), Toast.LENGTH_SHORT).show()
                    },
                    onEmulateHce = {
                        val specs = controller.buildTaskTriggerNdefSpecs()
                        if (specs.isEmpty()) {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_tasks_enable_one), Toast.LENGTH_SHORT).show()
                        } else {
                            val bytes = NdefCodec.encodeMessageBytes(specs)
                            val summary = rules.filter { it.enabled }.joinToString(", ") { it.name }
                            NfcBridgeHceRepository.startEmulation(bytes, summary)
                            subView = TasksSubView.MAIN
                        }
                    },
                    logsCount = logs.size,
                    onClearLogs = {
                        engine.clearLogs()
                        Toast.makeText(context, context.getString(ToolsR.string.tools_tasks_logs_cleared), Toast.LENGTH_SHORT).show()
                    }
                )
            }
            TasksSubView.MAIN -> {
                val recentLogs = remember(logs) { logs.take(10) }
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
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(top = 0.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        // Tarjetas superiores estilo Stitch
                        item {
                            ToolsStitchActionCard(
                                icon = Icons.Default.Add,
                                title = stringResource(ToolsR.string.tools_tasks_add_title),
                                subtitle = stringResource(ToolsR.string.tools_tasks_add_subtitle),
                                accentBadge = true,
                                onClick = { subView = TasksSubView.ADD_TASK }
                            )
                        }

                        item {
                            ToolsStitchActionCard(
                                icon = Icons.Default.Build,
                                title = stringResource(R.string.tools_write_more_options),
                                subtitle = stringResource(ToolsR.string.tools_tasks_more_subtitle),
                                accentBadge = false,
                                onClick = { subView = TasksSubView.MORE_OPTIONS }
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
                                    text = stringResource(ToolsR.string.tools_tasks_seq_header, rules.size),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NfcTheme.colors.textPrimary
                                )
                                if (rules.isNotEmpty()) {
                                    Text(
                                        text = stringResource(R.string.tools_read_clear_history),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NfcTheme.colors.accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showClearTasksDialog = true }
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (rules.isEmpty()) {
                            item {
                                ToolsCard {
                                    Text(
                                        text = stringResource(ToolsR.string.tools_tasks_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = NfcTheme.colors.textMuted
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = rules,
                                key = { _, it -> it.id },
                                contentType = { _, _ -> "task_rule" }
                            ) { idx, rule ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = NfcTheme.colors.surfaceCard,
                                    border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DragIndicator,
                                            contentDescription = null,
                                            tint = NfcTheme.colors.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .background(NfcTheme.colors.surfaceElevated, RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = actionIcon(rule.actionType),
                                                contentDescription = null,
                                                tint = if (rule.enabled) NfcTheme.colors.accent else NfcTheme.colors.textMuted,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = rule.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = NfcTheme.colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${triggerLabel(context, rule)} • ${actionLabel(context, rule)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = NfcTheme.colors.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (rules.size > 1 && idx > 0) {
                                                IconButton(
                                                    onClick = { engine.moveRule(rule.id, -1) },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = NfcTheme.colors.textMuted, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            if (rules.size > 1 && idx in 0 until rules.lastIndex) {
                                                IconButton(
                                                    onClick = { engine.moveRule(rule.id, 1) },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = NfcTheme.colors.textMuted, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            IconButton(
                                                onClick = { engine.runRuleManually(rule) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = stringResource(ToolsR.string.tools_tasks_run_now), tint = NfcTheme.colors.accent, modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = { engine.deleteRule(rule.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = NfcTheme.colors.textMuted, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (logs.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(ToolsR.string.tools_tasks_recent_runs),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NfcTheme.colors.textPrimary
                                    )
                                    TextButton(onClick = { engine.clearLogs() }) {
                                        Text(stringResource(ToolsR.string.tools_action_clear), color = NfcTheme.colors.accent)
                                    }
                                }
                            }
                            itemsIndexed(
                                items = recentLogs,
                                key = { idx, it -> "${idx}_${it.timestampMs}_${it.ruleName}" },
                                contentType = { _, _ -> "task_log" }
                            ) { _, log ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = NfcTheme.colors.surfaceCard,
                                    border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(if (log.success) LedGreen else RedDisconnect, CircleShape)
                                        )
                                        Column {
                                            Text(
                                                text = "${formatTaskTime(log.timestampMs)} • ${log.ruleName}",
                                                style = MonoSmall,
                                                color = NfcTheme.colors.textPrimary
                                            )
                                            Text(
                                                text = log.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = NfcTheme.colors.textMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Pie anclado inferior: Grabar tareas + barra de capacidad estimada
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (rules.none { it.enabled }) {
                                    Toast.makeText(context, context.getString(ToolsR.string.tools_tasks_enable_one), Toast.LENGTH_SHORT).show()
                                } else {
                                    controller.setOperationMode(ToolsOperationMode.WRITE_TASKS_TAG)
                                }
                            },
                            enabled = rules.isNotEmpty(),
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
                                text = stringResource(ToolsR.string.tools_tasks_write_tag),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        val refCapBytes = if (knownMaxBytes > 0) knownMaxBytes else 504
                        val pct = (taskBytes.toFloat() / refCapBytes.toFloat()).coerceIn(0f, 1f)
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
                                text = "$taskBytes / $refCapBytes bytes",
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

    if (showClearTasksDialog) {
        ClearTasksConfirmDialog(
            onDismiss = { showClearTasksDialog = false },
            onConfirm = {
                engine.clearRules()
                showClearTasksDialog = false
                Toast.makeText(context, context.getString(ToolsR.string.tools_tasks_list_cleared), Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showSaveProfileDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var profileName by remember { mutableStateOf("") }
        val defaultProfileName = stringResource(ToolsR.string.tools_tasks_profile_default_name)
        ModalBottomSheet(
            onDismissRequest = { showSaveProfileDialog = false },
            sheetState = sheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
            modifier = Modifier.statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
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
                            engine.saveProfile(profileName, defaultProfileName)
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
        ModalBottomSheet(
            onDismissRequest = { showProfilesDialog = false },
            sheetState = sheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            modifier = Modifier.statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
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
                    profiles.forEach { prof: SavedTaskProfile ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NfcTheme.colors.surfaceElevated,
                            border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    engine.loadProfile(prof.id)
                                    showProfilesDialog = false
                                    subView = TasksSubView.MAIN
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
                                        stringResource(ToolsR.string.tools_tasks_profile_rule_count, prof.rules.size),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NfcTheme.colors.textMuted
                                    )
                                }
                                IconButton(onClick = { engine.deleteProfile(prof.id) }) {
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
private fun ClearTasksConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        title = {
            Text(
                text = stringResource(ToolsR.string.tools_tasks_clear_dialog_title),
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.textPrimary
            )
        },
        text = {
            Text(
                text = stringResource(ToolsR.string.tools_tasks_clear_dialog_msg),
                color = NfcTheme.colors.textMuted
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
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
            TextButton(onClick = onDismiss) {
                Text(stringResource(ToolsR.string.tools_action_cancel), color = NfcTheme.colors.textMuted)
            }
        }
    )
}

@Composable
private fun TasksAddCategoryView(
    onCategoryClick: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 0.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Conectividad y Puente
        item {
            TasksSectionLabel(stringResource(ToolsR.string.tools_tasks_sec_net))
        }
        item {
            val catNet = stringResource(ToolsR.string.tools_tasks_cat_net)
            val catBridge = stringResource(ToolsR.string.tools_tasks_cat_bridge)
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                TaskGroupedRow(Icons.Default.Bolt, catNet, stringResource(ToolsR.string.tools_tasks_cat_net_sub)) {
                    onCategoryClick(catNet)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Sync, catBridge, stringResource(ToolsR.string.tools_tasks_cat_bridge_sub)) {
                    onCategoryClick(catBridge)
                }
            }
        }

        // 2. Sonido, Pantalla y Configuración
        item {
            TasksSectionLabel(stringResource(ToolsR.string.tools_tasks_sec_sys))
        }
        item {
            val catSound = stringResource(ToolsR.string.tools_tasks_cat_sound)
            val catDisplay = stringResource(ToolsR.string.tools_tasks_cat_display)
            val catSettings = stringResource(ToolsR.string.tools_tasks_cat_settings)
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                TaskGroupedRow(Icons.AutoMirrored.Filled.VolumeUp, catSound, stringResource(ToolsR.string.tools_tasks_cat_sound_sub)) {
                    onCategoryClick(catSound)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Brightness6, catDisplay, stringResource(ToolsR.string.tools_tasks_cat_display_sub)) {
                    onCategoryClick(catDisplay)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Settings, catSettings, stringResource(ToolsR.string.tools_tasks_cat_settings_sub)) {
                    onCategoryClick(catSettings)
                }
            }
        }

        // 3. Aplicaciones, Archivos y Lógica
        item {
            TasksSectionLabel(stringResource(ToolsR.string.tools_tasks_sec_app))
        }
        item {
            val catApps = stringResource(ToolsR.string.tools_tasks_cat_apps)
            val catPhone = stringResource(ToolsR.string.tools_tasks_cat_phone)
            val catFiles = stringResource(ToolsR.string.tools_tasks_cat_files)
            val catMisc = stringResource(ToolsR.string.tools_tasks_cat_misc)
            val catCond = stringResource(ToolsR.string.tools_tasks_cat_cond)
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                TaskGroupedRow(Icons.Default.Apps, catApps, stringResource(ToolsR.string.tools_tasks_cat_apps_sub)) {
                    onCategoryClick(catApps)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Phone, catPhone, stringResource(ToolsR.string.tools_tasks_cat_phone_sub)) {
                    onCategoryClick(catPhone)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.FolderOpen, catFiles, stringResource(ToolsR.string.tools_tasks_cat_files_sub)) {
                    onCategoryClick(catFiles)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Extension, catMisc, stringResource(ToolsR.string.tools_tasks_cat_misc_sub)) {
                    onCategoryClick(catMisc)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Code, catCond, stringResource(ToolsR.string.tools_tasks_cat_cond_sub)) {
                    onCategoryClick(catCond)
                }
            }
        }
    }
}

@Composable
private fun TasksMoreOptionsView(
    masterEnabled: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    profilesCount: Int,
    onClearList: () -> Unit,
    onSaveProfile: () -> Unit,
    onManageProfiles: () -> Unit,
    onExportProfiles: () -> Unit,
    onImportProfiles: () -> Unit,
    onImportFromTag: () -> Unit,
    onEmulateHce: () -> Unit,
    logsCount: Int,
    onClearLogs: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 0.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TasksSectionLabel(stringResource(ToolsR.string.tools_tasks_more_sec_list))
        }
        item {
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Switch) { onToggleMaster(!masterEnabled) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(ToolsR.string.tools_tasks_master_enable),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = NfcTheme.colors.textPrimary
                        )
                        Text(
                            text = stringResource(ToolsR.string.tools_tasks_master_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.textMuted
                        )
                    }
                    Switch(
                        checked = masterEnabled,
                        onCheckedChange = onToggleMaster,
                        colors = NfcTheme.switchColors()
                    )
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    Icons.Default.DeleteSweep,
                    stringResource(ToolsR.string.tools_tasks_more_clear_list),
                    stringResource(ToolsR.string.tools_tasks_more_clear_list_sub),
                    onClick = onClearList
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    Icons.Default.BookmarkAdd,
                    stringResource(ToolsR.string.tools_write_opt_save_profile),
                    stringResource(ToolsR.string.tools_tasks_more_save_profile_sub),
                    onClick = onSaveProfile
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    Icons.Default.FolderOpen,
                    stringResource(ToolsR.string.tools_write_opt_manage_profiles),
                    if (profilesCount > 0) {
                        stringResource(ToolsR.string.tools_write_opt_manage_profiles_sub, profilesCount)
                    } else {
                        stringResource(ToolsR.string.tools_write_no_saved_profiles)
                    },
                    onClick = onManageProfiles
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    Icons.Default.History,
                    stringResource(ToolsR.string.tools_tasks_more_clear_hist),
                    if (logsCount > 0) {
                        stringResource(ToolsR.string.tools_tasks_more_clear_hist_recent, logsCount)
                    } else {
                        stringResource(ToolsR.string.tools_tasks_more_clear_hist_empty)
                    },
                    onClick = onClearLogs
                )
            }
        }

        item {
            TasksSectionLabel(stringResource(ToolsR.string.tools_tasks_more_sec_profiles))
        }
        item {
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                TaskGroupedRow(
                    Icons.Default.Download,
                    stringResource(ToolsR.string.tools_tasks_more_export),
                    stringResource(ToolsR.string.tools_tasks_more_export_sub),
                    onClick = onExportProfiles
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    Icons.Default.UploadFile,
                    stringResource(ToolsR.string.tools_tasks_more_import),
                    stringResource(ToolsR.string.tools_tasks_more_import_sub),
                    onClick = onImportProfiles
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    Icons.Default.Nfc,
                    stringResource(ToolsR.string.tools_tasks_more_import_tag),
                    stringResource(ToolsR.string.tools_tasks_more_import_tag_sub),
                    onClick = onImportFromTag
                )
            }
        }

        item {
            TasksSectionLabel(stringResource(ToolsR.string.tools_write_section_emulation))
        }
        item {
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                TaskGroupedRow(
                    Icons.Default.Contactless,
                    stringResource(ToolsR.string.tools_write_opt_emulate_hce),
                    stringResource(ToolsR.string.tools_tasks_more_emulate_hce_sub),
                    onClick = onEmulateHce
                )
            }
        }
    }
}

@Composable
private fun TasksSubHeader(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = NfcTheme.colors.textPrimary
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = NfcTheme.colors.textPrimary
        )
    }
}

@Composable
private fun TasksSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = NfcTheme.colors.textPrimary
    )
}

@Composable
private fun TaskGroupedRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = NfcTheme.colors.accent,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = NfcTheme.colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = NfcTheme.colors.textMuted
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = NfcTheme.colors.textMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

private fun actionIcon(type: TaskActionType): ImageVector = when (type) {
    TaskActionType.OPEN_URL -> Icons.Default.OpenInBrowser
    TaskActionType.OPEN_APP -> Icons.Default.Apps
    TaskActionType.WEBHOOK_HTTP -> Icons.Default.Http
    TaskActionType.SHOW_NOTIFICATION -> Icons.Default.Notifications
    TaskActionType.SET_VOLUME_MODE -> Icons.AutoMirrored.Filled.VolumeUp
    TaskActionType.OPEN_WIFI_SETTINGS -> Icons.Default.Wifi
    TaskActionType.OPEN_BLUETOOTH_SETTINGS -> Icons.Default.Bluetooth
    TaskActionType.TOGGLE_SYNC_MODE -> Icons.Default.Sync
}

private fun actionTitle(context: android.content.Context, type: TaskActionType): String = when (type) {
    TaskActionType.OPEN_URL -> context.getString(ToolsR.string.tools_tasks_act_url)
    TaskActionType.OPEN_APP -> context.getString(ToolsR.string.tools_tasks_act_app)
    TaskActionType.WEBHOOK_HTTP -> "Webhook HTTP (GET/POST)"
    TaskActionType.SHOW_NOTIFICATION -> context.getString(ToolsR.string.tools_tasks_act_notif)
    TaskActionType.SET_VOLUME_MODE -> context.getString(ToolsR.string.tools_tasks_act_vol)
    TaskActionType.OPEN_WIFI_SETTINGS -> context.getString(ToolsR.string.tools_tasks_act_wifi)
    TaskActionType.OPEN_BLUETOOTH_SETTINGS -> context.getString(ToolsR.string.tools_tasks_act_bt)
    TaskActionType.TOGGLE_SYNC_MODE -> context.getString(ToolsR.string.tools_tasks_act_sync)
}

private fun triggerLabel(context: android.content.Context, rule: TagTaskRule): String = when (rule.triggerType) {
    TaskTriggerType.ANY_TAG -> context.getString(ToolsR.string.tools_tasks_trig_any)
    TaskTriggerType.BY_UID -> "UID ${rule.triggerFilter}"
    TaskTriggerType.BY_NDEF_CONTAINS -> context.getString(ToolsR.string.tools_tasks_trig_ndef, rule.triggerFilter)
}

private fun actionLabel(context: android.content.Context, rule: TagTaskRule): String =
    if (rule.actionParam.isNotBlank()) "${actionTitle(context, rule.actionType)} (${rule.actionParam})"
    else actionTitle(context, rule.actionType)

private val taskDateFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("HH:mm:ss", Locale.getDefault())
}

private fun formatTaskTime(ts: Long): String =
    taskDateFormatter.get()?.format(Date(ts)).orEmpty()
