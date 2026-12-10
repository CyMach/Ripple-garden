package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.AudioMode
import com.example.model.UserSettings
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight, 100% offline real-time procedural audio synthesizer for Ripple Garden.
 * Generates:
 * - Soft filtered water ambience (gentle pond shimmer)
 * - Unobtrusive ambient pentatonic harmonic pads & sparse chimes
 * - Tactile water droplet ripples, seed nudges, flower bloom bells, and completion arpeggios
 */
class PondAudioEngine {

    private val sampleRate = 22050
    private val bufferSamples = 1024
    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private val settingsRef = AtomicReference(UserSettings())

    private var audioThread: Thread? = null

    private enum class VoiceKind { WATER_DROP, CHIME, SEED_SHIMMER, UI_TAP }

    private class SynthVoice {
        @Volatile var active = false
        var kind = VoiceKind.WATER_DROP
        var ageSeconds = 0f
        var durationSeconds = 0.5f
        var baseFreq = 440f
        var endFreq = 660f
        var gain = 0.25f
        var phase = 0f
        var phase2 = 0f
        var delaySeconds = 0f
    }

    private val voices = Array(14) { SynthVoice() }
    private val voiceLock = Any()

    // Pentatonic C-major-9 scale frequencies (Hz) for peaceful, never-dissonant chimes
    private val pentatonicScale = floatArrayOf(
        261.63f, // C4
        293.66f, // D4
        329.63f, // E4
        392.00f, // G4
        440.00f, // A4
        523.25f, // C5
        587.33f, // D5
        659.25f, // E5
        783.99f  // G5
    )

    fun updateSettings(settings: UserSettings) {
        settingsRef.set(settings)
    }

    fun start() {
        if (running.getAndSet(true)) return
        paused.set(false)
        audioThread = Thread({ runAudioLoop() }, "RippleGardenAudio").apply {
            priority = Thread.NORM_PRIORITY
            isDaemon = true
            start()
        }
    }

    fun setPaused(isPaused: Boolean) {
        paused.set(isPaused)
    }

    fun stop() {
        running.set(false)
        audioThread?.interrupt()
        audioThread = null
    }

    fun playWaterTap(normalizedX: Float, normalizedY: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return

        // Pitch subtly varies across the pond for organic tactile variety
        val base = 310f + (1f - normalizedY.coerceIn(0f, 1f)) * 180f + (normalizedX - 0.5f) * 45f
        spawnVoice(
            kind = VoiceKind.WATER_DROP,
            baseFreq = base,
            endFreq = base * 1.62f,
            duration = 0.28f,
            gain = 0.24f
        )
    }

    fun playSeedNudge(intensity: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val note = pentatonicScale[(intensity * 5f).toInt().coerceIn(0, 5)]
        spawnVoice(
            kind = VoiceKind.SEED_SHIMMER,
            baseFreq = note * 1.5f,
            endFreq = note * 1.5f,
            duration = 0.35f,
            gain = 0.07f * intensity.coerceIn(0.2f, 1f)
        )
    }

