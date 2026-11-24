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

        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        proximitySensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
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

        // Cuando el teléfono está boca abajo sobre una mesa:
        // El eje Z de la gravedad es negativo (< -7.0 m/s²), y los ejes X e Y son cercanos a 0.
        // Si el sensor de proximidad está presente y detecta cercanía, o si el acelerómetro es concluyente.
        val zIsFacingDown = currentZ < -7.0f && abs(currentX) < 5.0f && abs(currentY) < 5.0f
        val faceDownResult = zIsFacingDown && (isProximityNear || proximitySensor == null || abs(currentZ) > 8.5f)

        updateFaceDownState(faceDownResult)
    }

    private fun updateFaceDownState(newState: Boolean) {
        if (_isFaceDown.value != newState) {
            _isFaceDown.value = newState
            onFaceDownChanged?.invoke(newState)
        }
    }
}
