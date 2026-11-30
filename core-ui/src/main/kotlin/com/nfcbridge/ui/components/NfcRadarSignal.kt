package com.nfcbridge.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
    baseSize: Dp = 140.dp,
    showLabels: Boolean = true,
    isNfcHardwareAvailable: Boolean = true
) {
    val tagDetectedColor = Color(0xFF10B981) // Verde esmeralda vibrante para tarjeta detectada
    val isNfcReady = isNfcHardwareAvailable && isNfcEnabled

    val activeColor by animateColorAsState(
        targetValue = when {
            !isNfcHardwareAvailable -> NfcTheme.colors.textMuted
            !isNfcEnabled -> RedDisconnect
            isPaused -> AmberPause
            !isActive -> RedDisconnect
            isTagPresent -> tagDetectedColor
            else -> NfcTheme.colors.accentContent
        },
        animationSpec = tween(durationMillis = 300),
        label = "RadarColorAnimation"
    )

    val tagPulseScale = animateFloatAsState(
        targetValue = if (isTagPresent) 1.15f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "TagDetectedPulse"
    )

    val isPulsing = isActive && !isPaused
    val pulseScale1: androidx.compose.runtime.State<Float>
    val pulseScale2: androidx.compose.runtime.State<Float>
    if (isPulsing) {
        val infiniteTransition = rememberInfiniteTransition(label = "RadarPulseTransition")
        pulseScale1 = infiniteTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "RingPulse1"
        )
        pulseScale2 = infiniteTransition.animateFloat(
            initialValue = 1.15f,
            targetValue = 1.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, delayMillis = 400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "RingPulse2"
        )
    } else {
        pulseScale1 = remember { mutableFloatStateOf(1.0f) }
        pulseScale2 = remember { mutableFloatStateOf(1.15f) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(baseSize * 1.5f)
                .drawBehind {
                    val baseRadius = baseSize.toPx() / 2f
                    val color = activeColor
                    val presentBoost = if (isTagPresent) 1.08f else 1.0f
                    val outerBoost = if (isTagPresent) 1.12f else 1.0f

                    if (isPulsing) {
                        // Anillo exterior 2 (dibujado en fase Draw sin recomposición ni re-layout)
                        drawCircle(
                            color = color.copy(alpha = if (isTagPresent) 0.35f else 0.15f),
                            radius = baseRadius * pulseScale2.value * outerBoost,
                            style = Stroke(width = (if (isTagPresent) 2.dp else 1.dp).toPx())
                        )
                        // Anillo exterior 1
                        drawCircle(
                            color = color.copy(alpha = if (isTagPresent) 0.55f else 0.30f),
                            radius = baseRadius * pulseScale1.value * presentBoost,
                            style = Stroke(width = (if (isTagPresent) 2.5.dp else 1.5.dp).toPx())
                        )
                    }

                    // Núcleo central relleno + borde
                    val coreRadius = baseRadius * tagPulseScale.value
                    drawCircle(
                        color = color.copy(alpha = if (isTagPresent) 0.22f else 0.12f),
                        radius = coreRadius
                    )
                    drawCircle(
                        color = color.copy(alpha = if (isTagPresent) 0.90f else 0.60f),
                        radius = coreRadius,
                        style = Stroke(width = (if (isTagPresent) 3.dp else 2.dp).toPx())
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(
                    if (!isNfcReady) R.drawable.ic_symbols_nfc_off else R.drawable.ic_symbols_nfc
                ),
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier
                    .size(baseSize * 0.45f)
                    .graphicsLayer {
                        val s = tagPulseScale.value
                        scaleX = s
                        scaleY = s
                    }
            )
        }

        if (showLabels) {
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
}
