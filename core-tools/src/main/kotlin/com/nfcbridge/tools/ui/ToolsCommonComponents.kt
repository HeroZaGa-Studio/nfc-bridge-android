package com.nfcbridge.tools.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.ui.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.DangerousOperationKind
import com.nfcbridge.tools.PendingDangerousConfirmation
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.ToolsOperationMode
import com.nfcbridge.tools.hce.NfcBridgeHceRepository
import com.nfcbridge.tools.model.NdefRecordCategory
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.model.WriteOperationResult
import com.nfcbridge.ui.components.DismissKeyboardOnSheetHide
import com.nfcbridge.ui.components.NfcModalBottomSheet
import com.nfcbridge.ui.components.NfcRadarSignal
import com.nfcbridge.ui.components.SymbolIcon
import com.nfcbridge.ui.components.Symbols
import com.nfcbridge.ui.components.guardedVerticalScroll
import com.nfcbridge.ui.components.rememberNfcModalBottomSheetState
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

private val combiningDiacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")

internal fun normalizeForSearch(input: String): String {
    if (input.isEmpty()) return ""
    val nfd = Normalizer.normalize(input, Normalizer.Form.NFD)
    return combiningDiacriticsRegex.replace(nfd, "").lowercase(Locale.ROOT)
}

internal fun normalizedContains(text: String, normalizedQuery: String): Boolean {
    if (normalizedQuery.isEmpty()) return true
    if (text.isEmpty()) return false
    return normalizeForSearch(text).contains(normalizedQuery)
}

@Composable
fun ToolsCard(
    modifier: Modifier = Modifier,
    borderColor: Color = NfcTheme.colors.outlineGhost,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    itemSpacing: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = NfcTheme.colors.surfaceCard,
        contentColor = NfcTheme.colors.textPrimary,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(itemSpacing),
            content = content
        )
    }
}

@Composable
fun ToolsStitchActionCard(
    symbol: Char,
    title: String,
    subtitle: String,
    accentBadge: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = NfcTheme.colors.surfaceCard,
        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                color = if (accentBadge) NfcTheme.colors.accent else NfcTheme.colors.surfaceElevated,
                border = if (accentBadge) NfcTheme.filledButtonBorder() else null,
                shape = CircleShape
            ) {
                Box(contentAlignment = Alignment.Center) {
                    SymbolIcon(
                        symbol = symbol,
                        contentDescription = null,
                        tint = if (accentBadge) NfcTheme.colors.onAccent else NfcTheme.colors.textPrimary,
                        size = 22.dp
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = NfcTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = NfcTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SymbolIcon(
                symbol = Symbols.CHEVRON_RIGHT,
                contentDescription = null,
                tint = NfcTheme.colors.textMuted,
                size = 20.dp
            )
        }
    }
}

