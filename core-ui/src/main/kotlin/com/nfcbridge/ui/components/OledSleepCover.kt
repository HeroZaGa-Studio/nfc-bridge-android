package com.nfcbridge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.NfcColors
import com.nfcbridge.ui.theme.NfcMonoTextStyle
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Full-screen pure #000000 AMOLED sleep cover.
 * Intercepts all accidental surface touches via [pointerInput] so placing an NFC card or setting
 * the phone face-down cannot trigger UI controls, while keeping the NFC antenna 100% active.
 * Waking requires an intentional double-tap on the dim unlock pill (or explicit button click).
 */
@Composable
fun OledSleepCover(
    activePcName: String,
    lastTagUid: String?,
    isFaceDownTriggered: Boolean,
    onWake: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var tapCount by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NfcColors.OledBlack)
            // Swallow every stray touch/swipe on the AMOLED cover so NFC tags don't cause ghost taps
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val up = waitForUpOrCancellation()
                    up?.consume()
                }
            }
            .semantics { contentDescription = "Modo Reposo AMOLED activo con bloqueo táctil" }
            .testTag("oled_sleep_cover"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.size(64.dp),
                shape = CircleShape,
                color = NfcColors.OledSurface,
                border = BorderStroke(1.dp, NfcColors.OledOutline)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Bloqueo táctil",
                        tint = ext.accent.copy(alpha = 0.35f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Bloqueo táctil activo",
                    style = MaterialTheme.typography.titleLarge,
                    color = NfcColors.OledDim.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isFaceDownTriggered) {
                        "Teléfono boca abajo • Antena NFC activa ($activePcName)"
                    } else {
                        "El lector NFC sigue funcionando en segundo plano ($activePcName)"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcColors.OledDim.copy(alpha = 0.45f),
                    textAlign = TextAlign.Center
                )
                if (!lastTagUid.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Último UID: $lastTagUid",
                        style = NfcMonoTextStyle,
                        color = ext.ledGreen.copy(alpha = 0.4f)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Surface(
                onClick = {
                    val now = System.currentTimeMillis()
                    if (now - lastTapTimeMs <= 700L) {
                        tapCount = 0
                        onWake()
                    } else {
                        tapCount = 1
                        lastTapTimeMs = now
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("oled_wake_button"),
                shape = CircleShape,
                color = NfcColors.OledSurface,
                border = BorderStroke(1.dp, NfcColors.OledOutline)
            ) {
                Text(
                    text = if (tapCount == 1) "Toca de nuevo para desbloquear" else "Doble toque para desbloquear",
                    style = MaterialTheme.typography.labelMedium,
                    color = NfcColors.OledDim.copy(alpha = 0.65f),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                )
            }
        }
    }
}
