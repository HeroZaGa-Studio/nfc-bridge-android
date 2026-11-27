package com.nfcbridge.tools.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.ToolsOperationMode
import com.nfcbridge.tools.tasks.TagTaskRule
import com.nfcbridge.tools.tasks.TaskActionType
import com.nfcbridge.tools.tasks.TaskTriggerType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsTasksScreen(controller: ToolsController) {
    val context = LocalContext.current
    val engine = controller.tasksEngine
    val masterEnabled by engine.tasksMasterEnabled.collectAsState()
    val rules by engine.rules.collectAsState()
    val logs by engine.logs.collectAsState()
    val activeMode by controller.activeOperation.collectAsState()
    val opResult by controller.lastOperationResult.collectAsState()

    var editingRule by remember { mutableStateOf<TagTaskRule?>(null) }
    var showRuleDialog by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }

    val exportTasksLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(engine.exportRulesJson().toByteArray())
                }
                Toast.makeText(context, "Tareas exportadas", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val importTasksLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val count = engine.importRulesJson(raw)
                Toast.makeText(context, "$count tarea(s) importada(s)", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "JSON inválido: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val armedMsg = if (activeMode == ToolsOperationMode.WRITE_TASKS_TAG) {
        "Acerca una etiqueta NFC para grabar el disparador de tareas"
    } else null
    val hasBanner = armedMsg != null || opResult != null

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (hasBanner) {
                item {
                    ToolsOperationBanner(
                        activeMode = activeMode,
                        result = opResult,
                        armedMessage = armedMsg,
                        onCancelMode = { controller.setOperationMode(ToolsOperationMode.INSPECT) },
                        onDismissResult = { controller.setOperationMode(ToolsOperationMode.INSPECT) }
                    )
                }
            }

            // Tarjetas superiores estilo Stitch
            item {
                ToolsStitchActionCard(
                    icon = Icons.Default.Add,
                    title = stringResource(ToolsR.string.tools_tasks_add_title),
                    subtitle = stringResource(ToolsR.string.tools_tasks_add_subtitle),
                    accentBadge = true,
                    onClick = {
                        editingRule = null
                        showRuleDialog = true
                    }
                )
            }

            item {
                ToolsStitchActionCard(
                    icon = Icons.Default.Build,
                    title = stringResource(R.string.tools_write_more_options),
                    subtitle = stringResource(ToolsR.string.tools_tasks_more_subtitle),
                    accentBadge = false,
                    onClick = { showMoreSheet = true }
                )
            }

            item {
                Text(
                    text = stringResource(ToolsR.string.tools_tasks_seq_header, rules.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = NfcTheme.colors.textPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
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
                items(rules, key = { it.id }) { rule ->
                    val idx = rules.indexOfFirst { it.id == rule.id }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                editingRule = rule
                                showRuleDialog = true
                            },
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
                                    text = "${triggerLabel(rule)} • ${actionLabel(rule)}",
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
        }

        // Pie anclado inferior: Grabar tareas en etiqueta
        Button(
            onClick = {
                if (rules.none { it.enabled }) {
                    Toast.makeText(context, "Activa o agrega al menos una tarea primero", Toast.LENGTH_SHORT).show()
                } else {
                    controller.setOperationMode(ToolsOperationMode.WRITE_TASKS_TAG)
                }
            },
            enabled = rules.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 12.dp)
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NfcTheme.colors.accent,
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
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            containerColor = NfcTheme.colors.surfaceCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(ToolsR.string.tools_tasks_master_enable),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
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
                        onCheckedChange = { engine.setMasterEnabled(it) }
                    )
                }

                HorizontalDivider(color = NfcTheme.colors.outlineGhost)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { exportTasksLauncher.launch("nfc_bridge_tasks.json") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exportar", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { importTasksLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Importar", maxLines = 1)
                    }
                }

                if (logs.isNotEmpty()) {
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ejecuciones recientes",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = NfcTheme.colors.textPrimary
                        )
                        TextButton(onClick = { engine.clearLogs() }) {
                            Text("Limpiar", color = NfcTheme.colors.accent)
                        }
                    }
                    logs.take(15).forEach { log ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = NfcTheme.colors.surfaceElevated,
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
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showRuleDialog) {
        TaskRuleEditorDialog(
            initial = editingRule,
            onDismiss = { showRuleDialog = false },
            onSave = { saved ->
                engine.addOrUpdateRule(saved)
                showRuleDialog = false
            }
        )
    }
}

