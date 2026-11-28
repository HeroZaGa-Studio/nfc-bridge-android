package com.nfcbridge.tools.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.ErrorOutline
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nfcbridge.tools.ToolsController
import com.nfcbridge.tools.ToolsOperationMode
import com.nfcbridge.tools.model.NdefRecordCategory
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.model.WriteOperationResult
import com.nfcbridge.ui.components.NfcRadarSignal
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import kotlinx.coroutines.delay

data class RecordFieldDef(
    val key: String,
    val label: String,
    val placeholder: String = "",
    val singleLine: Boolean = true,
    val defaultValue: String = "",
    val options: List<String> = emptyList()
)

data class RecordTypeMeta(
    val type: NdefRecordType,
    val category: NdefRecordCategory,
    val title: String,
    val icon: ImageVector,
    val fields: List<RecordFieldDef>
)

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
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        color = if (accentBadge) NfcTheme.colors.accent else NfcTheme.colors.surfaceElevated,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (accentBadge) NfcTheme.colors.onAccent else NfcTheme.colors.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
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
    isNfcEnabled: Boolean = true
) {
    val activeMode by controller.activeOperation.collectAsState()
    val opResult by controller.lastOperationResult.collectAsState()
    val isBusy by controller.isBusy.collectAsState()
    val cloneTemplate by controller.cloneTemplateRecords.collectAsState()
    val cloneCount by controller.cloneCount.collectAsState()
    val csvQueue by controller.csvQueue.collectAsState()
    val csvCursor by controller.csvCursorIndex.collectAsState()
    val isSyncEnabled by controller.isSyncModeEnabled.collectAsState()
    val isBridgePaused by controller.isBridgePaused.collectAsState()
    val pendingIoClass by controller.pendingRawIoClass.collectAsState()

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
            if (lastArmedMode != ToolsOperationMode.RAW_COMMAND && opResult != null) {
                completionResult = opResult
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

    val dismissAction: () -> Unit = {
        completionResult = null
        controller.resetCloneTemplate()
        controller.setOperationMode(ToolsOperationMode.INSPECT)
    }

    val syncBlocksLocal = isSyncEnabled && !isBridgePaused
    val displayDone = completionResult

    val modalTitle = when {
        displayDone != null -> if (displayDone.success) "Operación completada" else "Operación con aviso"
        activeMode == ToolsOperationMode.WRITE_NDEF -> "Acerca la etiqueta NFC"
        activeMode == ToolsOperationMode.WRITE_TASKS_TAG -> "Grabar tareas"
        activeMode == ToolsOperationMode.WRITE_CSV_BATCH -> "Lote CSV (${(csvCursor + 1).coerceAtMost(csvQueue.size)}/${csvQueue.size})"
        activeMode == ToolsOperationMode.CLONE_ONCE -> if (cloneTemplate.isEmpty()) "Copiar etiqueta (Paso 1/2)" else "Copiar etiqueta (Paso 2/2)"
        activeMode == ToolsOperationMode.CLONE_LOOP -> if (cloneTemplate.isEmpty()) "Copiar en bucle (Paso 1/2)" else "Copiando etiquetas ($cloneCount)"
        activeMode == ToolsOperationMode.WIPE -> "Borrar etiqueta"
        activeMode == ToolsOperationMode.FORMAT -> "Formatear memoria"
        activeMode == ToolsOperationMode.LOCK -> "Bloquear etiqueta"
        activeMode == ToolsOperationMode.SET_PASSWORD -> "Establecer contraseña"
        activeMode == ToolsOperationMode.REMOVE_PASSWORD -> "Eliminar contraseña"
        activeMode == ToolsOperationMode.DUMP_READ -> "Leer memoria"
        activeMode == ToolsOperationMode.DUMP_WRITE -> "Escribir Dump (.bin)"
        activeMode == ToolsOperationMode.RAW_COMMAND -> "Enviar comando NFC"
        else -> "Acerca la etiqueta NFC"
    }

    val modalSubtitle = when {
        displayDone != null -> displayDone.message
        !isNfcEnabled -> "El sensor NFC está desactivado. Enciende el NFC en tu teléfono para continuar."
        syncBlocksLocal -> "Apaga o pausa Sync arriba para liberar la antena NFC."
        isBusy -> "Procesando etiqueta NFC..."
        activeMode == ToolsOperationMode.WRITE_NDEF -> "Mantén la etiqueta pegada a la antena hasta completar la grabación."
        activeMode == ToolsOperationMode.WRITE_TASKS_TAG -> "Acerca la etiqueta NFC para grabar el disparador de tareas."
        activeMode == ToolsOperationMode.WRITE_CSV_BATCH -> "Acerca la siguiente etiqueta para grabar el registro del lote."
        activeMode == ToolsOperationMode.CLONE_ONCE && cloneTemplate.isEmpty() -> "Acerca primero la etiqueta ORIGEN para leer su contenido."
        activeMode == ToolsOperationMode.CLONE_ONCE -> "Origen leído (${cloneTemplate.size} reg.). Ahora acerca la etiqueta DESTINO."
        activeMode == ToolsOperationMode.CLONE_LOOP && cloneTemplate.isEmpty() -> "Acerca primero la etiqueta ORIGEN que quieres replicar."
        activeMode == ToolsOperationMode.CLONE_LOOP -> "Acerca cada etiqueta destino en secuencia (copiadas: $cloneCount)."
        activeMode == ToolsOperationMode.WIPE -> "Acerca la etiqueta para borrar su contenido NDEF."
        activeMode == ToolsOperationMode.FORMAT -> "Acerca la etiqueta para restablecer su formato NDEF de fábrica."
        activeMode == ToolsOperationMode.LOCK -> "Acerca la etiqueta para bloquearla permanentemente (solo lectura)."
        activeMode == ToolsOperationMode.SET_PASSWORD -> "Acerca la etiqueta NTAG21x para aplicar la protección por contraseña."
        activeMode == ToolsOperationMode.REMOVE_PASSWORD -> "Acerca la etiqueta protegida para quitar la contraseña."
        activeMode == ToolsOperationMode.DUMP_READ -> "Acerca la etiqueta para leer su mapa de memoria página a página."
        activeMode == ToolsOperationMode.DUMP_WRITE -> "Acerca la etiqueta destino compatible para escribir el binario."
        activeMode == ToolsOperationMode.RAW_COMMAND -> "Acerca una etiqueta ${pendingIoClass.label} para transmitir el comando."
        else -> "Acerca la etiqueta NFC al teléfono."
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
                            isActive = isNfcEnabled && !syncBlocksLocal,
                            isPaused = isNfcEnabled && syncBlocksLocal,
                            statusText = "",
                            subtitleText = "",
                            isNfcEnabled = isNfcEnabled,
                            isTagPresent = isNfcEnabled && !syncBlocksLocal && isBusy,
                            baseSize = 84.dp,
                            showLabels = false
                        )
                    }
                }

                Text(
                    text = modalSubtitle,
                    color = when {
                        displayDone != null -> if (displayDone.success) LedGreen else RedDisconnect
                        !isNfcEnabled -> RedDisconnect
                        syncBlocksLocal -> AmberPause
                        else -> NfcTheme.colors.textMuted
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )

                val stepNotice = opResult
                if (displayDone == null && stepNotice != null && isNfcEnabled && !syncBlocksLocal) {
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
                    text = if (displayDone != null || (activeMode == ToolsOperationMode.CLONE_LOOP && cloneCount > 0)) "Cerrar" else "Cancelar",
                    color = NfcTheme.colors.accent
                )
            }
        }
    )
}

