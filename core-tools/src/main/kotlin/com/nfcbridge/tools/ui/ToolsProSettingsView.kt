package com.nfcbridge.tools.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.storage.VaultPasswordEntry
import com.nfcbridge.ui.settings.SettingsSectionHeader
import com.nfcbridge.ui.settings.SettingsSwitchRow
import com.nfcbridge.ui.settings.SettingsTopBar
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsProSettingsView(
    controller: ToolsController,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val verifyAfterWrite by controller.verifyAfterWrite.collectAsState()
    val historyLimit by controller.historyLimit.collectAsState()
    val autoSaveVault by controller.autoSaveToVault.collectAsState()
    val confirmDangerous by controller.confirmDangerousOps.collectAsState()
    val vaultEntries by controller.passwordVault.entries.collectAsState()

    var showVaultSheet by remember { mutableStateOf(false) }
    var editingVaultEntry by remember { mutableStateOf<VaultPasswordEntry?>(null) }
    var showHistoryLimitMenu by remember { mutableStateOf(false) }
    var revealedId by remember { mutableStateOf<String?>(null) }

    val exportProfilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(controller.profilesRepository.exportProfilesJson().toByteArray())
                }
                Toast.makeText(context, "Perfiles exportados", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Error", Toast.LENGTH_LONG).show()
            }
        }
    }

    val exportHistoryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(controller.historyRepository.exportJson().toByteArray())
                }
                Toast.makeText(context, "Historial exportado", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Error", Toast.LENGTH_LONG).show()
            }
        }
    }

    val importProfilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val n = controller.profilesRepository.importProfilesJson(raw)
                Toast.makeText(context, "$n perfil(es) restaurado(s)", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Error", Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .padding(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SettingsTopBar(
            title = stringResource(ToolsR.string.tools_pro_settings_title),
            onBackClick = onBackClick
        )

        // 1. Preferencias de lectura, escritura e historial
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "Escritura, seguridad e historial")
            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = "Verificación post-escritura",
                        description = "Re-lee automáticamente tras escribir o clonar para detectar grabaciones incompletas",
                        checked = verifyAfterWrite,
                        onCheckedChange = { controller.setVerifyAfterWrite(it) }
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    SettingsSwitchRow(
                        title = "Confirmaciones de seguridad",
                        description = "Exige doble confirmación antes de bloquear tags de forma irreversible",
                        checked = confirmDangerous,
                        onCheckedChange = { controller.setConfirmDangerousOps(it) }
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Límite del historial",
                                style = MaterialTheme.typography.titleSmall,
                                color = NfcTheme.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Máximo de lecturas recientes guardadas localmente",
                                style = MaterialTheme.typography.bodySmall,
                                color = NfcTheme.colors.textMuted,
                                lineHeight = 18.sp
                            )
                        }
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = NfcTheme.colors.surfaceElevated,
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showHistoryLimitMenu = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "$historyLimit",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NfcTheme.colors.textPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = NfcTheme.colors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showHistoryLimitMenu,
                                onDismissRequest = { showHistoryLimitMenu = false }
                            ) {
                                listOf(10, 20, 50, 75, 100, 200).forEach { limit ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "$limit lecturas",
                                                fontWeight = if (historyLimit == limit) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (historyLimit == limit) NfcTheme.colors.accent else NfcTheme.colors.textPrimary
                                            )
                                        },
                                        trailingIcon = if (historyLimit == limit) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = NfcTheme.colors.accent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            controller.setHistoryLimit(limit)
                                            showHistoryLimitMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Bóveda cifrada de contraseñas NFC
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "Bóveda cifrada de contraseñas NFC")
            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsSwitchRow(
                        title = "Guardar claves automáticamente",
                        description = "Al proteger un tag NTAG21x en la pestaña Otros, cifra su UID y clave con Android Keystore",
                        checked = autoSaveVault,
                        onCheckedChange = { controller.setAutoSaveToVault(it) }
                    )
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Llaves guardadas (${vaultEntries.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = NfcTheme.colors.textPrimary
                            )
                            TextButton(onClick = {
                                editingVaultEntry = null
                                showVaultSheet = true
                            }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Agregar", color = NfcTheme.colors.accent)
                            }
                        }
                        if (vaultEntries.isEmpty()) {
                            Text(
                                text = "Aún no hay contraseñas guardadas en la bóveda cifrada.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NfcTheme.colors.textMuted
                            )
                        } else {
                            vaultEntries.forEach { entry ->
                                val revealed = revealedId == entry.id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = NfcTheme.colors.surfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            editingVaultEntry = entry
                                            showVaultSheet = true
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                            Text(entry.label, fontWeight = FontWeight.SemiBold, color = NfcTheme.colors.textPrimary)
                                            Text("UID: ${entry.uidHex}", style = MonoSmall, color = NfcTheme.colors.textMuted)
                                            Text(
                                                text = if (revealed) "PWD: ${entry.passwordHex}" else "PWD: ••••••••",
                                                style = MonoSmall,
                                                color = NfcTheme.colors.accent
                                            )
                                        }
                                        Row {
                                            IconButton(
                                                onClick = { revealedId = if (revealed) null else entry.id },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    if (revealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = null,
                                                    tint = NfcTheme.colors.textMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cb?.setPrimaryClip(ClipData.newPlainText("NFC PWD", entry.passwordHex))
                                                    Toast.makeText(context, "Clave copiada", Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.ContentCopy,
                                                    contentDescription = null,
                                                    tint = NfcTheme.colors.textMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    editingVaultEntry = entry
                                                    showVaultSheet = true
                                                },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = null,
                                                    tint = NfcTheme.colors.textMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { controller.passwordVault.removeEntry(entry.id) },
                                                modifier = Modifier.size(36.dp)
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
                    }
                }
            }
        }

        // 3. Backups y contrato SYNC_DATA
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSectionHeader(title = "Respaldos y sincronización")
            ToolsCard {
                OutlinedButton(
                    onClick = { exportProfilesLauncher.launch("nfc-bridge-tools-profiles.json") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Respaldar perfiles (JSON)")
                }
                OutlinedButton(
                    onClick = { importProfilesLauncher.launch(arrayOf("application/json", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restaurar perfiles (JSON)")
                }
                OutlinedButton(
                    onClick = { exportHistoryLauncher.launch("nfc-bridge-history.json") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Exportar historial completo (JSON)")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = NfcTheme.colors.accent, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Protocolo SYNC_DATA (0x50) listo para sincronización PC ↔ Móvil con Windows Tools.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NfcTheme.colors.textMuted
                    )
                }
            }
        }
    }

    if (showVaultSheet) {
        val currentEntry = editingVaultEntry
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var uid by remember(currentEntry?.id) { mutableStateOf(currentEntry?.uidHex.orEmpty()) }
        var label by remember(currentEntry?.id) { mutableStateOf(currentEntry?.label.orEmpty()) }
        var pwd by remember(currentEntry?.id) { mutableStateOf(currentEntry?.passwordHex.orEmpty()) }

        ModalBottomSheet(
            onDismissRequest = {
                showVaultSheet = false
                editingVaultEntry = null
            },
            sheetState = sheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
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
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = NfcTheme.colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = if (currentEntry != null) "Editar clave de Bóveda" else "Agregar clave a Bóveda",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary
                    )
                }

                OutlinedTextField(
                    value = uid,
                    onValueChange = { uid = it },
                    label = { Text("UID del tag (hex)") },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = NfcTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Etiqueta (ej. Puerta Casa)") },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = NfcTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("Contraseña (4 chars o 8 hex)") },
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
                        onClick = {
                            showVaultSheet = false
                            editingVaultEntry = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = {
                            val parsed = controller.parsePassword4Bytes(pwd)
                            if (uid.trim().isEmpty() || parsed == null) {
                                Toast.makeText(context, "UID y contraseña válidos requeridos", Toast.LENGTH_SHORT).show()
                            } else {
                                controller.passwordVault.savePassword(
                                    uidHex = uid,
                                    label = label,
                                    chipName = currentEntry?.chipName?.ifBlank { "Manual" } ?: "Manual",
                                    passwordHex = parsed.joinToString("") { "%02X".format(it) },
                                    packHex = currentEntry?.packHex ?: "8080",
                                    existingId = currentEntry?.id
                                )
                                showVaultSheet = false
                                editingVaultEntry = null
                            }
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
                        Text("Guardar", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
