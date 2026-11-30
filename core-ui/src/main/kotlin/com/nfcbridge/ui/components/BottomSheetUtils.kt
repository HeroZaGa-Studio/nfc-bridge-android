package com.nfcbridge.ui.components

import android.os.SystemClock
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.theme.NfcTheme
import java.util.Collections
import java.util.WeakHashMap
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

@OptIn(ExperimentalMaterial3Api::class)
internal class NfcSheetDismissPolicy(
    private val touchSlopPx: Float,
    private val nowMs: () -> Long = { SystemClock.uptimeMillis() }
) {
    private var sheetStateRef: SheetState? = null
    private var dragHandleHeightPx: Int = 0
    private var contentHeightPx: Int = 0
    private var expandedOffsetPx: Float? = null

    private var activeTrackingId: PointerId? = null
    private var isPointerDown: Boolean = false
    private var dragStartOffsetPx: Float = 0f
    private var maxMovedDuringTouchPx: Float = 0f
    private var lastDragReleaseMs: Long = 0L

    // +1 = hacia abajo, -1 = hacia arriba, 0 = neutro
    private var lastIntentionalDirection: Int = 0
    private var currentRunDir: Int = 0
    private var currentRunAccumPx: Float = 0f
    private val directionFlipThresholdPx: Float = maxOf(touchSlopPx * 0.5f, 6f)

    fun bindSheetState(state: SheetState) {
        sheetStateRef = state
    }

    fun updateDragHandleHeight(px: Int) {
        if (px > 0) dragHandleHeightPx = px
    }

    fun updateContentHeight(px: Int) {
        if (px > 0) contentHeightPx = px
    }

    fun recordSettledOffsetIfExpanded() {
        val st = sheetStateRef ?: return
        if (!isPointerDown && st.currentValue == SheetValue.Expanded) {
            safeOffset(st)?.let { expandedOffsetPx = it }
        }
    }

    fun onPointerDown(pointerId: PointerId?) {
        activeTrackingId = pointerId
        isPointerDown = true
        maxMovedDuringTouchPx = 0f
        lastIntentionalDirection = 0
        currentRunDir = 0
        currentRunAccumPx = 0f
        val st = sheetStateRef
        val cur = st?.let(::safeOffset)
        if (cur != null) {
            if (st.currentValue == SheetValue.Expanded && expandedOffsetPx == null) {
                expandedOffsetPx = cur
            }
            dragStartOffsetPx = cur
        }
    }

    fun onPointerMove(dy: Float) {
        if (!isPointerDown) return
        val st = sheetStateRef
        val cur = st?.let(::safeOffset)
        if (cur != null) {
            val base = expandedOffsetPx ?: dragStartOffsetPx
            val moved = (cur - base).coerceAtLeast(0f)
            if (moved > maxMovedDuringTouchPx) {
                maxMovedDuringTouchPx = moved
            }
        }
        if (abs(dy) < 0.5f) return
        val dir = if (dy > 0f) 1 else -1
        if (dir != currentRunDir) {
            currentRunDir = dir
            currentRunAccumPx = abs(dy)
        } else {
            currentRunAccumPx += abs(dy)
        }
        if (currentRunAccumPx >= directionFlipThresholdPx) {
            lastIntentionalDirection = dir
        }
    }

    fun onPointerUp() {
        if (isPointerDown) {
            val st = sheetStateRef
            val cur = st?.let(::safeOffset)
            if (cur != null) {
                val base = expandedOffsetPx ?: dragStartOffsetPx
                val moved = (cur - base).coerceAtLeast(0f)
                if (moved > maxMovedDuringTouchPx) {
                    maxMovedDuringTouchPx = moved
                }
            }
            isPointerDown = false
            activeTrackingId = null
            lastDragReleaseMs = nowMs()
        }
    }

    fun currentTrackingId(): PointerId? = activeTrackingId
    fun updateTrackingId(pointerId: PointerId?) {
        activeTrackingId = pointerId
    }

    fun allowHiddenTransition(): Boolean {
        val st = sheetStateRef ?: return true
        val currentOffset = safeOffset(st) ?: return true
        val baseExpanded = expandedOffsetPx ?: dragStartOffsetPx
        val movedFromExpanded = (currentOffset - baseExpanded).coerceAtLeast(0f)
        val occupiedHeightPx = (dragHandleHeightPx + contentHeightPx).toFloat()
        return evaluateSheetDismissDecision(
            movedFromExpandedPx = movedFromExpanded,
            occupiedHeightPx = occupiedHeightPx,
            lastIntentionalDirection = lastIntentionalDirection,
            isPointerDown = isPointerDown,
            maxMovedDuringTouchPx = maxMovedDuringTouchPx,
            elapsedSinceReleaseMs = nowMs() - lastDragReleaseMs
        )
    }

    internal fun currentIntentionalDirectionForTest(): Int = lastIntentionalDirection

    private fun safeOffset(state: SheetState): Float? = try {
        val v = state.requireOffset()
        if (v.isNaN()) null else v
    } catch (_: IllegalStateException) {
        null
    }
}

