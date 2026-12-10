package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Provides clear, reliable tactile haptic vibrations across Android 8–15 devices
 * (both LRA amplitude-controlled motors and standard ERM vibration motors).
 *
 * Uses VibrationAttributes.USAGE_MEDIA on Android 13+ (API 33+) and AudioAttributes.USAGE_GAME
 * on Android 8–12 so game haptics are properly routed and not silently dropped by OS touch-tone
 * suppression or motor spin-up thresholds.
 */
class HapticFeedbackHelper(private val context: Context) {

    private val vibrator: Vibrator? by lazy {
        runCatching {
            val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (v?.hasVibrator() == true) v else null
        }.getOrNull()
    }

    fun gentleTapDown(enabled: Boolean) {
        vibrateOneShot(enabled, durationMs = 22L, amplitude = 135)
    }

    fun gentleRipple(enabled: Boolean) {
        vibrateOneShot(enabled, durationMs = 32L, amplitude = 175)
    }

    fun chargeReadyPulse(enabled: Boolean) {
        vibrateOneShot(enabled, durationMs = 40L, amplitude = 210)
    }

    fun creatureGreeting(enabled: Boolean) {
        vibratePattern(
            enabled = enabled,
            timings = longArrayOf(0L, 24L, 55L, 32L),
            amplitudes = intArrayOf(0, 155, 0, 200),
            fallbackDurationMs = 34L
        )
    }

    fun gentleBloom(enabled: Boolean) {
        vibrateOneShot(enabled, durationMs = 46L, amplitude = 220)
    }

    fun harmonicBloom(enabled: Boolean) {
        vibratePattern(
            enabled = enabled,
            timings = longArrayOf(0L, 34L, 65L, 58L),
            amplitudes = intArrayOf(0, 185, 0, 245),
            fallbackDurationMs = 60L
        )
    }

    private fun vibrateOneShot(enabled: Boolean, durationMs: Long, amplitude: Int) {
        if (!enabled) return
        val v = vibrator ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amp = if (v.hasAmplitudeControl()) {
                    amplitude.coerceIn(1, 255)
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                val effect = VibrationEffect.createOneShot(durationMs, amp)
                dispatchEffect(v, effect)
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        }
    }

    private fun vibratePattern(
        enabled: Boolean,
        timings: LongArray,
        amplitudes: IntArray,
        fallbackDurationMs: Long
    ) {
        if (!enabled) return
        val v = vibrator ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (v.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(timings, amplitudes, -1)
                } else {
                    VibrationEffect.createWaveform(timings, -1)
                }
                dispatchEffect(v, effect)
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(fallbackDurationMs)
            }
        }
    }

    private fun dispatchEffect(v: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_MEDIA)
                .build()
            v.vibrate(effect, attrs)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            @Suppress("DEPRECATION")
            v.vibrate(effect, audioAttrs)
        }
    }
}
