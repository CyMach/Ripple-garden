package com.example.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Provides nuanced, delicate tactile haptic signatures for water touches, charged swells,
 * creature greetings, flower blooms, and harmonic resonance chains.
 */
class HapticFeedbackHelper(private val context: Context) {

    private fun getVibrator(): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    fun gentleTapDown(enabled: Boolean) {
        vibrateOneShot(enabled, durationMs = 8L, amplitude = 26)
    }

    fun gentleRipple(enabled: Boolean) {
        vibrateOneShot(enabled, durationMs = 14L, amplitude = 42)
    }

    fun chargeReadyPulse(enabled: Boolean) {
        vibrateOneShot(enabled, durationMs = 16L, amplitude = 58)
    }

    fun creatureGreeting(enabled: Boolean) {
        if (!enabled) return
        val vibrator = getVibrator() ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0L, 10L, 42L, 12L)
                val amplitudes = intArrayOf(0, 34, 0, 50)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(14L)
            }
        }
    }

    fun gentleBloom(enabled: Boolean) {
        vibrateOneShot(enabled, durationMs = 26L, amplitude = 74)
    }

    fun harmonicBloom(enabled: Boolean) {
        if (!enabled) return
        val vibrator = getVibrator() ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0L, 18L, 55L, 28L)
                val amplitudes = intArrayOf(0, 55, 0, 92)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(32L)
            }
        }
    }

    private fun vibrateOneShot(enabled: Boolean, durationMs: Long, amplitude: Int) {
        if (!enabled) return
        val vibrator = getVibrator() ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }
}
