package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.AudioMode
import com.example.model.SoundscapeStyle
import com.example.model.UserSettings
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lush, 100% offline real-time stereo procedural sound engine for Ripple Garden.
 * Uses a lock-free voice spawn queue so UI taps and water ripples NEVER block on the audio thread.
 */
class PondAudioEngine {

    private val sampleRate = 22050
    private val frameCount = 512 // ~23ms crisp water droplet latency
    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private val settingsRef = AtomicReference(UserSettings())

    private var audioThread: Thread? = null

    private enum class VoiceKind { WATER_DROP, WATER_SKIM, CHIME, SEED_SHIMMER, UI_TAP }

    private class PendingVoice(
        val kind: VoiceKind,
        val baseFreq: Float,
        val endFreq: Float,
        val duration: Float,
        val gain: Float,
        val pan: Float,
        val delay: Float
    )

    private class SynthVoice {
        var active = false
        var kind = VoiceKind.WATER_DROP
        var ageSeconds = 0f
        var durationSeconds = 0.5f
        var baseFreq = 440f
        var endFreq = 660f
        var gain = 0.25f
        var pan = 0f // -1.0 left .. +1.0 right
        var phase = 0f
        var phase2 = 0f
        var phase3 = 0f
        var delaySeconds = 0f
    }

    // Owned exclusively by the audio thread — zero locking during sample synthesis!
    private val voices = Array(22) { SynthVoice() }
    private val spawnQueue = ConcurrentLinkedQueue<PendingVoice>()

    // Lydian-tinted pentatonic scale (C4..A5) for warm, transcendent, never-harsh chords
    private val pentatonicScale = floatArrayOf(
        261.63f, // C4
        293.66f, // D4
        329.63f, // E4
        392.00f, // G4
        440.00f, // A4
        493.88f, // B4
        523.25f, // C5
        587.33f, // D5
        659.25f, // E5
        783.99f, // G5
        880.00f  // A5
    )

    fun updateSettings(settings: UserSettings) {
        settingsRef.set(settings)
    }

    fun start() {
        if (running.getAndSet(true)) return
        paused.set(false)
        audioThread = Thread({ runAudioLoop() }, "RippleGardenStereoAudio").apply {
            priority = Thread.NORM_PRIORITY + 1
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

    fun playWaterTap(normalizedX: Float, normalizedY: Float, power: Float = 0f) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return

        val p = power.coerceIn(0f, 1f)
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.1f).coerceIn(-0.65f, 0.65f)
        val base = (295f - p * 85f) + (1f - normalizedY.coerceIn(0f, 1f)) * 165f + (normalizedX - 0.5f) * 36f
        enqueueVoice(
            kind = VoiceKind.WATER_DROP,
            baseFreq = base,
            endFreq = base * (1.72f - p * 0.22f),
            duration = 0.34f + p * 0.16f,
            gain = 0.24f + p * 0.09f,
            pan = pan
        )
        if (p > 0.32f) {
            enqueueVoice(
                kind = VoiceKind.SEED_SHIMMER,
                baseFreq = base * 0.5f,
                endFreq = base * 0.5f,
                duration = 0.55f + p * 0.25f,
                gain = 0.08f * p * s.sfxVolume,
                pan = pan
            )
        }
    }