    fun playFlowerBloom(flowerIndex: Int) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val idx = (flowerIndex * 2 + 2) % pentatonicScale.size
        val root = pentatonicScale[idx]
        spawnVoice(VoiceKind.CHIME, root, root, 1.35f, 0.20f)
        spawnVoice(VoiceKind.CHIME, root * 1.5f, root * 1.5f, 1.15f, 0.11f, delay = 0.07f)
    }

    fun playLevelComplete() {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val arpeggio = intArrayOf(0, 2, 3, 5, 7)
        arpeggio.forEachIndexed { i, scaleIndex ->
            val freq = pentatonicScale[scaleIndex]
            spawnVoice(
                kind = VoiceKind.CHIME,
                baseFreq = freq,
                endFreq = freq,
                duration = 1.85f,
                gain = 0.16f,
                delay = i * 0.13f
            )
        }
    }

    fun playUiTap() {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        spawnVoice(VoiceKind.UI_TAP, 520f, 380f, 0.07f, 0.12f)
    }

    private fun spawnVoice(
        kind: VoiceKind,
        baseFreq: Float,
        endFreq: Float,
        duration: Float,
        gain: Float,
        delay: Float = 0f
    ) {
        synchronized(voiceLock) {
            val slot = voices.firstOrNull { !it.active } ?: voices.maxByOrNull { it.ageSeconds } ?: return
            slot.kind = kind
            slot.baseFreq = baseFreq
            slot.endFreq = endFreq
            slot.durationSeconds = duration
            slot.gain = gain
            slot.ageSeconds = 0f
            slot.phase = 0f
            slot.phase2 = 0f
            slot.delaySeconds = delay
            slot.active = true
        }
    }

    private fun runAudioLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(bufferSamples * 2)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        val pcm = ShortArray(bufferSamples)
        val dt = 1f / sampleRate
        val twoPi = (2.0 * PI).toFloat()
        val rng = Random(1337)

        // Low-pass filtered noise state for silky pond water ambience
        var lp1 = 0f
        var lp2 = 0f
        var ambientClock = 0f

        // Gentle evolving pad state
        var padPhaseA = 0f
        var padPhaseB = 0f
        var padPhaseC = 0f
        var musicNoteTimer = 1.5f
        var musicNoteIndex = 0
        var padTargetFreqA = 130.81f // C3
        var padTargetFreqB = 196.00f // G3
        var padTargetFreqC = 293.66f // D4

        try {
            track.play()
            while (running.get()) {
                val s = settingsRef.get()
                if (paused.get() || s.audioMode == AudioMode.SILENT) {
                    pcm.fill(0)
                    track.write(pcm, 0, pcm.size)
                    try {
                        Thread.sleep(25)
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }

                val allowMusic = s.audioMode == AudioMode.MUSIC_AND_EFFECTS && s.musicVolume > 0.01f
                val allowSfx = s.audioMode == AudioMode.MUSIC_AND_EFFECTS && s.sfxVolume > 0.01f
                val ambientGain = s.ambientVolume * 0.10f
                val musicGain = if (allowMusic) s.musicVolume * 0.085f else 0f
                val sfxScale = if (allowSfx) s.sfxVolume else 0f

                for (i in 0 until bufferSamples) {
                    ambientClock += dt
                    var sample = 0f

                    // 1. Gentle water pond ambience (double-filtered pink-ish water shimmer with slow breathing LFO)
                    if (ambientGain > 0.0005f) {
                        val white = rng.nextFloat() * 2f - 1f
                        lp1 += 0.045f * (white - lp1)
                        lp2 += 0.018f * (lp1 - lp2)
                        val swell = 0.65f + 0.35f * sin(ambientClock * 0.24f)
                        sample += (lp2 * 2.2f + (lp1 - lp2) * 0.22f) * swell * ambientGain
                    }

                    // 2. Subtle atmospheric ambient music pad + sparse quiet pentatonic note
                    if (musicGain > 0.0005f) {
                        musicNoteTimer -= dt
                        if (musicNoteTimer <= 0f) {
                            musicNoteTimer = 4.5f + rng.nextFloat() * 3.5f
                            musicNoteIndex = (musicNoteIndex + 1 + rng.nextInt(2)) % 4
                            when (musicNoteIndex) {
                                0 -> { padTargetFreqA = 130.81f; padTargetFreqB = 196.00f; padTargetFreqC = 293.66f } // Cmaj9
                                1 -> { padTargetFreqA = 110.00f; padTargetFreqB = 164.81f; padTargetFreqC = 261.63f } // Am7
                                2 -> { padTargetFreqA = 174.61f; padTargetFreqB = 220.00f; padTargetFreqC = 329.63f } // Fmaj7
                                else -> { padTargetFreqA = 146.83f; padTargetFreqB = 220.00f; padTargetFreqC = 329.63f } // Dm9
                            }
                            // Occasional soft music box tone
                            if (allowMusic) {
                                val bellFreq = pentatonicScale[rng.nextInt(3, pentatonicScale.size)]
                                spawnVoice(VoiceKind.SEED_SHIMMER, bellFreq, bellFreq, 2.1f, 0.045f * s.musicVolume)
                            }
                        }
                        padPhaseA = (padPhaseA + twoPi * padTargetFreqA * dt) % twoPi
                        padPhaseB = (padPhaseB + twoPi * padTargetFreqB * dt) % twoPi
                        padPhaseC = (padPhaseC + twoPi * padTargetFreqC * dt) % twoPi
                        val breathe = 0.60f + 0.40f * sin(ambientClock * 0.32f)
                        val pad = (sin(padPhaseA) * 0.48f + sin(padPhaseB) * 0.32f + sin(padPhaseC) * 0.20f)
                        sample += pad * breathe * musicGain
                    }

                    // 3. Polyphonic interactive SFX voices
                    if (sfxScale > 0.001f || allowMusic) {
                        var voiceSum = 0f
                        synchronized(voiceLock) {
                            for (v in voices) {
                                if (!v.active) continue
                                if (v.delaySeconds > 0f) {
                                    v.delaySeconds -= dt
                                    continue
                                }
                                v.ageSeconds += dt
                                if (v.ageSeconds >= v.durationSeconds) {
                                    v.active = false
                                    continue
                                }
                                val t = v.ageSeconds / v.durationSeconds
                                when (v.kind) {
                                    VoiceKind.WATER_DROP -> {
                                        // Smooth rising pitch bubble drop with soft exponential envelope
                                        val freq = v.baseFreq + (v.endFreq - v.baseFreq) * (1f - exp(-t * 4.5f))
                                        v.phase += twoPi * freq * dt
                                        val env = (t / 0.04f).coerceAtMost(1f) * exp(-t * 5.2f)
                                        voiceSum += sin(v.phase) * env * v.gain * sfxScale
                                    }
                                    VoiceKind.CHIME -> {
                                        v.phase += twoPi * v.baseFreq * dt
                                        v.phase2 += twoPi * (v.baseFreq * 2.0f) * dt
                                        val env = (t / 0.015f).coerceAtMost(1f) * exp(-t * 3.2f)
                                        val tone = sin(v.phase) * 0.78f + sin(v.phase2) * 0.22f * exp(-t * 5f)
                                        voiceSum += tone * env * v.gain * sfxScale
                                    }
                                    VoiceKind.SEED_SHIMMER -> {
                                        v.phase += twoPi * v.baseFreq * dt
                                        val env = (t / 0.08f).coerceAtMost(1f) * exp(-t * 2.8f)
                                        voiceSum += sin(v.phase) * env * v.gain
                                    }
                                    VoiceKind.UI_TAP -> {
                                        val freq = v.baseFreq + (v.endFreq - v.baseFreq) * t
                                        v.phase += twoPi * freq * dt
                                        val env = (t / 0.08f).coerceAtMost(1f) * exp(-t * 7.5f)
                                        voiceSum += sin(v.phase) * env * v.gain * sfxScale
                                    }
                                }
                            }
                        }
                        sample += voiceSum
                    }

                    // Soft clip limiter to prevent any digital distortion
                    val clamped = sample.coerceIn(-0.92f, 0.92f)
                    pcm[i] = (clamped * 32767f).toInt().toShort()
                }

                track.write(pcm, 0, pcm.size)
            }
        } catch (_: Throwable) {
            // Audio fails silently if device audio subsystem is unavailable
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }
}
