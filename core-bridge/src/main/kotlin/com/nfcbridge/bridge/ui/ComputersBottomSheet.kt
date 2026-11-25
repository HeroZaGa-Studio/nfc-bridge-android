package com.nfcbridge.bridge.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.LedState
import com.nfcbridge.ui.components.OsLogoIcon
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect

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

    LaunchedEffect(profiles.isEmpty()) {
        if (profiles.isEmpty()) {
            isEditMode = false
            editingProfile = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.canvasDark,
        tonalElevation = 0.dp,
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 16.dp)
    ) {
        CompositionLocalProvider(
            LocalConfiguration provides parentConfig,
            LocalContext provides parentContext
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Cabecera: Título "Mis computadoras" + Botón morphing "Agregar PC" <-> "X" en modo edición
                val headerBtnBg by animateColorAsState(
                    targetValue = if (isEditMode) NfcTheme.colors.surfaceElevated else NfcTheme.colors.accent,
                    animationSpec = tween(260),
                    label = "ComputersHeaderBtnBg"
                )
                val headerBtnFg by animateColorAsState(
                    targetValue = if (isEditMode) NfcTheme.colors.textPrimary else NfcTheme.colors.onAccent,
                    animationSpec = tween(260),
                    label = "ComputersHeaderBtnFg"
                )
                val headerBtnBorder by animateColorAsState(
                    targetValue = if (isEditMode) NfcTheme.colors.outlineGhost else NfcTheme.colors.accent,
                    animationSpec = tween(260),
                    label = "ComputersHeaderBtnBorder"
                )
                val headerIconRotation by animateFloatAsState(
                    targetValue = if (isEditMode) 135f else 0f,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "ComputersHeaderIconRotation"
                )
                val headerIconSize by animateDpAsState(
                    targetValue = if (isEditMode) 20.dp else 17.dp,
                    animationSpec = spring(
                        dampingRatio = 0.8f,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "ComputersHeaderIconSize"
                )
                val headerBtnPad by animateDpAsState(
                    targetValue = if (isEditMode) 10.dp else 16.dp,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "ComputersHeaderBtnPad"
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

                    Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = headerBtnBg,
                        border = BorderStroke(1.dp, headerBtnBorder),
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(9999.dp))
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = 0.78f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                            .clickable {
                                if (isEditMode) {
                                    isEditMode = false
                                } else {
                                    onAddPcClick()
                                }
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .height(40.dp)
                                .padding(horizontal = headerBtnPad)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(
                                    if (isEditMode) R.string.computers_exit_edit_mode else R.string.computers_add_pc
                                ),
                                tint = headerBtnFg,
                                modifier = Modifier
                                    .size(headerIconSize)
                                    .rotate(headerIconRotation)
                            )

                            AnimatedVisibility(
                                visible = !isEditMode,
                                enter = expandHorizontally(
                                    expandFrom = Alignment.Start,
                                    animationSpec = spring(
                                        dampingRatio = 0.8f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) + fadeIn(tween(180)),
                                exit = shrinkHorizontally(
                                    shrinkTowards = Alignment.Start,
                                    animationSpec = spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                ) + fadeOut(tween(130))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.computers_add_pc),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = headerBtnFg,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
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
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(profiles, key = { it.id }) { pc ->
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
                                TransportType.TCP -> Icons.Default.Wifi
                            }
                            val transportContentDesc = when (pc.transportType) {
                                TransportType.USB -> stringResource(R.string.transport_desc_usb)
                                TransportType.BLUETOOTH -> stringResource(R.string.transport_desc_bluetooth)
                                TransportType.WIFI_DIRECT -> stringResource(R.string.transport_desc_wifi_direct)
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
                                            if (!isEditMode) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                isEditMode = true
                                            }
                                        }
                                    ),
                                color = NfcTheme.colors.surfaceCard,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) NfcTheme.colors.accent else NfcTheme.colors.outlineGhost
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
                                                tint = if (isSelected) NfcTheme.colors.accent else NfcTheme.colors.textMuted,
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
                                                    text = "ID: ${pc.id}",
                                                    style = MonoSmall,
                                                    color = NfcTheme.colors.textMuted
                                                )

                                                Surface(
                                                    color = NfcTheme.colors.accent.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(9999.dp),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        NfcTheme.colors.accent.copy(alpha = 0.45f)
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
                                                            tint = NfcTheme.colors.accent,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Acciones derechas: en modo edición -> editar + borrar (sin check);
                                    // en modo normal -> solo check si está seleccionada.
                                    if (isEditMode) {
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
                                                    tint = NfcTheme.colors.accent,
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
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .background(NfcTheme.colors.accent, CircleShape),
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
        AlertDialog(
            onDismissRequest = { editingProfile = null },
            containerColor = NfcTheme.colors.surfaceCard,
            title = {
                Text(
                    text = stringResource(R.string.computers_rename_title),
                    color = NfcTheme.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                OutlinedTextField(
                    value = editNameDraft,
                    onValueChange = { editNameDraft = it },
                    label = { Text(stringResource(R.string.computers_rename_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NfcTheme.colors.accent,
                        unfocusedBorderColor = NfcTheme.colors.outlineGhost,
                        focusedLabelColor = NfcTheme.colors.accent,
                        unfocusedLabelColor = NfcTheme.colors.textMuted,
                        focusedTextColor = NfcTheme.colors.textPrimary,
                        unfocusedTextColor = NfcTheme.colors.textPrimary
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editNameDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onRenameProfile(targetForRename.id, trimmed)
                        }
                        editingProfile = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.accent,
                        contentColor = NfcTheme.colors.onAccent
                    )
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingProfile = null }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = NfcTheme.colors.textMuted
                    )
                }
            }
        )
    }
}
