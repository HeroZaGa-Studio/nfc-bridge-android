package com.nfcbridge.bridge.sensor

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Gestor de respuesta háptica física para eventos de NFC Bridge
 * (Lectura de tag, reposo automático al voltear boca abajo, error de conexión).
 */
class HapticFeedbackHelper(private val context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var toneGenerator: android.media.ToneGenerator? = null

    init {
        try {
            toneGenerator = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 85)
        } catch (_: Exception) {}
    }

    /**
     * Vibración física directa e inequívoca al detectar o escribir una etiqueta NFC.
     * Utiliza USAGE_ALARM en VibrationAttributes para asegurar que el motor háptico físico
     * responda en Xiaomi / POCO (HyperOS / MIUI) incluso si los efectos táctiles de UI están silenciados.
     */
    fun performTagDetected() {
        if (vibrator == null || !vibrator.hasVibrator()) return
        vibrateHardware(120)
    }

    /**
     * Emite un sonido audible de confirmación (tono de notificación o beep de transcepción).
     */
    fun playConfirmationSound() {
        var played = false
        try {
            toneGenerator?.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 120)
            played = true
        } catch (_: Exception) {}

        if (!played) {
            try {
                val notificationUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = android.media.RingtoneManager.getRingtone(context, notificationUri)
                ringtone?.play()
            } catch (_: Exception) {}
        }
    }

    /**
     * Pulsación suave al entrar o salir del Modo Reposo automáticamente (boca abajo).
     */
    fun performSleepToggle() {
        vibrateHardware(60)
    }

    /**
     * Patrón de doble pulsación para error o tag perdido.
     */
    fun performError() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val timings = longArrayOf(0, 40, 60, 40)
            val amplitudes = intArrayOf(0, 200, 0, 200)
            vibrator?.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(longArrayOf(0, 40, 60, 40), -1)
        }
    }

    private fun vibrateHardware(durationMs: Long) {
        if (vibrator == null || !vibrator.hasVibrator()) return

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val effect = VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                val attrs = android.os.VibrationAttributes.Builder()
                    .setUsage(android.os.VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(effect, attrs)
                return
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                val audioAttrs = android.media.AudioAttributes.Builder()
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(effect, audioAttrs)
                return
            }
        } catch (_: Exception) {}

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Exception) {
            try {
                @Suppress("DEPRECATION")
                vibrator.vibrate(longArrayOf(0, durationMs), -1)
            } catch (_: Exception) {}
        }
    }
}
