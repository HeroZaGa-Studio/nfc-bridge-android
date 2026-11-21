package com.nfcbridge.bridge.sleep

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors [Sensor.TYPE_ACCELEROMETER] and [Sensor.TYPE_PROXIMITY] to detect when the device
 * is placed face-down on a table to operate as a dedicated NFC desk pad, automatically engaging
 * the pure-black #000000 AMOLED sleep cover.
 */
class SleepSensorManager(
    context: Context
) : SensorEventListener {

    private val sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val proximity: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    private var isNear: Boolean = false
    private var isGravityFaceDown: Boolean = false
    private var faceDownStartMs: Long = 0L
    private var registered: Boolean = false

    private val _isFaceDown = MutableStateFlow(false)
    val isFaceDown: StateFlow<Boolean> = _isFaceDown.asStateFlow()

    fun start() {
        if (registered || sensorManager == null) return
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        proximity?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        registered = true
    }

    fun stop() {
        if (!registered || sensorManager == null) return
        sensorManager.unregisterListener(this)
        registered = false
        isNear = false
        isGravityFaceDown = false
        faceDownStartMs = 0L
        _isFaceDown.value = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val ev = event ?: return
        when (ev.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val z = ev.values.getOrNull(2) ?: return
                // Device lying flat face-down: Z acceleration approaches -9.81 m/s^2
                isGravityFaceDown = if (isGravityFaceDown) {
                    z < -6.5f // hysteresis to avoid flicker
                } else {
                    z < -8.2f
                }
                evaluateFaceDown()
            }

            Sensor.TYPE_PROXIMITY -> {
                val distance = ev.values.getOrNull(0) ?: return
                val maxRange = ev.sensor.maximumRange.coerceAtLeast(1f)
                isNear = distance < maxRange && distance < 5f
                evaluateFaceDown()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun evaluateFaceDown() {
        val candidate = if (proximity != null) {
            isGravityFaceDown && isNear
        } else {
            isGravityFaceDown
        }

        if (candidate) {
            val now = System.currentTimeMillis()
            if (faceDownStartMs == 0L) {
                faceDownStartMs = now
            } else if (now - faceDownStartMs >= FACE_DOWN_DEBOUNCE_MS) {
                _isFaceDown.value = true
            }
        } else {
            faceDownStartMs = 0L
            _isFaceDown.value = false
        }
    }

    companion object {
        private const val FACE_DOWN_DEBOUNCE_MS = 650L
    }
}
