package com.nfcbridge.bridge.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.DismissKeyboardOnSheetHide
import com.nfcbridge.ui.components.LedState
import com.nfcbridge.ui.components.NfcModalBottomSheet
import com.nfcbridge.ui.components.guardSheetLazyScroll
import com.nfcbridge.ui.components.OsLogoIcon
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import kotlin.math.roundToInt

/**
 * BottomSheet con la lista de computadoras guardadas.
 * En modo normal permite seleccionar PC o agregar una nueva.
 * Al mantener presionado cualquier dispositivo entra en modo edición (renombrar/eliminar)
 * y el botón de cabecera pasa a "X" para salir del modo edición.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ComputersBottomSheet(
    profiles: List<PcProfile>,
    activeProfileId: String?,
    onSelectProfile: (String) -> Unit,
    onRenameProfile: (String, String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onAddPcClick: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val parentConfig = LocalConfiguration.current
    val parentContext = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var isEditMode by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<PcProfile?>(null) }
    var editNameDraft by remember { mutableStateOf("") }

    val canEditAny = profiles.any {
        it.id != com.nfcbridge.bridge.model.PcProfileRepository.EPHEMERAL_USB_PROFILE_ID &&
            it.transportType != TransportType.USB
    }

    LaunchedEffect(profiles.isEmpty(), canEditAny) {
        if (profiles.isEmpty() || !canEditAny) {
            isEditMode = false
            editingProfile = null
        }
    }

    NfcModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = modifier.statusBarsPadding()
    ) {
        CompositionLocalProvider(
            LocalConfiguration provides parentConfig,
            LocalContext provides parentContext
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Cabecera: Título "Mis computadoras" + Botón morphing "Agregar PC" <-> "X" (120Hz GPU/Draw-only)
                val morphProgressState = animateFloatAsState(
                    targetValue = if (isEditMode) 1f else 0f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    label = "ComputersHeaderMorph"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.computers_sheet_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )

                    MorphingAddOrExitButton(
                        isEditMode = isEditMode,
                        morphProgress = morphProgressState,
                        onClick = {
                            if (isEditMode) {
                                isEditMode = false
                            } else {
                                onAddPcClick()
                            }
                        }
                    )
                }

                // Lista de computadoras guardadas
                if (profiles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.computers_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = NfcTheme.colors.textMuted
                            )
                            Text(
                                text = stringResource(R.string.computers_empty_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = NfcTheme.colors.textMuted
                            )
                        }
                    }
                } else {
                    val computersListState = rememberLazyListState()
                    LazyColumn(
                        state = computersListState,
                        modifier = Modifier.guardSheetLazyScroll(computersListState),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = profiles,
                            key = { it.id },
                            contentType = { "pc_profile_item" }
                        ) { pc ->
                            val isEphemeralUsb =
                                pc.id == com.nfcbridge.bridge.model.PcProfileRepository.EPHEMERAL_USB_PROFILE_ID ||
                                    pc.transportType == TransportType.USB
                            val isSelected = pc.id == activeProfileId
                            val ledColor = when (pc.status) {
                                LedState.CONNECTED -> LedGreen
                                LedState.PAUSED -> AmberPause
                                LedState.DISCONNECTED -> RedDisconnect
                            }
                            val transportIcon = when (pc.transportType) {
                                TransportType.USB -> Icons.Default.Usb
                                TransportType.BLUETOOTH -> Icons.Default.Bluetooth
                                TransportType.WIFI_DIRECT -> Icons.Default.WifiTethering
                                TransportType.RELAY -> Icons.Default.Link
                                TransportType.TCP -> Icons.Default.Wifi
                            }
                            val transportContentDesc = when (pc.transportType) {
                                TransportType.USB -> stringResource(R.string.transport_desc_usb)
                                TransportType.BLUETOOTH -> stringResource(R.string.transport_desc_bluetooth)
                                TransportType.WIFI_DIRECT -> stringResource(R.string.transport_desc_wifi_direct)
                                TransportType.RELAY -> stringResource(R.string.transport_desc_relay)
                                TransportType.TCP -> stringResource(R.string.transport_wifi)
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (!isEditMode) {
                                                onSelectProfile(pc.id)
                                            }
                                        },
                                        onLongClick = {
                                            if (!isEditMode && canEditAny) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                isEditMode = true
                                            }
                                        }
                                    ),
                                color = NfcTheme.colors.surfaceCard,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) NfcTheme.colors.accentOutline else NfcTheme.colors.outlineGhost
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        // Icono SO
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(NfcTheme.colors.surfaceElevated, RoundedCornerShape(8.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            OsLogoIcon(
                                                osName = pc.osType.name,
                                                tint = if (isSelected) NfcTheme.colors.accentContent else NfcTheme.colors.textMuted,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = pc.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = NfcTheme.colors.textPrimary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                // Punto LED de estado junto al nombre
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .background(ledColor, CircleShape)
                                                )
                                            }

                                            // ID + píldora de acento con el icono del tipo de vinculación
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = if (isEphemeralUsb) {
                                                        stringResource(R.string.pairing_usb_cable)
                                                    } else {
                                                        "ID: ${pc.id}"
                                                    },
                                                    style = MonoSmall,
                                                    color = NfcTheme.colors.textMuted
                                                )

                                                Surface(
                                                    color = NfcTheme.colors.accentSoft,
                                                    shape = RoundedCornerShape(9999.dp),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        NfcTheme.colors.accentOutline.copy(alpha = 0.6f)
                                                    )
                                                ) {
                                                    Box(
                                                        modifier = Modifier.padding(
                                                            horizontal = 8.dp,
                                                            vertical = 3.dp
                                                        ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = transportIcon,
                                                            contentDescription = transportContentDesc,
                                                            tint = NfcTheme.colors.accentContent,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Acciones derechas: en modo edición -> editar + borrar (sin check);
                                    // en modo normal -> solo check si está seleccionada.
                                    if (isEditMode && !isEphemeralUsb) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    editingProfile = pc
                                                    editNameDraft = pc.name
                                                },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = stringResource(R.string.computers_edit_pc),
                                                    tint = NfcTheme.colors.accentContent,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }

                                            IconButton(
                                                onClick = { onDeleteProfile(pc.id) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = stringResource(R.string.computers_delete_pc),
                                                    tint = RedDisconnect,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    } else if (isSelected) {
                                        val checkOutlineColor = NfcTheme.colors.accentOutline
                                        val lowSurfaceContrast = NfcTheme.colors.hasLowSurfaceContrast
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .background(NfcTheme.colors.accent, CircleShape)
                                                .then(
                                                    if (lowSurfaceContrast) {
                                                        Modifier.drawBehind {
                                                            drawCircle(
                                                                color = checkOutlineColor,
                                                                style = Stroke(width = 1.dp.toPx())
                                                            )
                                                        }
                                                    } else Modifier
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = NfcTheme.colors.onAccent,
                                                modifier = Modifier.size(16.dp)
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

    val targetForRename = editingProfile
    if (targetForRename != null) {
        val renameSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        DismissKeyboardOnSheetHide(renameSheetState)
        NfcModalBottomSheet(
            onDismissRequest = { editingProfile = null },
            sheetState = renameSheetState,
            containerColor = NfcTheme.colors.surfaceCard,
            modifier = Modifier.statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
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
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = NfcTheme.colors.accentContent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.computers_rename_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NfcTheme.colors.textPrimary
                    )
                }

                OutlinedTextField(
                    value = editNameDraft,
                    onValueChange = { editNameDraft = it },
                    label = { Text(stringResource(R.string.computers_rename_label)) },
                    singleLine = true,
                    shape = NfcTheme.inputShape,
                    modifier = Modifier.fillMaxWidth(),
                    colors = NfcTheme.outlinedTextFieldColors()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { editingProfile = null },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(text = stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            val trimmed = editNameDraft.trim()
                            if (trimmed.isNotEmpty()) {
                                onRenameProfile(targetForRename.id, trimmed)
                            }
                            editingProfile = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = NfcTheme.filledButtonBorder(),
                        colors = NfcTheme.filledButtonColors()
                    ) {
                        Text(
                            text = stringResource(R.string.action_save),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Botón morphing de alta eficiencia (cero recomposición por fotograma) que transforma
 * suavemente la píldora "+ Agregar PC" en un botón circular "×" para salir del modo edición.
 */
