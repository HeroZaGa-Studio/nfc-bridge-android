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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.tasks.TaskActionType
import com.nfcbridge.tools.viewmodel.ToolsUiState
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Tools Tab 4 ("Tareas"): Create, toggle, and inspect live tag-triggered NFC automations.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsTasksTab(
    toolsState: ToolsUiState,
    onAddRule: (name: String, triggerUid: String, actionType: TaskActionType, payload: String) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors
    var ruleName by remember { mutableStateOf("") }
    var triggerUid by remember { mutableStateOf("") }
    var selectedAction by remember { mutableStateOf(TaskActionType.OPEN_URL) }
    var payload by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // New Automation Rule Builder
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Nueva tarea NFC",
                            tint = ext.accent
                        )
                        Text(
                            text = "NUEVA AUTOMATIZACIÓN NFC",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textMuted
                        )
                    }

                    OutlinedTextField(
                        value = ruleName,
                        onValueChange = { ruleName = it },
                        label = { Text("Nombre de la tarea") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_name_input")
                    )

                    OutlinedTextField(
                        value = triggerUid,
                        onValueChange = { triggerUid = it.uppercase() },
                        label = { Text("UID disparador (vacío = cualquier etiqueta)") },
                        placeholder = {
                            Text(
                                toolsState.lastReadUid ?: "04:A1:7C:22",
                                style = NfcMonoTextStyle
                            )
                        },
                        singleLine = true,
                        textStyle = NfcMonoTextStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_uid_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TaskActionType.entries.forEach { action ->
                            FilterChip(
                                selected = selectedAction == action,
                                onClick = { selectedAction = action },
                                label = { Text(action.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.accentSoft,
                                    selectedLabelColor = ext.onAccentSoft
                                ),
                                modifier = Modifier.testTag("task_action_${action.name.lowercase()}")
                            )
                        }
                    }

                    if (selectedAction != TaskActionType.TOGGLE_BRIDGE) {
                        OutlinedTextField(
                            value = payload,
                            onValueChange = { payload = it },
                            label = {
                                Text(
                                    when (selectedAction) {
                                        TaskActionType.OPEN_URL -> "URL a abrir (vacío = usar NDEF)"
                                        TaskActionType.COPY_CLIPBOARD -> "Texto a copiar (vacío = usar NDEF)"
                                        TaskActionType.LAUNCH_APP -> "Package Name de la app"
                                        TaskActionType.TOGGLE_BRIDGE -> ""
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_payload_input")
                        )
                    }

                    Button(
                        onClick = {
                            onAddRule(ruleName, triggerUid, selectedAction, payload)
                            ruleName = ""
                            triggerUid = ""
                            payload = ""
                        },
                        enabled = ruleName.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.accent,
                            contentColor = ext.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_create_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("  Crear regla automática")
                    }
                }
            }
        }

        // Configured Rules
        item {
            Text(
                text = "REGLAS CONFIGURADAS (${toolsState.automationRules.size})",
                style = MaterialTheme.typography.labelMedium,
                color = ext.textMuted
            )
        }

        if (toolsState.automationRules.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceCard,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Crea reglas para ejecutar acciones automáticas al acercar etiquetas NFC (en modo local).",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(toolsState.automationRules, key = { it.id }) { rule ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceCard,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = rule.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${rule.actionType.label} • UID: ${rule.triggerUid.ifBlank { "Cualquiera" }}",
                                style = NfcMonoTextStyle,
                                color = ext.textMuted
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { onToggleRule(rule.id) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ext.onAccent,
                                    checkedTrackColor = ext.accent
                                ),
                                modifier = Modifier.testTag("task_toggle_${rule.id}")
                            )
                            IconButton(
                                onClick = { onDeleteRule(rule.id) },
                                modifier = Modifier.testTag("task_delete_${rule.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Eliminar tarea",
                                    tint = ext.redDisconnect
                                )
                            }
                        }
                    }
                }
            }
        }

        // Execution History
        if (toolsState.executionLogs.isNotEmpty()) {
            item {
                Text(
                    text = "HISTORIAL DE EJECUCIONES",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textMuted
                )
            }
            items(toolsState.executionLogs) { log ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.surfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${log.ruleName} (${log.tagUid})",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.ledGreen
                        )
                        Text(
                            text = log.resultSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
