package com.nfcbridge.tools.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Streetview
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.ui.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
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
import com.nfcbridge.ui.components.guardedVerticalScroll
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

/**
 * Persiste qué categorías de acordeón fueron compactadas manualmente por el usuario.
 * Por defecto todas las categorías comienzan expandidas (conjunto vacío).
 */
internal object AccordionCategoryPrefs {
    private const val PREFS_NAME = "nfc_tools_prefs"
    const val KEY_PRESET_COMMANDS = "collapsed_preset_categories"
    const val KEY_FILAMENT_TAGS = "collapsed_filament_tag_categories"

    fun loadCollapsedIds(context: Context, key: String): Set<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(key, emptySet())
        return if (raw.isNullOrEmpty()) emptySet() else HashSet(raw)
    }

    fun toggleCollapsed(
        context: Context,
        key: String,
        categoryId: String,
        currentCollapsed: Set<String>
    ): Set<String> {
        val next = HashSet(currentCollapsed)
        if (!next.add(categoryId)) {
            next.remove(categoryId)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(key, HashSet(next))
            .apply()
        return next
    }

    fun ensureExpanded(
        context: Context,
        key: String,
        categoryId: String,
        currentCollapsed: Set<String>
    ): Set<String> {
        if (!currentCollapsed.contains(categoryId)) return currentCollapsed
        val next = HashSet(currentCollapsed)
        next.remove(categoryId)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(key, HashSet(next))
            .apply()
        return next
    }
}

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

data class RecordFieldDef(
    val key: String,
    val label: String,
    val placeholder: String = "",
    val singleLine: Boolean = true,
    val defaultValue: String = "",
    val options: List<String> = emptyList(),
    @StringRes val labelRes: Int = 0,
    @StringRes val placeholderRes: Int = 0
)

data class RecordTypeMeta(
    val type: NdefRecordType,
    val category: NdefRecordCategory,
    val title: String,
    val icon: ImageVector,
    val fields: List<RecordFieldDef>,
    val description: String = "",
    @StringRes val titleRes: Int = 0,
    @StringRes val descriptionRes: Int = 0
)

@Composable
internal fun RecordTypeMeta.localizedTitle(): String =
    if (titleRes != 0) stringResource(titleRes) else title

@Composable
internal fun RecordTypeMeta.localizedDescription(): String =
    if (descriptionRes != 0) stringResource(descriptionRes) else description

@Composable
internal fun RecordFieldDef.localizedLabel(): String =
    if (labelRes != 0) stringResource(labelRes) else label

@Composable
internal fun RecordFieldDef.localizedPlaceholder(): String =
    if (placeholderRes != 0) stringResource(placeholderRes) else placeholder

@StringRes
internal fun emergencyOptionLabelRes(option: String): Int = when (option) {
    "Inglés (recomendado)" -> ToolsR.string.emg_opt_lang_en
    "Español" -> ToolsR.string.emg_opt_lang_es
    "Francés" -> ToolsR.string.emg_opt_lang_fr
    "Alemán" -> ToolsR.string.emg_opt_lang_de
    "Desconocido" -> ToolsR.string.emg_opt_unknown
    "No especificado" -> ToolsR.string.emg_opt_unspecified
    "Sí" -> ToolsR.string.emg_opt_yes
    "No" -> ToolsR.string.emg_opt_no
    "Ninguno" -> ToolsR.string.rec_opt_none
    else -> 0
}

@Composable
internal fun localizedOptionLabel(option: String): String {
    val res = emergencyOptionLabelRes(option)
    return if (res != 0) stringResource(res) else option
}

@StringRes
internal fun categoryLabelRes(category: NdefRecordCategory): Int = when (category) {
    NdefRecordCategory.BASICS_WEB -> ToolsR.string.rec_cat_basics
    NdefRecordCategory.COMMUNICATION -> ToolsR.string.rec_cat_comm
    NdefRecordCategory.GEOLOCATION -> ToolsR.string.rec_cat_geo
    NdefRecordCategory.CONNECTIVITY_TECH -> ToolsR.string.rec_cat_tech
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
    icon: ImageVector,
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
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (accentBadge) NfcTheme.colors.onAccent else NfcTheme.colors.textPrimary,
                        modifier = Modifier.size(22.dp)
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
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = NfcTheme.colors.textMuted,
                modifier = Modifier.size(20.dp)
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

    val isVisible = activeMode != ToolsOperationMode.INSPECT || completionResult != null
    if (!isVisible) return

    ToolsNfcTapDialogBody(
        controller = controller,
        activeMode = activeMode,
        completionResult = completionResult,
        onClearCompletion = { completionResult = null },
        isNfcEnabled = isNfcEnabled,
        isNfcHardwareAvailable = isNfcHardwareAvailable
    )
}

