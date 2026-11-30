package com.nfcbridge.tools.ui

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import com.nfcbridge.ui.components.DismissKeyboardOnSheetHide
import com.nfcbridge.ui.components.guardedVerticalScroll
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
    onSubViewHeaderChange: (title: String?, onBack: (() -> Unit)?) -> Unit = { _, _ -> },
    isTabActive: Boolean = true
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

    val taskBytes = remember(rules) {
        if (rules.none { it.enabled }) 0
        else NdefCodec.calculateMessageByteSize(controller.buildTaskTriggerNdefSpecs())
    }
    val knownMaxBytes = lastScan?.let { if (it.maxNdefBytes > 0) it.maxNdefBytes else it.totalUserBytes } ?: 0
    val overCapacity = knownMaxBytes > 0 && taskBytes > knownMaxBytes

    var subView by rememberSaveable { mutableStateOf(TasksSubView.MAIN) }
    var showClearTasksDialog by remember { mutableStateOf(false) }
    var showSaveProfileDialog by remember { mutableStateOf(false) }
    var showProfilesDialog by remember { mutableStateOf(false) }

    val addTaskTitle = stringResource(ToolsR.string.tools_tasks_add_title)
    val moreOptionsTitle = stringResource(ToolsR.string.tools_write_more_options)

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

    BackHandler(enabled = isTabActive && subView != TasksSubView.MAIN) {
        subView = TasksSubView.MAIN
    }

    val exportTasksLauncher = rememberJsonExportLauncher(
        exportContentProvider = { engine.exportRulesJson() },
        successToastMessage = context.getString(ToolsR.string.tools_tasks_exported),
        errorToastFormatter = { msg -> "Error: $msg" }
    )

    val importTasksLauncher = rememberJsonImportLauncher(
        onJsonLoaded = { raw ->
            val count = engine.importRulesJson(raw)
            context.getString(ToolsR.string.tools_tasks_imported, count)
        },
        errorToastFormatter = { msg -> context.getString(ToolsR.string.tools_write_invalid_json, msg) }
    )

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
                    onImportProfiles = { importTasksLauncher.launch(arrayOf("application/json", "text/json")) },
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
                    HceActiveBannerCard()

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
                                symbol = com.nfcbridge.ui.components.Symbols.ADD,
                                title = stringResource(ToolsR.string.tools_tasks_add_title),
                                subtitle = stringResource(ToolsR.string.tools_tasks_add_subtitle),
                                accentBadge = true,
                                onClick = { subView = TasksSubView.ADD_TASK }
                            )
                        }

                        item {
                            ToolsStitchActionCard(
                                symbol = com.nfcbridge.ui.components.Symbols.BUILD,
                                title = stringResource(ToolsR.string.tools_write_more_options),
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
                                        text = stringResource(ToolsR.string.tools_read_clear_history),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NfcTheme.colors.accentContent,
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
                                        com.nfcbridge.ui.components.SymbolIcon(
                                            symbol = com.nfcbridge.ui.components.Symbols.DRAG_INDICATOR,
                                            contentDescription = null,
                                            tint = NfcTheme.colors.textMuted,
                                            size = 18.dp
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .background(NfcTheme.colors.surfaceElevated, RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            com.nfcbridge.ui.components.SymbolIcon(
                                                symbol = actionSymbol(rule.actionType),
                                                contentDescription = null,
                                                tint = if (rule.enabled) NfcTheme.colors.accentContent else NfcTheme.colors.textMuted,
                                                size = 19.dp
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
                                                    com.nfcbridge.ui.components.SymbolIcon(symbol = com.nfcbridge.ui.components.Symbols.ARROW_UPWARD, contentDescription = null, tint = NfcTheme.colors.textMuted, size = 16.dp)
                                                }
                                            }
                                            if (rules.size > 1 && idx in 0 until rules.lastIndex) {
                                                IconButton(
                                                    onClick = { engine.moveRule(rule.id, 1) },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    com.nfcbridge.ui.components.SymbolIcon(symbol = com.nfcbridge.ui.components.Symbols.ARROW_DOWNWARD, contentDescription = null, tint = NfcTheme.colors.textMuted, size = 16.dp)
                                                }
                                            }
                                            IconButton(
                                                onClick = { engine.runRuleManually(rule) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                com.nfcbridge.ui.components.SymbolIcon(symbol = com.nfcbridge.ui.components.Symbols.PLAY_ARROW, contentDescription = stringResource(ToolsR.string.tools_tasks_run_now), tint = NfcTheme.colors.accentContent, size = 18.dp)
                                            }
                                            IconButton(
                                                onClick = { engine.deleteRule(rule.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                com.nfcbridge.ui.components.SymbolIcon(symbol = com.nfcbridge.ui.components.Symbols.DELETE, contentDescription = null, tint = NfcTheme.colors.textMuted, size = 18.dp)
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
                                        Text(stringResource(ToolsR.string.tools_action_clear), color = NfcTheme.colors.accentContent)
                                    }
                                }
                            }
                            itemsIndexed(
                                items = recentLogs,
                                key = { _, it -> it.id },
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
                    TagCapacityWriteFooter(
                        buttonText = stringResource(ToolsR.string.tools_tasks_write_tag, taskBytes),
                        buttonEnabled = rules.isNotEmpty(),
                        totalBytes = taskBytes,
                        knownMaxBytes = knownMaxBytes,
                        overCapacity = overCapacity,
                        verifyAfterWrite = verifyAfterWrite,
                        onWriteClick = {
                            if (rules.none { it.enabled }) {
                                Toast.makeText(context, context.getString(ToolsR.string.tools_tasks_enable_one), Toast.LENGTH_SHORT).show()
                            } else {
                                controller.setOperationMode(ToolsOperationMode.WRITE_TASKS_TAG)
                            }
                        }
                    )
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
        val defaultProfileName = stringResource(ToolsR.string.tools_tasks_profile_default_name)
        SaveProfileBottomSheet(
            onSave = { profileName ->
                engine.saveProfile(profileName, defaultProfileName)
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
            itemSubtitle = { prof -> stringResource(ToolsR.string.tools_tasks_profile_rule_count, prof.rules.size) },
            onSelect = { prof ->
                engine.loadProfile(prof.id)
                showProfilesDialog = false
                subView = TasksSubView.MAIN
            },
            onDelete = { prof -> engine.deleteProfile(prof.id) },
            onDismiss = { showProfilesDialog = false }
        )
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
                border = NfcTheme.filledButtonBorder(),
                colors = NfcTheme.filledButtonColors(),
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
                TaskGroupedRow(com.nfcbridge.ui.components.Symbols.BOLT, catNet, stringResource(ToolsR.string.tools_tasks_cat_net_sub)) {
                    onCategoryClick(catNet)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    title = catBridge,
                    subtitle = stringResource(ToolsR.string.tools_tasks_cat_bridge_sub),
                    symbol = com.nfcbridge.ui.components.Symbols.SYNC
                ) {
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
                TaskGroupedRow(com.nfcbridge.ui.components.Symbols.VOLUME_UP, catSound, stringResource(ToolsR.string.tools_tasks_cat_sound_sub)) {
                    onCategoryClick(catSound)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(com.nfcbridge.ui.components.Symbols.BRIGHTNESS_6, catDisplay, stringResource(ToolsR.string.tools_tasks_cat_display_sub)) {
                    onCategoryClick(catDisplay)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(com.nfcbridge.ui.components.Symbols.SETTINGS, catSettings, stringResource(ToolsR.string.tools_tasks_cat_settings_sub)) {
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
                TaskGroupedRow(com.nfcbridge.ui.components.Symbols.APPS, catApps, stringResource(ToolsR.string.tools_tasks_cat_apps_sub)) {
                    onCategoryClick(catApps)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(com.nfcbridge.ui.components.Symbols.PHONE, catPhone, stringResource(ToolsR.string.tools_tasks_cat_phone_sub)) {
                    onCategoryClick(catPhone)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(com.nfcbridge.ui.components.Symbols.FOLDER_OPEN, catFiles, stringResource(ToolsR.string.tools_tasks_cat_files_sub)) {
                    onCategoryClick(catFiles)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(com.nfcbridge.ui.components.Symbols.EXTENSION, catMisc, stringResource(ToolsR.string.tools_tasks_cat_misc_sub)) {
                    onCategoryClick(catMisc)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(com.nfcbridge.ui.components.Symbols.CODE, catCond, stringResource(ToolsR.string.tools_tasks_cat_cond_sub)) {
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
                    com.nfcbridge.ui.components.Symbols.DELETE_SWEEP,
                    stringResource(ToolsR.string.tools_tasks_more_clear_list),
                    stringResource(ToolsR.string.tools_tasks_more_clear_list_sub),
                    onClick = onClearList
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    com.nfcbridge.ui.components.Symbols.BOOKMARK_ADD,
                    stringResource(ToolsR.string.tools_write_opt_save_profile),
                    stringResource(ToolsR.string.tools_tasks_more_save_profile_sub),
                    onClick = onSaveProfile
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    com.nfcbridge.ui.components.Symbols.BOOKMARKS,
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
                    title = stringResource(ToolsR.string.tools_tasks_more_clear_hist),
                    subtitle = if (logsCount > 0) {
                        stringResource(ToolsR.string.tools_tasks_more_clear_hist_recent, logsCount)
                    } else {
                        stringResource(ToolsR.string.tools_tasks_more_clear_hist_empty)
                    },
                    symbol = com.nfcbridge.ui.components.Symbols.DELETE_HISTORY,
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
                    com.nfcbridge.ui.components.Symbols.DOWNLOAD,
                    stringResource(ToolsR.string.tools_tasks_more_export),
                    stringResource(ToolsR.string.tools_tasks_more_export_sub),
                    onClick = onExportProfiles
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    title = stringResource(ToolsR.string.tools_tasks_more_import),
                    subtitle = stringResource(ToolsR.string.tools_tasks_more_import_sub),
                    symbol = com.nfcbridge.ui.components.Symbols.UPLOAD_2,
                    onClick = onImportProfiles
                )
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    com.nfcbridge.ui.components.Symbols.NFC,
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
                    com.nfcbridge.ui.components.Symbols.CONTACTLESS,
                    stringResource(ToolsR.string.tools_write_opt_emulate_hce),
                    stringResource(ToolsR.string.tools_tasks_more_emulate_hce_sub),
                    onClick = onEmulateHce
                )
            }
        }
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
    symbol: Char? = null,
    title: String,
    subtitle: String,
    tint: Color = NfcTheme.colors.accentContent,
    onClick: () -> Unit
) = ToolsGroupedActionRow(
    title = title,
    subtitle = subtitle,
    symbol = symbol,
    tint = tint,
    showChevron = true,
    onClick = onClick
)

private fun actionSymbol(type: TaskActionType): Char = when (type) {
    TaskActionType.OPEN_URL -> com.nfcbridge.ui.components.Symbols.OPEN_IN_BROWSER
    TaskActionType.OPEN_APP -> com.nfcbridge.ui.components.Symbols.APPS
    TaskActionType.WEBHOOK_HTTP -> com.nfcbridge.ui.components.Symbols.HTTP
    TaskActionType.SHOW_NOTIFICATION -> com.nfcbridge.ui.components.Symbols.NOTIFICATIONS
    TaskActionType.SET_VOLUME_MODE -> com.nfcbridge.ui.components.Symbols.VOLUME_UP
    TaskActionType.OPEN_WIFI_SETTINGS -> com.nfcbridge.ui.components.Symbols.WIFI
    TaskActionType.OPEN_BLUETOOTH_SETTINGS -> com.nfcbridge.ui.components.Symbols.BLUETOOTH
    TaskActionType.TOGGLE_SYNC_MODE -> com.nfcbridge.ui.components.Symbols.SYNC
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
