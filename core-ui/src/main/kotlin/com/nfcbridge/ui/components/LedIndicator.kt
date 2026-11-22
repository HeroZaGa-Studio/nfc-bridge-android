package com.nfcbridge.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.AmberGlow
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.LedGreenGlow
import com.nfcbridge.ui.theme.RedDisconnect
import com.nfcbridge.ui.theme.RedGlow

enum class LedState {
    CONNECTED,   // Verde
    PAUSED,      // Ámbar
    DISCONNECTED // Rojo
}

/**
 * Indicador LED semafórico con halo reactivo para estado de hardware y enlace.
 */
@Composable
fun LedIndicator(
    state: LedState,
    modifier: Modifier = Modifier,
    size: Dp = 10.dp,
    animated: Boolean = true
) {
    val (coreColor, glowColor) = when (state) {
        LedState.CONNECTED -> LedGreen to LedGreenGlow
        LedState.PAUSED -> AmberPause to AmberGlow
        LedState.DISCONNECTED -> RedDisconnect to RedGlow
    }

    val infiniteTransition = rememberInfiniteTransition(label = "LedGlowTransition")
    val glowScale by if (animated && state == LedState.CONNECTED) {
        infiniteTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "GlowScale"
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1.0f) }
    }

    Box(
        modifier = modifier.size(size * 2),
        contentAlignment = Alignment.Center
    ) {
        // Halo de resplandor difuso (Glow)
        if (state != LedState.DISCONNECTED) {
            Box(
                modifier = Modifier
                    .size(size * glowScale)
                    .clip(CircleShape)
                    .background(glowColor)
            )
        }

        // Núcleo del LED
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(coreColor)
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun LedIndicatorConnectedPreview() {
    com.nfcbridge.ui.theme.NfcBridgeTheme {
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            LedIndicator(state = LedState.CONNECTED, size = 12.dp)
            LedIndicator(state = LedState.PAUSED, size = 12.dp)
            LedIndicator(state = LedState.DISCONNECTED, size = 12.dp)
        }
    }
}
