package com.nfcbridge.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcSheetDismissPolicyTest {

    @Test
    fun `blocks dismiss when dragged down less than one third of occupied sheet height`() {
        assertFalse(
            evaluateSheetDismissDecision(
                movedFromExpandedPx = 299f,
                occupiedHeightPx = 900f,
                lastIntentionalDirection = 1,
                isPointerDown = false,
                maxMovedDuringTouchPx = 299f,
                elapsedSinceReleaseMs = 10L
            )
        )
    }

    @Test
    fun `allows dismiss when dragged down at least one third without upward gesture`() {
        assertTrue(
            evaluateSheetDismissDecision(
                movedFromExpandedPx = 300f,
                occupiedHeightPx = 900f,
                lastIntentionalDirection = 1,
                isPointerDown = false,
                maxMovedDuringTouchPx = 300f,
                elapsedSinceReleaseMs = 10L
            )
        )
    }

    @Test
    fun `blocks dismiss even past half height when release gesture is moving upward`() {
        assertFalse(
            evaluateSheetDismissDecision(
                movedFromExpandedPx = 650f,
                occupiedHeightPx = 900f,
                lastIntentionalDirection = -1,
                isPointerDown = false,
                maxMovedDuringTouchPx = 700f,
                elapsedSinceReleaseMs = 10L
            )
        )
    }

    @Test
    fun `tracks intentional direction reversal and ignores sub-threshold jitter`() {
        var fakeNow = 1_000L
        val policy = NfcSheetDismissPolicy(touchSlopPx = 24f, nowMs = { fakeNow })

        policy.onPointerDown(pointerId = null)
        policy.onPointerMove(120f)
        assertTrue(policy.currentIntentionalDirectionForTest() == 1)

        // Jitter mínimo hacia arriba (< threshold 12px) no revierte dirección.
        policy.onPointerMove(-2f)
        assertTrue(policy.currentIntentionalDirectionForTest() == 1)

        // Deslizamiento intencional hacia arriba (>= 12px) sí cambia la dirección a arriba (-1).
        policy.onPointerMove(-15f)
        assertTrue(policy.currentIntentionalDirectionForTest() == -1)

        fakeNow = 1_050L
        policy.onPointerUp()
    }

    @Test
    fun `allows scrim or programmatic dismiss when resting at expanded`() {
        assertTrue(
            evaluateSheetDismissDecision(
                movedFromExpandedPx = 0f,
                occupiedHeightPx = 900f,
                lastIntentionalDirection = 0,
                isPointerDown = false,
                maxMovedDuringTouchPx = 0f,
                elapsedSinceReleaseMs = 500L
            )
        )
    }
}
