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

    /**
     * Vibración física clara de confirmación al detectar o escribir una etiqueta NFC.
     * En Android 10+ (API 29+) utiliza el efecto háptico nativo de click del sistema con fallback a OneShot de 80ms.
     */
    fun performTagDetected() {
        if (vibrator == null || !vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
                return
            } catch (_: Exception) {}
        }
        vibrate(80, 220)
    }

    /**
     * Emite un sonido audible de confirmación (tono de notificación del sistema o click).
     */
    fun playConfirmationSound() {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
            audioManager?.playSoundEffect(android.media.AudioManager.FX_KEY_CLICK, 1.0f)
        } catch (_: Exception) {}

        try {
            val toneG = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 85)
            toneG.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 100)
        } catch (_: Exception) {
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
        vibrate(50, 120)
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

    private fun vibrate(durationMs: Long, amplitude: Int) {
        if (vibrator == null || !vibrator.hasVibrator()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    durationMs,
                    amplitude.coerceIn(1, 255)
                )
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(durationMs)
        }
    }
}
