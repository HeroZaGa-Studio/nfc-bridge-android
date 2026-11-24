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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.NfcTheme
import com.nfcbridge.ui.theme.RedDisconnect

/**
 * Radar central que visualiza la actividad del campo NFC con aros de respiración armónica.
 * Diseñado siguiendo estrictamente las maquetas y espaciados de Google Stitch (Imagen 7).
 */
@Composable
fun NfcRadarSignal(
    isActive: Boolean,
    isPaused: Boolean,
    statusText: String,
    subtitleText: String,
    modifier: Modifier = Modifier,
    isNfcEnabled: Boolean = true,
    baseSize: Dp = 140.dp
) {
    val activeColor by animateColorAsState(
        targetValue = when {
            !isNfcEnabled -> RedDisconnect
            isPaused -> AmberPause
            !isActive -> RedDisconnect
            else -> NfcTheme.colors.accent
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
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(baseSize * 1.5f),
            contentAlignment = Alignment.Center
        ) {
            // Anillo exterior difuso 2 (respiración)
            if (isActive && !isPaused) {
                Box(
                    modifier = Modifier
                        .size(baseSize * pulseScale2)
                        .clip(CircleShape)
                        .border(1.dp, activeColor.copy(alpha = 0.15f), CircleShape)
                )
            }

            // Anillo exterior difuso 1 (respiración)
            if (isActive && !isPaused) {
                Box(
                    modifier = Modifier
                        .size(baseSize * pulseScale1)
                        .clip(CircleShape)
                        .border(1.5.dp, activeColor.copy(alpha = 0.30f), CircleShape)
                )
            }

            // Núcleo central con icono rectangular NFC (o nfc_off si está desactivado)
            Box(
                modifier = Modifier
                    .size(baseSize)
                    .clip(CircleShape)
                    .background(activeColor.copy(alpha = 0.12f))
                    .border(2.dp, activeColor.copy(alpha = 0.60f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (!isNfcEnabled) {
                    Icon(
                        painter = painterResource(R.drawable.ic_symbols_nfc_off),
                        contentDescription = null,
                        tint = activeColor,
                        modifier = Modifier.size(baseSize * 0.45f)
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_symbols_nfc),
                        contentDescription = null,
                        tint = activeColor,
                        modifier = Modifier.size(baseSize * 0.45f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Título del estado (Stitch Imagen 7)
        Text(
            text = statusText,
            style = MaterialTheme.typography.headlineSmall,
            color = NfcTheme.colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Descripción con espaciado equilibrado y centrado (Stitch Imagen 7)
        Text(
            text = subtitleText,
            style = MaterialTheme.typography.bodyMedium,
            color = NfcTheme.colors.textMuted,
            textAlign = TextAlign.Center,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}
