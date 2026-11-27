package com.nfcbridge.tools.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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

private enum class TasksSubView {
    MAIN,
    ADD_TASK,
    MORE_OPTIONS
}

@Composable
fun ToolsTasksScreen(
    controller: ToolsController,
    onSubViewHeaderChange: (title: String?, onBack: (() -> Unit)?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val engine = controller.tasksEngine
    val masterEnabled by engine.tasksMasterEnabled.collectAsState()
    val rules by engine.rules.collectAsState()
    val logs by engine.logs.collectAsState()
    val activeMode by controller.activeOperation.collectAsState()
    val opResult by controller.lastOperationResult.collectAsState()

    var subView by remember { mutableStateOf(TasksSubView.MAIN) }
    var showClearTasksDialog by remember { mutableStateOf(false) }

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
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(engine.exportRulesJson().toByteArray())
                }
                Toast.makeText(context, "Perfiles de tareas exportados", Toast.LENGTH_SHORT).show()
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
                        Toast.makeText(context, "$label — próximamente", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            TasksSubView.MORE_OPTIONS -> {
                TasksMoreOptionsView(
                    masterEnabled = masterEnabled,
                    onToggleMaster = { engine.setMasterEnabled(it) },
                    onClearList = { showClearTasksDialog = true },
                    onExportProfiles = { exportTasksLauncher.launch("nfc_bridge_tasks.json") },
                    onImportProfiles = { importTasksLauncher.launch(arrayOf("application/json", "*/*")) },
                    onImportFromTag = {
                        Toast.makeText(context, "Importar desde etiqueta — próximamente", Toast.LENGTH_SHORT).show()
                    },
                    logsCount = logs.size,
                    onClearLogs = {
                        engine.clearLogs()
                        Toast.makeText(context, "Registro de ejecuciones limpiado", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            TasksSubView.MAIN -> {
                val armedMsg = if (activeMode == ToolsOperationMode.WRITE_TASKS_TAG) {
                    "Acerca una etiqueta NFC para grabar el disparador de tareas"
                } else null
                val hasBanner = armedMsg != null || opResult != null

                Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(top = 0.dp, bottom = 12.dp),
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
                            items(rules, key = { it.id }) { rule ->
                                val idx = rules.indexOfFirst { it.id == rule.id }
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
                            items(logs.take(10), key = { "${it.timestampMs}_${it.ruleName}" }) { log ->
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
            }
        }
    }

    if (showClearTasksDialog) {
        ClearTasksConfirmDialog(
            onDismiss = { showClearTasksDialog = false },
            onConfirm = {
                engine.clearRules()
                showClearTasksDialog = false
                Toast.makeText(context, "Lista de tareas borrada", Toast.LENGTH_SHORT).show()
            }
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
        title = { Text("¿Limpiar secuencia de tareas?") },
        text = { Text("Se eliminarán todas las tareas configuradas de la lista actual.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Limpiar", color = NfcTheme.colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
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
            TasksSectionLabel("Conectividad y Redes")
        }
        item {
            ToolsCard {
                TaskGroupedRow(Icons.Default.Bolt, "Redes", "Administre sus redes Wi-Fi y Bluetooth") {
                    onCategoryClick("Redes")
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Sync, "Puente PC (NFC Bridge)", "Activar Sync, pausar o entrar en Modo Reposo") {
                    onCategoryClick("Puente PC")
                }
            }
        }

        // 2. Sonido, Pantalla y Configuración
        item {
            TasksSectionLabel("Sistema y Dispositivo")
        }
        item {
            ToolsCard {
                TaskGroupedRow(Icons.AutoMirrored.Filled.VolumeUp, "Sonido y medios de comunicación", "Controles de sonido y volumen") {
                    onCategoryClick("Sonido y medios")
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Brightness6, "Visualización", "Configurar los ajustes de la pantalla") {
                    onCategoryClick("Visualización")
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Settings, "Configuración", "Administrar la configuración de su dispositivo") {
                    onCategoryClick("Configuración")
                }
            }
        }

        // 3. Aplicaciones, Archivos y Lógica
        item {
            TasksSectionLabel("Aplicaciones y Automatización")
        }
        item {
            ToolsCard {
                TaskGroupedRow(Icons.Default.Apps, "Aplicaciones", "Tareas ligadas a las aplicaciones") {
                    onCategoryClick("Aplicaciones")
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Phone, "Teléfono y alertas", "Funciones telefónicas y notificaciones") {
                    onCategoryClick("Teléfono y alertas")
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.FolderOpen, "Operaciones en los archivos", "Gestión de archivos, carpetas y webhooks") {
                    onCategoryClick("Operaciones en archivos")
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Extension, "Diverso", "Otras tareas generales") {
                    onCategoryClick("Diverso")
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Code, "Bloques condicionales", "Incluya sus tareas con condiciones") {
                    onCategoryClick("Bloques condicionales")
                }
            }
        }
    }
}

@Composable
private fun TasksMoreOptionsView(
    masterEnabled: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onClearList: () -> Unit,
    onExportProfiles: () -> Unit,
    onImportProfiles: () -> Unit,
    onImportFromTag: () -> Unit,
    logsCount: Int,
    onClearLogs: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 0.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TasksSectionLabel("Lista y ejecución")
        }
        item {
            ToolsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Switch) { onToggleMaster(!masterEnabled) }
                        .padding(vertical = 4.dp, horizontal = 4.dp),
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
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = NfcTheme.colors.onAccent,
                            checkedTrackColor = NfcTheme.colors.accent,
                            checkedBorderColor = Color.Transparent
                        )
                    )
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.DeleteSweep, "Borrar lista", "Borra la lista actual de tareas", onClick = onClearList)
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(
                    Icons.Default.History,
                    "Limpiar historial de ejecuciones",
                    if (logsCount > 0) "$logsCount registro(s) recientes" else "Sin registros recientes",
                    onClick = onClearLogs
                )
            }
        }

        item {
            TasksSectionLabel("Perfiles y etiquetas")
        }
        item {
            ToolsCard {
                TaskGroupedRow(Icons.Default.Download, "Exportar perfiles de tareas", "Exporta tus tareas en formato JSON", onClick = onExportProfiles)
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.UploadFile, "Importar perfiles de tareas", "Importa tareas desde un archivo JSON", onClick = onImportProfiles)
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                TaskGroupedRow(Icons.Default.Nfc, "Importar tareas desde una etiqueta", "Añadir tareas desde una etiqueta existente", onClick = onImportFromTag)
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
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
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