@Composable
private fun MorphingAddOrExitButton(
    isEditMode: Boolean,
    morphProgress: State<Float>,
    onClick: () -> Unit
) {
    val addLabel = stringResource(R.string.computers_add_pc)
    val exitDesc = stringResource(R.string.computers_exit_edit_mode)
    val labelStyle = MaterialTheme.typography.labelMedium
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val labelWidthPx = remember(addLabel, labelStyle) {
        textMeasurer.measure(addLabel, style = labelStyle).size.width
    }
    val pillHeightPx = with(density) { 40.dp.roundToPx() }
    val expandedWidthPx = with(density) {
        (16.dp.toPx() + 17.dp.toPx() + 5.dp.toPx() + labelWidthPx + 16.dp.toPx()).roundToInt()
    }

    val accentColor = NfcTheme.colors.accent
    val accentOutlineColor = if (NfcTheme.colors.hasLowSurfaceContrast) NfcTheme.colors.accentOutline else accentColor
    val onAccentColor = NfcTheme.colors.onAccent
    val elevatedColor = NfcTheme.colors.surfaceElevated
    val textPrimaryColor = NfcTheme.colors.textPrimary
    val outlineColor = NfcTheme.colors.outlineGhost
    val addPainter = rememberVectorPainter(Icons.Default.Add)

    Box(
        modifier = Modifier
            .height(40.dp)
            .semantics {
                contentDescription = if (isEditMode) exitDesc else addLabel
            }
            .layout { measurable, constraints ->
                val p = morphProgress.value
                val w = lerp(expandedWidthPx, pillHeightPx, p)
                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = w,
                        maxWidth = w,
                        minHeight = pillHeightPx,
                        maxHeight = pillHeightPx
                    )
                )
                layout(w, pillHeightPx) {
                    placeable.placeRelative(0, 0)
                }
            }
            .clip(CircleShape)
            .drawBehind {
                val p = morphProgress.value
                val bg = lerp(accentColor, elevatedColor, p)
                val brd = lerp(accentOutlineColor, outlineColor, p)
                val radius = size.height / 2f
                drawRoundRect(
                    color = bg,
                    cornerRadius = CornerRadius(radius, radius)
                )
                drawRoundRect(
                    color = brd,
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Canvas(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(20.dp)
                .graphicsLayer {
                    val p = morphProgress.value
                    val startX = 14.5.dp.toPx()
                    val endX = 10.dp.toPx()
                    translationX = startX + (endX - startX) * p
                    rotationZ = 135f * p
                    val scale = 0.85f + 0.15f * p
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            val iconColor = lerp(onAccentColor, textPrimaryColor, morphProgress.value)
            with(addPainter) {
                draw(
                    size = size,
                    colorFilter = ColorFilter.tint(iconColor)
                )
            }
        }

        Text(
            text = addLabel,
            style = labelStyle,
            color = onAccentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .graphicsLayer {
                    val p = morphProgress.value
                    translationX = (16.dp + 17.dp + 5.dp).toPx() - 8.dp.toPx() * p
                    alpha = (1f - p * 2.5f).coerceIn(0f, 1f)
                }
        )
    }
}
