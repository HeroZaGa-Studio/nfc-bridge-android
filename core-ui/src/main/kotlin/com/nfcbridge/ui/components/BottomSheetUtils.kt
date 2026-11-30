package com.nfcbridge.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.NfcTheme
import kotlin.math.abs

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

internal interface NfcSheetScrollEntry {
    fun canScrollUp(): Boolean
    fun canScrollDown(): Boolean
    fun dispatchRawDelta(delta: Float): Float
}

internal class NfcSheetScrollController {
    private val entries = mutableListOf<NfcSheetScrollEntry>()
    var lockedForSheetDrag: Boolean = false

    fun register(target: NfcSheetScrollEntry): () -> Unit {
        entries.add(target)
        return { entries.remove(target) }
    }

    private fun activeEntry(): NfcSheetScrollEntry? = entries.lastOrNull()

    fun canScrollUp(): Boolean = entries.any { it.canScrollUp() }
    fun canScrollDown(): Boolean = entries.any { it.canScrollDown() }
    fun dispatchRawDelta(delta: Float): Float = activeEntry()?.dispatchRawDelta(delta) ?: 0f
}

private val LocalNfcSheetScrollController = compositionLocalOf<NfcSheetScrollController?> { null }

private class SheetScrollGuardState {
    var lockedForSheetDrag: Boolean = false
}

private class Zone2TouchTracker {
    var trackingId: PointerId? = null
    var totalDx: Float = 0f
    var totalDy: Float = 0f
    var interceptingVertical: Boolean = false
    var wasPressed: Boolean = false
}

/**
 * Panel inferior unificado para NFC Bridge dividido estrictamente en dos zonas de extremo a extremo:
 * 1. **Zona superior (línea indicativa)**: arrastrar hacia abajo desde cualquier punto de esta banda
 *    siempre baja o cierra el panel, sin importar el scroll actual del contenido.
 * 2. **Bloque de contenido**: arrastrar hacia abajo en cualquier punto (incluidos encabezados,
 *    márgenes o espacios en blanco) scrollea primero el contenido hacia arriba y bloquea el cierre
 *    hasta que el usuario inicie un gesto nuevo estando ya en el tope superior.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NfcModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = NfcTheme.colors.surfaceCard,
    contentColor: Color = NfcTheme.colors.textPrimary,
    tonalElevation: Dp = 0.dp,
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    content: @Composable ColumnScope.() -> Unit
) {
    val scrollController = remember { NfcSheetScrollController() }
    val tracker = remember { Zone2TouchTracker() }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val parentConfig = LocalConfiguration.current
    val parentContext = LocalContext.current

    val nestedConnection = remember(scrollController) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed.y != 0f) {
                    scrollController.lockedForSheetDrag = true
                }
                return if (scrollController.lockedForSheetDrag && available.y > 0f) {
                    Offset(0f, available.y)
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                return if (scrollController.lockedForSheetDrag && available.y > 0f) {
                    Velocity(0f, available.y)
                } else {
                    Velocity.Zero
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        contentWindowInsets = contentWindowInsets,
        dragHandle = {
            // Zona 1: banda superior de extremo a extremo alrededor de la línea indicativa.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .background(
                            color = NfcTheme.colors.textMuted.copy(alpha = 0.45f),
                            shape = CircleShape
                        )
                )
            }
        }
    ) {
        // Zona 2: bloque de contenido completo de extremo a extremo.
        CompositionLocalProvider(
            LocalNfcSheetScrollController provides scrollController,
            LocalConfiguration provides parentConfig,
            LocalContext provides parentContext
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(scrollController, tracker) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val anyPressed = event.changes.any { it.pressed }
                                if (!tracker.wasPressed && anyPressed) {
                                    scrollController.lockedForSheetDrag = scrollController.canScrollUp()
                                    tracker.trackingId = event.changes.firstOrNull { it.pressed }?.id
                                    tracker.totalDx = 0f
                                    tracker.totalDy = 0f
                                    tracker.interceptingVertical = false
                                } else if (!anyPressed) {
                                    tracker.trackingId = null
                                    tracker.totalDx = 0f
                                    tracker.totalDy = 0f
                                    tracker.interceptingVertical = false
                                } else if (
                                    tracker.trackingId != null &&
                                    event.changes.none { it.id == tracker.trackingId && it.pressed }
                                ) {
                                    tracker.trackingId = event.changes.firstOrNull { it.pressed }?.id
                                    tracker.totalDx = 0f
                                    tracker.totalDy = 0f
                                    tracker.interceptingVertical = false
                                }
                                tracker.wasPressed = anyPressed
                            }
                        }
                    }
                    .pointerInput(scrollController, tracker, touchSlop) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val activeId = tracker.trackingId ?: continue
                                val change = event.changes.firstOrNull { it.id == activeId } ?: continue
                                if (!change.pressed || change.isConsumed) continue

                                val delta = change.positionChange()
                                if (delta == Offset.Zero) continue
                                tracker.totalDx += delta.x
                                tracker.totalDy += delta.y

                                if (!tracker.interceptingVertical) {
                                    if (abs(tracker.totalDy) > touchSlop && abs(tracker.totalDy) > abs(tracker.totalDx)) {
                                        val shouldIntercept = when {
                                            tracker.totalDy > 0f -> scrollController.lockedForSheetDrag
                                            tracker.totalDy < 0f -> scrollController.canScrollDown()
                                            else -> false
                                        }
                                        if (shouldIntercept) {
                                            tracker.interceptingVertical = true
                                            scrollController.lockedForSheetDrag = true
                                            scrollController.dispatchRawDelta(-tracker.totalDy)
                                            change.consume()
                                        }
                                    }
                                } else {
                                    scrollController.dispatchRawDelta(-delta.y)
                                    change.consume()
                                }
                            }
                        }
                    }
                    .nestedScroll(nestedConnection),
                content = content
            )
        }
    }
}

/**
 * Bloquea el cierre por arrastre de un `ModalBottomSheet` mientras el gesto táctil activo
 * haya comenzado con scroll previo (`canScrollUp() == true`) o haya scrolleado durante ese
 * mismo toque. Cuando se usa dentro de [NfcModalBottomSheet], la coordinación de Zona 2
 * ya se aplica a todo el bloque de contenido.
 */