    fun playResonanceBell(normalizedX: Float, pitchIndex: Int) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.0f).coerceIn(-0.6f, 0.6f)
        val scaleIdx = (pitchIndex.mod(pentatonicScale.size - 3) + 1)
        val root = pentatonicScale[scaleIdx]
        enqueueVoice(VoiceKind.CHIME, root, root, 2.35f, 0.21f, pan = pan)
        enqueueVoice(VoiceKind.CHIME, root * 1.5f, root * 1.5f, 1.65f, 0.085f, pan = -pan * 0.4f, delay = 0.025f)
        enqueueVoice(VoiceKind.SEED_SHIMMER, root * 2.0f, root * 2.0f, 2.10f, 0.055f * s.sfxVolume, pan = pan * 0.5f)
    }

    fun playWaterSkim(normalizedX: Float, normalizedY: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.1f).coerceIn(-0.65f, 0.65f)
        val base = 420f + (1f - normalizedY.coerceIn(0f, 1f)) * 220f
        enqueueVoice(
            kind = VoiceKind.WATER_SKIM,
            baseFreq = base,
            endFreq = base * 1.38f,
            duration = 0.20f,
            gain = 0.11f,
            pan = pan
        )
    }

    fun playSoftRaindrop(normalizedX: Float) {
        val s = settingsRef.get()
        if (s.audioMode == AudioMode.SILENT || s.ambientVolume <= 0.01f) return
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.3f).coerceIn(-0.7f, 0.7f)
        val base = 540f + (normalizedX * 380f)
        enqueueVoice(
            kind = VoiceKind.WATER_SKIM,
            baseFreq = base,
            endFreq = base * 1.48f,
            duration = 0.15f,
            gain = 0.075f * s.ambientVolume,
            pan = pan
        )
    }

    fun playSeedNudge(intensity: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val note = pentatonicScale[(intensity * 6f).toInt().coerceIn(0, 6)]
        enqueueVoice(
            kind = VoiceKind.SEED_SHIMMER,
            baseFreq = note * 1.5f,
            endFreq = note * 1.5f,
            duration = 0.45f,
            gain = 0.065f * intensity.coerceIn(0.2f, 1f),
            pan = (intensity - 0.5f) * 0.5f
        )
    }

    fun playFlowerBloom(flowerIndex: Int, harmonicChain: Int = 1) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val chainLift = (harmonicChain - 1).coerceIn(0, 3)
        val idx = (flowerIndex * 2 + 2 + chainLift) % (pentatonicScale.size - 1)
        val root = pentatonicScale[idx]
        val pan = if (flowerIndex % 2 == 0) -0.22f else 0.22f
        enqueueVoice(VoiceKind.CHIME, root, root, 1.85f, 0.20f, pan = pan)
        enqueueVoice(VoiceKind.CHIME, root * 1.5f, root * 1.5f, 1.55f, 0.115f, pan = -pan, delay = 0.06f)
        enqueueVoice(VoiceKind.SEED_SHIMMER, root * 2.0f, root * 2.0f, 1.95f, 0.065f, pan = 0f, delay = 0.11f)
        if (harmonicChain >= 2) {
            // Radiant fifth-above-octave shimmer for Harmonic Bloom combos
            enqueueVoice(VoiceKind.CHIME, root * 2.5f, root * 2.5f, 1.90f, 0.09f, pan = pan * 0.6f, delay = 0.16f)
        }
    }

    fun playLevelComplete() {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val arpeggio = intArrayOf(0, 2, 3, 5, 7, 9)
        arpeggio.forEachIndexed { i, scaleIndex ->
            val freq = pentatonicScale[scaleIndex]
            val pan = -0.35f + (i.toFloat() / arpeggio.lastIndex) * 0.70f
            enqueueVoice(
                kind = VoiceKind.CHIME,
                baseFreq = freq,
                endFreq = freq,
                duration = 2.25f,
                gain = 0.15f,
                pan = pan,
                delay = i * 0.11f
            )
        }
    }

    fun playUiTap() {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        enqueueVoice(VoiceKind.UI_TAP, 510f, 360f, 0.075f, 0.11f, pan = 0f)
    }

    private fun enqueueVoice(
        kind: VoiceKind,
        baseFreq: Float,
        endFreq: Float,
        duration: Float,
        gain: Float,
        pan: Float = 0f,
        delay: Float = 0f
    ) {
        if (spawnQueue.size > 24) return
        spawnQueue.offer(
            PendingVoice(
                kind = kind,
                baseFreq = baseFreq,
                endFreq = endFreq,
                duration = duration,
                gain = gain,
                pan = pan.coerceIn(-1f, 1f),
                delay = delay
            )
        )
    }

    private fun activateVoiceOnAudioThread(p: PendingVoice) {
        var slot: SynthVoice? = null
        var oldest: SynthVoice = voices[0]
        for (v in voices) {
            if (!v.active) {
                slot = v
                break
            }
            if (v.ageSeconds > oldest.ageSeconds) oldest = v
        }
        val target = slot ?: oldest
        target.kind = p.kind
        target.baseFreq = p.baseFreq
        target.endFreq = p.endFreq
        target.durationSeconds = p.duration
        target.gain = p.gain
        target.pan = p.pan
        target.ageSeconds = 0f
        target.phase = 0f
        target.phase2 = 0f
        target.phase3 = 0f
        target.delaySeconds = p.delay
        target.active = true
    }

    private fun runAudioLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(frameCount * 4)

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
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        val pcm = ShortArray(frameCount * 2)
        val dt = 1f / sampleRate
        val twoPi = (2.0 * PI).toFloat()
        val rng = Random(1337)

        // Stereo cross-fed warm reverb delay buffers (zero allocations after init)
        val reverbLenL = 6144 // ~278ms
        val reverbLenR = 8448 // ~383ms
        val revBufL = FloatArray(reverbLenL)
        val revBufR = FloatArray(reverbLenR)
        var revIdxL = 0
        var revIdxR = 0
        var revLpL = 0f
        var revLpR = 0f

        // Stereo pond water ambience filters
        var lp1L = 0f
        var lp2L = 0f
        var lp1R = 0f
        var lp2R = 0f
        var ambientClock = 0f

        // Lush wide stereo ambient pad oscillators
        var padPhaseA = 0f
        var padPhaseB = 0f
        var padPhaseC = 0f
        var padPhaseDetune = 0f
        var musicNoteTimer = 1.6f
        var chordIndex = 0
        var targetA = 130.81f
        var targetB = 196.00f
        var targetC = 293.66f
        var curA = targetA
        var curB = targetB
        var curC = targetC

        try {
            track.play()
            while (running.get()) {
                val s = settingsRef.get()
                if (paused.get() || s.audioMode == AudioMode.SILENT) {
                    while (spawnQueue.poll() != null) { /* drain while muted */ }
                    pcm.fill(0)
                    track.write(pcm, 0, pcm.size)
                    try {
                        Thread.sleep(25)
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }

                // Drain all pending voices ONCE per buffer — zero lock contention!
                while (true) {
                    val pending = spawnQueue.poll() ?: break
                    activateVoiceOnAudioThread(pending)
                }

                val allowMusic = s.audioMode == AudioMode.MUSIC_AND_EFFECTS && s.musicVolume > 0.01f
                val allowSfx = s.audioMode == AudioMode.MUSIC_AND_EFFECTS && s.sfxVolume > 0.01f
                val ambientGain = s.ambientVolume * 0.095f
                val musicGain = if (allowMusic) s.musicVolume * 0.082f else 0f
                val sfxScale = if (allowSfx) s.sfxVolume else 0f

                for (f in 0 until frameCount) {
                    ambientClock += dt
                    var dryL = 0f
                    var dryR = 0f
                    var reverbSendL = 0f
                    var reverbSendR = 0f

                    // 1. Stereo ambient soundscape bed
                    if (ambientGain > 0.0005f) {
                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        val cutoff = when (s.soundscapeStyle) {
                            SoundscapeStyle.SPRING_RAIN -> 0.085f
                            SoundscapeStyle.FROST_HARP -> 0.062f
                            SoundscapeStyle.BAMBOO_CHIMES -> 0.036f
                            SoundscapeStyle.TRANQUIL_POND -> 0.042f
                        }
                        lp1L += cutoff * (wL - lp1L)
                        lp2L += 0.016f * (lp1L - lp2L)
                        lp1R += cutoff * (wR - lp1R)
                        lp2R += 0.016f * (lp1R - lp2R)
                        val swellL = 0.65f + 0.35f * sin(ambientClock * 0.21f)
                        val swellR = 0.65f + 0.35f * sin(ambientClock * 0.21f + 0.8f)
                        val hissMix = if (s.soundscapeStyle == SoundscapeStyle.SPRING_RAIN) 0.42f else 0.20f
                        dryL += (lp2L * 2.1f + (lp1L - lp2L) * hissMix) * swellL * ambientGain
                        dryR += (lp2R * 2.1f + (lp1R - lp2R) * hissMix) * swellR * ambientGain

                        if (s.soundscapeStyle == SoundscapeStyle.SPRING_RAIN && rng.nextInt(14000) == 0) {
                            val rainFreq = 580f + rng.nextFloat() * 440f
                            val rainPan = (rng.nextFloat() - 0.5f) * 1.4f
                            activateVoiceOnAudioThread(
                                PendingVoice(VoiceKind.WATER_SKIM, rainFreq, rainFreq * 1.45f, 0.14f, 0.055f * s.ambientVolume, rainPan, 0f)
                            )
                        }
                    }

                    // 2. Lush wide stereo harmonic pad with soundscape-themed sparse chimes
                    if (musicGain > 0.0005f) {
                        musicNoteTimer -= dt
                        if (musicNoteTimer <= 0f) {
                            musicNoteTimer = when (s.soundscapeStyle) {
                                SoundscapeStyle.BAMBOO_CHIMES -> 3.4f + rng.nextFloat() * 2.8f
                                SoundscapeStyle.FROST_HARP -> 3.8f + rng.nextFloat() * 3.0f
                                else -> 5.0f + rng.nextFloat() * 3.8f
                            }
                            chordIndex = (chordIndex + 1 + rng.nextInt(2)) % 4
                            when (chordIndex) {
                                0 -> { targetA = 130.81f; targetB = 196.00f; targetC = 293.66f } // Cmaj9
                                1 -> { targetA = 110.00f; targetB = 164.81f; targetC = 246.94f } // Am9
                                2 -> { targetA = 174.61f; targetB = 220.00f; targetC = 329.63f } // Fmaj7
                                else -> { targetA = 146.83f; targetB = 220.00f; targetC = 329.63f } // Dm9
                            }
                            if (allowMusic) {
                                val bellPan = (rng.nextFloat() - 0.5f) * 0.8f
                                when (s.soundscapeStyle) {
                                    SoundscapeStyle.BAMBOO_CHIMES -> {
                                        val note = pentatonicScale[rng.nextInt(0, 6)]
                                        activateVoiceOnAudioThread(PendingVoice(VoiceKind.UI_TAP, note * 1.2f, note, 0.42f, 0.09f * s.musicVolume, bellPan, 0f))
                                    }
                                    SoundscapeStyle.FROST_HARP -> {
                                        val note = pentatonicScale[rng.nextInt(5, pentatonicScale.size)] * 1.5f
                                        activateVoiceOnAudioThread(PendingVoice(VoiceKind.CHIME, note, note, 2.6f, 0.048f * s.musicVolume, bellPan, 0f))
                                    }
                                    else -> {
                                        val bellFreq = pentatonicScale[rng.nextInt(3, pentatonicScale.size)]
                                        activateVoiceOnAudioThread(PendingVoice(VoiceKind.SEED_SHIMMER, bellFreq, bellFreq, 2.4f, 0.042f * s.musicVolume, bellPan, 0f))
                                    }
                                }
                            }
                        }
                        curA += (targetA - curA) * 0.0006f
                        curB += (targetB - curB) * 0.0006f
                        curC += (targetC - curC) * 0.0006f

                        padPhaseA = (padPhaseA + twoPi * curA * dt) % twoPi
                        padPhaseB = (padPhaseB + twoPi * curB * dt) % twoPi
                        padPhaseC = (padPhaseC + twoPi * curC * dt) % twoPi
                        padPhaseDetune = (padPhaseDetune + twoPi * (curB * 1.003f) * dt) % twoPi

                        val breathe = 0.62f + 0.38f * sin(ambientClock * 0.28f)
                        val padL = (sin(padPhaseA) * 0.46f + sin(padPhaseB) * 0.30f + sin(padPhaseC) * 0.24f) * breathe * musicGain
                        val padR = (sin(padPhaseA) * 0.46f + sin(padPhaseDetune) * 0.30f + sin(padPhaseC) * 0.24f) * breathe * musicGain
                        dryL += padL
                        dryR += padR
                    }

                    // 3. Spatially panned polyphonic voices (lock-free!)
                    if (sfxScale > 0.001f || allowMusic || ambientGain > 0.001f) {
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
                            val monoSample = when (v.kind) {
                                VoiceKind.WATER_DROP -> {
                                    val freq = v.baseFreq + (v.endFreq - v.baseFreq) * (1f - exp(-t * 4.8f))
                                    v.phase += twoPi * freq * dt
                                    v.phase2 += twoPi * (v.baseFreq * 0.52f) * dt
                                    v.phase3 += twoPi * (freq * 2.02f) * dt
                                    val envMain = (t / 0.03f).coerceAtMost(1f) * exp(-t * 5.4f)
                                    val envBody = (t / 0.015f).coerceAtMost(1f) * exp(-t * 9.0f)
                                    val tone = sin(v.phase) * 0.72f * envMain +
                                        sin(v.phase2) * 0.20f * envBody +
                                        sin(v.phase3) * 0.10f * envBody
                                    tone * v.gain * sfxScale
                                }
                                VoiceKind.WATER_SKIM -> {
                                    val freq = v.baseFreq + (v.endFreq - v.baseFreq) * t
                                    v.phase += twoPi * freq * dt
                                    val env = (t / 0.12f).coerceAtMost(1f) * exp(-t * 6.0f)
                                    sin(v.phase) * env * v.gain * (if (sfxScale > 0.01f) sfxScale else 0.7f)
                                }
                                VoiceKind.CHIME -> {
                                    v.phase += twoPi * v.baseFreq * dt
                                    v.phase2 += twoPi * (v.baseFreq * 2.0f) * dt
                                    v.phase3 += twoPi * (v.baseFreq * 3.0f) * dt
                                    val env = (t / 0.012f).coerceAtMost(1f) * exp(-t * 2.9f)
                                    val tone = sin(v.phase) * 0.72f +
                                        sin(v.phase2) * 0.20f * exp(-t * 4.2f) +
                                        sin(v.phase3) * 0.08f * exp(-t * 7.0f)
                                    tone * env * v.gain * sfxScale
                                }
                                VoiceKind.SEED_SHIMMER -> {
                                    v.phase += twoPi * v.baseFreq * dt
                                    val env = (t / 0.06f).coerceAtMost(1f) * exp(-t * 2.5f)
                                    sin(v.phase) * env * v.gain
                                }
                                VoiceKind.UI_TAP -> {
                                    val freq = v.baseFreq + (v.endFreq - v.baseFreq) * t
                                    v.phase += twoPi * freq * dt
                                    val env = (t / 0.06f).coerceAtMost(1f) * exp(-t * 8.0f)
                                    sin(v.phase) * env * v.gain * sfxScale
                                }
                            }

                            val gainL = (1f - v.pan) * 0.5f + 0.25f
                            val gainR = (1f + v.pan) * 0.5f + 0.25f
                            val vL = monoSample * gainL
                            val vR = monoSample * gainR
                            dryL += vL
                            dryR += vR

                            if (v.kind != VoiceKind.UI_TAP) {
                                reverbSendL += vL * 0.44f
                                reverbSendR += vR * 0.44f
                            }
                        }
                    }

                    // 4. Cross-fed warm low-pass stereo courtyard reverb
                    val delayedL = revBufL[revIdxL]
                    val delayedR = revBufR[revIdxR]
                    revLpL += 0.24f * (delayedL - revLpL)
                    revLpR += 0.24f * (delayedR - revLpR)
                    revBufL[revIdxL] = (reverbSendL + revLpR * 0.44f).coerceIn(-0.9f, 0.9f)
                    revBufR[revIdxR] = (reverbSendR + revLpL * 0.44f).coerceIn(-0.9f, 0.9f)
                    revIdxL = (revIdxL + 1) % reverbLenL
                    revIdxR = (revIdxR + 1) % reverbLenR

                    val outL = (dryL + revLpL * 0.46f).coerceIn(-0.92f, 0.92f)
                    val outR = (dryR + revLpR * 0.46f).coerceIn(-0.92f, 0.92f)
                    pcm[f * 2] = (outL * 32767f).toInt().toShort()
                    pcm[f * 2 + 1] = (outR * 32767f).toInt().toShort()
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