@Composable
private fun TaskRuleEditorDialog(
    initial: TagTaskRule?,
    onDismiss: () -> Unit,
    onSave: (TagTaskRule) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var enabled by remember(initial) { mutableStateOf(initial?.enabled ?: true) }
    var triggerType by remember(initial) { mutableStateOf(initial?.triggerType ?: TaskTriggerType.ANY_TAG) }
    var triggerFilter by remember(initial) { mutableStateOf(initial?.triggerFilter ?: "") }
    var actionType by remember(initial) { mutableStateOf(initial?.actionType ?: TaskActionType.OPEN_URL) }
    var actionParam by remember(initial) { mutableStateOf(initial?.actionParam ?: "") }
    var secondaryParam by remember(initial) { mutableStateOf(initial?.secondaryParam ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nueva tarea NFC" else "Editar tarea NFC") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tarea activa",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NfcTheme.colors.textPrimary
                    )
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it }
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la regla") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Disparador", style = MaterialTheme.typography.labelLarge, color = NfcTheme.colors.accent)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TaskTriggerType.entries.forEach { trig ->
                        FilterChip(
                            selected = triggerType == trig,
                            onClick = { triggerType = trig },
                            label = {
                                Text(
                                    when (trig) {
                                        TaskTriggerType.ANY_TAG -> "Cualquier tag"
                                        TaskTriggerType.BY_UID -> "Por UID específico"
                                        TaskTriggerType.BY_NDEF_CONTAINS -> "Si NDEF contiene texto"
                                    }
                                )
                            }
                        )
                    }
                }
                if (triggerType != TaskTriggerType.ANY_TAG) {
                    OutlinedTextField(
                        value = triggerFilter,
                        onValueChange = { triggerFilter = it },
                        label = {
                            Text(if (triggerType == TaskTriggerType.BY_UID) "UID (ej. 04:AA:BB...)" else "Texto a buscar")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Acción a ejecutar", style = MaterialTheme.typography.labelLarge, color = NfcTheme.colors.accent)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TaskActionType.entries.forEach { act ->
                        FilterChip(
                            selected = actionType == act,
                            onClick = { actionType = act },
                            label = { Text(actionTitle(act)) }
                        )
                    }
                }

                if (actionType != TaskActionType.OPEN_WIFI_SETTINGS && actionType != TaskActionType.OPEN_BLUETOOTH_SETTINGS) {
                    OutlinedTextField(
                        value = actionParam,
                        onValueChange = { actionParam = it },
                        label = { Text(primaryParamLabel(actionType)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (actionType == TaskActionType.WEBHOOK_HTTP || actionType == TaskActionType.SHOW_NOTIFICATION) {
                    OutlinedTextField(
                        value = secondaryParam,
                        onValueChange = { secondaryParam = it },
                        label = {
                            Text(
                                if (actionType == TaskActionType.WEBHOOK_HTTP) "Método (POST / GET)" else "Mensaje secundario"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    TagTaskRule(
                        id = initial?.id ?: UUID.randomUUID().toString(),
                        name = name.trim().ifBlank { actionTitle(actionType) },
                        enabled = enabled,
                        triggerType = triggerType,
                        triggerFilter = triggerFilter.trim(),
                        actionType = actionType,
                        actionParam = actionParam.trim(),
                        secondaryParam = secondaryParam.trim()
                    )
                )
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

private fun actionIcon(type: TaskActionType): ImageVector = when (type) {
    TaskActionType.OPEN_URL -> Icons.Default.OpenInBrowser
    TaskActionType.OPEN_APP -> Icons.Default.Apps
    TaskActionType.WEBHOOK_HTTP -> Icons.Default.Http
    TaskActionType.SHOW_NOTIFICATION -> Icons.Default.Notifications
    TaskActionType.SET_VOLUME_MODE -> Icons.Default.VolumeUp
    TaskActionType.OPEN_WIFI_SETTINGS -> Icons.Default.Wifi
    TaskActionType.OPEN_BLUETOOTH_SETTINGS -> Icons.Default.Bluetooth
    TaskActionType.TOGGLE_SYNC_MODE -> Icons.Default.Sync
}

private fun actionTitle(type: TaskActionType): String = when (type) {
    TaskActionType.OPEN_URL -> "Abrir URL"
    TaskActionType.OPEN_APP -> "Abrir aplicación (package)"
    TaskActionType.WEBHOOK_HTTP -> "Webhook HTTP (GET/POST)"
    TaskActionType.SHOW_NOTIFICATION -> "Mostrar notificación"
    TaskActionType.SET_VOLUME_MODE -> "Sonido / Volumen"
    TaskActionType.OPEN_WIFI_SETTINGS -> "Abrir panel Wi-Fi"
    TaskActionType.OPEN_BLUETOOTH_SETTINGS -> "Abrir Bluetooth"
    TaskActionType.TOGGLE_SYNC_MODE -> "Cambiar modo Sync"
}

private fun primaryParamLabel(type: TaskActionType): String = when (type) {
    TaskActionType.OPEN_URL -> "URL (ej. https://...)"
    TaskActionType.OPEN_APP -> "Package ID (ej. com.spotify.music)"
    TaskActionType.WEBHOOK_HTTP -> "URL Webhook (ej. http://192.168.1.50:8123/...)"
    TaskActionType.SHOW_NOTIFICATION -> "Título de notificación"
    TaskActionType.SET_VOLUME_MODE -> "NORMAL, VIBRATE, SILENT o 0..100"
    TaskActionType.TOGGLE_SYNC_MODE -> "ON, OFF o TOGGLE"
    else -> "Parámetro"
}

private fun triggerLabel(rule: TagTaskRule): String = when (rule.triggerType) {
    TaskTriggerType.ANY_TAG -> "Cualquier tag"
    TaskTriggerType.BY_UID -> "UID ${rule.triggerFilter}"
    TaskTriggerType.BY_NDEF_CONTAINS -> "NDEF contiene '${rule.triggerFilter}'"
}

private fun actionLabel(rule: TagTaskRule): String =
    if (rule.actionParam.isNotBlank()) "${actionTitle(rule.actionType)} (${rule.actionParam})"
    else actionTitle(rule.actionType)

private fun formatTaskTime(ts: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts))
