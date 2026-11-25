package com.nfcbridge.bridge.sensor

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FaceDownDetectorTest {

    @Test
    fun `transitions from face up to face down and back to face up`() {
        var faceDown = FaceDownDetector.computeFaceDownState(
            wasFaceDown = false,
            x = 0.2f,
            y = 0.1f,
            z = 9.7f,
            isProximityNear = false,
            hasProximitySensor = true
        )
        assertThat(faceDown).isFalse()

        faceDown = FaceDownDetector.computeFaceDownState(
            wasFaceDown = faceDown,
            x = 0.1f,
            y = 0.2f,
            z = -9.6f,
            isProximityNear = true,
            hasProximitySensor = true
        )
        assertThat(faceDown).isTrue()

        // Pequeña vibración sobre la mesa no debe desactivar el modo reposo
        faceDown = FaceDownDetector.computeFaceDownState(
            wasFaceDown = faceDown,
            x = 1.0f,
            y = 1.0f,
            z = -7.1f,
            isProximityNear = false,
            hasProximitySensor = true
        )
        assertThat(faceDown).isTrue()

        // Voltear el teléfono boca arriba debe desactivar el modo reposo
        faceDown = FaceDownDetector.computeFaceDownState(
            wasFaceDown = faceDown,
            x = 0.3f,
            y = 0.2f,
            z = 9.5f,
            isProximityNear = false,
            hasProximitySensor = true
        )
        assertThat(faceDown).isFalse()
    }
}
