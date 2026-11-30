package com.nfcbridge.bridge.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.BridgeEngine
import com.nfcbridge.bridge.transport.SwitchTransportDirective
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect

@Composable
internal fun UsbWarningAlertDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                color = NfcTheme.colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = message,
                color = NfcTheme.colors.textMuted
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                border = NfcTheme.filledButtonBorder(),
                colors = NfcTheme.filledButtonColors()
            ) {
                Text(stringResource(R.string.action_accept))
            }
        },
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp
    )
}

@Composable
internal fun SwitchTransportConfirmDialog(
    directive: SwitchTransportDirective,
    onRespond: (Boolean) -> Unit
) {
    val targetLabel = when (directive.transport) {
        "bluetooth", "bt" -> stringResource(R.string.transport_desc_bluetooth)
        "relay" -> stringResource(R.string.transport_desc_relay)
        "usb" -> stringResource(R.string.transport_desc_usb)
        "wifi_direct", "wifi-direct" -> stringResource(R.string.transport_desc_wifi_direct)
        else -> stringResource(R.string.transport_wifi)
    }
    AlertDialog(
        onDismissRequest = { onRespond(false) },
        title = {
            Text(
                text = stringResource(R.string.sync_switch_dialog_title),
                color = NfcTheme.colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = stringResource(R.string.sync_switch_dialog_message, directive.pcName, targetLabel),
                color = NfcTheme.colors.textMuted
            )
        },
        confirmButton = {
            Button(
                onClick = { onRespond(true) },
                border = NfcTheme.filledButtonBorder(),
                colors = NfcTheme.filledButtonColors()
            ) {
                Text(stringResource(R.string.sync_switch_dialog_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = { onRespond(false) }) {
                Text(
                    text = stringResource(R.string.sync_switch_dialog_reject),
                    color = NfcTheme.colors.textMuted
                )
            }
        },
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp
    )
}

@Composable
internal fun InvalidPairingAlertDialog(
    notice: BridgeEngine.InvalidPairingNotice,
    onDeleteProfile: (Boolean) -> Unit
) {
    val displayPcName = when (notice.transportType) {
        TransportType.TCP -> "${notice.pcName} (Wi-Fi)"
        TransportType.WIFI_DIRECT -> "${notice.pcName} (Wi-Fi Direct)"
        TransportType.BLUETOOTH -> "${notice.pcName} (Bluetooth)"
        TransportType.RELAY -> "${notice.pcName} (Cloud Relay)"
        TransportType.USB -> "${notice.pcName} (USB)"
        null -> notice.pcName
    }
    AlertDialog(
        onDismissRequest = { onDeleteProfile(false) },
        title = {
            Text(
                text = stringResource(R.string.invalid_pairing_dialog_title),
                color = NfcTheme.colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = stringResource(R.string.invalid_pairing_dialog_message, displayPcName),
                color = NfcTheme.colors.textMuted
            )
        },
        confirmButton = {
            Button(
                onClick = { onDeleteProfile(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = RedDisconnect,
                    contentColor = Color.White
                )
            ) {
                Text(stringResource(R.string.invalid_pairing_dialog_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = { onDeleteProfile(false) }) {
                Text(
                    text = stringResource(R.string.invalid_pairing_dialog_keep),
                    color = NfcTheme.colors.textMuted
                )
            }
        },
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp
    )
}