fun Modifier.guardSheetScrollDismiss(
    canScrollUp: () -> Boolean
): Modifier = composed {
    if (LocalNfcSheetScrollController.current != null) {
        return@composed this
    }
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

fun Modifier.guardedVerticalScroll(scrollState: ScrollState): Modifier = composed {
    val controller = LocalNfcSheetScrollController.current
    if (controller != null) {
        DisposableEffect(controller, scrollState) {
            val unregister = controller.register(
                object : NfcSheetScrollEntry {
                    override fun canScrollUp(): Boolean = scrollState.canScrollBackward
                    override fun canScrollDown(): Boolean = scrollState.canScrollForward
                    override fun dispatchRawDelta(delta: Float): Float = scrollState.dispatchRawDelta(delta)
                }
            )
            onDispose { unregister() }
        }
    }
    this
        .guardSheetScrollDismiss { scrollState.canScrollBackward }
        .verticalScroll(scrollState)
}

fun Modifier.guardSheetLazyScroll(listState: LazyListState): Modifier = composed {
    val controller = LocalNfcSheetScrollController.current
    if (controller != null) {
        DisposableEffect(controller, listState) {
            val unregister = controller.register(
                object : NfcSheetScrollEntry {
                    override fun canScrollUp(): Boolean = listState.canScrollBackward
                    override fun canScrollDown(): Boolean = listState.canScrollForward
                    override fun dispatchRawDelta(delta: Float): Float = listState.dispatchRawDelta(delta)
                }
            )
            onDispose { unregister() }
        }
    }
    this.guardSheetScrollDismiss { listState.canScrollBackward }
}
