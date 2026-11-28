package com.nfcbridge.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Velocity

/**
 * Oculta el teclado IME en cuanto el [ModalBottomSheet] comienza a cerrarse
 * (por toque fuera del panel, gesto de arrastre o botón Atrás), sin esperar a que
 * termine la animación de salida.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DismissKeyboardOnSheetHide(sheetState: SheetState) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(sheetState.targetValue) {
        if (sheetState.targetValue == SheetValue.Hidden) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }
}

private class SheetScrollGuardState {
    var lockedForSheetDrag: Boolean = false
}

/**
 * Bloquea el cierre por arrastre de un `ModalBottomSheet` mientras el gesto táctil activo
 * haya comenzado con scroll previo (`canScrollUp() == true`) o haya scrolleado durante ese
 * mismo toque. De este modo, si el usuario llega arriba del todo sin levantar el dedo, el panel
 * permanece en modo scroll y solo se cerrará por arrastre en un gesto nuevo iniciado ya arriba
 * (o al instante mediante gesto/botón Atrás).
 */
fun Modifier.guardSheetScrollDismiss(
    canScrollUp: () -> Boolean
): Modifier = composed {
    val state = remember { SheetScrollGuardState() }
    val connection = remember(state) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed.y != 0f) {
                    state.lockedForSheetDrag = true
                }
                return if (state.lockedForSheetDrag && available.y > 0f) {
                    Offset(0f, available.y)
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                return if (state.lockedForSheetDrag && available.y > 0f) {
                    Velocity(0f, available.y)
                } else {
                    Velocity.Zero
                }
            }
        }
    }

    this
        .pointerInput(state) {
            awaitPointerEventScope {
                var wasPressed = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val anyPressed = event.changes.any { it.pressed }
                    if (!wasPressed && anyPressed) {
                        state.lockedForSheetDrag = canScrollUp()
                    }
                    wasPressed = anyPressed
                }
            }
        }
        .nestedScroll(connection)
}

fun Modifier.guardedVerticalScroll(scrollState: ScrollState): Modifier =
    this
        .guardSheetScrollDismiss { scrollState.canScrollBackward }
        .verticalScroll(scrollState)

fun Modifier.guardSheetLazyScroll(listState: LazyListState): Modifier =
    this.guardSheetScrollDismiss { listState.canScrollBackward }