@Composable
private fun ToolsNfcTapDialogBody(
    controller: ToolsController,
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
        onClearCompletion()
        controller.resetCloneTemplate()
        controller.setOperationMode(ToolsOperationMode.INSPECT)
    }

    val syncBlocksLocal = isSyncEnabled && !isBridgePaused
    val displayDone = completionResult

    val modalTitle = when {
        displayDone != null -> if (displayDone.success) stringResource(ToolsR.string.tap_title_done) else stringResource(ToolsR.string.tap_title_warning)
        !isNfcHardwareAvailable -> stringResource(R.string.nfc_unsupported_title)
        !isNfcEnabled -> stringResource(ToolsR.string.nfc_disabled_title)
        activeMode == ToolsOperationMode.WRITE_NDEF -> stringResource(ToolsR.string.tap_title_approach)
        activeMode == ToolsOperationMode.WRITE_TASKS_TAG -> stringResource(ToolsR.string.tools_tasks_tap_title)
        activeMode == ToolsOperationMode.WRITE_CSV_BATCH -> stringResource(
            ToolsR.string.tap_title_csv_batch,
            (csvCursor + 1).coerceAtMost(csvQueue.size),
            csvQueue.size
        )
        activeMode == ToolsOperationMode.CLONE_ONCE -> if (cloneTemplate.isEmpty()) stringResource(ToolsR.string.tap_title_clone_step1) else stringResource(ToolsR.string.tap_title_clone_step2)
        activeMode == ToolsOperationMode.CLONE_LOOP -> if (cloneTemplate.isEmpty()) stringResource(ToolsR.string.tap_title_clone_loop_step1) else stringResource(ToolsR.string.tap_title_clone_loop_count, cloneCount)
        activeMode == ToolsOperationMode.WIPE -> stringResource(ToolsR.string.tap_title_wipe)
        activeMode == ToolsOperationMode.FORMAT -> stringResource(ToolsR.string.tap_title_format)
        activeMode == ToolsOperationMode.LOCK -> stringResource(ToolsR.string.tap_title_lock)
        activeMode == ToolsOperationMode.SET_PASSWORD -> stringResource(ToolsR.string.tap_title_set_pwd)
        activeMode == ToolsOperationMode.REMOVE_PASSWORD -> stringResource(ToolsR.string.tap_title_remove_pwd)
        activeMode == ToolsOperationMode.DUMP_READ -> stringResource(ToolsR.string.tap_title_dump_read)
        activeMode == ToolsOperationMode.DUMP_WRITE -> stringResource(ToolsR.string.tap_title_dump_write)
        activeMode == ToolsOperationMode.RAW_COMMAND -> stringResource(ToolsR.string.tap_title_raw_cmd)
        else -> stringResource(ToolsR.string.tap_title_approach)
    }

    val modalSubtitle = when {
        displayDone != null -> displayDone.message
        !isNfcHardwareAvailable -> stringResource(ToolsR.string.tap_sub_nfc_unsupported)
        !isNfcEnabled -> stringResource(ToolsR.string.tap_sub_nfc_off)
        syncBlocksLocal -> stringResource(ToolsR.string.tap_sub_sync_active)
        isBusy -> stringResource(ToolsR.string.tap_sub_processing)
        activeMode == ToolsOperationMode.WRITE_NDEF -> stringResource(ToolsR.string.tap_sub_write_ndef)
        activeMode == ToolsOperationMode.WRITE_TASKS_TAG -> stringResource(ToolsR.string.tap_sub_write_tasks)
        activeMode == ToolsOperationMode.WRITE_CSV_BATCH -> stringResource(ToolsR.string.tap_sub_csv_batch)
        activeMode == ToolsOperationMode.CLONE_ONCE && cloneTemplate.isEmpty() -> stringResource(ToolsR.string.tap_sub_clone_once_read)
        activeMode == ToolsOperationMode.CLONE_ONCE -> stringResource(ToolsR.string.tap_sub_clone_once_write, cloneTemplate.size)
        activeMode == ToolsOperationMode.CLONE_LOOP && cloneTemplate.isEmpty() -> stringResource(ToolsR.string.tap_sub_clone_loop_read)
        activeMode == ToolsOperationMode.CLONE_LOOP -> stringResource(ToolsR.string.tap_sub_clone_loop_write, cloneCount)
        activeMode == ToolsOperationMode.WIPE -> stringResource(ToolsR.string.tap_sub_wipe)
        activeMode == ToolsOperationMode.FORMAT -> stringResource(ToolsR.string.tap_sub_format)
        activeMode == ToolsOperationMode.LOCK -> stringResource(ToolsR.string.tap_sub_lock)
        activeMode == ToolsOperationMode.SET_PASSWORD -> stringResource(ToolsR.string.tap_sub_set_pwd)
        activeMode == ToolsOperationMode.REMOVE_PASSWORD -> stringResource(ToolsR.string.tap_sub_remove_pwd)
        activeMode == ToolsOperationMode.DUMP_READ -> stringResource(ToolsR.string.tap_sub_dump_read)
        activeMode == ToolsOperationMode.DUMP_WRITE -> stringResource(ToolsR.string.tap_sub_dump_write)
        activeMode == ToolsOperationMode.RAW_COMMAND -> stringResource(ToolsR.string.tap_sub_raw_cmd, pendingIoClass.label)
        else -> stringResource(ToolsR.string.tap_sub_default)
    }

    AlertDialog(
        onDismissRequest = dismissAction,
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        title = {
            Text(
                text = modalTitle,
                color = NfcTheme.colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                when {
                    displayDone != null -> {
                        Icon(
                            imageVector = if (displayDone.success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = if (displayDone.success) LedGreen else RedDisconnect,
                            modifier = Modifier.size(56.dp)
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
        },
        confirmButton = {
            TextButton(onClick = dismissAction) {
                Text(
                    text = if (displayDone != null || (activeMode == ToolsOperationMode.CLONE_LOOP && cloneCount > 0)) {
                        stringResource(ToolsR.string.tools_action_close)
                    } else {
                        stringResource(ToolsR.string.tools_action_cancel)
                    },
                    color = NfcTheme.colors.accentContent
                )
            }
        }
    )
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
            Icon(Icons.Default.Nfc, contentDescription = null, modifier = Modifier.size(20.dp))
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                    Icon(
                        imageVector = Icons.Default.BookmarkAdd,
                        contentDescription = null,
                        tint = NfcTheme.colors.accentContent,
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = NfcTheme.colors.accentContent,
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

internal object NfcRecordSymbolIcons {
    val GlobeLocationPin: ImageVector by lazy {
        ImageVector.Builder(
            name = "GlobeLocationPin",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M12 22q-2.075 0-3.9-.788t-3.175-2.137T2.788 15.9T2 12t.788-3.9t2.137-3.175T8.1 2.788T12 2q1.9 0 3.6.663T18.625 4.5t2.2 2.775t1.1 3.475q-.5-.275-1.05-.45t-1.125-.25q-.475-1.875-1.713-3.3T15 4.6V5q0 .825-.587 1.413T13 7h-2v2q0 .425-.288.713T10 10H8v2h6.5q-.725.8-1.112 1.8T13 15.9q0 1.95.775 3.025t2 2.35q-.9.35-1.85.538T12 22m-1-2.05V18q-.825 0-1.412-.587T9 16v-1l-4.8-4.8q-.075.45-.137.9T4 12q0 3.025 1.988 5.3T11 19.95m9.063-2.887q.437-.438.437-1.063t-.425-1.062t-1.05-.438q-.65 0-1.088.438T17.5 16t.438 1.063T19 17.5t1.063-.437M19 22q-.075 0-.4-.275l-.1-.175q-.55-.95-1.388-1.687T15.676 18.2q-.35-.5-.513-1.088T15 15.9q0-1.65 1.175-2.775T19 12t2.825 1.125T23 15.9q0 .625-.162 1.213t-.513 1.087q-.6.925-1.437 1.663T19.5 21.55l-.1.175q-.05.125-.162.2T19 22"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val MapPinHeart: ImageVector by lazy {
        ImageVector.Builder(
            name = "MapPinHeart",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M12 14.3q1.35-1.25 2.1-2t1.175-1.25q.4-.5.563-.925T16 9.2q0-.9-.65-1.55T13.8 7q-.525 0-1.013.212T12 7.8q-.3-.375-.775-.587T10.2 7q-.9 0-1.55.65T8 9.2q0 .525.15.925t.55.9q.425.5 1.15 1.25T12 14.3m0 7.7q-4.025-3.425-6.012-6.362T4 10.2q0-3.75 2.413-5.975T12 2t5.588 2.225T20 10.2q0 2.5-1.987 5.438T12 22"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val WifiFind: ImageVector by lazy {
        ImageVector.Builder(
            name = "WifiFind",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M12 21L0 8.975q2.325-2.325 5.388-3.65T12 4t6.613 1.325T24 8.975l-1.875 1.9Q21.375 9.6 20.063 8.8T17 8q-2.5 0-4.25 1.75T11 14q0 1.725.813 3.063t2.037 2.062zm9.6-1l-2.575-2.55q-.45.275-.95.413T17 18q-1.7 0-2.85-1.15T13 14t1.15-2.85T17 10t2.85 1.15T21 14q0 .575-.137 1.075t-.413.95L23 18.6zm-3.175-4.575Q19 14.85 19 14t-.575-1.425T17 12t-1.425.575T15 14t.575 1.425T17 16t1.425-.575"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val DocumentSearch: ImageVector by lazy {
        ImageVector.Builder(
            name = "DocumentSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M16.5 19q1.05 0 1.775-.725T19 16.5t-.725-1.775T16.5 14t-1.775.725T14 16.5t.725 1.775T16.5 19m5.1 4l-2.7-2.675q-.525.325-1.137.5T16.5 21q-1.875 0-3.187-1.312T12 16.5t1.313-3.187T16.5 12t3.188 1.313T21 16.5q0 .675-.187 1.288t-.513 1.137L23 21.6zM5 22q-.825 0-1.412-.587T3 20V4q0-.825.588-1.412T5 2h8l6 6v2.5q-.6-.25-1.225-.375T16.5 10q-3.075 0-4.812 2.038T9.95 16.575q0 1.55.738 3T13.025 22zm7-13h5l-5-5l5 5l-5-5z"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val TravelExplore: ImageVector by lazy {
        ImageVector.Builder(
            name = "TravelExplore",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M12 22q-2.075 0-3.9-.788t-3.175-2.137T2.788 15.9T2 12t.788-3.9t2.137-3.175T8.1 2.788T12 2q3.65 0 6.388 2.288t3.412 5.737h-2.05q-.475-1.825-1.713-3.262T15 4.6V5q0 .825-.587 1.413T13 7h-2v2q0 .425-.288.713T10 10H8v2h2v3H9l-4.8-4.8q-.075.45-.137.9T4 12q0 3.275 2.3 5.625T12 20zm9.1-.5l-3.2-3.2q-.525.3-1.125.5T15.5 19q-1.875 0-3.187-1.312T11 14.5t1.313-3.187T15.5 10t3.188 1.313T20 14.5q0 .675-.2 1.275t-.5 1.125l3.2 3.2zm-3.825-5.225Q18 15.55 18 14.5t-.725-1.775T15.5 12t-1.775.725T13 14.5t.725 1.775T15.5 17t1.775-.725"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val GroupSearch: ImageVector by lazy {
        ImageVector.Builder(
            name = "GroupSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M6.175 10.825Q5 9.65 5 8t1.175-2.825T9 4t2.825 1.175T13 8t-1.175 2.825T9 12t-2.825-1.175M18.413 18.5q.562-.5.587-1.5q.025-.85-.562-1.425T17 15t-1.425.575T15 17t.575 1.425T17 19t1.413-.5M21.6 23l-2.55-2.55q-.45.275-.962.413T17 21q-1.65 0-2.825-1.175T13 17t1.175-2.825T17 13t2.825 1.175T21 17q0 .575-.137 1.088t-.413.962L23 21.6zM1 20v-2.8q0-.85.438-1.562T2.6 14.55q1.55-.775 3.15-1.162T9 13q.8 0 1.613.088t1.612.287q-.6.8-.912 1.725T11 17q0 .8.2 1.563T11.8 20zm16.825-9.175Q16.65 12 15 12q-.275 0-.7-.062t-.7-.138q.675-.8 1.038-1.775T15 8t-.362-2.025T13.6 4.2q.35-.125.7-.163T15 4q1.65 0 2.825 1.175T19 8t-1.175 2.825"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val VideoSearch: ImageVector by lazy {
        ImageVector.Builder(
            name = "VideoSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "m19.6 21l-6.3-6.3q-.75.6-1.725.95T9.5 16q-2.725 0-4.612-1.888T3 9.5t1.888-4.612T9.5 3t4.613 1.888T16 9.5q0 1.1-.35 2.075T14.7 13.3l6.3 6.3zM9.5 14q1.875 0 3.188-1.312T14 9.5t-1.312-3.187T9.5 5T6.313 6.313T5 9.5t1.313 3.188T9.5 14M8 12V7l4 2.5z"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    val DatabaseSearch: ImageVector by lazy {
        ImageVector.Builder(
            name = "DatabaseSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(
                    "M11.8 21q-1.05-.025-2.562-.238t-2.9-.687t-2.363-1.237T3 17v-2.5q0 .9.713 1.588t1.787 1.15t2.363.75t2.412.412q.225.725.613 1.388T11.8 21m-1.775-5.125q-1.125-.125-2.363-.413T5.389 14.7t-1.713-1.137T3 12V9.5q0 .95.788 1.65t1.95 1.188t2.525.75t2.487.362q-.3.55-.488 1.163t-.237 1.262M12 11q-3.725 0-6.363-1.175T3 7t2.638-2.825T12 3q3.75 0 6.375 1.175T21 7t-2.625 2.825T12 11m9.6 12l-2.7-2.7q-.55.325-1.15.513T16.5 21q-1.875 0-3.187-1.312T12 16.5t1.313-3.187T16.5 12t3.188 1.313T21 16.5q0 .65-.187 1.25T20.3 18.9l2.7 2.7zm-3.325-4.725Q19 17.55 19 16.5t-.725-1.775T16.5 14t-1.775.725T14 16.5t.725 1.775T16.5 19t1.775-.725"
                ).toNodes(),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }
}

private val cachedEditableRecordCatalog: List<RecordTypeMeta> by lazy {
    listOf(
        // Básicos y Web
        RecordTypeMeta(
            type = NdefRecordType.TEXT,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Texto",
            description = "Guarda texto plano con código de idioma",
            titleRes = ToolsR.string.rec_title_text,
            descriptionRes = ToolsR.string.rec_desc_text,
            icon = Icons.Default.TextFields,
            fields = listOf(
                RecordFieldDef("lang", "Idioma (ISO)", "es", defaultValue = "es", labelRes = ToolsR.string.rec_field_lang_iso),
                RecordFieldDef("text", "Contenido de texto", "Hola mundo", singleLine = false, labelRes = ToolsR.string.rec_field_text_body, placeholderRes = ToolsR.string.rec_ph_hello)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.URI,
            category = NdefRecordCategory.BASICS_WEB,
            title = "URL / URI",
            description = "Abre un enlace web o URI estándar",
            titleRes = ToolsR.string.rec_title_uri,
            descriptionRes = ToolsR.string.rec_desc_uri,
            icon = Icons.Default.Link,
            fields = listOf(RecordFieldDef("url", "URL o URI", "https://ejemplo.com", labelRes = ToolsR.string.rec_field_url))
        ),
        RecordTypeMeta(
            type = NdefRecordType.CUSTOM_URI,
            category = NdefRecordCategory.BASICS_WEB,
            title = "URL personalizada",
            description = "Enlace con esquema propio o deep link",
            titleRes = ToolsR.string.rec_title_custom_uri,
            descriptionRes = ToolsR.string.rec_desc_custom_uri,
            icon = Icons.Default.Public,
            fields = listOf(RecordFieldDef("url", "Esquema o enlace", "myapp://open/item", labelRes = ToolsR.string.rec_field_scheme))
        ),
        RecordTypeMeta(
            type = NdefRecordType.MULTI_LINK,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Enlace múltiple",
            description = "Comparte una página con varios enlaces",
            titleRes = ToolsR.string.rec_title_multi_link,
            descriptionRes = ToolsR.string.rec_desc_multi_link,
            icon = Icons.Default.Share,
            fields = listOf(RecordFieldDef("url", "Enlace hub (Unit.Link / Linktree)", "https://linktr.ee/usuario", labelRes = ToolsR.string.rec_field_hub_url))
        ),
        RecordTypeMeta(
            type = NdefRecordType.SEARCH,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Búsqueda",
            description = "Lanza una búsqueda en el motor elegido",
            titleRes = ToolsR.string.rec_title_search,
            descriptionRes = ToolsR.string.rec_desc_search,
            icon = Icons.Default.Search,
            fields = listOf(
                RecordFieldDef("engine", "Buscador", "https://... o selecciona con el icono", defaultValue = "", labelRes = ToolsR.string.rec_field_search_engine, placeholderRes = ToolsR.string.rec_ph_engine),
                RecordFieldDef("query", "Término de búsqueda", "NFC Bridge", labelRes = ToolsR.string.rec_field_search_query)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.PAYMENT_LINK,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Enlace de pago",
            description = "Solicita un pago por proveedor o enlace",
            titleRes = ToolsR.string.rec_title_payment,
            descriptionRes = ToolsR.string.rec_desc_payment,
            icon = Icons.Default.Payment,
            fields = listOf(
                RecordFieldDef("provider", "Proveedor", "PayPal o URL personalizada", defaultValue = "PayPal", labelRes = ToolsR.string.rec_field_payment_provider, placeholderRes = ToolsR.string.rec_ph_provider),
                RecordFieldDef("recipient", "Destinatario", "usuario / correo / dirección", labelRes = ToolsR.string.rec_field_payment_recipient, placeholderRes = ToolsR.string.rec_ph_recipient),
                RecordFieldDef("amount", "Monto", "0.00", labelRes = ToolsR.string.rec_field_payment_amount),
                RecordFieldDef("currency", "Moneda", "USD", labelRes = ToolsR.string.rec_field_payment_currency)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.SOCIAL,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Redes sociales",
            description = "Vincula un perfil o usuario social",
            titleRes = ToolsR.string.rec_title_social,
            descriptionRes = ToolsR.string.rec_desc_social,
            icon = Icons.Default.Groups,
            fields = listOf(
                RecordFieldDef("network", "Red", "https://...", defaultValue = "", labelRes = ToolsR.string.rec_field_social_network),
                RecordFieldDef("handle", "Usuario", "@usuario", labelRes = ToolsR.string.rec_field_social_handle, placeholderRes = ToolsR.string.rec_ph_user)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.VIDEO,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Video",
            description = "Abre un video en YouTube, Vimeo o URL",
            titleRes = ToolsR.string.rec_title_video,
            descriptionRes = ToolsR.string.rec_desc_video,
            icon = Icons.Default.Videocam,
            fields = listOf(RecordFieldDef("url", "Enlace del video", "https://youtu.be/...", labelRes = ToolsR.string.rec_field_video_url))
        ),
        RecordTypeMeta(
            type = NdefRecordType.FILE_LINK,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Archivo",
            description = "Apunta a un documento o archivo local",
            titleRes = ToolsR.string.rec_title_file,
            descriptionRes = ToolsR.string.rec_desc_file,
            icon = Icons.Default.FolderOpen,
            fields = listOf(RecordFieldDef("url", "Ruta / URI del archivo", "https://.../documento.pdf", labelRes = ToolsR.string.rec_field_file_uri))
        ),
        RecordTypeMeta(
            type = NdefRecordType.APPLICATION,
            category = NdefRecordCategory.BASICS_WEB,
            title = "Aplicación (AAR)",
            description = "Inicia una aplicación Android instalada",
            titleRes = ToolsR.string.rec_title_app,
            descriptionRes = ToolsR.string.rec_desc_app,
            icon = Icons.Default.Apps,
            fields = listOf(RecordFieldDef("package", "Package ID Android", "com.nfcbridge.lite", labelRes = ToolsR.string.rec_field_app_pkg))
        ),

        // Comunicación
        RecordTypeMeta(
            type = NdefRecordType.EMAIL,
            category = NdefRecordCategory.COMMUNICATION,
            title = "E-mail",
            description = "Prepara un correo con asunto y mensaje",
            titleRes = ToolsR.string.rec_title_email,
            descriptionRes = ToolsR.string.rec_desc_email,
            icon = Icons.Default.AlternateEmail,
            fields = listOf(
                RecordFieldDef("to", "Destinatario", "correo@dominio.com", labelRes = ToolsR.string.rec_field_email_to),
                RecordFieldDef("subject", "Asunto", "Contacto NFC", labelRes = ToolsR.string.rec_field_email_subject, placeholderRes = ToolsR.string.rec_ph_email_subj),
                RecordFieldDef("body", "Mensaje", "", singleLine = false, labelRes = ToolsR.string.rec_field_email_body)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.VCARD,
            category = NdefRecordCategory.COMMUNICATION,
            title = "Contacto (vCard)",
            description = "Comparte una tarjeta de contacto completa",
            titleRes = ToolsR.string.rec_title_vcard,
            descriptionRes = ToolsR.string.rec_desc_vcard,
            icon = Icons.Default.Contacts,
            fields = listOf(
                RecordFieldDef("name", "Nombre completo", "Ana Pérez", labelRes = ToolsR.string.rec_field_full_name),
                RecordFieldDef("org", "Empresa / Organización", "", labelRes = ToolsR.string.rec_field_org),
                RecordFieldDef("phone", "Teléfono", "+51 999 000 111", labelRes = ToolsR.string.rec_field_phone),
                RecordFieldDef("email", "Correo", "ana@ejemplo.com", labelRes = ToolsR.string.rec_field_email),
                RecordFieldDef("address", "Dirección", "", labelRes = ToolsR.string.rec_field_address),
                RecordFieldDef("website", "Web", "", labelRes = ToolsR.string.rec_field_website)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.PHONE,
            category = NdefRecordCategory.COMMUNICATION,
            title = "Número de teléfono",
            description = "Marca un número telefónico al escanear",
            titleRes = ToolsR.string.rec_title_phone,
            descriptionRes = ToolsR.string.rec_desc_phone,
            icon = Icons.Default.Phone,
            fields = listOf(RecordFieldDef("phone", "Teléfono", "+51999000111", labelRes = ToolsR.string.rec_field_phone))
        ),
        RecordTypeMeta(
            type = NdefRecordType.SMS,
            category = NdefRecordCategory.COMMUNICATION,
            title = "SMS",
            description = "Redacta un mensaje SMS prellenado",
            titleRes = ToolsR.string.rec_title_sms,
            descriptionRes = ToolsR.string.rec_desc_sms,
            icon = Icons.Default.Sms,
            fields = listOf(
                RecordFieldDef("phone", "Teléfono", "+51999000111", labelRes = ToolsR.string.rec_field_phone),
                RecordFieldDef("message", "Mensaje", "Hola desde NFC", singleLine = false, labelRes = ToolsR.string.rec_field_sms_body, placeholderRes = ToolsR.string.rec_ph_sms_hello)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.EMERGENCY,
            category = NdefRecordCategory.COMMUNICATION,
            title = "Información de emergencia",
            description = "Muestra ficha médica y contacto ICE",
            titleRes = ToolsR.string.rec_title_emergency,
            descriptionRes = ToolsR.string.rec_desc_emergency,
            icon = Icons.Default.MedicalServices,
            fields = listOf(
                RecordFieldDef(
                    key = "lang",
                    label = "Idioma",
                    defaultValue = "Inglés (recomendado)",
                    options = emergencyLanguageOptions,
                    labelRes = ToolsR.string.rec_field_emg_lang
                ),
                RecordFieldDef("name", "Nombre completo", "", labelRes = ToolsR.string.rec_field_full_name),
                RecordFieldDef("birthDate", "Fecha de nacimiento", "dd/mm/aaaa", labelRes = ToolsR.string.rec_field_emg_birth, placeholderRes = ToolsR.string.rec_ph_date),
                RecordFieldDef("address", "Dirección", "", labelRes = ToolsR.string.rec_field_address),
                RecordFieldDef("allergies", "Alergias y condiciones", "", singleLine = false, labelRes = ToolsR.string.rec_field_emg_allergies),
                RecordFieldDef(
                    key = "bloodType",
                    label = "Grupo sanguíneo",
                    defaultValue = "Desconocido",
                    options = emergencyBloodTypeOptions,
                    labelRes = ToolsR.string.rec_field_emg_blood
                ),
                RecordFieldDef(
                    key = "organDonor",
                    label = "Donante de órganos",
                    defaultValue = "No especificado",
                    options = emergencyOrganDonorOptions,
                    labelRes = ToolsR.string.rec_field_emg_donor
                ),
                RecordFieldDef("notes", "Informaciones adicionales", "", singleLine = false, labelRes = ToolsR.string.rec_field_emg_notes),
                RecordFieldDef("contactName", "Nombre", "", labelRes = ToolsR.string.rec_field_emg_contact_name),
                RecordFieldDef("contactPhone", "Tel", "", labelRes = ToolsR.string.rec_field_emg_contact_tel)
            )
        ),

        // Geolocalización
        RecordTypeMeta(
            type = NdefRecordType.LOCATION,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Ubicación",
            description = "Abre unas coordenadas GPS en el mapa",
            titleRes = ToolsR.string.rec_title_location,
            descriptionRes = ToolsR.string.rec_desc_location,
            icon = Icons.Default.LocationOn,
            fields = listOf(
                RecordFieldDef("lat", "Latitud", "-12.0464", labelRes = ToolsR.string.rec_field_lat),
                RecordFieldDef("lon", "Longitud", "-77.0428", labelRes = ToolsR.string.rec_field_lon)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.CUSTOM_LOCATION,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Localización personalizada",
            description = "Coordenadas GPS con etiqueta personalizada",
            titleRes = ToolsR.string.rec_title_custom_location,
            descriptionRes = ToolsR.string.rec_desc_custom_location,
            icon = NfcRecordSymbolIcons.GlobeLocationPin,
            fields = listOf(
                RecordFieldDef("label", "Nombre de la ubicación", "", labelRes = ToolsR.string.rec_field_loc_label),
                RecordFieldDef("lat", "Latitud", "-12.0464", labelRes = ToolsR.string.rec_field_lat),
                RecordFieldDef("lon", "Longitud", "-77.0428", labelRes = ToolsR.string.rec_field_lon)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.ADDRESS,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Dirección",
            description = "Busca una dirección postal en mapas",
            titleRes = ToolsR.string.rec_title_address,
            descriptionRes = ToolsR.string.rec_desc_address,
            icon = Icons.Default.Flag,
            fields = listOf(RecordFieldDef("address", "Dirección postal", "Av. Principal 123, Lima", labelRes = ToolsR.string.rec_field_postal_addr))
        ),
        RecordTypeMeta(
            type = NdefRecordType.DESTINATION_ADDRESS,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Dirección de destino (Maps)",
            description = "Inicia navegación GPS hacia un destino",
            titleRes = ToolsR.string.rec_title_destination,
            descriptionRes = ToolsR.string.rec_desc_destination,
            icon = Icons.Default.Directions,
            fields = listOf(RecordFieldDef("address", "Destino o coordenadas", "Aeropuerto Jorge Chávez", labelRes = ToolsR.string.rec_field_dest_addr))
        ),
        RecordTypeMeta(
            type = NdefRecordType.PROXIMITY_SEARCH,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Búsqueda por proximidad",
            description = "Busca lugares cercanos desde unas coordenadas",
            titleRes = ToolsR.string.rec_title_proximity,
            descriptionRes = ToolsR.string.rec_desc_proximity,
            icon = Icons.Default.Map,
            fields = listOf(
                RecordFieldDef("query", "Qué buscar", "Cafetería", labelRes = ToolsR.string.rec_field_prox_query, placeholderRes = ToolsR.string.rec_ph_prox_coffee),
                RecordFieldDef("lat", "Latitud (opcional)", "", labelRes = ToolsR.string.rec_field_lat_opt),
                RecordFieldDef("lon", "Longitud (opcional)", "", labelRes = ToolsR.string.rec_field_lon_opt)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.STREET_VIEW,
            category = NdefRecordCategory.GEOLOCATION,
            title = "Street View",
            description = "Abre la vista de calle en Google Street View",
            titleRes = ToolsR.string.rec_title_street_view,
            descriptionRes = ToolsR.string.rec_desc_street_view,
            icon = Icons.Default.Streetview,
            fields = listOf(
                RecordFieldDef("lat", "Latitud", "-12.0464", labelRes = ToolsR.string.rec_field_lat),
                RecordFieldDef("lon", "Longitud", "-77.0428", labelRes = ToolsR.string.rec_field_lon)
            )
        ),

        // Conectividad y Técnicos
        RecordTypeMeta(
            type = NdefRecordType.BLUETOOTH_OOB,
            category = NdefRecordCategory.CONNECTIVITY_TECH,
            title = "Bluetooth (OOB)",
            description = "Emparejamiento rápido Bluetooth por MAC",
            titleRes = ToolsR.string.rec_title_bluetooth,
            descriptionRes = ToolsR.string.rec_desc_bluetooth,
            icon = Icons.Default.Bluetooth,
            fields = listOf(
                RecordFieldDef("mac", "Dirección MAC", "AA:BB:CC:DD:EE:FF", labelRes = ToolsR.string.rec_field_bt_mac),
                RecordFieldDef("name", "Nombre del dispositivo", "Altavoz NFC", labelRes = ToolsR.string.rec_field_device_name, placeholderRes = ToolsR.string.rec_ph_bt_speaker)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.WIFI_WSC,
            category = NdefRecordCategory.CONNECTIVITY_TECH,
            title = "Red Wi-Fi (WSC)",
            description = "Comparte credenciales para conectarse al Wi-Fi",
            titleRes = ToolsR.string.rec_title_wifi,
            descriptionRes = ToolsR.string.rec_desc_wifi,
            icon = Icons.Default.Wifi,
            fields = listOf(
                RecordFieldDef(
                    key = "auth",
                    label = "Autenticación",
                    defaultValue = "WPA/WPA2-Personal",
                    options = listOf(
                        "Open",
                        "WPA-Personal",
                        "Shared",
                        "WPA-Enterprise",
                        "WPA2-Enterprise",
                        "WPA2-Personal",
                        "WPA/WPA2-Personal"
                    ),
                    labelRes = ToolsR.string.rec_field_wifi_auth
                ),
                RecordFieldDef(
                    key = "enc",
                    label = "Encriptación",
                    defaultValue = "AES/TKIP",
                    options = listOf("None", "WEP", "TKIP", "AES", "AES/TKIP"),
                    labelRes = ToolsR.string.rec_field_wifi_enc
                ),
                RecordFieldDef("ssid", "SSID", "MiWiFi", labelRes = ToolsR.string.rec_field_wifi_ssid),
                RecordFieldDef("password", "Contraseña", "", labelRes = ToolsR.string.rec_field_wifi_pwd)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.PRINT_3D_FILAMENT,
            category = NdefRecordCategory.CONNECTIVITY_TECH,
            title = "Impresión 3D (Filamento)",
            description = "Perfil OpenTag de filamento y temperaturas",
            titleRes = ToolsR.string.rec_title_print3d,
            descriptionRes = ToolsR.string.rec_desc_print3d,
            icon = Icons.Default.ViewInAr,
            fields = listOf(
                RecordFieldDef("standard", "Estándar", defaultValue = "OpenPrintTag", options = openPrintTagStandards, labelRes = ToolsR.string.rec_field_3d_standard),
                RecordFieldDef("materialType", "Tipo", defaultValue = "Ninguno", options = openPrintTagMaterialTypes, labelRes = ToolsR.string.rec_field_3d_type),
                RecordFieldDef("material", "Nombre del material", "PLA Black", labelRes = ToolsR.string.rec_field_3d_material),
                RecordFieldDef("brand", "Marca", "Nombre de la marca", labelRes = ToolsR.string.rec_field_3d_brand, placeholderRes = ToolsR.string.rec_ph_3d_brand),
                RecordFieldDef("colorHex", "Color", "FF8800", labelRes = ToolsR.string.rec_field_3d_color),
                RecordFieldDef("nozzleTemp", "Boquilla (mín, °C)", "190", labelRes = ToolsR.string.rec_field_3d_nozzle),
                RecordFieldDef("nozzleTempMax", "Boquilla (máx, °C)", "230", labelRes = ToolsR.string.rec_field_3d_nozzle_max),
                RecordFieldDef("bedTemp", "Cama (mín, °C)", "55", labelRes = ToolsR.string.rec_field_3d_bed),
                RecordFieldDef("bedTempMax", "Cama (máx, °C)", "65", labelRes = ToolsR.string.rec_field_3d_bed_max),
                RecordFieldDef("diameter", "Diámetro (mm)", "1.75", labelRes = ToolsR.string.rec_field_3d_diameter),
                RecordFieldDef("density", "Densidad (g/cm³)", "1.24", labelRes = ToolsR.string.rec_field_3d_density),
                RecordFieldDef("weight", "Peso del filamento (g)", "1000", labelRes = ToolsR.string.rec_field_3d_weight),
                // Campos avanzados - Colores
                RecordFieldDef("color2Hex", "Color 2", "00AA00", labelRes = ToolsR.string.rec_field_3d_color2),
                RecordFieldDef("color3Hex", "Color 3", "0000AA", labelRes = ToolsR.string.rec_field_3d_color3),
                RecordFieldDef("color4Hex", "Color 4", "AA00AA", labelRes = ToolsR.string.rec_field_3d_color4),
                RecordFieldDef("ral", "RAL", "3020", labelRes = ToolsR.string.rec_field_3d_ral),
                // Campos avanzados - Temperaturas
                RecordFieldDef("preheatTemp", "Precalentamiento (°C)", "170", labelRes = ToolsR.string.rec_field_3d_preheat),
                RecordFieldDef("chamberTemp", "Cámara (objetivo, °C)", "35", labelRes = ToolsR.string.rec_field_3d_chamber),
                RecordFieldDef("chamberTempMin", "Cámara (mín, °C)", "10", labelRes = ToolsR.string.rec_field_3d_chamber_min),
                RecordFieldDef("chamberTempMax", "Cámara (máx, °C)", "50", labelRes = ToolsR.string.rec_field_3d_chamber_max),
                RecordFieldDef("dryingTemp", "Secado (°C)", "45", labelRes = ToolsR.string.rec_field_3d_drying_temp),
                RecordFieldDef("dryingTime", "Tiempo de secado (min)", "480", labelRes = ToolsR.string.rec_field_3d_drying_time),
                // Campos avanzados - Impresión y filamento
                RecordFieldDef("minNozzleDiameter", "Ø mín. de boquilla (mm)", "0.4", labelRes = ToolsR.string.rec_field_3d_min_nozzle),
                RecordFieldDef("tdHueForge", "TD (HueForge)", "6.6", labelRes = ToolsR.string.rec_field_3d_td),
                RecordFieldDef("shoreA", "Shore A", "95", labelRes = ToolsR.string.rec_field_3d_shore_a),
                RecordFieldDef("shoreD", "Shore D", "63", labelRes = ToolsR.string.rec_field_3d_shore_d),
                // Campos avanzados - Peso y bobina
                RecordFieldDef("measuredWeight", "Peso medido (g)", "1002", labelRes = ToolsR.string.rec_field_3d_measured_weight),
                RecordFieldDef("emptySpoolWeight", "Peso de bobina vacía (g)", "100", labelRes = ToolsR.string.rec_field_3d_empty_spool),
                RecordFieldDef("nominalLength", "Longitud nominal (m)", "330", labelRes = ToolsR.string.rec_field_3d_nominal_len),
                RecordFieldDef("measuredLength", "Longitud medida (m)", "336", labelRes = ToolsR.string.rec_field_3d_measured_len),
                RecordFieldDef("coreDiameter", "Ø del núcleo (mm)", "100", labelRes = ToolsR.string.rec_field_3d_core_diam),
                RecordFieldDef("spoolWidth", "Ancho de bobina (mm)", "75", labelRes = ToolsR.string.rec_field_3d_spool_width),
                RecordFieldDef("outerDiameter", "Ø exterior de bobina (mm)", "200", labelRes = ToolsR.string.rec_field_3d_outer_diam),
                RecordFieldDef("hubDiameter", "Ø del agujero central (mm)", "52", labelRes = ToolsR.string.rec_field_3d_hub_diam),
                // Campos avanzados - Propiedades del material
                RecordFieldDef("tags", "Etiquetas", "", labelRes = ToolsR.string.rec_field_3d_tags),
                RecordFieldDef("certifications", "Certificaciones", "", labelRes = ToolsR.string.rec_field_3d_certs),
                RecordFieldDef("abbreviation", "Abreviatura", "PLA-CF", labelRes = ToolsR.string.rec_field_3d_abbr),
                RecordFieldDef("country", "País (código ISO)", "FR", labelRes = ToolsR.string.rec_field_3d_country),
                // Campos avanzados - Trazabilidad
                RecordFieldDef("gtin", "GTIN", "314159265359", labelRes = ToolsR.string.rec_field_3d_gtin),
                RecordFieldDef("unitId", "ID de unidad (fabricante)", "ID", labelRes = ToolsR.string.rec_field_3d_unit_id),
                RecordFieldDef("productId", "ID de producto (fabricante)", "ID", labelRes = ToolsR.string.rec_field_3d_product_id),
                RecordFieldDef("materialId", "ID de material (fabricante)", "ID", labelRes = ToolsR.string.rec_field_3d_material_id),
                RecordFieldDef("manufactureDate", "Fecha de fabricación", "AAAA-MM-DD", labelRes = ToolsR.string.rec_field_3d_mfg_date, placeholderRes = ToolsR.string.rec_ph_date_iso),
                RecordFieldDef("expirationDate", "Fecha de caducidad", "AAAA-MM-DD", labelRes = ToolsR.string.rec_field_3d_exp_date, placeholderRes = ToolsR.string.rec_ph_date_iso)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.MIME_CUSTOM,
            category = NdefRecordCategory.CONNECTIVITY_TECH,
            title = "Datos MIME personalizados",
            description = "Carga datos arbitrarios con tipo MIME",
            titleRes = ToolsR.string.rec_title_mime,
            descriptionRes = ToolsR.string.rec_desc_mime,
            icon = Icons.Default.Description,
            fields = listOf(
                RecordFieldDef("mime", "Tipo MIME", "application/json", defaultValue = "text/plain", labelRes = ToolsR.string.rec_field_mime_type),
                RecordFieldDef("data", "Contenido", "", singleLine = false, labelRes = ToolsR.string.rec_field_mime_data)
            )
        ),
        RecordTypeMeta(
            type = NdefRecordType.EXTERNAL_TYPE,
            category = NdefRecordCategory.CONNECTIVITY_TECH,
            title = "Tipo externo (TNF 4)",
            description = "Payload personalizado de dominio externo",
            titleRes = ToolsR.string.rec_title_external,
            descriptionRes = ToolsR.string.rec_desc_external,
            icon = Icons.Default.Code,
            fields = listOf(
                RecordFieldDef("domainType", "Dominio:tipo", "nfcbridge.com:tag", defaultValue = "nfcbridge.com:tag", labelRes = ToolsR.string.rec_field_ext_domain),
                RecordFieldDef("data", "Payload", "", singleLine = false, labelRes = ToolsR.string.rec_field_ext_payload)
            )
        )
    )
}

private val cachedMetaByType: Map<NdefRecordType, RecordTypeMeta> by lazy {
    cachedEditableRecordCatalog.associateBy { it.type }
}

fun editableRecordCatalog(): List<RecordTypeMeta> = cachedEditableRecordCatalog

fun metaForRecordType(type: NdefRecordType): RecordTypeMeta =
    cachedMetaByType[type] ?: cachedEditableRecordCatalog.first()

fun summarizeSpec(spec: NdefRecordSpec): String {
    val f = spec.fields
    return when (spec.type) {
        NdefRecordType.TEXT -> f["text"].orEmpty()
        NdefRecordType.URI, NdefRecordType.CUSTOM_URI, NdefRecordType.MULTI_LINK,
        NdefRecordType.VIDEO, NdefRecordType.FILE_LINK -> f["url"].orEmpty()
        NdefRecordType.PAYMENT_LINK -> {
            val rec = f["recipient"].orEmpty().ifBlank { f["url"].orEmpty() }
            val prov = f["provider"].orEmpty()
            val amt = f["amount"].orEmpty()
            val cur = f["currency"].orEmpty()
            buildString {
                if (prov.isNotBlank()) append("$prov: ")
                append(rec)
                if (amt.isNotBlank()) append(" ($amt $cur)".trimEnd())
            }
        }
        NdefRecordType.SEARCH -> "${f["engine"].orEmpty()}: ${f["query"].orEmpty()}"
        NdefRecordType.SOCIAL -> "${f["network"].orEmpty()}: ${f["handle"].orEmpty()}"
        NdefRecordType.APPLICATION -> f["package"].orEmpty()
        NdefRecordType.EMAIL -> f["to"].orEmpty()
        NdefRecordType.VCARD -> f["name"].orEmpty().ifBlank { f["phone"].orEmpty() }
        NdefRecordType.PHONE, NdefRecordType.SMS -> f["phone"].orEmpty()
        NdefRecordType.EMERGENCY -> {
            val name = f["name"].orEmpty()
            val blood = f["bloodType"].orEmpty()
            val phone = f["contactPhone"].orEmpty().ifBlank { f["contact"].orEmpty() }
            listOfNotNull(
                name.takeIf { it.isNotBlank() },
                blood.takeIf { it.isNotBlank() && it != "Desconocido" },
                phone.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
        }
        NdefRecordType.LOCATION, NdefRecordType.CUSTOM_LOCATION, NdefRecordType.STREET_VIEW ->
            "${f["lat"].orEmpty()}, ${f["lon"].orEmpty()}"
        NdefRecordType.ADDRESS, NdefRecordType.DESTINATION_ADDRESS -> f["address"].orEmpty()
        NdefRecordType.PROXIMITY_SEARCH -> f["query"].orEmpty()
        NdefRecordType.BLUETOOTH_OOB -> "${f["name"].orEmpty()} (${f["mac"].orEmpty()})"
        NdefRecordType.WIFI_WSC -> "SSID: ${f["ssid"].orEmpty()} (${f["auth"].orEmpty()})"
        NdefRecordType.PRINT_3D_FILAMENT -> {
            val mat = f["material"].orEmpty().trim().ifBlank {
                f["materialType"].orEmpty().trim().takeUnless { it == "Ninguno" }.orEmpty()
            }
            val brand = f["brand"].orEmpty().trim()
            listOfNotNull(mat.takeIf { it.isNotBlank() }, brand.takeIf { it.isNotBlank() }).joinToString(" • ")
        }
        NdefRecordType.MIME_CUSTOM -> "${f["mime"].orEmpty()}: ${f["data"].orEmpty().take(40)}"
        NdefRecordType.EXTERNAL_TYPE -> "${f["domainType"].orEmpty()}: ${f["data"].orEmpty().take(40)}"
        else -> spec.rawPayloadHex.take(32)
    }.ifBlank { metaForRecordType(spec.type).title }
}

/**
 * Fila de acción agrupada dentro de un [ToolsCard], compatible con [ImageVector] o [Painter].
 */
@Composable
fun ToolsGroupedActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector? = null,
    painter: Painter? = null,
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
        when {
            icon != null -> Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            painter != null -> Icon(painter, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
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
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = NfcTheme.colors.textMuted,
                modifier = Modifier.size(20.dp)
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
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = NfcTheme.colors.accentContent,
                    modifier = Modifier.size(16.dp)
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

internal data class FilamentTagDef(
    val id: String,
    val label: String
)

internal data class FilamentTagCategoryDef(
    val id: String,
    @StringRes val titleRes: Int,
    val tags: List<FilamentTagDef>
)

internal data class FilamentCertDef(
    val id: String,
    val label: String
)

internal val openPrintTagStandards = listOf("OpenPrintTag", "OpenTag3D", "OpenSpool")

internal val openPrintTagMaterialTypes = listOf(
    "Ninguno",
    "PLA", "PETG", "TPU", "ABS", "ASA", "PC", "PCTG", "PP",
    "PA6", "PA11", "PA12", "PA612", "PA66", "CPE", "TPE", "HIPS",
    "PHA", "PET", "PEI", "PBT", "PVB", "PVA", "PEKK", "PEEK",
    "BVOH", "TPC", "PPS", "PPSU", "PVC", "PEBA", "PVDF", "PPA",
    "PCL", "PES", "PMMA", "POM", "PPE", "PS", "PSU", "TPI",
    "SBS", "OBC", "EVA"
)

internal val openPrintTagTagCategories = listOf(
    FilamentTagCategoryDef(
        id = "biological",
        titleRes = ToolsR.string.tag_cat_biological,
        tags = listOf(
            FilamentTagDef("filtration_recommended", "Filtration recommended"),
            FilamentTagDef("biocompatible", "Biocompatible"),
            FilamentTagDef("home_compostable", "Home compostable"),
            FilamentTagDef("industrially_compostable", "Industrially compostable"),
            FilamentTagDef("bio_based", "Bio-based"),
            FilamentTagDef("antibacterial", "Antibacterial"),
            FilamentTagDef("air_filtering", "Air filtering")
        )
    ),
    FilamentTagCategoryDef(
        id = "physical",
        titleRes = ToolsR.string.tag_cat_physical,
        tags = listOf(
            FilamentTagDef("abrasive", "Abrasive"),
            FilamentTagDef("foaming", "Foaming"),
            FilamentTagDef("castable", "Castable"),
            FilamentTagDef("self_extinguishing", "Self-extinguishing"),
            FilamentTagDef("paramagnetic", "Paramagnetic"),
            FilamentTagDef("radiation_shielding", "Radiation shielding"),
            FilamentTagDef("high_temperature", "High temperature"),
            FilamentTagDef("high_speed", "High speed"),
            FilamentTagDef("uv_resistant", "UV resistant")
        )
    ),
    FilamentTagCategoryDef(
        id = "electrical",
        titleRes = ToolsR.string.tag_cat_electrical,
        tags = listOf(
            FilamentTagDef("esd_safe", "ESD safe"),
            FilamentTagDef("conductive", "Conductive"),
            FilamentTagDef("emi_shielding", "EMI shielding")
        )
    ),
    FilamentTagCategoryDef(
        id = "chemical",
        titleRes = ToolsR.string.tag_cat_chemical,
        tags = listOf(
            FilamentTagDef("blend", "Blend"),
            FilamentTagDef("water_soluble", "Water soluble"),
            FilamentTagDef("ipa_soluble", "IPA soluble"),
            FilamentTagDef("limonene_soluble", "Limonene soluble"),
            FilamentTagDef("acetone_soluble", "Acetone soluble"),
            FilamentTagDef("low_outgassing", "Low outgassing")
        )
    ),
    FilamentTagCategoryDef(
        id = "visual",
        titleRes = ToolsR.string.tag_cat_visual,
        tags = listOf(
            FilamentTagDef("matte", "Matte"),
            FilamentTagDef("silk", "Silk"),
            FilamentTagDef("translucent", "Translucent"),
            FilamentTagDef("transparent", "Transparent"),
            FilamentTagDef("without_pigments", "Without pigments"),
            FilamentTagDef("iridescent", "Iridescent"),
            FilamentTagDef("pearlescent", "Pearlescent"),
            FilamentTagDef("glitter", "Glitter"),
            FilamentTagDef("glow_in_the_dark", "Glow in the dark"),
            FilamentTagDef("neon", "Neon"),
            FilamentTagDef("illuminescent_color_change", "Illuminescent color change"),
            FilamentTagDef("temperature_color_change", "Temperature color change"),
            FilamentTagDef("gradual_color_change", "Gradual color change"),
            FilamentTagDef("coextruded", "Coextruded")
        )
    ),
    FilamentTagCategoryDef(
        id = "additives_organic",
        titleRes = ToolsR.string.tag_cat_additives_organic,
        tags = listOf(
            FilamentTagDef("contains_organic_material", "Contains organic material"),
            FilamentTagDef("contains_cork", "Contains cork"),
            FilamentTagDef("contains_wax", "Contains wax"),
            FilamentTagDef("contains_wood", "Contains wood"),
            FilamentTagDef("contains_algae", "Contains algae"),
            FilamentTagDef("contains_bamboo", "Contains bamboo"),
            FilamentTagDef("contains_pine", "Contains pine")
        )
    ),
    FilamentTagCategoryDef(
        id = "additives_metal",
        titleRes = ToolsR.string.tag_cat_additives_metal,
        tags = listOf(
            FilamentTagDef("contains_metal", "Contains metal"),
            FilamentTagDef("contains_bronze", "Contains bronze"),
            FilamentTagDef("contains_iron", "Contains iron"),
            FilamentTagDef("contains_steel", "Contains steel"),
            FilamentTagDef("contains_silver", "Contains silver"),
            FilamentTagDef("contains_copper", "Contains copper"),
            FilamentTagDef("contains_aluminium", "Contains aluminium"),
            FilamentTagDef("contains_brass", "Contains brass"),
            FilamentTagDef("contains_tungsten", "Contains tungsten")
        )
    ),
    FilamentTagCategoryDef(
        id = "additives_other",
        titleRes = ToolsR.string.tag_cat_additives_other,
        tags = listOf(
            FilamentTagDef("contains_carbon", "Contains carbon"),
            FilamentTagDef("contains_carbon_fiber", "Contains carbon fiber"),
            FilamentTagDef("contains_carbon_nano_tubes", "Contains carbon nano tubes"),
            FilamentTagDef("contains_graphene", "Contains graphene"),
            FilamentTagDef("contains_glass", "Contains glass"),
            FilamentTagDef("contains_glass_fiber", "Contains glass fiber"),
            FilamentTagDef("contains_kevlar", "Contains Kevlar"),
            FilamentTagDef("contains_ptfe", "Contains PTFE"),
            FilamentTagDef("contains_stone", "Contains stone"),
            FilamentTagDef("contains_magnetite", "Contains magnetite"),
            FilamentTagDef("contains_ceramic", "Contains ceramic"),
            FilamentTagDef("contains_boron_carbide", "Contains boron carbide")
        )
    ),
    FilamentTagCategoryDef(
        id = "imitation",
        titleRes = ToolsR.string.tag_cat_imitation,
        tags = listOf(
            FilamentTagDef("imitates_wood", "Imitates wood"),
            FilamentTagDef("imitates_metal", "Imitates metal"),
            FilamentTagDef("imitates_marble", "Imitates marble"),
            FilamentTagDef("imitates_stone", "Imitates stone")
        )
    ),
    FilamentTagCategoryDef(
        id = "other",
        titleRes = ToolsR.string.tag_cat_other,
        tags = listOf(
            FilamentTagDef("lithophane", "Lithophane"),
            FilamentTagDef("recycled", "Recycled"),
            FilamentTagDef("limited_edition", "Limited edition")
        )
    )
)

internal val openPrintTagCertifications = listOf(
    FilamentCertDef("ul_2818", "UL 2818"),
    FilamentCertDef("ul_94_v0", "UL 94 V0"),
    FilamentCertDef("ul_2904", "UL 2904")
)
