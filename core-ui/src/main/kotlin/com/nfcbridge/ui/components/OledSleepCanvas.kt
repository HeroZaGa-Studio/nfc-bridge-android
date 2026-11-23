package com.nfcbridge.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.NfcBridgeTheme
import com.nfcbridge.ui.theme.OledBlack
import com.nfcbridge.ui.theme.OledDim
import com.nfcbridge.ui.theme.OledOutline
import com.nfcbridge.ui.theme.OledSurface

/**
 * Pantalla de Modo Reposo AMOLED (Negro puro #000000) según el diseño de Google Stitch.
 *
 * Mantiene la antena NFC activa en segundo plano con bloqueo táctil total contra toques accidentales.
 * Se desbloquea manteniendo pulsado el botón inferior de candado, con doble toque o volteando el celular boca arriba.
 */
@Composable
fun OledSleepCanvas(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    pcName: String = "Master PC Race"
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { onDismissRequest() },
                    onLongPress = { onDismissRequest() }
                )
            }
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Arriba: Punto verde + PC conectada
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(Color(0xFF10B981), CircleShape)
                )
                Text(
                    text = "$pcName • NFC Activo",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9E9E9E),
                    fontSize = 13.sp
                )
            }

            // 2. Centro exacto: Contenedor sutil con icono NFC favorito del usuario
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF141414))
                    .border(1.dp, Color(0xFF242424), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Nfc,
                    contentDescription = "Lector NFC en espera",
                    tint = Color(0xFF9E9E9E),
                    modifier = Modifier.size(32.dp)
                )
            }

            // 3. Parte inferior: Botón minimalista con candado + textos de desbloqueo
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF141414))
                        .border(1.dp, Color(0xFF242424), CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = { onDismissRequest() },
                                onTap = { onDismissRequest() }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Mantén pulsado para desbloquear",
                        tint = Color(0xFF9E9E9E),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Mantén pulsado para desbloquear",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFFE0E0E0),
                        fontSize = 15.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                    )
                    Text(
                        text = "o voltea el celular boca arriba",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF757575),
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Preview(name = "OledSleepCanvasPreview", showBackground = true, backgroundColor = 0xFF000000, heightDp = 800)
@Composable
fun OledSleepCanvasPreview() {
    NfcBridgeTheme {
        OledSleepCanvas(
            onDismissRequest = {},
            pcName = "Master PC Race"
        )
    }
}
