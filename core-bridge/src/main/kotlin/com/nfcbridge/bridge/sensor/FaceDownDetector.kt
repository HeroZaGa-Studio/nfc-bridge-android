package com.nfcbridge.bridge.sensor

import android.app.KeyguardManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Detector de orientación para activar automáticamente el Modo Reposo cuando el teléfono
 * se coloca boca abajo sobre una mesa o superficie plana (dejando la antena NFC trasera hacia arriba).
 *
 * Utiliza la combinación del Acelerómetro (eje Z negativo) y el Sensor de Proximidad.
 * Solo activo mientras el dispositivo está desbloqueado y en primer plano dentro de la app.
 */
class FaceDownDetector(
    context: Context,
    private val onFaceDownChanged: ((Boolean) -> Unit)? = null
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    private val _isFaceDown = MutableStateFlow(false)
    val isFaceDown: StateFlow<Boolean> = _isFaceDown.asStateFlow()

    private var currentZ = 9.8f
    private var currentX = 0f
    private var currentY = 0f
    private var isProximityNear = false

    var isEnabled: Boolean = true

    fun startListening() {
        if (!isEnabled || sensorManager == null) return
        if (keyguardManager?.isKeyguardLocked == true) return

        currentX = 0f
        currentY = 0f
        currentZ = 9.8f
        isProximityNear = false
        _isFaceDown.value = false

        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        proximitySensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stopListening(notify: Boolean = false) {
        sensorManager?.unregisterListener(this)
        if (notify) {
            updateFaceDownState(false)
        } else {
            _isFaceDown.value = false
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !isEnabled) return

        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                currentX = event.values[0]
                currentY = event.values[1]
                currentZ = event.values[2]
                evaluateOrientation()
            }
            Sensor.TYPE_PROXIMITY -> {
                val distance = event.values[0]
                val maxRange = event.sensor.maximumRange
                isProximityNear = distance < maxRange && distance < 2.0f
                evaluateOrientation()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No requerido para umbrales de orientación
    }

    private fun evaluateOrientation() {
        if (keyguardManager?.isKeyguardLocked == true) {
            updateFaceDownState(false)
            return
        }

        val faceDownResult = computeFaceDownState(
            wasFaceDown = _isFaceDown.value,
            x = currentX,
            y = currentY,
            z = currentZ,
            isProximityNear = isProximityNear,
            hasProximitySensor = proximitySensor != null
        )

        updateFaceDownState(faceDownResult)
    }

    companion object {
        /**
         * Evalúa con histéresis si el teléfono está boca abajo y cuándo vuelve a estar boca arriba.
         */
        internal fun computeFaceDownState(
            wasFaceDown: Boolean,
            x: Float,
            y: Float,
            z: Float,
            isProximityNear: Boolean,
            hasProximitySensor: Boolean
        ): Boolean {
            return if (wasFaceDown) {
                z < -3.0f && abs(x) < 7.0f && abs(y) < 7.0f
            } else {
                val zIsFacingDown = z < -7.5f && abs(x) < 4.5f && abs(y) < 4.5f
                zIsFacingDown && (isProximityNear || !hasProximitySensor || abs(z) > 8.5f)
            }
        }
    }

    private fun updateFaceDownState(newState: Boolean) {
        if (_isFaceDown.value != newState) {
            _isFaceDown.value = newState
            onFaceDownChanged?.invoke(newState)
        }
    }
}
