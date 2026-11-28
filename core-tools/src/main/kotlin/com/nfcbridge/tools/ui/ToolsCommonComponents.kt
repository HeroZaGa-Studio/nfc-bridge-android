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
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Streetview
import androidx.compose.material.icons.filled.TextFields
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
import androidx.compose.ui.graphics.vector.ImageVector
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
    val defaultValue: String = ""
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
            RecordFieldDef("engine", "Buscador (google/duckduckgo/youtube)", "google", defaultValue = "google"),
            RecordFieldDef("query", "Término de búsqueda", "NFC Bridge")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.PAYMENT_LINK,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Enlace de pago",
        icon = Icons.Default.Payment,
        fields = listOf(RecordFieldDef("url", "URL de pago (PayPal / Stripe / etc.)", "https://paypal.me/usuario"))
    ),
    RecordTypeMeta(
        type = NdefRecordType.SOCIAL,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Redes sociales",
        icon = Icons.Default.Share,
        fields = listOf(
            RecordFieldDef("network", "Red (instagram/x/youtube/tiktok/github)", "instagram", defaultValue = "instagram"),
            RecordFieldDef("handle", "Usuario o URL", "@usuario")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.VIDEO,
        category = NdefRecordCategory.BASICS_WEB,
        title = "Video",
        icon = Icons.Default.PlayCircleOutline,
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
            RecordFieldDef("name", "Nombre", ""),
            RecordFieldDef("bloodType", "Grupo sanguíneo", "O+"),
            RecordFieldDef("allergies", "Alergias", "Ninguna"),
            RecordFieldDef("contact", "Contacto ICE", "+51...")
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
            RecordFieldDef("lon", "Longitud", "-77.0428"),
            RecordFieldDef("label", "Etiqueta opcional", "Oficina")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.CUSTOM_LOCATION,
        category = NdefRecordCategory.GEOLOCATION,
        title = "Localización personalizada",
        icon = Icons.Default.Explore,
        fields = listOf(
            RecordFieldDef("lat", "Latitud", "-12.0464"),
            RecordFieldDef("lon", "Longitud", "-77.0428"),
            RecordFieldDef("label", "Nombre del punto", "")
        )
    ),
    RecordTypeMeta(
        type = NdefRecordType.ADDRESS,
        category = NdefRecordCategory.GEOLOCATION,
        title = "Dirección",
        icon = Icons.Default.LocationOn,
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
        icon = Icons.Default.Search,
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
            RecordFieldDef("ssid", "Nombre de red (SSID)", "MiWiFi"),
            RecordFieldDef("auth", "Seguridad (WPA2 / WPA_PSK / OPEN)", "WPA2", defaultValue = "WPA2"),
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
        NdefRecordType.PAYMENT_LINK, NdefRecordType.VIDEO, NdefRecordType.FILE_LINK -> f["url"].orEmpty()
        NdefRecordType.SEARCH -> "${f["engine"].orEmpty()}: ${f["query"].orEmpty()}"
        NdefRecordType.SOCIAL -> "${f["network"].orEmpty()}: ${f["handle"].orEmpty()}"
        NdefRecordType.APPLICATION -> f["package"].orEmpty()
        NdefRecordType.EMAIL -> f["to"].orEmpty()
        NdefRecordType.VCARD -> f["name"].orEmpty().ifBlank { f["phone"].orEmpty() }
        NdefRecordType.PHONE, NdefRecordType.SMS -> f["phone"].orEmpty()
        NdefRecordType.EMERGENCY -> "${f["name"].orEmpty()} (${f["bloodType"].orEmpty()})"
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