@Composable
fun AnimatedToolsOperationBanner(
    activeMode: ToolsOperationMode,
    result: WriteOperationResult?,
    armedMessage: String?,
    onCancelMode: () -> Unit,
    onDismissResult: () -> Unit,
    bottomSpacing: androidx.compose.ui.unit.Dp = 12.dp
) {
    val visible = (armedMessage != null && activeMode != ToolsOperationMode.INSPECT) || result != null
    var lastMode by remember { mutableStateOf(activeMode) }
    var lastResult by remember { mutableStateOf(result) }
    var lastArmedMessage by remember { mutableStateOf(armedMessage) }

    if (visible) {
        lastMode = activeMode
        lastResult = result
        lastArmedMessage = armedMessage
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + expandVertically(tween(240)),
        exit = fadeOut(tween(180)) + shrinkVertically(tween(220))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ToolsOperationBanner(
                activeMode = lastMode,
                result = lastResult,
                armedMessage = lastArmedMessage,
                onCancelMode = onCancelMode,
                onDismissResult = onDismissResult
            )
            if (bottomSpacing > 0.dp) {
                Spacer(modifier = Modifier.height(bottomSpacing))
            }
        }
    }
}

@Composable
fun ToolsOperationBanner(
    activeMode: ToolsOperationMode,
    result: WriteOperationResult?,
    armedMessage: String?,
    onCancelMode: () -> Unit,
    onDismissResult: () -> Unit
) {
    if (armedMessage != null && activeMode != ToolsOperationMode.INSPECT) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = NfcTheme.colors.accentSoft,
            border = BorderStroke(1.dp, NfcTheme.colors.accent.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(AmberPause, CircleShape)
                    )
                    Text(
                        text = armedMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = NfcTheme.colors.textPrimary
                    )
                }
                Text(
                    text = "Cancelar",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = NfcTheme.colors.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancelMode)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    } else if (result != null) {
        val ok = result.success
        val col = if (ok) LedGreen else RedDisconnect
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = col.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, col.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = col,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = result.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = NfcTheme.colors.textPrimary
                    )
                }
                Text(
                    text = "OK",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = col,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismissResult)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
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
}

