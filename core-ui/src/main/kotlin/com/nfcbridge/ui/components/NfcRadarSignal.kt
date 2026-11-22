package com.nfcbridge.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.ElectricBlue
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect
import com.nfcbridge.ui.theme.TextMuted
import com.nfcbridge.ui.theme.TextPrimary

/**
 * Radar central que visualiza la actividad del campo NFC con aros de respiración armónica.
 */
@Composable
fun NfcRadarSignal(
    isActive: Boolean,
    isPaused: Boolean,
    statusText: String,
    subtitleText: String,
    modifier: Modifier = Modifier,
    baseSize: Dp = 140.dp
) {
    val activeColor by animateColorAsState(
        targetValue = when {
            isPaused -> AmberPause
            isActive -> NfcTheme.colors.accent
            else -> RedDisconnect
        },
        label = "RadarColorAnimation"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "RadarPulseTransition")

    val pulseScale1 by if (isActive && !isPaused) {
        infiniteTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "RingPulse1"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1.0f) }
    }

    val pulseScale2 by if (isActive && !isPaused) {
        infiniteTransition.animateFloat(
            initialValue = 1.15f,
            targetValue = 1.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, delayMillis = 400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "RingPulse2"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1.15f) }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(baseSize * 1.5f),
            contentAlignment = Alignment.Center
        ) {
            // Anillo exterior difuso 2
            if (isActive && !isPaused) {
                Box(
                    modifier = Modifier
                        .size(baseSize * pulseScale2)
                        .clip(CircleShape)
                        .border(1.dp, activeColor.copy(alpha = 0.15f), CircleShape)
                )
            }

            // Anillo exterior difuso 1
            if (isActive && !isPaused) {
                Box(
                    modifier = Modifier
                        .size(baseSize * pulseScale1)
                        .clip(CircleShape)
                        .border(1.5.dp, activeColor.copy(alpha = 0.30f), CircleShape)
                )
            }

            // Núcleo central con icono
            Box(
                modifier = Modifier
                    .size(baseSize)
                    .clip(CircleShape)
                    .background(activeColor.copy(alpha = 0.12f))
                    .border(2.dp, activeColor.copy(alpha = 0.60f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Nfc,
                    contentDescription = null,
                    tint = activeColor,
                    modifier = Modifier.size(baseSize * 0.45f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = statusText,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = subtitleText,
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun NfcRadarSignalActivePreview() {
    com.nfcbridge.ui.theme.NfcBridgeTheme {
        NfcRadarSignal(
            isActive = true,
            isPaused = false,
            statusText = "Lector NFC activo",
            subtitleText = "Acerca una etiqueta o pon el celular boca abajo"
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun NfcRadarSignalPausedPreview() {
    com.nfcbridge.ui.theme.NfcBridgeTheme {
        NfcRadarSignal(
            isActive = true,
            isPaused = true,
            statusText = "Lector NFC en pausa",
            subtitleText = "Toca Reanudar para volver a leer etiquetas"
        )
    }
}