@Composable
fun ToolsKvRow(
    label: String,
    value: String,
    mono: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = NfcTheme.colors.textMuted
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = if (mono) MonoSmall else MaterialTheme.typography.bodyMedium,
            color = NfcTheme.colors.textPrimary,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Ventana modal centrada con radar NFC animado para operaciones de lectura, escritura,
 * clonación en 2 pasos o comandos avanzados crudos.
 */
@Composable
fun ToolsNfcTapDialog(
    controller: ToolsController,
    isNfcEnabled: Boolean = true,
    isNfcHardwareAvailable: Boolean = true
) {
    val activeMode by controller.activeOperation.collectAsState()
    val pendingConfirmation by controller.pendingConfirmation.collectAsState()
    var wasWaiting by remember { mutableStateOf(false) }
    var lastArmedMode by remember { mutableStateOf(ToolsOperationMode.INSPECT) }
    var completionResult by remember { mutableStateOf<WriteOperationResult?>(null) }

    LaunchedEffect(activeMode) {
        if (activeMode != ToolsOperationMode.INSPECT) {
            lastArmedMode = activeMode
            wasWaiting = true
            completionResult = null
        } else if (wasWaiting) {
            wasWaiting = false
            val latestResult = controller.lastOperationResult.value
            if (lastArmedMode != ToolsOperationMode.RAW_COMMAND && latestResult != null) {
                completionResult = latestResult
            }
        }
    }

    LaunchedEffect(completionResult) {
        if (completionResult != null) {
            delay(1_150L)
            completionResult = null
        }
    }

    val isVisible = pendingConfirmation != null ||
        activeMode != ToolsOperationMode.INSPECT ||
        completionResult != null
    if (!isVisible) return

    ToolsNfcTapDialogBody(
        controller = controller,
        pendingConfirmation = pendingConfirmation,
        activeMode = activeMode,
        completionResult = completionResult,
        onClearCompletion = { completionResult = null },
        isNfcEnabled = isNfcEnabled,
        isNfcHardwareAvailable = isNfcHardwareAvailable
    )
}

private sealed interface ToolsDialogStage {
    data class Confirm(
        val kind: DangerousOperationKind,
        val step: Int,
        val dumpBytesCount: Int
    ) : ToolsDialogStage

    data class TapNfc(
        val mode: ToolsOperationMode
    ) : ToolsDialogStage
}

@Composable
private fun ToolsNfcTapDialogBody(
    controller: ToolsController,
    pendingConfirmation: PendingDangerousConfirmation?,
    activeMode: ToolsOperationMode,
    completionResult: WriteOperationResult?,
    onClearCompletion: () -> Unit,
    isNfcEnabled: Boolean,
    isNfcHardwareAvailable: Boolean
) {
    val isNfcReady = isNfcHardwareAvailable && isNfcEnabled
    val opResult by controller.lastOperationResult.collectAsState()
    val isBusy by controller.isBusy.collectAsState()
    val cloneTemplate by controller.cloneTemplateRecords.collectAsState()
    val cloneCount by controller.cloneCount.collectAsState()
    val csvQueue by controller.csvQueue.collectAsState()
    val csvCursor by controller.csvCursorIndex.collectAsState()
    val isSyncEnabled by controller.isSyncModeEnabled.collectAsState()
    val isBridgePaused by controller.isBridgePaused.collectAsState()
    val pendingIoClass by controller.pendingRawIoClass.collectAsState()

    val dismissAction: () -> Unit = {
        if (pendingConfirmation != null) {
            controller.dismissPendingConfirmation()
        } else {
            onClearCompletion()
            controller.resetCloneTemplate()
            controller.setOperationMode(ToolsOperationMode.INSPECT)
        }
    }

    val currentStage: ToolsDialogStage = if (pendingConfirmation != null) {
        ToolsDialogStage.Confirm(
            kind = pendingConfirmation.kind,
            step = pendingConfirmation.step,
            dumpBytesCount = pendingConfirmation.dumpBytes?.size ?: 0
        )
    } else {
        ToolsDialogStage.TapNfc(mode = activeMode)
    }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        entered = true
    }
    val scrimAlpha by animateFloatAsState(
        targetValue = if (entered) 0.60f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "ToolsDialogScrimAlpha"
    )

    Dialog(
        onDismissRequest = dismissAction,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        SideEffect {
            val dialogWindow = (view.parent as? DialogWindowProvider)?.window
            dialogWindow?.setDimAmount(0f)
            dialogWindow?.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val outerDismissSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = outerDismissSource,
                    indication = null,
                    onClick = dismissAction
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(
                    visible = entered,
                    modifier = Modifier.fillMaxSize(),
                    enter = fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.86f,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                    ),
                    exit = ExitTransition.None
                ) {
                    AnimatedContent(
                        targetState = currentStage,
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.86f,
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                            )).togetherWith(
                                fadeOut(tween(100)) + scaleOut(
                                    targetScale = 0.94f,
                                    animationSpec = tween(durationMillis = 100)
                                )
                            ).using(SizeTransform(clip = false))
                        },
                        label = "ToolsDialogStageTransition"
                    ) { stage ->
                        val cardClickSource = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = NfcTheme.colors.surfaceCard,
                                tonalElevation = 0.dp,
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                                modifier = Modifier
                                    .padding(horizontal = 24.dp)
                                    .widthIn(min = 280.dp, max = 440.dp)
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = cardClickSource,
                                        indication = null,
                                        onClick = {}
                                    )
                            ) {
                        when (stage) {
                            is ToolsDialogStage.Confirm -> {
                                val (confirmTitle, confirmMsg, confirmLabel) = when (stage.kind) {
                                    DangerousOperationKind.LOCK -> if (stage.step == 1) {
                                        Triple(
                                            stringResource(ToolsR.string.tools_other_lock_step1_title),
                                            stringResource(ToolsR.string.tools_other_lock_step1_msg),
                                            stringResource(ToolsR.string.tools_action_continue)
                                        )
                                    } else {
                                        Triple(
                                            stringResource(ToolsR.string.tools_other_lock_step2_title),
                                            stringResource(ToolsR.string.tools_other_lock_step2_msg),
                                            stringResource(ToolsR.string.tools_other_lock_confirm_btn)
                                        )
                                    }
                                    DangerousOperationKind.WIPE -> Triple(
                                        stringResource(ToolsR.string.tools_other_wipe_confirm_title),
                                        stringResource(ToolsR.string.tools_other_wipe_confirm_msg),
                                        stringResource(ToolsR.string.tools_action_continue)
                                    )
                                    DangerousOperationKind.FORMAT -> Triple(
                                        stringResource(ToolsR.string.tools_other_format_confirm_title),
                                        stringResource(ToolsR.string.tools_other_format_confirm_msg),
                                        stringResource(ToolsR.string.tools_action_continue)
                                    )
                                    DangerousOperationKind.DUMP_WRITE -> Triple(
                                        stringResource(ToolsR.string.tools_other_dump_confirm_title),
                                        stringResource(ToolsR.string.tools_other_dump_confirm_msg, stage.dumpBytesCount),
                                        stringResource(ToolsR.string.tools_action_continue)
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Text(
                                        text = confirmTitle,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NfcTheme.colors.textPrimary
                                    )
                                    Text(
                                        text = confirmMsg,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = NfcTheme.colors.textMuted
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(onClick = { controller.dismissPendingConfirmation() }) {
                                            Text(
                                                text = stringResource(ToolsR.string.tools_action_cancel),
                                                color = NfcTheme.colors.textMuted
                                            )
                                        }
                                        Button(
                                            onClick = { controller.advanceOrConfirmPendingOperation() },
                                            border = NfcTheme.filledButtonBorder(),
                                            colors = NfcTheme.filledButtonColors(),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                text = confirmLabel,
                                                fontWeight = if (stage.kind == DangerousOperationKind.LOCK && stage.step >= 2) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            is ToolsDialogStage.TapNfc -> {
                                val syncBlocksLocal = isSyncEnabled && !isBridgePaused
                                val displayDone = completionResult
                                val stageMode = stage.mode

                                val modalTitle = when {
                                    displayDone != null -> if (displayDone.success) stringResource(ToolsR.string.tap_title_done) else stringResource(ToolsR.string.tap_title_warning)
                                    !isNfcHardwareAvailable -> stringResource(R.string.nfc_unsupported_title)
                                    !isNfcEnabled -> stringResource(ToolsR.string.nfc_disabled_title)
                                    stageMode == ToolsOperationMode.WRITE_NDEF -> stringResource(ToolsR.string.tap_title_approach)
                                    stageMode == ToolsOperationMode.WRITE_TASKS_TAG -> stringResource(ToolsR.string.tools_tasks_tap_title)
                                    stageMode == ToolsOperationMode.WRITE_CSV_BATCH -> stringResource(
                                        ToolsR.string.tap_title_csv_batch,
                                        (csvCursor + 1).coerceAtMost(csvQueue.size),
                                        csvQueue.size
                                    )
                                    stageMode == ToolsOperationMode.CLONE_ONCE -> if (cloneTemplate.isEmpty()) stringResource(ToolsR.string.tap_title_clone_step1) else stringResource(ToolsR.string.tap_title_clone_step2)
                                    stageMode == ToolsOperationMode.CLONE_LOOP -> if (cloneTemplate.isEmpty()) stringResource(ToolsR.string.tap_title_clone_loop_step1) else stringResource(ToolsR.string.tap_title_clone_loop_count, cloneCount)
                                    stageMode == ToolsOperationMode.WIPE -> stringResource(ToolsR.string.tap_title_wipe)
                                    stageMode == ToolsOperationMode.FORMAT -> stringResource(ToolsR.string.tap_title_format)
                                    stageMode == ToolsOperationMode.LOCK -> stringResource(ToolsR.string.tap_title_lock)
                                    stageMode == ToolsOperationMode.SET_PASSWORD -> stringResource(ToolsR.string.tap_title_set_pwd)
                                    stageMode == ToolsOperationMode.REMOVE_PASSWORD -> stringResource(ToolsR.string.tap_title_remove_pwd)
                                    stageMode == ToolsOperationMode.DUMP_READ -> stringResource(ToolsR.string.tap_title_dump_read)
                                    stageMode == ToolsOperationMode.DUMP_WRITE -> stringResource(ToolsR.string.tap_title_dump_write)
                                    stageMode == ToolsOperationMode.RAW_COMMAND -> stringResource(ToolsR.string.tap_title_raw_cmd)
                                    else -> stringResource(ToolsR.string.tap_title_approach)
                                }

                                val modalSubtitle = when {
                                    displayDone != null -> displayDone.message
                                    !isNfcHardwareAvailable -> stringResource(ToolsR.string.tap_sub_nfc_unsupported)
                                    !isNfcEnabled -> stringResource(ToolsR.string.tap_sub_nfc_off)
                                    syncBlocksLocal -> stringResource(ToolsR.string.tap_sub_sync_active)
                                    isBusy -> stringResource(ToolsR.string.tap_sub_processing)
                                    stageMode == ToolsOperationMode.WRITE_NDEF -> stringResource(ToolsR.string.tap_sub_write_ndef)
                                    stageMode == ToolsOperationMode.WRITE_TASKS_TAG -> stringResource(ToolsR.string.tap_sub_write_tasks)
                                    stageMode == ToolsOperationMode.WRITE_CSV_BATCH -> stringResource(ToolsR.string.tap_sub_csv_batch)
                                    stageMode == ToolsOperationMode.CLONE_ONCE && cloneTemplate.isEmpty() -> stringResource(ToolsR.string.tap_sub_clone_once_read)
                                    stageMode == ToolsOperationMode.CLONE_ONCE -> stringResource(ToolsR.string.tap_sub_clone_once_write, cloneTemplate.size)
                                    stageMode == ToolsOperationMode.CLONE_LOOP && cloneTemplate.isEmpty() -> stringResource(ToolsR.string.tap_sub_clone_loop_read)
                                    stageMode == ToolsOperationMode.CLONE_LOOP -> stringResource(ToolsR.string.tap_sub_clone_loop_write, cloneCount)
                                    stageMode == ToolsOperationMode.WIPE -> stringResource(ToolsR.string.tap_sub_wipe)
                                    stageMode == ToolsOperationMode.FORMAT -> stringResource(ToolsR.string.tap_sub_format)
                                    stageMode == ToolsOperationMode.LOCK -> stringResource(ToolsR.string.tap_sub_lock)
                                    stageMode == ToolsOperationMode.SET_PASSWORD -> stringResource(ToolsR.string.tap_sub_set_pwd)
                                    stageMode == ToolsOperationMode.REMOVE_PASSWORD -> stringResource(ToolsR.string.tap_sub_remove_pwd)
                                    stageMode == ToolsOperationMode.DUMP_READ -> stringResource(ToolsR.string.tap_sub_dump_read)
                                    stageMode == ToolsOperationMode.DUMP_WRITE -> stringResource(ToolsR.string.tap_sub_dump_write)
                                    stageMode == ToolsOperationMode.RAW_COMMAND -> stringResource(ToolsR.string.tap_sub_raw_cmd, pendingIoClass.label)
                                    else -> stringResource(ToolsR.string.tap_sub_default)
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Text(
                                        text = modalTitle,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = NfcTheme.colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        when {
                                            displayDone != null -> {
                                                SymbolIcon(
                                                    symbol = if (displayDone.success) Symbols.CHECK_CIRCLE else Symbols.ERROR,
                                                    contentDescription = null,
                                                    tint = if (displayDone.success) LedGreen else RedDisconnect,
                                                    size = 56.dp
                                                )
                                            }
                                            else -> {
                                                NfcRadarSignal(
                                                    isActive = isNfcReady && !syncBlocksLocal,
                                                    isPaused = isNfcReady && syncBlocksLocal,
                                                    statusText = "",
                                                    subtitleText = "",
                                                    isNfcEnabled = isNfcEnabled,
                                                    isTagPresent = isNfcReady && !syncBlocksLocal && isBusy,
                                                    baseSize = 84.dp,
                                                    showLabels = false,
                                                    isNfcHardwareAvailable = isNfcHardwareAvailable
                                                )
                                            }
                                        }

                                        Text(
                                            text = modalSubtitle,
                                            color = when {
                                                displayDone != null -> if (displayDone.success) LedGreen else RedDisconnect
                                                !isNfcHardwareAvailable -> NfcTheme.colors.textMuted
                                                !isNfcEnabled -> RedDisconnect
                                                syncBlocksLocal -> AmberPause
                                                else -> NfcTheme.colors.textMuted
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center
                                        )

                                        val stepNotice = opResult
                                        if (displayDone == null && stepNotice != null && isNfcReady && !syncBlocksLocal) {
                                            Text(
                                                text = stepNotice.message,
                                                color = if (stepNotice.success) LedGreen else RedDisconnect,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = dismissAction) {
                                            Text(
                                                text = if (displayDone != null || (stageMode == ToolsOperationMode.CLONE_LOOP && cloneCount > 0)) {
                                                    stringResource(ToolsR.string.tools_action_close)
                                                } else {
                                                    stringResource(ToolsR.string.tools_action_cancel)
                                                },
                                                color = NfcTheme.colors.accentContent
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

/**
 * Contenedor colapsable optimizado para banners/avisos de Tools: anima altura y opacidad en una
 * sola pasada de Layout + GraphicsLayer (cero recomposiciones por fotograma).
 */
@Composable
fun SmoothCollapseSlot(
    visible: Boolean,
    collapsedHeight: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    var mountContent by remember { mutableStateOf(visible) }

    LaunchedEffect(visible) {
        if (visible) {
            mountContent = true
            withFrameNanos { }
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        } else if (mountContent) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
            )
            mountContent = false
        }
    }

    val collapsedPx = with(LocalDensity.current) { collapsedHeight.roundToPx() }

    Layout(
        modifier = Modifier.clipToBounds(),
        content = {
            if (mountContent) {
                content()
            }
        }
    ) { measurables, constraints ->
        val p = progress.value
        val placeable = measurables.firstOrNull()?.measure(constraints.copy(minHeight = 0))
        val fullH = placeable?.height ?: collapsedPx
        val curH = (collapsedPx + (fullH - collapsedPx) * p).roundToInt().coerceAtLeast(collapsedPx)
        val width = placeable?.width ?: constraints.maxWidth
        layout(width, curH) {
            if (placeable != null && p > 0.001f) {
                placeable.placeWithLayer(0, 0) {
                    alpha = p
                }
            }
        }
    }
}

/**
 * Copia texto al portapapeles del sistema mostrando confirmación opcional vía `Toast`.
 */
fun copyToClipboardWithToast(
    context: Context,
    label: String,
    value: String,
    toastMessage: String? = null
) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cb.setPrimaryClip(ClipData.newPlainText(label, value))
    if (!toastMessage.isNullOrBlank()) {
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun rememberJsonExportLauncher(
    exportContentProvider: () -> String,
    successToastMessage: String,
    errorToastFormatter: (String) -> String
): ManagedActivityResultLauncher<String, Uri?> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val bytes = exportContentProvider().toByteArray()
                    context.contentResolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, successToastMessage, Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, errorToastFormatter(e.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}

@Composable
fun rememberJsonImportLauncher(
    onJsonLoaded: (String) -> String,
    errorToastFormatter: (String) -> String
): ManagedActivityResultLauncher<Array<String>, Uri?> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                    val successMsg = onJsonLoaded(raw)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, successMsg, Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, errorToastFormatter(e.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}

@Composable
fun HceActiveBannerCard() {
    val hceEnabled by NfcBridgeHceRepository.isEnabled.collectAsState()
    val hceBytes by NfcBridgeHceRepository.ndefBytes.collectAsState()
    val hceServed by NfcBridgeHceRepository.serveCount.collectAsState()
    val hceSummary by NfcBridgeHceRepository.summary.collectAsState()

    AnimatedVisibility(
        visible = hceEnabled,
        enter = fadeIn(tween(220)) + expandVertically(tween(240)),
        exit = fadeOut(tween(180)) + shrinkVertically(tween(220))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ToolsCard(borderColor = NfcTheme.colors.accentOutline.copy(alpha = 0.6f)) {
                Text(
                    text = stringResource(ToolsR.string.tools_write_hce_active, hceBytes.size, hceServed),
                    style = MaterialTheme.typography.bodySmall,
                    color = NfcTheme.colors.textPrimary
                )
                if (hceSummary.isNotBlank()) {
                    Text(
                        text = hceSummary,
                        style = MonoSmall,
                        color = NfcTheme.colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { NfcBridgeHceRepository.stopEmulation() },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = stringResource(ToolsR.string.tools_write_hce_stop))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun TagCapacityWriteFooter(
    buttonText: String,
    buttonEnabled: Boolean,
    totalBytes: Int,
    knownMaxBytes: Int,
    overCapacity: Boolean,
    verifyAfterWrite: Boolean,
    onWriteClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onWriteClick,
            enabled = buttonEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            border = if (!overCapacity && buttonEnabled) NfcTheme.filledButtonBorder() else null,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (overCapacity) MaterialTheme.colorScheme.error else NfcTheme.colors.accent,
                contentColor = NfcTheme.colors.onAccent
            )
        ) {
            SymbolIcon(symbol = Symbols.NFC, contentDescription = null, size = 20.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = buttonText,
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
            color = if (overCapacity) MaterialTheme.colorScheme.error else NfcTheme.colors.accentContent,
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
                        text = "• ${stringResource(ToolsR.string.tools_write_verify_badge)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NfcTheme.colors.accentContent,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveProfileBottomSheet(
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberNfcModalBottomSheetState(skipPartiallyExpanded = true)
    DismissKeyboardOnSheetHide(sheetState)
    var profileName by remember { mutableStateOf("") }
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
                    SymbolIcon(
                        symbol = Symbols.BOOKMARK_ADD,
                        contentDescription = null,
                        tint = NfcTheme.colors.accentContent,
                        size = 20.dp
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
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(ToolsR.string.tools_action_cancel))
                }
                Button(
                    onClick = { onSave(profileName) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = NfcTheme.filledButtonBorder(),
                    colors = NfcTheme.filledButtonColors()
                ) {
                    Text(stringResource(ToolsR.string.tools_action_save), fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SavedProfilesBottomSheet(
    items: List<T>,
    itemTitle: (T) -> String,
    itemSubtitle: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDelete: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberNfcModalBottomSheetState(skipPartiallyExpanded = true)
    NfcModalBottomSheet(
        onDismissRequest = onDismiss,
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
                    SymbolIcon(
                        symbol = Symbols.FOLDER_OPEN,
                        contentDescription = null,
                        tint = NfcTheme.colors.accentContent,
                        size = 20.dp
                    )
                }
                Text(
                    text = stringResource(ToolsR.string.tools_write_saved_profiles_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NfcTheme.colors.textPrimary
                )
            }

            if (items.isEmpty()) {
                Text(
                    text = stringResource(ToolsR.string.tools_write_no_saved_profiles),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textMuted,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                items.forEach { prof ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NfcTheme.colors.surfaceElevated,
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(prof) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(itemTitle(prof), fontWeight = FontWeight.SemiBold, color = NfcTheme.colors.textPrimary)
                                Text(
                                    itemSubtitle(prof),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NfcTheme.colors.textMuted
                                )
                            }
                            IconButton(onClick = { onDelete(prof) }) {
                                SymbolIcon(symbol = Symbols.DELETE, contentDescription = null, tint = NfcTheme.colors.textMuted, size = 24.dp)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

internal fun <T> LazyListScope.groupedCardItems(
    items: List<T>,
    keyPrefix: String,
    keySelector: (Int, T) -> Any,
    contentType: String = keyPrefix,
    cardColor: Color,
    outlineColor: Color,
    rowContent: @Composable (T) -> Unit
) {
    itemsIndexed(
        items = items,
        key = { idx, item -> "${keyPrefix}_${keySelector(idx, item)}" },
        contentType = { _, _ -> contentType }
    ) { idx, item ->
        val isFirst = idx == 0
        val isLast = idx == items.lastIndex
        val shape = when {
            isFirst && isLast -> RoundedCornerShape(16.dp)
            isFirst -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            isLast -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
            else -> RoundedCornerShape(0.dp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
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
                rowContent(item)
                if (!isLast) {
                    HorizontalDivider(color = outlineColor)
                }
            }
        }
    }
}

/**
 * Fila de acción agrupada dentro de un [ToolsCard], usando Material Symbols Outlined.
 */
@Composable
fun ToolsGroupedActionRow(
    title: String,
    subtitle: String,
    symbol: Char? = null,
    tint: Color = NfcTheme.colors.accentContent,
    showChevron: Boolean = false,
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
        if (symbol != null) {
            SymbolIcon(symbol = symbol, contentDescription = null, tint = tint, size = 22.dp)
        }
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
        if (showChevron) {
            SymbolIcon(
                symbol = Symbols.CHEVRON_RIGHT,
                contentDescription = null,
                tint = NfcTheme.colors.textMuted,
                size = 20.dp
            )
        }
    }
}

/**
 * Menú desplegable estilizado acorde al tema de NFC Bridge y alineado al ancho del disparador.
 */
@Composable
fun ToolsStyledDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    matchWidthPx: Int = 0,
    minWidth: Dp = 0.dp,
    shape: Shape = NfcTheme.inputShape,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val widthModifier = when {
        matchWidthPx > 0 && minWidth > 0.dp -> Modifier.widthIn(min = maxOf(with(density) { matchWidthPx.toDp() }, minWidth))
        matchWidthPx > 0 -> Modifier.width(with(density) { matchWidthPx.toDp() })
        minWidth > 0.dp -> Modifier.widthIn(min = minWidth)
        else -> Modifier
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = widthModifier.background(NfcTheme.colors.surfaceElevated),
        offset = DpOffset(0.dp, 4.dp),
        shape = shape,
        containerColor = NfcTheme.colors.surfaceElevated,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
        content = content
    )
}

/**
 * Elemento de menú desplegable estilizado con resaltado de selección acorde a [NfcTheme].
 */
@Composable
fun ToolsStyledDropdownItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) NfcTheme.colors.accentContent else NfcTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailingIcon = if (selected) {
            {
                SymbolIcon(
                    symbol = Symbols.CHECK,
                    contentDescription = null,
                    tint = NfcTheme.colors.accentContent,
                    size = 16.dp
                )
            }
        } else null,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
        modifier = Modifier
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) NfcTheme.colors.accentSoft else Color.Transparent)
    )
}