internal fun evaluateSheetDismissDecision(
    movedFromExpandedPx: Float,
    occupiedHeightPx: Float,
    lastIntentionalDirection: Int,
    isPointerDown: Boolean,
    maxMovedDuringTouchPx: Float,
    elapsedSinceReleaseMs: Long
): Boolean {
    // Toque directo sobre el fondo oscuro (scrim) o cierre programático estando en reposo.
    if (!isPointerDown &&
        movedFromExpandedPx <= 2f &&
        (elapsedSinceReleaseMs > 160L || maxMovedDuringTouchPx <= 2f)
    ) {
        return true
    }

    // Si el gesto activo al soltar va hacia arriba, restaurar a su altura original.
    if (lastIntentionalDirection < 0) {
        return false
    }

    // Para cerrar arrastrando hacia abajo, exigir al menos 1/3 de la altura visible actual del panel.
    if (occupiedHeightPx <= 1f) {
        return true
    }
    return movedFromExpandedPx >= (occupiedHeightPx / 3f)
}

@OptIn(ExperimentalMaterial3Api::class)
private val sheetDismissPolicies =
    Collections.synchronizedMap(WeakHashMap<SheetState, NfcSheetDismissPolicy>())

/**
 * Crea un [SheetState] con la política estándar de NFC Bridge para paneles inferiores:
 * - Si el gesto al soltar se dirige hacia arriba, el panel nunca se cierra y vuelve arriba.
 * - Si el gesto va hacia abajo, exige bajar al menos 1/3 de la altura que ocupa en ese momento.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberNfcModalBottomSheetState(
    skipPartiallyExpanded: Boolean = true,
    confirmValueChange: (SheetValue) -> Boolean = { true }
): SheetState {
    val touchSlopPx = LocalViewConfiguration.current.touchSlop
    val policy = remember(touchSlopPx) { NfcSheetDismissPolicy(touchSlopPx) }
    val guardedConfirm: (SheetValue) -> Boolean = remember(policy, confirmValueChange) {
        { target ->
            if (target == SheetValue.Hidden && !policy.allowHiddenTransition()) {
                false
            } else {
                confirmValueChange(target)
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = skipPartiallyExpanded,
        confirmValueChange = guardedConfirm
    )
    policy.bindSheetState(sheetState)
    sheetDismissPolicies[sheetState] = policy
    return sheetState
}

@OptIn(ExperimentalMaterial3Api::class)
private fun Modifier.trackSheetDragDirection(policy: NfcSheetDismissPolicy?): Modifier {
    if (policy == null) return this
    return this.pointerInput(policy) {
        awaitPointerEventScope {
            var pressedLocally = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressedChanges = event.changes.filter { it.pressed }
                if (pressedChanges.isNotEmpty()) {
                    if (!pressedLocally) {
                        pressedLocally = true
                        policy.onPointerDown(pressedChanges.first().id)
                    } else {
                        val tracked = policy.currentTrackingId()
                        val change = pressedChanges.firstOrNull { it.id == tracked }
                            ?: pressedChanges.first().also { policy.updateTrackingId(it.id) }
                        policy.onPointerMove(change.positionChange().y)
                    }
                } else if (pressedLocally) {
                    pressedLocally = false
                    policy.onPointerUp()
                }
            }
        }
    }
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
    sheetState: SheetState = rememberNfcModalBottomSheetState(skipPartiallyExpanded = true),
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
    val dismissPolicy = remember(sheetState) { sheetDismissPolicies[sheetState] }

    LaunchedEffect(sheetState.currentValue, dismissPolicy) {
        if (sheetState.currentValue == SheetValue.Expanded) {
            dismissPolicy?.recordSettledOffsetIfExpanded()
        }
    }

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
                    .onSizeChanged { dismissPolicy?.updateDragHandleHeight(it.height) }
                    .trackSheetDragDirection(dismissPolicy)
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
                    .onSizeChanged { dismissPolicy?.updateContentHeight(it.height) }
                    .trackSheetDragDirection(dismissPolicy)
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
