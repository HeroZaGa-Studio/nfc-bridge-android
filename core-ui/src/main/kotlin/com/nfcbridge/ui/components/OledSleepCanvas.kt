package com.nfcbridge.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.NfcBridgeTheme
import com.nfcbridge.ui.theme.NfcTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Pantalla de Modo Reposo AMOLED (Negro puro #000000).
 *
 * Mantiene la antena NFC activa con bloqueo táctil contra toques accidentales.
 * La única forma de desbloquear es arrastrar el botón inferior de candado hasta
 * alcanzar el círculo central (que pasa de ícono NFC a ícono de desbloqueo).
 */
@Composable
fun OledSleepCanvas(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    pcName: String = "",
    pureBlackOled: Boolean = false
) {
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val accentColor = NfcTheme.colors.accent

    val dragOffsetY = remember { Animatable(0f) }
    var targetCenterY by remember { mutableFloatStateOf(0f) }
    var handleRestCenterY by remember { mutableFloatStateOf(0f) }

    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var isUnlockCompleted by remember { mutableStateOf(false) }
    var arrivedHapticPlayed by remember { mutableStateOf(false) }
    var revealPureBlackUi by remember { mutableStateOf(false) }

    val maxDragUpPx = remember(targetCenterY, handleRestCenterY) {
        if (targetCenterY > 0f && handleRestCenterY > targetCenterY) {
            targetCenterY - handleRestCenterY
        } else {
            -400f
        }
    }

    val dragProgress = if (maxDragUpPx < -1f) {
        (dragOffsetY.value / maxDragUpPx).coerceIn(0f, 1f)
    } else {
        0f
    }

    val isAtTarget = dragProgress >= 0.88f || isUnlockCompleted
    val isUnlockMode = isPressed || isDragging || isUnlockCompleted

    LaunchedEffect(pureBlackOled, revealPureBlackUi, isUnlockMode) {
        if (pureBlackOled && revealPureBlackUi && !isUnlockMode) {
            delay(3500L)
            revealPureBlackUi = false
        }
    }

    val idleChromeAlpha by animateFloatAsState(
        targetValue = if (!pureBlackOled || isUnlockMode || revealPureBlackUi) 1f else 0f,
        animationSpec = tween(180),
        label = "PureBlackChromeAlpha"
    )

    LaunchedEffect(isAtTarget) {
        if (isAtTarget && !arrivedHapticPlayed) {
            arrivedHapticPlayed = true
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        } else if (!isAtTarget) {
            arrivedHapticPlayed = false
        }
    }

    // 1. Animación al presionar el indicador inferior de desbloqueo
    val handleScale by animateFloatAsState(
        targetValue = when {
            isUnlockCompleted -> 0.85f
            isPressed || isDragging -> 1.14f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "SleepHandleScale"
    )

    val handleBorderColor by animateColorAsState(
        targetValue = if (isPressed || isDragging) Color.White else Color(0xFF2E2E2E),
        animationSpec = tween(150),
        label = "SleepHandleBorder"
    )

    // 2. Animación del círculo central NFC -> Desbloqueo y pulso de llegada
    val completionRipple = remember { Animatable(0f) }
    val targetScale by animateFloatAsState(
        targetValue = when {
            isUnlockCompleted -> 1.24f
            isAtTarget -> 1.18f
            isUnlockMode -> 1.06f + (0.08f * dragProgress)
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "SleepTargetScale"
    )

    val targetBorderColor by animateColorAsState(
        targetValue = when {
            isAtTarget -> accentColor
            isUnlockMode -> Color(0xFF4B5563)
            else -> Color(0xFF242424)
        },
        animationSpec = tween(180),
        label = "SleepTargetBorder"
    )

    val targetIconTint by animateColorAsState(
        targetValue = when {
            isAtTarget -> accentColor
            isUnlockMode -> Color(0xFFE5E7EB)
            else -> Color(0xFF9E9E9E)
        },
        animationSpec = tween(180),
        label = "SleepTargetTint"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(pureBlackOled) {
                if (!pureBlackOled) return@pointerInput
                detectTapGestures {
                    revealPureBlackUi = true
                }
            }
            .displayCutoutPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = idleChromeAlpha },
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
                    text = "$pcName • ${stringResource(R.string.nfc_active_label)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9E9E9E),
                    fontSize = 13.sp
                )
            }

            // 2. Centro exacto: Indicador NFC que se transforma en Desbloqueo al presionar/arrastrar
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.onGloballyPositioned { coords ->
                    targetCenterY = coords.positionInRoot().y + (coords.size.height / 2f)
                }
            ) {
                // Onda expansiva al llegar el candado al objetivo
                if (completionRipple.value > 0f) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .graphicsLayer {
                                val s = 1f + completionRipple.value * 0.9f
                                scaleX = s
                                scaleY = s
                                alpha = (1f - completionRipple.value).coerceIn(0f, 1f)
                            }
                            .border(2.dp, accentColor, CircleShape)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .graphicsLayer {
                            scaleX = targetScale
                            scaleY = targetScale
                        }
                        .clip(CircleShape)
                        .background(Color(0xFF141414))
                        .border(1.5.dp, targetBorderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = isUnlockMode,
                        transitionSpec = {
                            (fadeIn(tween(160)) + scaleIn(initialScale = 0.72f, animationSpec = tween(180)))
                                .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.72f, animationSpec = tween(120)))
                        },
                        label = "NfcToUnlockIcon"
                    ) { unlocking ->
                        Icon(
                            imageVector = if (unlocking) Icons.Default.LockOpen else Icons.Default.Nfc,
                            contentDescription = stringResource(R.string.nfc_reader_ready_hint),
                            tint = targetIconTint,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            // 3. Parte inferior: Botón deslizable limitado exactamente hasta el círculo central
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(bottom = 16.dp)
                    .zIndex(2f)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = null,
                    tint = Color(0xFF616161),
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            alpha = (1f - dragProgress * 2f).coerceIn(0f, 0.7f)
                        }
                )

                // Contenedor estacionario para medir la posición de reposo exacta sin que cambie al arrastrar
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        handleRestCenterY = coords.positionInRoot().y + (coords.size.height / 2f)
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                            .graphicsLayer {
                                scaleX = handleScale
                                scaleY = handleScale
                                alpha = if (isUnlockCompleted) {
                                    0f
                                } else {
                                    (1f - ((dragProgress - 0.78f).coerceAtLeast(0f) / 0.22f) * 0.75f).coerceIn(0.25f, 1f)
                                }
                            }
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF141414))
                            .border(1.5.dp, handleBorderColor, CircleShape)
                            .pointerInput(isUnlockCompleted) {
                                if (isUnlockCompleted) return@pointerInput
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    isPressed = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    waitForUpOrCancellation()
                                    isPressed = false
                                }
                            }
                            .pointerInput(maxDragUpPx, isUnlockCompleted) {
                                if (isUnlockCompleted) return@pointerInput
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        isDragging = true
                                    },
                                    onDragEnd = {
                                        isDragging = false
                                        val reachedTarget = maxDragUpPx < -10f &&
                                            (-dragOffsetY.value >= -maxDragUpPx * 0.88f)
                                        if (reachedTarget) {
                                            isUnlockCompleted = true
                                            coroutineScope.launch {
                                                dragOffsetY.animateTo(
                                                    maxDragUpPx,
                                                    animationSpec = tween(100, easing = FastOutSlowInEasing)
                                                )
                                                completionRipple.animateTo(
                                                    1f,
                                                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                                                )
                                                delay(40L)
                                                onDismissRequest()
                                            }
                                        } else {
                                            coroutineScope.launch {
                                                dragOffsetY.animateTo(
                                                    0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                        coroutineScope.launch {
                                            dragOffsetY.animateTo(
                                                0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            )
                                        }
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        // Límite estricto: entre 0 (abajo) y maxDragUpPx (centro exacto del círculo NFC)
                                        val newOffset = (dragOffsetY.value + dragAmount)
                                            .coerceIn(maxDragUpPx, 0f)
                                        coroutineScope.launch {
                                            dragOffsetY.snapTo(newOffset)
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = stringResource(R.string.sleep_swipe_unlock),
                            tint = if (isPressed || isDragging) Color.White else Color(0xFFB0B0B0),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.sleep_swipe_unlock),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9E9E9E).copy(alpha = 0.60f),
                    fontSize = 12.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.graphicsLayer {
                        alpha = (1f - dragProgress * 1.6f).coerceIn(0f, 1f)
                    }
                )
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
