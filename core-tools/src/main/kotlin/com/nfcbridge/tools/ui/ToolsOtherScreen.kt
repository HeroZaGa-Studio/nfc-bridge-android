package com.nfcbridge.tools.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyOff
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.tools.PendingPasswordParams
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.RawConsoleEntry
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.ToolsOperationMode
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.tools.nfc.NfcIoClass
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.DismissKeyboardOnSheetHide
import com.nfcbridge.ui.components.NfcModalBottomSheet
import com.nfcbridge.ui.components.guardSheetLazyScroll
import com.nfcbridge.ui.components.guardedVerticalScroll
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class DangerousConfirmAction {
    WIPE,
    FORMAT,
    DUMP_WRITE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsOtherScreen(
    controller: ToolsController,
    onSubViewHeaderChange: (title: String?, onBack: (() -> Unit)?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lastDump by controller.lastDump.collectAsState()
    val rawHistory by controller.rawConsoleHistory.collectAsState()
    val profiles by controller.profilesRepository.profiles.collectAsState()
    val bridgeConnState by controller.bridgeConnectionState.collectAsState()
    val confirmDangerousOps by controller.confirmDangerousOps.collectAsState()

    var showAdvancedCommands by rememberSaveable { mutableStateOf(false) }
    var showAdvancedDisclaimer by remember { mutableStateOf(false) }
    var lockStep by remember { mutableIntStateOf(0) } // 1 = primer aviso, 2 = confirmación final
    var pendingDangerousConfirm by remember { mutableStateOf<DangerousConfirmAction?>(null) }
    var pendingDumpBytes by remember { mutableStateOf<ByteArray?>(null) }
    var passwordDialogMode by remember { mutableStateOf<ToolsOperationMode?>(null) }
    var pwdInput by remember { mutableStateOf("") }
    var pwdStartPage by remember { mutableStateOf("4") }
    var showPcSyncDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = showAdvancedCommands) {
        showAdvancedCommands = false
    }

    LaunchedEffect(showAdvancedCommands) {
        if (showAdvancedCommands) {
            onSubViewHeaderChange(context.getString(ToolsR.string.tools_other_adv_header)) { showAdvancedCommands = false }
        } else {
            onSubViewHeaderChange(null, null)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onSubViewHeaderChange(null, null) }
    }

    val exportSyncProfilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val bytes = controller.profilesRepository.exportProfilesJson().toByteArray()
                    context.contentResolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_other_export_pc_ok), Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_write_export_error, e.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val importSyncProfilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                    val count = controller.profilesRepository.importProfilesJson(raw)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_write_profiles_imported, count), Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_other_import_error, e.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val saveBinLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val dump = lastDump
        if (uri != null && dump != null && dump.rawDump.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out -> out.write(dump.rawDump) }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_other_bin_saved, dump.rawDump.size), Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_other_bin_save_err, e.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    val loadBinLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val bytes = context.contentResolver.openInputStream(uri)?.readBytes()
                    withContext(Dispatchers.Main) {
                        if (bytes != null && bytes.isNotEmpty()) {
                            if (confirmDangerousOps) {
                                pendingDumpBytes = bytes
                                pendingDangerousConfirm = DangerousConfirmAction.DUMP_WRITE
                            } else {
                                controller.prepareDumpForWrite(bytes)
                            }
                        } else {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_other_bin_empty), Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_other_bin_read_err, e.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    AnimatedContent(
        targetState = showAdvancedCommands,
        transitionSpec = {
            if (targetState) {
                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 5 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { -it / 5 })
            } else {
                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 5 }) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { it / 5 })
            }
        },
        label = "OtherSubViewTransition"
    ) { inAdvanced ->
        if (inAdvanced) {
            ToolsAdvancedCommandsView(
                controller = controller,
                rawHistory = rawHistory
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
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
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                OtherActionRow(Icons.Default.ContentCopy, stringResource(ToolsR.string.tools_other_clone_once), stringResource(ToolsR.string.tools_other_clone_once_sub)) {
                    controller.resetCloneTemplate()
                    controller.setOperationMode(ToolsOperationMode.CLONE_ONCE)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(Icons.Default.AllInclusive, stringResource(ToolsR.string.tools_other_clone_loop), stringResource(ToolsR.string.tools_other_clone_loop_sub)) {
                    controller.resetCloneTemplate()
                    controller.setOperationMode(ToolsOperationMode.CLONE_LOOP)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(
                    painter = painterResource(ToolsR.drawable.ic_symbols_ink_eraser),
                    title = stringResource(ToolsR.string.tools_other_wipe),
                    subtitle = stringResource(ToolsR.string.tools_other_wipe_sub)
                ) {
                    if (confirmDangerousOps) {
                        pendingDangerousConfirm = DangerousConfirmAction.WIPE
                    } else {
                        controller.setOperationMode(ToolsOperationMode.WIPE)
                    }
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(Icons.Default.CleaningServices, stringResource(ToolsR.string.tools_other_format), stringResource(ToolsR.string.tools_other_format_sub)) {
                    if (confirmDangerousOps) {
                        pendingDangerousConfirm = DangerousConfirmAction.FORMAT
                    } else {
                        controller.setOperationMode(ToolsOperationMode.FORMAT)
                    }
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(
                    icon = Icons.Default.Lock,
                    title = stringResource(ToolsR.string.tools_other_lock),
                    subtitle = stringResource(ToolsR.string.tools_other_lock_sub)
                ) {
                    lockStep = if (confirmDangerousOps) 1 else 2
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
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                OtherActionRow(Icons.Default.Memory, stringResource(ToolsR.string.tools_other_dump_read), stringResource(ToolsR.string.tools_other_dump_read_sub)) {
                    controller.setOperationMode(ToolsOperationMode.DUMP_READ)
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(
                    painter = painterResource(ToolsR.drawable.ic_symbols_file_export),
                    title = stringResource(ToolsR.string.tools_other_dump_write),
                    subtitle = stringResource(ToolsR.string.tools_other_dump_write_sub)
                ) {
                    loadBinLauncher.launch(arrayOf("application/octet-stream", "application/x-binary"))
                }
                val dump = lastDump
                if (dump != null && dump.success && dump.rawDump.isNotEmpty()) {
                    HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                    Box(modifier = Modifier.padding(16.dp)) {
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
                            Text(stringResource(ToolsR.string.tools_other_dump_save, dump.rawDump.size))
                        }
                    }
                }
            }
        }

        if (lastDump != null && lastDump!!.pages.isNotEmpty()) {
            item(key = "dump_card", contentType = "dump_card") {
                val dump = lastDump!!
                val formattedLines = remember(dump) {
                    dump.pages.take(64).map { page ->
                        val hex = page.bytes.joinToString(" ") { "%02X".format(it) }
                        val ascii = page.bytes.map { b ->
                            val ch = b.toInt() and 0xFF
                            if (ch in 32..126) ch.toChar() else '.'
                        }.joinToString("")
                        "%03d │ %-12s │ %-4s │ %s".format(page.pageIndex, hex, ascii, page.label)
                    }
                }
                ToolsCard {
                    Text(
                        text = stringResource(ToolsR.string.tools_other_hex_viewer_title, dump.chipFamily.displayName, dump.pages.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = NfcTheme.colors.accentContent
                    )
                    formattedLines.forEach { line ->
                        Text(
                            text = line,
                            style = MonoSmall,
                            color = NfcTheme.colors.textPrimary
                        )
                    }
                    if (dump.pages.size > 64) {
                        Text(
                            text = stringResource(ToolsR.string.tools_other_hex_viewer_more, dump.pages.size - 64),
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
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                OtherActionRow(Icons.Default.Key, stringResource(ToolsR.string.tools_other_set_pwd), stringResource(ToolsR.string.tools_other_set_pwd_sub)) {
                    pwdInput = ""
                    pwdStartPage = "4"
                    passwordDialogMode = ToolsOperationMode.SET_PASSWORD
                }
                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                OtherActionRow(Icons.Default.KeyOff, stringResource(ToolsR.string.tools_other_remove_pwd), stringResource(ToolsR.string.tools_other_remove_pwd_sub)) {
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
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                OtherActionRow(
                    icon = Icons.Default.Sync,
                    title = stringResource(ToolsR.string.tools_other_pc_sync_title),
                    subtitle = stringResource(ToolsR.string.tools_other_pc_sync_desc)
                ) {
                    showPcSyncDialog = true
                }
            }
        }

        // 5. Consola NFC avanzada
        item {
            Text(
                text = stringResource(R.string.tools_other_section_console),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.textPrimary
            )
        }
        item {
            ToolsCard(contentPadding = PaddingValues(0.dp), itemSpacing = 0.dp) {
                OtherActionRow(
                    icon = Icons.Default.Terminal,
                    title = stringResource(ToolsR.string.tools_other_adv_cmds),
                    subtitle = stringResource(ToolsR.string.tools_other_adv_cmds_sub),
                    showChevron = true
                ) {
                    showAdvancedDisclaimer = true
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }

    // Doble confirmación para bloqueo permanente
    if (lockStep == 1) {
        AlertDialog(
            onDismissRequest = { lockStep = 0 },
            containerColor = NfcTheme.colors.surfaceCard,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(ToolsR.string.tools_other_lock_step1_title),
                    fontWeight = FontWeight.SemiBold,
                    color = NfcTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(ToolsR.string.tools_other_lock_step1_msg),
                    color = NfcTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = { lockStep = 2 },
                    border = NfcTheme.filledButtonBorder(),
                    colors = NfcTheme.filledButtonColors(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = { lockStep = 0 }) {
                    Text(stringResource(ToolsR.string.tools_action_cancel), color = NfcTheme.colors.textMuted)
                }
            }
        )
    } else if (lockStep == 2) {
        AlertDialog(
            onDismissRequest = { lockStep = 0 },
            containerColor = NfcTheme.colors.surfaceCard,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(ToolsR.string.tools_other_lock_step2_title),
                    fontWeight = FontWeight.SemiBold,
                    color = NfcTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(ToolsR.string.tools_other_lock_step2_msg),
                    color = NfcTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        lockStep = 0
                        controller.setOperationMode(ToolsOperationMode.LOCK)
                    },
                    border = NfcTheme.filledButtonBorder(),
                    colors = NfcTheme.filledButtonColors(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_other_lock_confirm_btn), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { lockStep = 0 }) {
                    Text(stringResource(ToolsR.string.tools_action_cancel), color = NfcTheme.colors.textMuted)
                }
            }
        )
    }

    pendingDangerousConfirm?.let { dangerousAction ->
        val (titleText, bodyText) = when (dangerousAction) {
            DangerousConfirmAction.WIPE -> stringResource(ToolsR.string.tools_other_wipe_confirm_title) to
                stringResource(ToolsR.string.tools_other_wipe_confirm_msg)
            DangerousConfirmAction.FORMAT -> stringResource(ToolsR.string.tools_other_format_confirm_title) to
                stringResource(ToolsR.string.tools_other_format_confirm_msg)
            DangerousConfirmAction.DUMP_WRITE -> stringResource(ToolsR.string.tools_other_dump_confirm_title) to
                stringResource(ToolsR.string.tools_other_dump_confirm_msg, pendingDumpBytes?.size ?: 0)
        }
        AlertDialog(
            onDismissRequest = {
                pendingDangerousConfirm = null
                pendingDumpBytes = null
            },
            containerColor = NfcTheme.colors.surfaceCard,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = titleText,
                    fontWeight = FontWeight.SemiBold,
                    color = NfcTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = bodyText,
                    color = NfcTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (dangerousAction) {
                            DangerousConfirmAction.WIPE -> controller.setOperationMode(ToolsOperationMode.WIPE)
                            DangerousConfirmAction.FORMAT -> controller.setOperationMode(ToolsOperationMode.FORMAT)
                            DangerousConfirmAction.DUMP_WRITE -> pendingDumpBytes?.let { controller.prepareDumpForWrite(it) }
                        }
                        pendingDangerousConfirm = null
                        pendingDumpBytes = null
                    },
                    border = NfcTheme.filledButtonBorder(),
                    colors = NfcTheme.filledButtonColors(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_continue))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingDangerousConfirm = null
                        pendingDumpBytes = null
                    }
                ) {
                    Text(stringResource(ToolsR.string.tools_action_cancel), color = NfcTheme.colors.textMuted)
                }
            }
        )
    }

    if (showAdvancedDisclaimer) {
        AlertDialog(
            onDismissRequest = { showAdvancedDisclaimer = false },
            containerColor = NfcTheme.colors.surfaceCard,
            tonalElevation = 0.dp,
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = RedDisconnect,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = stringResource(ToolsR.string.tools_other_disclaimer_title),
                    fontWeight = FontWeight.SemiBold,
                    color = NfcTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(ToolsR.string.tools_other_disclaimer_msg),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAdvancedDisclaimer = false
                        showAdvancedCommands = true
                    },
                    border = NfcTheme.filledButtonBorder(),
                    colors = NfcTheme.filledButtonColors(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_other_disclaimer_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdvancedDisclaimer = false }) {
                    Text(stringResource(ToolsR.string.tools_action_cancel), color = NfcTheme.colors.textMuted)
                }
            }
        )
    }

    passwordDialogMode?.let { mode ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        DismissKeyboardOnSheetHide(sheetState)
        NfcModalBottomSheet(
            onDismissRequest = { passwordDialogMode = null },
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
                            tint = NfcTheme.colors.accentContent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (mode == ToolsOperationMode.SET_PASSWORD) ToolsR.string.tap_title_set_pwd else ToolsR.string.tap_title_remove_pwd
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary
                    )
                }

                OutlinedTextField(
                    value = pwdInput,
                    onValueChange = { pwdInput = it },
                    label = { Text(stringResource(ToolsR.string.tools_other_pwd_label)) },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = NfcTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (mode == ToolsOperationMode.SET_PASSWORD) {
                    OutlinedTextField(
                        value = pwdStartPage,
                        onValueChange = { pwdStartPage = it.filter { c -> c.isDigit() } },
                        label = { Text(stringResource(ToolsR.string.tools_other_pwd_page_label)) },
                        singleLine = true,
                        shape = NfcTheme.inputShape,
                        colors = NfcTheme.outlinedTextFieldColors(),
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
                        Text(stringResource(ToolsR.string.tools_action_cancel))
                    }
                    Button(
                        onClick = {
                            if (controller.parsePassword4Bytes(pwdInput) == null) {
                                Toast.makeText(context, context.getString(ToolsR.string.tools_other_pwd_empty), Toast.LENGTH_SHORT).show()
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
                        border = NfcTheme.filledButtonBorder(),
                        colors = NfcTheme.filledButtonColors()
                    ) {
                        Text(stringResource(ToolsR.string.tools_action_arm), fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showPcSyncDialog) {
        val isPcConnected = bridgeConnState is ConnectionState.Connected
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        NfcModalBottomSheet(
            onDismissRequest = { showPcSyncDialog = false },
            sheetState = sheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            modifier = Modifier.statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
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
                            tint = NfcTheme.colors.accentContent,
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
                        stringResource(ToolsR.string.tools_other_pc_sync_status_on, "Windows Tools")
                    } else {
                        stringResource(ToolsR.string.tools_other_pc_sync_status_off)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = NfcTheme.colors.textMuted
                )
                Button(
                    onClick = {
                        if (controller.syncProfilesToPc()) {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_other_pc_profiles_sent, profiles.size), Toast.LENGTH_SHORT).show()
                            showPcSyncDialog = false
                        } else {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_other_pc_connect_first), Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = isPcConnected && profiles.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = if (isPcConnected && profiles.isNotEmpty()) NfcTheme.filledButtonBorder() else null,
                    colors = NfcTheme.filledButtonColors()
                ) {
                    Text(stringResource(ToolsR.string.tools_other_pc_send_profiles, profiles.size), fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = {
                        if (controller.syncLastDumpToPc()) {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_other_pc_dump_sent, lastDump?.rawDump?.size ?: 0), Toast.LENGTH_SHORT).show()
                            showPcSyncDialog = false
                        } else {
                            Toast.makeText(context, context.getString(ToolsR.string.tools_other_pc_read_dump_first), Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = isPcConnected && lastDump?.success == true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_other_pc_send_dump))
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
                        Text(stringResource(ToolsR.string.tools_other_export_json), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { importSyncProfilesLauncher.launch(arrayOf("application/json", "text/json")) },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(ToolsR.string.tools_other_import_json), maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

private data class AdvancedCommandPreset(
    val title: String,
    val subtitle: String? = null,
    val hex: String,
    val ioClass: NfcIoClass,
    val savedId: String? = null
)

private data class AdvancedCommandCategory(
    val id: String,
    val title: String,
    val items: List<AdvancedCommandPreset>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolsAdvancedCommandsView(
    controller: ToolsController,
    rawHistory: List<RawConsoleEntry>
) {
    val context = LocalContext.current
    val savedCustomCommands by controller.savedRawCommands.collectAsState()
    var selectedIoClass by rememberSaveable { mutableStateOf(NfcIoClass.NFC_A) }
    var showIoClassMenu by remember { mutableStateOf(false) }
    var rawCmdInput by rememberSaveable { mutableStateOf("") }
    var showPresetsSheet by remember { mutableStateOf(false) }
    var showSaveCustomSheet by remember { mutableStateOf(false) }
    var customCmdNameInput by remember { mutableStateOf("") }
    var customCmdHexInput by remember { mutableStateOf("") }
    var customCmdIoClass by remember { mutableStateOf(NfcIoClass.NFC_A) }
    var showCustomIoMenu by remember { mutableStateOf(false) }
    var collapsedCategories by remember {
        mutableStateOf(
            AccordionCategoryPrefs.loadCollapsedIds(context, AccordionCategoryPrefs.KEY_PRESET_COMMANDS)
        )
    }

    val staticCategories = remember(context.resources.configuration) {
        listOf(
            AdvancedCommandCategory(
                id = "general",
                title = context.getString(ToolsR.string.tools_other_cat_general),
                items = listOf(
                    AdvancedCommandPreset("GET_VERSION", context.getString(ToolsR.string.tools_other_preset_get_version), "60", NfcIoClass.NFC_A),
                    AdvancedCommandPreset(context.getString(ToolsR.string.tools_other_preset_read0_title), context.getString(ToolsR.string.tools_other_preset_read0), "30 00", NfcIoClass.NFC_A),
                    AdvancedCommandPreset("READ Page 4 (NDEF)", context.getString(ToolsR.string.tools_other_preset_read4), "30 04", NfcIoClass.NFC_A),
                    AdvancedCommandPreset("READ_SIG", context.getString(ToolsR.string.tools_other_preset_sig), "3C 00", NfcIoClass.NFC_A),
                    AdvancedCommandPreset("READ_CNT", context.getString(ToolsR.string.tools_other_preset_cnt), "39 02", NfcIoClass.NFC_A),
                    AdvancedCommandPreset("SELECT PPSE", context.getString(ToolsR.string.tools_other_preset_ppse), "00 A4 04 00 0E 32 50 41 59 2E 53 59 53 2E 44 44 46 30 31 00", NfcIoClass.ISO_DEP),
                    AdvancedCommandPreset("SELECT NDEF AID", context.getString(ToolsR.string.tools_other_preset_ndef_aid), "00 A4 04 00 07 D2 76 00 00 85 01 01 00", NfcIoClass.ISO_DEP),
                    AdvancedCommandPreset("GET CHALLENGE", context.getString(ToolsR.string.tools_other_preset_challenge), "00 84 00 00 08", NfcIoClass.ISO_DEP),
                    AdvancedCommandPreset("GET SYSTEM INFO", context.getString(ToolsR.string.tools_other_preset_sysinfo), "02 2B", NfcIoClass.NFC_V),
                    AdvancedCommandPreset("POLLING FeliCa", context.getString(ToolsR.string.tools_other_preset_felica), "06 00 FF FF 00 00", NfcIoClass.NFC_F)
                )
            ),
            AdvancedCommandCategory(
                id = "type2",
                title = "Tag Type 2 (ISO 14443-3A)",
                items = listOf(
                    AdvancedCommandPreset("Read 16 bytes (eg: from block 0x04)", hex = "30:04", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("Write 4 bytes (eg: FF:FF:FF:FF on block 0x04)", hex = "A2:04:FF:FF:FF:FF", ioClass = NfcIoClass.NFC_A)
                )
            ),
            AdvancedCommandCategory(
                id = "type5",
                title = "Tag Type 5 (ISO 15693)",
                items = listOf(
                    AdvancedCommandPreset("Read single block (eg: block 0x00)", hex = "02:20:00", ioClass = NfcIoClass.NFC_V),
                    AdvancedCommandPreset("Read multiple block (eg: 4 blocks from 0x00)", hex = "02:23:00:04", ioClass = NfcIoClass.NFC_V),
                    AdvancedCommandPreset("Write single block (eg: FF:FF:FF:FF on block 0x00)", hex = "02:21:00:FF:FF:FF:FF", ioClass = NfcIoClass.NFC_V),
                    AdvancedCommandPreset("Lock block (eg: block 00)", hex = "02:22:00", ioClass = NfcIoClass.NFC_V),
                    AdvancedCommandPreset("Get info", hex = "02:2B", ioClass = NfcIoClass.NFC_V)
                )
            ),
            AdvancedCommandCategory(
                id = "nxp",
                title = "NXP",
                items = listOf(
                    AdvancedCommandPreset("NTAG21x: Read signature", hex = "3C:00", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG21x: Read counter", hex = "39:02", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG21x: Get product version", hex = "60", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG21x: Read multiple pages (eg: 04 to 08)", hex = "3A:04:08", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG213: NFC counter ON (ACCESS: 0x10)", hex = "A2:2A:10:05:00:00", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG215: NFC counter ON (ACCESS: 0x10)", hex = "A2:84:10:05:00:00", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG216: NFC counter ON (ACCESS: 0x10)", hex = "A2:E4:10:05:00:00", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG213: NFC counter OFF (ACCESS: 0x00)", hex = "A2:2A:00:05:00:00", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG215: NFC counter OFF (ACCESS: 0x00)", hex = "A2:84:00:05:00:00", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG216: NFC counter OFF (ACCESS: 0x00)", hex = "A2:E4:00:05:00:00", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG424 DNA: Read signature", hex = "00:A4:04:00:07:D2:76:00:00:85:01:00,90:3C:00:00:01:00:00", ioClass = NfcIoClass.ISO_DEP),
                    AdvancedCommandPreset("NTAG213 TT: Tag Tamper ON (TT: 0x02)", hex = "A2:29:00:02:00:FF", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG213 TT: Tag Tamper OFF (TT: 0x00)", hex = "A2:29:00:00:00:FF", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("NTAG213 TT: Tag Tamper STATUS", hex = "A4:00", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("MIFARE Ultralight EV1 48b: Format NDEF", hex = "A2:03:E1:10:06:00,A2:04:03:04:D8:00,A2:05:00:00:FE:00", ioClass = NfcIoClass.NFC_A),
                    AdvancedCommandPreset("MIFARE Ultralight EV1 128b: Format NDEF", hex = "A2:03:E1:10:10:00,A2:04:03:04:D8:00,A2:05:00:00:FE:00", ioClass = NfcIoClass.NFC_A)
                )
            ),
            AdvancedCommandCategory(
                id = "em",
                title = "EM Microelectronic",
                items = listOf(
                    AdvancedCommandPreset("Read System Configuration (64bits)", hex = "02:20:60:00:00:00:00:00:00:00:00", ioClass = NfcIoClass.NFC_V),
                    AdvancedCommandPreset("Activate HF Crypto Mode", hex = "02:21:60:00:00:00:00:01:00:00:00", ioClass = NfcIoClass.NFC_V),
                    AdvancedCommandPreset("Read Tamper Alarm - V10 & V16", hex = "02:20:C2", ioClass = NfcIoClass.NFC_V),
                    AdvancedCommandPreset("Read Tamper Alarm - V11 & V12", hex = "02:20:61", ioClass = NfcIoClass.NFC_V),
                    AdvancedCommandPreset("V10 Personalization", hex = "02:21:60:00:00:00:80:F0:27:04:71,02:21:2F:00:00:00:00:00:00:00:F8,02:21:E1:40:17:09:03:00:FE:00,02:21:61:00:00:00:00:88:00:00:00,02:21:60:00:00:00:80:F1:27:04:71", ioClass = NfcIoClass.NFC_V),
                    AdvancedCommandPreset("V16 Personalization", hex = "02:21:60:00:00:00:80:C0:07:01:61,02:21:61:01:80:00:00:80:00:00:01", ioClass = NfcIoClass.NFC_V),
                    AdvancedCommandPreset("V11 Personalization", hex = "02:21:60:00:00:00:78:F0:07:3F:20,02:21:61:01:80:00:00:00:00:00:00", ioClass = NfcIoClass.NFC_V)
                )
            )
        )
    }

    val categories = remember(savedCustomCommands, staticCategories, context.resources.configuration) {
        if (savedCustomCommands.isEmpty()) {
            staticCategories
        } else {
            val customCat = AdvancedCommandCategory(
                id = "custom",
                title = context.getString(ToolsR.string.tools_other_cat_custom),
                items = savedCustomCommands.map { saved ->
                    AdvancedCommandPreset(
                        title = saved.name,
                        hex = saved.hex,
                        ioClass = saved.ioClass,
                        savedId = saved.id
                    )
                }
            )
            listOf(customCat) + staticCategories
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ToolsCard(itemSpacing = 0.dp) {
            // Selector de I/O Class
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(ToolsR.string.tools_other_io_class_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textMuted
                )
                var ioMenuWidthPx by remember { mutableIntStateOf(0) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { ioMenuWidthPx = it.size.width }
                ) {
                    Surface(
                        shape = NfcTheme.inputShape,
                        color = NfcTheme.colors.surfaceElevated,
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(NfcTheme.inputShape)
                            .clickable { showIoClassMenu = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = selectedIoClass.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NfcTheme.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = NfcTheme.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    ToolsStyledDropdownMenu(
                        expanded = showIoClassMenu,
                        onDismissRequest = { showIoClassMenu = false },
                        matchWidthPx = ioMenuWidthPx
                    ) {
                        NfcIoClass.entries.forEach { ioClass ->
                            ToolsStyledDropdownItem(
                                text = ioClass.label,
                                selected = ioClass == selectedIoClass,
                                onClick = {
                                    selectedIoClass = ioClass
                                    showIoClassMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Campo Data (Hex) + Botón lupa 1:1 alineado al marco del input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val hasValidHex = remember(rawCmdInput) { NdefCodec.parseHexCommandSequence(rawCmdInput).isNotEmpty() }
                OutlinedTextField(
                    value = rawCmdInput,
                    onValueChange = { rawCmdInput = it },
                    placeholder = { Text(stringResource(ToolsR.string.tools_other_data_hex_ph), style = MonoSmall) },
                    label = { Text(stringResource(ToolsR.string.tools_other_data_hex)) },
                    textStyle = MonoSmall,
                    singleLine = true,
                    trailingIcon = {
                        if (hasValidHex) {
                            IconButton(
                                onClick = {
                                    customCmdNameInput = ""
                                    customCmdHexInput = rawCmdInput
                                    customCmdIoClass = selectedIoClass
                                    showSaveCustomSheet = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkAdd,
                                    contentDescription = stringResource(ToolsR.string.tools_other_save_custom_cd),
                                    tint = NfcTheme.colors.accentContent
                                )
                            }
                        }
                    },
                    shape = NfcTheme.inputShape,
                    colors = NfcTheme.outlinedTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = NfcTheme.inputShape,
                    color = NfcTheme.colors.surfaceElevated,
                    border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .size(56.dp)
                        .clip(NfcTheme.inputShape)
                        .clickable { showPresetsSheet = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(ToolsR.string.tools_other_freq_cmds),
                            tint = NfcTheme.colors.accentContent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    val commands = NdefCodec.parseHexCommandSequence(rawCmdInput)
                    if (commands.isEmpty()) {
                        Toast.makeText(context, context.getString(ToolsR.string.tools_other_hex_invalid), Toast.LENGTH_SHORT).show()
                    } else {
                        controller.prepareRawCommandHex(rawCmdInput, selectedIoClass)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = NfcTheme.filledButtonBorder(),
                colors = NfcTheme.filledButtonColors()
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(ToolsR.string.tools_other_send_cmd), fontWeight = FontWeight.SemiBold)
            }
        }

        // Encabezado Logs + Limpiar / Copiar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(ToolsR.string.tools_other_logs_header),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = NfcTheme.colors.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { controller.clearRawConsoleHistory() },
                    enabled = rawHistory.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_clear), style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = {
                        val formatted = rawHistory.joinToString("\n\n") { entry ->
                            buildString {
                                if (entry.ioClassLabel.isNotBlank()) appendLine("[${entry.ioClassLabel}]")
                                appendLine("TX > ${entry.commandHex}")
                                append("RX < ${entry.responseHex}")
                            }
                        }
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("NFC Logs", formatted))
                        Toast.makeText(context, context.getString(ToolsR.string.tools_other_logs_copied), Toast.LENGTH_SHORT).show()
                    },
                    enabled = rawHistory.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_other_copy_clip), style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = NfcTheme.colors.surfaceCard,
            border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (rawHistory.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Text(
                        text = stringResource(ToolsR.string.tools_other_waiting_cmd),
                        style = MonoSmall,
                        color = NfcTheme.colors.textMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(rawHistory, key = { it.id }) { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (entry.ioClassLabel.isNotBlank()) {
                                Text(
                                    text = "> [${entry.ioClassLabel}]",
                                    style = MonoSmall,
                                    color = NfcTheme.colors.accentContent
                                )
                            }
                            Text(
                                text = "TX > ${entry.commandHex}",
                                style = MonoSmall,
                                color = NfcTheme.colors.textMuted
                            )
                            Text(
                                text = "RX < ${entry.responseHex}",
                                style = MonoSmall,
                                color = if (entry.isError) RedDisconnect else LedGreen
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPresetsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        NfcModalBottomSheet(
            onDismissRequest = { showPresetsSheet = false },
            sheetState = sheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            contentColor = NfcTheme.colors.textPrimary,
            modifier = Modifier.statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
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
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = NfcTheme.colors.accentContent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = stringResource(ToolsR.string.tools_other_freq_cmds),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NfcTheme.colors.textPrimary
                        )
                    }
                    IconButton(
                        onClick = {
                            customCmdNameInput = ""
                            customCmdHexInput = rawCmdInput
                            customCmdIoClass = selectedIoClass
                            showSaveCustomSheet = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(ToolsR.string.tools_other_save_cmd_title),
                            tint = NfcTheme.colors.accentContent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val cardSurfaceColor = NfcTheme.colors.surfaceElevated
                val outlineStrokeColor = NfcTheme.colors.outlineGhost
                val presetsListState = rememberLazyListState()
                LazyColumn(
                    state = presetsListState,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .guardSheetLazyScroll(presetsListState),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = categories,
                        key = { "cat_${it.id}" },
                        contentType = { "preset_category_card" }
                    ) { category ->
                        val isExpanded = category.items.isNotEmpty() && !collapsedCategories.contains(category.id)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cardSurfaceColor,
                            border = BorderStroke(1.dp, outlineStrokeColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            collapsedCategories = AccordionCategoryPrefs.toggleCollapsed(
                                                context = context,
                                                key = AccordionCategoryPrefs.KEY_PRESET_COMMANDS,
                                                categoryId = category.id,
                                                currentCollapsed = collapsedCategories
                                            )
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = category.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NfcTheme.colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = NfcTheme.colors.textMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                                    exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        category.items.forEach { preset ->
                                            HorizontalDivider(color = outlineStrokeColor)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        rawCmdInput = preset.hex
                                                        selectedIoClass = preset.ioClass
                                                        showPresetsSheet = false
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Memory,
                                                    contentDescription = null,
                                                    tint = NfcTheme.colors.textMuted,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = preset.title,
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            fontWeight = FontWeight.Medium,
                                                            color = NfcTheme.colors.textPrimary,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = preset.ioClass.label.substringBefore(" "),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = NfcTheme.colors.accentContent
                                                        )
                                                    }
                                                    if (!preset.subtitle.isNullOrBlank()) {
                                                        Text(
                                                            text = preset.subtitle,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = NfcTheme.colors.textMuted
                                                        )
                                                    }
                                                    Text(
                                                        text = preset.hex,
                                                        style = MonoSmall,
                                                        color = NfcTheme.colors.textMuted,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (preset.savedId != null) {
                                                    IconButton(
                                                        onClick = { controller.deleteCustomRawCommand(preset.savedId) },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.DeleteOutline,
                                                            contentDescription = stringResource(ToolsR.string.tools_other_del_saved_cmd),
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
            }
        }
    }

    if (showSaveCustomSheet) {
        val saveSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        DismissKeyboardOnSheetHide(saveSheetState)
        NfcModalBottomSheet(
            onDismissRequest = { showSaveCustomSheet = false },
            sheetState = saveSheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            contentColor = NfcTheme.colors.textPrimary,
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
                            tint = NfcTheme.colors.accentContent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(ToolsR.string.tools_other_save_custom_cd),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary
                    )
                }

                OutlinedTextField(
                    value = customCmdNameInput,
                    onValueChange = { customCmdNameInput = it },
                    label = { Text(stringResource(ToolsR.string.tools_other_cmd_name_label)) },
                    placeholder = { Text(stringResource(ToolsR.string.tools_other_cmd_name_ph)) },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = NfcTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = customCmdHexInput,
                    onValueChange = { customCmdHexInput = it },
                    label = { Text(stringResource(ToolsR.string.tools_other_data_hex)) },
                    placeholder = { Text(stringResource(ToolsR.string.tools_other_custom_hex_ph)) },
                    textStyle = MonoSmall,
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    colors = NfcTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                var customIoMenuWidthPx by remember { mutableIntStateOf(0) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { customIoMenuWidthPx = it.size.width }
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
                            .clickable { showCustomIoMenu = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(ToolsR.string.tools_other_io_class_value, customCmdIoClass.label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = NfcTheme.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = NfcTheme.colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    ToolsStyledDropdownMenu(
                        expanded = showCustomIoMenu,
                        onDismissRequest = { showCustomIoMenu = false },
                        matchWidthPx = customIoMenuWidthPx
                    ) {
                        NfcIoClass.entries.forEach { ioClass ->
                            ToolsStyledDropdownItem(
                                text = ioClass.label,
                                selected = ioClass == customCmdIoClass,
                                onClick = {
                                    customCmdIoClass = ioClass
                                    showCustomIoMenu = false
                                }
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
                        onClick = { showSaveCustomSheet = false },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(stringResource(ToolsR.string.tools_action_cancel))
                    }
                    Button(
                        onClick = {
                            if (customCmdNameInput.isBlank()) {
                                Toast.makeText(context, context.getString(ToolsR.string.tools_other_cmd_name_empty), Toast.LENGTH_SHORT).show()
                            } else if (NdefCodec.parseHexCommandSequence(customCmdHexInput).isEmpty()) {
                                Toast.makeText(context, context.getString(ToolsR.string.tools_other_hex_invalid_short), Toast.LENGTH_SHORT).show()
                            } else {
                                controller.saveCustomRawCommand(
                                    name = customCmdNameInput,
                                    hex = customCmdHexInput,
                                    ioClass = customCmdIoClass
                                )
                                collapsedCategories = AccordionCategoryPrefs.ensureExpanded(
                                    context = context,
                                    key = AccordionCategoryPrefs.KEY_PRESET_COMMANDS,
                                    categoryId = "custom",
                                    currentCollapsed = collapsedCategories
                                )
                                showSaveCustomSheet = false
                                Toast.makeText(context, context.getString(ToolsR.string.tools_other_cmd_saved), Toast.LENGTH_SHORT).show()
                            }
                        },
                        border = NfcTheme.filledButtonBorder(),
                        colors = NfcTheme.filledButtonColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(stringResource(ToolsR.string.tools_action_save), fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun OtherActionRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String,
    tint: Color = NfcTheme.colors.accentContent,
    showChevron: Boolean = false,
    painter: Painter? = null,
    onClick: () -> Unit
) = ToolsGroupedActionRow(
    title = title,
    subtitle = subtitle,
    icon = icon,
    painter = painter,
    tint = tint,
    showChevron = showChevron,
    onClick = onClick
)
