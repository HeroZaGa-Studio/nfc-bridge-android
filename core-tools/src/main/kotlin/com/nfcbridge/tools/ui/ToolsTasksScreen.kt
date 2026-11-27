package com.nfcbridge.tools.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.tasks.TagTaskRule
import com.nfcbridge.tools.tasks.TaskActionType
import com.nfcbridge.tools.tasks.TaskTriggerType
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun ToolsTasksScreen(controller: ToolsController) {
    val engine = controller.tasksEngine
    val masterEnabled by engine.tasksMasterEnabled.collectAsState()
    val rules by engine.rules.collectAsState()
    val logs by engine.logs.collectAsState()

    var editingRule by remember { mutableStateOf<TagTaskRule?>(null) }
    var showRuleDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ToolsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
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

                Button(
                    onClick = {
                        editingRule = null
                        showRuleDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.accent,
                        contentColor = NfcTheme.colors.onAccent
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(ToolsR.string.tools_tasks_add))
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
            items(rules, key = { it.id }) { rule ->
                ToolsCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingRule = rule
                                showRuleDialog = true
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = actionIcon(rule.actionType),
                                contentDescription = null,
                                tint = NfcTheme.colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = rule.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NfcTheme.colors.textPrimary
                                )
                                Text(
                                    text = "${triggerLabel(rule)} → ${actionLabel(rule)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NfcTheme.colors.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { engine.toggleRuleEnabled(rule.id, it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = { engine.runRuleManually(rule) },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(ToolsR.string.tools_tasks_run_now))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(onClick = { engine.deleteRule(rule.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = NfcTheme.colors.textMuted)
                        }
                    }
                }
            }
        }

        if (logs.isNotEmpty()) {
            item {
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
            }
            items(logs.take(15), key = { "${it.timestampMs}_${it.ruleName}" }) { log ->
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
        item { Spacer(modifier = Modifier.height(12.dp)) }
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
                        enabled = initial?.enabled ?: true,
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
