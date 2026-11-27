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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.tools.PendingPasswordParams
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.ToolsOperationMode
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsOtherScreen(controller: ToolsController) {
    val context = LocalContext.current
    val activeMode by controller.activeOperation.collectAsState()
    val opResult by controller.lastOperationResult.collectAsState()
    val lastDump by controller.lastDump.collectAsState()
    val cloneTemplate by controller.cloneTemplateRecords.collectAsState()
    val cloneCount by controller.cloneCount.collectAsState()
    val rawHistory by controller.rawConsoleHistory.collectAsState()
    val profiles by controller.profilesRepository.profiles.collectAsState()
    val bridgeConnState by controller.bridgeConnectionState.collectAsState()

    var lockStep by remember { mutableStateOf(0) } // 1 = primer aviso, 2 = confirmación final
    var passwordDialogMode by remember { mutableStateOf<ToolsOperationMode?>(null) }
    var pwdInput by remember { mutableStateOf("") }
    var pwdStartPage by remember { mutableStateOf("4") }
    var rawCmdInput by remember { mutableStateOf("30 00") }
    var showPcSyncDialog by remember { mutableStateOf(false) }

    val exportSyncProfilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(controller.profilesRepository.exportProfilesJson().toByteArray())
                }
                Toast.makeText(context, "Perfiles exportados para PC", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Error exportando: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val importSyncProfilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val count = controller.profilesRepository.importProfilesJson(raw)
                Toast.makeText(context, "$count perfil(es) importado(s)", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Error importando: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val saveBinLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val dump = lastDump
        if (uri != null && dump != null && dump.rawDump.isNotEmpty()) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(dump.rawDump)
                }
                Toast.makeText(context, "Dump .bin guardado (${dump.rawDump.size} B)", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Error guardando .bin: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val loadBinLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.readBytes()
                if (bytes != null && bytes.isNotEmpty()) {
                    controller.prepareDumpForWrite(bytes)
                } else {
                    Toast.makeText(context, "El archivo .bin está vacío", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error leyendo .bin: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val armedMessage = when (activeMode) {
        ToolsOperationMode.CLONE_ONCE ->
            if (cloneTemplate.isEmpty()) "Paso 1/2: acerca la etiqueta ORIGEN para copiar"
            else "Paso 2/2: acerca la etiqueta DESTINO para clonar"
        ToolsOperationMode.CLONE_LOOP ->
            if (cloneTemplate.isEmpty()) "Clonado continuo: acerca primero la etiqueta ORIGEN"
            else "Clonado continuo ($cloneCount grabados): acerca siguiente etiqueta DESTINO"
        ToolsOperationMode.WIPE -> "Acerca la etiqueta para BORRAR su contenido NDEF"
        ToolsOperationMode.FORMAT -> "Acerca la etiqueta para FORMATEAR a NDEF limpio"
        ToolsOperationMode.LOCK -> "ADVERTENCIA: acerca la etiqueta para BLOQUEARLA permanentemente"
        ToolsOperationMode.SET_PASSWORD -> "Acerca la etiqueta NTAG21x para establecer contraseña"
        ToolsOperationMode.REMOVE_PASSWORD -> "Acerca la etiqueta protegida para quitar contraseña"
        ToolsOperationMode.DUMP_READ -> "Acerca la etiqueta para leer toda su memoria (.bin)"
        ToolsOperationMode.DUMP_WRITE -> "Acerca la etiqueta destino para grabar el dump .bin"
        ToolsOperationMode.RAW_COMMAND -> "Acerca la etiqueta para enviar: ${rawCmdInput.trim()}"
        else -> null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedToolsOperationBanner(
            activeMode = activeMode,
            result = opResult,
            armedMessage = armedMessage,
            onCancelMode = {
                controller.resetCloneTemplate()
                controller.setOperationMode(ToolsOperationMode.INSPECT)
            },
            onDismissResult = { controller.setOperationMode(ToolsOperationMode.INSPECT) }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 0.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Acciones de etiqueta
        item {
            Text(
                text = stringResource(R.string.tools_other_section_tag),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.textPrimary
            )
        }
        item {
            ToolsCard {
                OtherActionRow(Icons.Default.ContentCopy, "Copiar una etiqueta", "Lee el origen y lo replica en otro tag") {
                    controller.resetCloneTemplate()
                    controller.setOperationMode(ToolsOperationMode.CLONE_ONCE)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(Icons.Default.AllInclusive, "Copiar indefinidamente", "Clona el mismo contenido en múltiples tags seguidos") {
                    controller.resetCloneTemplate()
                    controller.setOperationMode(ToolsOperationMode.CLONE_LOOP)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(Icons.Default.DeleteSweep, "Borrar etiqueta", "Escribe un registro NDEF vacío verificando tras grabar") {
                    controller.setOperationMode(ToolsOperationMode.WIPE)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(Icons.Default.CleaningServices, "Formatear memoria", "Reinicia formato NDEF / TLV de fábrica") {
                    controller.setOperationMode(ToolsOperationMode.FORMAT)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(
                    icon = Icons.Default.Lock,
                    title = "Bloquear etiqueta (Solo lectura)",
                    subtitle = "Irreversible — requiere doble confirmación",
                    tint = RedDisconnect
                ) {
                    lockStep = 1
                }
            }
        }

        // 2. Memoria y Dumps .bin
        item {
            Text(
                text = stringResource(R.string.tools_other_section_memory),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.textPrimary
            )
        }
        item {
            ToolsCard {
                OtherActionRow(Icons.Default.Memory, "Leer la memoria (Hex + ASCII)", "Inspecciona página por página y prepara dump .bin") {
                    controller.setOperationMode(ToolsOperationMode.DUMP_READ)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(Icons.Default.UploadFile, "Escribir Dump (.bin)", "Selecciona un archivo .bin y grábalo con verificación") {
                    loadBinLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                }
                val dump = lastDump
                if (dump != null && dump.success && dump.rawDump.isNotEmpty()) {
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    OutlinedButton(
                        onClick = {
                            val fname = "${dump.chipFamily.name.lowercase()}_${dump.uidHex}.bin"
                            saveBinLauncher.launch(fname)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Guardar último dump (${dump.rawDump.size} B)")
                    }
                }
            }
        }

        if (lastDump != null && lastDump!!.pages.isNotEmpty()) {
            item {
                val dump = lastDump!!
                ToolsCard {
                    Text(
                        text = "Visor Hex + ASCII (${dump.chipFamily.displayName} • ${dump.pages.size} páginas)",
                        style = MaterialTheme.typography.labelLarge,
                        color = NfcTheme.colors.accent
                    )
                    dump.pages.take(64).forEach { page ->
                        val hex = page.bytes.joinToString(" ") { "%02X".format(it) }
                        val ascii = page.bytes.map { b ->
                            val ch = b.toInt() and 0xFF
                            if (ch in 32..126) ch.toChar() else '.'
                        }.joinToString("")
                        Text(
                            text = "%03d │ %-12s │ %-4s │ %s".format(page.pageIndex, hex, ascii, page.label),
                            style = MonoSmall,
                            color = NfcTheme.colors.textPrimary
                        )
                    }
                    if (dump.pages.size > 64) {
                        Text(
                            text = "... (${dump.pages.size - 64} páginas adicionales incluidas al guardar el archivo .bin)",
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.textMuted
                        )
                    }
                }
            }
        }

        // 3. Seguridad y Contraseñas
        item {
            Text(
                text = stringResource(R.string.tools_other_section_security),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.textPrimary
            )
        }
        item {
            ToolsCard {
                OtherActionRow(Icons.Default.Key, "Establecer contraseña (NTAG21x)", "Protege escritura con PWD de 4 bytes") {
                    pwdInput = ""
                    pwdStartPage = "4"
                    passwordDialogMode = ToolsOperationMode.SET_PASSWORD
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(Icons.Default.KeyOff, "Eliminar contraseña (NTAG21x)", "Autentica con PWD_AUTH y libera páginas") {
                    pwdInput = ""
                    passwordDialogMode = ToolsOperationMode.REMOVE_PASSWORD
                }
            }
        }

        // 4. Sincronización con PC (Puente Desktop)
        item {
            Text(
                text = stringResource(ToolsR.string.tools_other_pc_sync_section),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.textPrimary
            )
        }
        item {
            ToolsCard {
                OtherActionRow(
                    icon = Icons.Default.Sync,
                    title = stringResource(ToolsR.string.tools_other_pc_sync_title),
                    subtitle = stringResource(ToolsR.string.tools_other_pc_sync_desc)
                ) {
                    showPcSyncDialog = true
                }
            }
        }

        // 4. Consola NFC avanzada
        item {
            Text(
                text = stringResource(R.string.tools_other_section_console),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.textPrimary
            )
        }
        item {
            ToolsCard {
                OutlinedTextField(
                    value = rawCmdInput,
                    onValueChange = { rawCmdInput = it },
                    label = { Text("Comando hexadecimal (ej. 60 ó 30 00)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (NdefCodec.hexToBytes(rawCmdInput).isEmpty()) {
                            Toast.makeText(context, "Ingresa bytes hexadecimales pares", Toast.LENGTH_SHORT).show()
                        } else {
                            controller.prepareRawCommandHex(rawCmdInput)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.accent,
                        contentColor = NfcTheme.colors.onAccent
                    )
                ) {
                    Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Armar envío al apoyar etiqueta")
                }
            }
        }

        if (rawHistory.isNotEmpty()) {
            items(rawHistory.take(15), key = { it.timestampMs }) { entry ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NfcTheme.colors.surfaceCard,
                    border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(text = "TX > ${entry.commandHex}", style = MonoSmall, color = NfcTheme.colors.textMuted)
                        Text(
                            text = "RX < ${entry.responseHex}",
                            style = MonoSmall,
                            color = if (entry.isError) RedDisconnect else LedGreen
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    // Doble confirmación para bloqueo permanente
    if (lockStep == 1) {
        AlertDialog(
            onDismissRequest = { lockStep = 0 },
            title = { Text("Bloqueo permanente (Paso 1/2)") },
            text = { Text("Una vez bloqueada la etiqueta en solo lectura, NUNCA podrá volver a escribirse ni borrarse. ¿Continuar?") },
            confirmButton = {
                TextButton(onClick = { lockStep = 2 }) {
                    Text("Continuar", color = RedDisconnect)
                }
            },
            dismissButton = {
                TextButton(onClick = { lockStep = 0 }) { Text("Cancelar") }
            }
        )
    } else if (lockStep == 2) {
        AlertDialog(
            onDismissRequest = { lockStep = 0 },
            title = { Text("Confirmación final (Paso 2/2)") },
            text = { Text("Confirma que deseas armar el bloqueo irreversible de la próxima etiqueta que acerques.") },
            confirmButton = {
                TextButton(onClick = {
                    lockStep = 0
                    controller.setOperationMode(ToolsOperationMode.LOCK)
                }) {
                    Text("SÍ, BLOQUEAR", color = RedDisconnect, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { lockStep = 0 }) { Text("Cancelar") }
            }
        )
    }

    passwordDialogMode?.let { mode ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { passwordDialogMode = null },
            sheetState = sheetState,
            containerColor = NfcTheme.colors.surfaceCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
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
                            imageVector = if (mode == ToolsOperationMode.SET_PASSWORD) Icons.Default.Key else Icons.Default.KeyOff,
                            contentDescription = null,
                            tint = NfcTheme.colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = if (mode == ToolsOperationMode.SET_PASSWORD) "Establecer contraseña" else "Eliminar contraseña",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary
                    )
                }

                OutlinedTextField(
                    value = pwdInput,
                    onValueChange = { pwdInput = it },
                    label = { Text("Contraseña (4 caracteres ó 8 hex, ej. 1234)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (mode == ToolsOperationMode.SET_PASSWORD) {
                    OutlinedTextField(
                        value = pwdStartPage,
                        onValueChange = { pwdStartPage = it.filter { c -> c.isDigit() } },
                        label = { Text("Proteger desde página (ej. 4)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { passwordDialogMode = null },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = {
                            if (controller.parsePassword4Bytes(pwdInput) == null) {
                                Toast.makeText(context, "Ingresa exactamente 4 caracteres u 8 dígitos hex", Toast.LENGTH_SHORT).show()
                            } else {
                                controller.preparePasswordParams(
                                    PendingPasswordParams(
                                        pwdHexOrAscii = pwdInput,
                                        protectFromPage = pwdStartPage.toIntOrNull() ?: 4
                                    )
                                )
                                controller.setOperationMode(mode)
                                passwordDialogMode = null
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
                        Text("Armar", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showPcSyncDialog) {
        val isPcConnected = bridgeConnState is ConnectionState.Connected
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPcSyncDialog = false },
            sheetState = sheetState,
            containerColor = NfcTheme.colors.surfaceCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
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
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            tint = NfcTheme.colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(ToolsR.string.tools_other_pc_sync_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary
                    )
                }

                Text(
                    text = if (isPcConnected) {
                        "Enlace PC conectado. Puedes enviar perfiles NDEF o dumps .bin directo a NFC Bridge Tools en Windows."
                    } else {
                        "Sync con PC no está conectado ahora mismo. Activa Sync en el encabezado superior para transferir en vivo, o intercambia por archivo JSON."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = NfcTheme.colors.textMuted
                )
                Button(
                    onClick = {
                        if (controller.syncProfilesToPc()) {
                            Toast.makeText(context, "${profiles.size} perfil(es) enviados a PC", Toast.LENGTH_SHORT).show()
                            showPcSyncDialog = false
                        } else {
                            Toast.makeText(context, "Conecta Sync con tu PC primero", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = isPcConnected && profiles.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.accent,
                        contentColor = NfcTheme.colors.onAccent
                    )
                ) {
                    Text("Enviar perfiles a PC (${profiles.size})", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = {
                        if (controller.syncLastDumpToPc()) {
                            Toast.makeText(context, "Dump .bin enviado a PC", Toast.LENGTH_SHORT).show()
                            showPcSyncDialog = false
                        } else {
                            Toast.makeText(context, "Conecta Sync con PC y lee un dump .bin primero", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = isPcConnected && lastDump?.success == true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Enviar último dump (.bin) a PC")
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { exportSyncProfilesLauncher.launch("nfc_bridge_profiles.json") },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Exportar JSON", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { importSyncProfilesLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Importar JSON", maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun OtherActionRow(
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
    }
}