fun editableRecordCatalog(): List<RecordTypeMeta> = listOf(
    // Básicos y Web
    RecordTypeMeta(
        type = NdefRecordType.TEXT,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Texto",
        icon = Icons.Default.TextFields,
        fields = listOf(
            RecordFieldDef("lang", "Idioma (ISO)", "es", defaultValue = "es"),
            RecordFieldDef("text", "Contenido de texto", "Hola mundo", singleLine = false)
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.URI,
        category = NdefRecordCategory.BASICS_WEB,
        title = "URL / URI",
        icon = Icons.Default.Link,
        fields = listOf(RecordFieldDef("url", "URL o URI", "https://ejemplo.com"))
    ),
    RecordTypeMeta(
        type = NdefRecordType.CUSTOM_URI,
        category = NdefRecordCategory.BASICS_WEB,
        title = "URL personalizada",
        icon = Icons.Default.Public,
        fields = listOf(RecordFieldDef("url", "Esquema o enlace", "myapp://open/item"))
    ),
    RecordTypeMeta(
        type = NdefRecordType.MULTI_LINK,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Enlace múltiple",
        icon = Icons.Default.Share,
        fields = listOf(RecordFieldDef("url", "Enlace hub (Unit.Link / Linktree)", "https://linktr.ee/usuario"))
    ),
    RecordTypeMeta(
        type = NdefRecordType.SEARCH,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Búsqueda",
        icon = Icons.Default.Search,
        fields = listOf(
            RecordFieldDef("engine", "Buscador", "https://... o selecciona con el icono", defaultValue = ""),
            RecordFieldDef("query", "Término de búsqueda", "NFC Bridge")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.PAYMENT_LINK,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Enlace de pago",
        icon = Icons.Default.Payment,
        fields = listOf(
            RecordFieldDef(
                key = "provider",
                label = "Proveedor",
                defaultValue = "PayPal",
                options = paymentProviderOptions
            ),
            RecordFieldDef("recipient", "Destinatario", "usuario / correo / dirección"),
            RecordFieldDef("amount", "Monto", "0.00"),
            RecordFieldDef("currency", "Moneda", "USD")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.SOCIAL,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Redes sociales",
        icon = Icons.Default.Groups,
        fields = listOf(
            RecordFieldDef("network", "Red", "https://...", defaultValue = ""),
            RecordFieldDef("handle", "Usuario", "@usuario")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.VIDEO,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Video",
        icon = Icons.Default.Videocam,
        fields = listOf(RecordFieldDef("url", "Enlace del video", "https://youtu.be/..."))
    ),
    RecordTypeMeta(
        type = NdefRecordType.FILE_LINK,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Archivo",
        icon = Icons.Default.FolderOpen,
        fields = listOf(RecordFieldDef("url", "Ruta / URI del archivo", "https://.../documento.pdf"))
    ),
    RecordTypeMeta(
        type = NdefRecordType.APPLICATION,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Aplicación (AAR)",
        icon = Icons.Default.Apps,
        fields = listOf(RecordFieldDef("package", "Package ID Android", "com.nfcbridge.lite"))
    ),

    // Comunicación
    RecordTypeMeta(
        type = NdefRecordType.EMAIL,
        category = NdefRecordCategory.COMMUNICATION,
        title = "E-mail",
        icon = Icons.Default.AlternateEmail,
        fields = listOf(
            RecordFieldDef("to", "Destinatario", "correo@dominio.com"),
            RecordFieldDef("subject", "Asunto", "Contacto NFC"),
            RecordFieldDef("body", "Mensaje", "", singleLine = false)
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.VCARD,
        category = NdefRecordCategory.COMMUNICATION,
        title = "Contacto (vCard)",
        icon = Icons.Default.Contacts,
        fields = listOf(
            RecordFieldDef("name", "Nombre completo", "Ana Pérez"),
            RecordFieldDef("org", "Empresa / Organización", ""),
            RecordFieldDef("phone", "Teléfono", "+51 999 000 111"),
            RecordFieldDef("email", "Correo", "ana@ejemplo.com"),
            RecordFieldDef("address", "Dirección", ""),
            RecordFieldDef("website", "Web", "")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.PHONE,
        category = NdefRecordCategory.COMMUNICATION,
        title = "Número de teléfono",
        icon = Icons.Default.Phone,
        fields = listOf(RecordFieldDef("phone", "Teléfono", "+51999000111"))
    ),
    RecordTypeMeta(
        type = NdefRecordType.SMS,
        category = NdefRecordCategory.COMMUNICATION,
        title = "SMS",
        icon = Icons.Default.Sms,
        fields = listOf(
            RecordFieldDef("phone", "Teléfono", "+51999000111"),
            RecordFieldDef("message", "Mensaje", "Hola desde NFC", singleLine = false)
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.EMERGENCY,
        category = NdefRecordCategory.COMMUNICATION,
        title = "Información de emergencia",
        icon = Icons.Default.MedicalServices,
        fields = listOf(
            RecordFieldDef(
                key = "lang",
                label = "Idioma",
                defaultValue = "Inglés (recomendado)",
                options = emergencyLanguageOptions
            ),
            RecordFieldDef("name", "Nombre completo", ""),
            RecordFieldDef("birthDate", "Fecha de nacimiento", "dd/mm/aaaa"),
            RecordFieldDef("address", "Dirección", ""),
            RecordFieldDef("allergies", "Alergias, medicamentos o condiciones especiales", "", singleLine = false),
            RecordFieldDef(
                key = "bloodType",
                label = "Grupo sanguíneo",
                defaultValue = "Desconocido",
                options = emergencyBloodTypeOptions
            ),
            RecordFieldDef(
                key = "organDonor",
                label = "Donante de órganos",
                defaultValue = "No especificado",
                options = emergencyOrganDonorOptions
            ),
            RecordFieldDef("notes", "Informaciones adicionales", "", singleLine = false),
            RecordFieldDef("contactName", "Nombre", ""),
            RecordFieldDef("contactPhone", "Tel", "")
        )
    ),

    // Geolocalización
    RecordTypeMeta(
        type = NdefRecordType.LOCATION,
        category = NdefRecordCategory.GEOLOCATION,
        title = "Ubicación",
        icon = Icons.Default.LocationOn,
        fields = listOf(
            RecordFieldDef("lat", "Latitud", "-12.0464"),
            RecordFieldDef("lon", "Longitud", "-77.0428")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.CUSTOM_LOCATION,
        category = NdefRecordCategory.GEOLOCATION,
        title = "Localización personalizada",
        icon = NfcRecordSymbolIcons.GlobeLocationPin,
        fields = listOf(
            RecordFieldDef("label", "Nombre de la ubicación", ""),
            RecordFieldDef("lat", "Latitud", "-12.0464"),
            RecordFieldDef("lon", "Longitud", "-77.0428")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.ADDRESS,
        category = NdefRecordCategory.GEOLOCATION,
        title = "Dirección",
        icon = NfcRecordSymbolIcons.MapPinHeart,
        fields = listOf(RecordFieldDef("address", "Dirección postal", "Av. Principal 123, Lima"))
    ),
    RecordTypeMeta(
        type = NdefRecordType.DESTINATION_ADDRESS,
        category = NdefRecordCategory.GEOLOCATION,
        title = "Dirección de destino (Maps)",
        icon = Icons.Default.Directions,
        fields = listOf(RecordFieldDef("address", "Destino o coordenadas", "Aeropuerto Jorge Chávez"))
    ),
    RecordTypeMeta(
        type = NdefRecordType.PROXIMITY_SEARCH,
        category = NdefRecordCategory.GEOLOCATION,
        title = "Búsqueda por proximidad",
        icon = Icons.Default.Map,
        fields = listOf(
            RecordFieldDef("query", "Qué buscar", "Cafetería"),
            RecordFieldDef("lat", "Latitud (opcional)", ""),
            RecordFieldDef("lon", "Longitud (opcional)", "")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.STREET_VIEW,
        category = NdefRecordCategory.GEOLOCATION,
        title = "Street View",
        icon = Icons.Default.Streetview,
        fields = listOf(
            RecordFieldDef("lat", "Latitud", "-12.0464"),
            RecordFieldDef("lon", "Longitud", "-77.0428")
        )
    ),

    // Conectividad y Técnicos
    RecordTypeMeta(
        type = NdefRecordType.BLUETOOTH_OOB,
        category = NdefRecordCategory.CONNECTIVITY_TECH,
        title = "Bluetooth (OOB)",
        icon = Icons.Default.Bluetooth,
        fields = listOf(
            RecordFieldDef("mac", "Dirección MAC", "AA:BB:CC:DD:EE:FF"),
            RecordFieldDef("name", "Nombre del dispositivo", "Altavoz NFC")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.WIFI_WSC,
        category = NdefRecordCategory.CONNECTIVITY_TECH,
        title = "Red Wi-Fi (WSC)",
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
                )
            ),
            RecordFieldDef(
                key = "enc",
                label = "Encriptación",
                defaultValue = "AES/TKIP",
                options = listOf("None", "WEP", "TKIP", "AES", "AES/TKIP")
            ),
            RecordFieldDef("ssid", "SSID", "MiWiFi"),
            RecordFieldDef("password", "Contraseña", "")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.PRINT_3D_FILAMENT,
        category = NdefRecordCategory.CONNECTIVITY_TECH,
        title = "Impresión 3D (Filamento)",
        icon = Icons.Default.ViewInAr,
        fields = listOf(
            RecordFieldDef("brand", "Marca", "Generic"),
            RecordFieldDef("material", "Material", "PLA+"),
            RecordFieldDef("colorHex", "Color Hex", "#3B82F6"),
            RecordFieldDef("nozzleTemp", "Boquilla (°C)", "210"),
            RecordFieldDef("bedTemp", "Cama (°C)", "60")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.MIME_CUSTOM,
        category = NdefRecordCategory.CONNECTIVITY_TECH,
        title = "Datos MIME personalizados",
        icon = Icons.Default.Description,
        fields = listOf(
            RecordFieldDef("mime", "Tipo MIME", "application/json", defaultValue = "text/plain"),
            RecordFieldDef("data", "Contenido", "", singleLine = false)
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.EXTERNAL_TYPE,
        category = NdefRecordCategory.CONNECTIVITY_TECH,
        title = "Tipo externo (TNF 4)",
        icon = Icons.Default.Code,
        fields = listOf(
            RecordFieldDef("domainType", "Dominio:tipo", "nfcbridge.com:tag", defaultValue = "nfcbridge.com:tag"),
            RecordFieldDef("data", "Payload", "", singleLine = false)
        )
    )
)

fun metaForRecordType(type: NdefRecordType): RecordTypeMeta =
    editableRecordCatalog().firstOrNull { it.type == type } ?: editableRecordCatalog().first()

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
        NdefRecordType.PRINT_3D_FILAMENT -> "${f["material"].orEmpty()} • ${f["brand"].orEmpty()}"
        NdefRecordType.MIME_CUSTOM -> "${f["mime"].orEmpty()}: ${f["data"].orEmpty().take(40)}"
        NdefRecordType.EXTERNAL_TYPE -> "${f["domainType"].orEmpty()}: ${f["data"].orEmpty().take(40)}"
        else -> spec.rawPayloadHex.take(32)
    }.ifBlank { metaForRecordType(spec.type).title }
}
