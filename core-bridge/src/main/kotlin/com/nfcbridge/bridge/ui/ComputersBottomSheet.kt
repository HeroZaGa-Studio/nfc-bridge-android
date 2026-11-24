package com.nfcbridge.bridge.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.LedState
import com.nfcbridge.ui.components.OsLogoIcon
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect

/**
 * BottomSheet con la lista de computadoras guardadas según el diseño de Google Stitch.
 * Permite seleccionar una PC activa, agregar una nueva vía QR/métodos o eliminar una existente.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComputersBottomSheet(
    profiles: List<PcProfile>,
    activeProfileId: String?,
    onSelectProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onAddPcClick: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val parentConfig = LocalConfiguration.current
    val parentContext = LocalContext.current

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
            // Cabecera: Título "Mis computadoras" + Botón de acento "Agregar PC"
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

                Button(
                    onClick = onAddPcClick,
                    shape = RoundedCornerShape(9999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.accent,
                        contentColor = NfcTheme.colors.onAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.computers_add_pc),
                        style = MaterialTheme.typography.labelMedium
                    )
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

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectProfile(pc.id) },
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

                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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

                                        Text(
                                            text = "ID: ${pc.id}",
                                            style = MonoSmall,
                                            color = NfcTheme.colors.textMuted
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (isSelected) {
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
                                        Spacer(modifier = Modifier.width(4.dp))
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
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
