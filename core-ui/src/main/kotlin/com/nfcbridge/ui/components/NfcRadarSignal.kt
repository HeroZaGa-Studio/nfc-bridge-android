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
import androidx.compose.foundation.layout.heightIn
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
    isTagPresent: Boolean = false,
    baseSize: Dp = 140.dp
) {
    val tagDetectedColor = Color(0xFF10B981) // Verde esmeralda vibrante para tarjeta detectada

    val activeColor by animateColorAsState(
        targetValue = when {
            !isNfcEnabled -> RedDisconnect
            isPaused -> AmberPause
            !isActive -> RedDisconnect
            isTagPresent -> tagDetectedColor
            else -> NfcTheme.colors.accent
        },
        animationSpec = tween(durationMillis = 300),
        label = "RadarColorAnimation"
    )

    val tagPulseScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isTagPresent) 1.15f else 1.0f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessLow
        ),
        label = "TagDetectedPulse"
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
            // Anillo exterior difuso 2 (respiración / pulso de tarjeta)
            if (isActive && !isPaused) {
                Box(
                    modifier = Modifier
                        .size(baseSize * pulseScale2 * (if (isTagPresent) 1.12f else 1.0f))
                        .clip(CircleShape)
                        .border(
                            if (isTagPresent) 2.dp else 1.dp,
                            activeColor.copy(alpha = if (isTagPresent) 0.35f else 0.15f),
                            CircleShape
                        )
                )
            }

            // Anillo exterior difuso 1 (respiración / pulso de tarjeta)
            if (isActive && !isPaused) {
                Box(
                    modifier = Modifier
                        .size(baseSize * pulseScale1 * (if (isTagPresent) 1.08f else 1.0f))
                        .clip(CircleShape)
                        .border(
                            if (isTagPresent) 2.5.dp else 1.5.dp,
                            activeColor.copy(alpha = if (isTagPresent) 0.55f else 0.30f),
                            CircleShape
                        )
                )
            }

            // Núcleo central con icono rectangular NFC (o nfc_off si está desactivado)
            Box(
                modifier = Modifier
                    .size(baseSize * tagPulseScale)
                    .clip(CircleShape)
                    .background(activeColor.copy(alpha = if (isTagPresent) 0.22f else 0.12f))
                    .border(
                        if (isTagPresent) 3.dp else 2.dp,
                        activeColor.copy(alpha = if (isTagPresent) 0.90f else 0.60f),
                        CircleShape
                    ),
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
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .heightIn(min = 42.dp)
        )
    }
}
