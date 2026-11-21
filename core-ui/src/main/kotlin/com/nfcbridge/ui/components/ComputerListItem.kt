package com.nfcbridge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Paired PC item card used in "Mis computadoras" screen with status LED,
 * monospace UUID, endpoint IP:port, active border highlight, and unlink confirmation.
 */
@Composable
fun ComputerListItem(
    name: String,
    uuid: String,
    endpointSummary: String,
    isActive: Boolean,
    ledState: LinkLedState,
    onSelect: () -> Unit,
    onUnlink: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors
    var showUnlinkConfirm by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .testTag("computer_item_$uuid"),
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) ext.accentSoft.copy(alpha = 0.45f) else ext.surfaceCard,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) ext.accentBorder else ext.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ext.surfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    WindowsLogoIcon(
                        tint = if (isActive) ext.accent else MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isActive) {
                            StatusLedDot(state = ledState, size = 8.dp)
                        }
                    }
                    Text(
                        text = "ID: $uuid",
                        style = NfcMonoTextStyle,
                        color = ext.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = endpointSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = { showUnlinkConfirm = true },
                modifier = Modifier.testTag("unlink_computer_$uuid")
            ) {
                Icon(
                    imageVector = Icons.Rounded.LinkOff,
                    contentDescription = "Desvincular $name",
                    tint = ext.redDisconnect
                )
            }
        }
    }

    if (showUnlinkConfirm) {
        AlertDialog(
            onDismissRequest = { showUnlinkConfirm = false },
            containerColor = ext.surfaceCard,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Desvincular computadora",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "¿Deseas eliminar \"$name\" ($uuid) de tus dispositivos guardados? Deberás volver a vincularla mediante código QR o IP.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnlinkConfirm = false
                        onUnlink()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.redDisconnectSoft,
                        contentColor = ext.redDisconnect
                    ),
                    border = BorderStroke(1.dp, ext.redDisconnectBorder),
                    modifier = Modifier.testTag("confirm_unlink_button")
                ) {
                    Text("Desvincular")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUnlinkConfirm = false },
                    modifier = Modifier.testTag("cancel_unlink_button")
                ) {
                    Text("Cancelar", color = ext.textMuted)
                }
            }
        )
    }
}
