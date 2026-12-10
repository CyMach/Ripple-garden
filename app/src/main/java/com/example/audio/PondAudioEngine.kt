package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.AudioMode
import com.example.model.PondTheme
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
 * Live immutable snapshot of pond state that continuously shapes the procedural music
 * (vertical harmonic bloom layering, horizontal melodic pacing, theme key, and celebration resolve).
 */
data class MusicContext(
    val theme: PondTheme = PondTheme.TWILIGHT,
    val bloomProgress: Float = 0f,
    val pondActivity: Float = 0f,
    val harmonicTension: Float = 0f,
    val isCelebration: Boolean = false,
    val isSubdued: Boolean = false
)

/**
 * Lush, 100% offline real-time stereo gameplay-adaptive procedural music & sound engine.
 * Uses a lock-free voice spawn queue and zero-allocation audio loop so UI taps and water
 * ripples never block, while every creature tap, bell, and bloom harmonizes with the live score.
 */
class PondAudioEngine {

    private val sampleRate = 22050
    private val frameCount = 512 // ~23ms crisp water droplet latency
    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private val settingsRef = AtomicReference(UserSettings())
    private val musicContextRef = AtomicReference(MusicContext())

    private var audioThread: Thread? = null

    private enum class VoiceKind { WATER_DROP, WATER_SKIM, CHIME, HARP_PLUCK, CELESTA, SEED_SHIMMER, UI_TAP }

    private class PendingVoice(
        val kind: VoiceKind,
        val baseFreq: Float,
        val endFreq: Float,
        val duration: Float,
        val gain: Float,
        val pan: Float,
        val delay: Float,
        val isMusicLayer: Boolean = false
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
        var isMusicLayer = false
    }

    // Owned exclusively by the audio thread — zero locking during sample synthesis!
    private val voices = Array(28) { SynthVoice() }
    private val spawnQueue = ConcurrentLinkedQueue<PendingVoice>()

    // 3 Theme-matched harmonic worlds (11 ascending scale tones each)
    // 0: Morning & Sakura Spring — Sunlit C Lydian/Major pentatonic
    private val sunlitScale = floatArrayOf(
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

    // 1: Twilight & Autumn Maple — Warm D Dorian / F Major
    private val duskScale = floatArrayOf(
        293.66f, // D4
        329.63f, // E4
        349.23f, // F4
        440.00f, // A4
        493.88f, // B4
        523.25f, // C5
        587.33f, // D5
        659.25f, // E5
        698.46f, // F5
        880.00f, // A5
        1046.50f // C6
    )

    // 2: Moonlit & Winter Lanterns — Serene A Aeolian / E Minor
    private val nocturnalScale = floatArrayOf(
        246.94f, // B3
        293.66f, // D4
        329.63f, // E4
        392.00f, // G4
        440.00f, // A4
        493.88f, // B4
        587.33f, // D5
        659.25f, // E5
        783.99f, // G5
        880.00f, // A5
        987.77f  // B5
    )

    private fun harmonicFamilyFor(theme: PondTheme): Int = when (theme) {
        PondTheme.MORNING, PondTheme.SAKURA_SPRING -> 0
        PondTheme.TWILIGHT, PondTheme.AUTUMN_MAPLE -> 1
        PondTheme.MOONLIT, PondTheme.WINTER_LANTERNS -> 2
    }

    private fun scaleFor(theme: PondTheme): FloatArray = when (harmonicFamilyFor(theme)) {
        0 -> sunlitScale
        1 -> duskScale
        else -> nocturnalScale
    }

    fun updateSettings(settings: UserSettings) {
        settingsRef.set(settings)
    }

    fun updateMusicContext(context: MusicContext) {
        musicContextRef.set(context)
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
        if (p > 0.30f) {
            val scale = scaleFor(musicContextRef.get().theme)
            val swellNote = scale[0] * 0.5f
            enqueueVoice(
                kind = VoiceKind.SEED_SHIMMER,
                baseFreq = swellNote,
                endFreq = swellNote,
                duration = 0.65f + p * 0.25f,
                gain = 0.09f * p * s.sfxVolume,
                pan = pan
            )
        }
    }

    fun playChargeReadyCue(normalizedX: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val scale = scaleFor(musicContextRef.get().theme)
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 0.9f).coerceIn(-0.55f, 0.55f)
        enqueueVoice(
            kind = VoiceKind.CELESTA,
            baseFreq = scale[6],
            endFreq = scale[6],
            duration = 0.55f,
            gain = 0.065f,
            pan = pan
        )
    }

    fun playKoiInteract(normalizedX: Float, variant: Int, isPlayful: Boolean) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val scale = scaleFor(musicContextRef.get().theme)
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.15f).coerceIn(-0.68f, 0.68f)
        val baseIdx = (variant.mod(3) * 2 + 1).coerceIn(0, scale.size - 3)
        if (isPlayful) {
            // Warm liquid harp double-note ascending in the pond's active scale
            enqueueVoice(VoiceKind.HARP_PLUCK, scale[baseIdx], scale[baseIdx], 1.15f, 0.16f, pan = pan)
            enqueueVoice(VoiceKind.HARP_PLUCK, scale[baseIdx + 2], scale[baseIdx + 2], 1.25f, 0.12f, pan = -pan * 0.35f, delay = 0.085f)
        } else {
            // Soft descending water-glide whisper when startled
            enqueueVoice(VoiceKind.WATER_SKIM, scale[baseIdx + 1], scale[baseIdx] * 0.92f, 0.28f, 0.10f, pan = pan)
        }
    }

    fun playDragonflyFlutter(normalizedX: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val scale = scaleFor(musicContextRef.get().theme)
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.2f).coerceIn(-0.70f, 0.70f)
        // Airy crystalline upper-register celesta flutter triad
        enqueueVoice(VoiceKind.CELESTA, scale[7], scale[7], 0.95f, 0.115f, pan = pan)
        enqueueVoice(VoiceKind.CELESTA, scale[9], scale[9], 1.05f, 0.095f, pan = (pan + 0.18f).coerceIn(-0.7f, 0.7f), delay = 0.065f)
        enqueueVoice(VoiceKind.CELESTA, scale[10], scale[10], 1.25f, 0.070f, pan = (pan - 0.15f).coerceIn(-0.7f, 0.7f), delay = 0.135f)
    }

    fun playResonanceBell(normalizedX: Float, pitchIndex: Int) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val scale = scaleFor(musicContextRef.get().theme)
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.0f).coerceIn(-0.6f, 0.6f)
        val scaleIdx = (pitchIndex.mod(scale.size - 3) + 1)
        val root = scale[scaleIdx]
        enqueueVoice(VoiceKind.CHIME, root, root, 2.40f, 0.21f, pan = pan)
        enqueueVoice(VoiceKind.CHIME, root * 1.5f, root * 1.5f, 1.70f, 0.088f, pan = -pan * 0.4f, delay = 0.025f)
        enqueueVoice(VoiceKind.SEED_SHIMMER, root * 2.0f, root * 2.0f, 2.15f, 0.055f * s.sfxVolume, pan = pan * 0.5f)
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
        val scale = scaleFor(musicContextRef.get().theme)
        val note = scale[(intensity * 6f).toInt().coerceIn(0, 6)]
        enqueueVoice(
            kind = VoiceKind.SEED_SHIMMER,
            baseFreq = note * 1.5f,
            endFreq = note * 1.5f,
            duration = 0.45f,
            gain = 0.062f * intensity.coerceIn(0.2f, 1f),
            pan = (intensity - 0.5f) * 0.5f
        )
    }

    fun playFlowerBloom(flowerIndex: Int, harmonicChain: Int = 1) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val scale = scaleFor(musicContextRef.get().theme)
        val chainLift = (harmonicChain - 1).coerceIn(0, 3)
        val idx = (flowerIndex * 2 + 2 + chainLift) % (scale.size - 1)
        val root = scale[idx]
        val pan = if (flowerIndex % 2 == 0) -0.22f else 0.22f
        enqueueVoice(VoiceKind.CHIME, root, root, 1.95f, 0.20f, pan = pan)
        enqueueVoice(VoiceKind.HARP_PLUCK, root * 1.5f, root * 1.5f, 1.65f, 0.125f, pan = -pan, delay = 0.06f)
        enqueueVoice(VoiceKind.SEED_SHIMMER, root * 2.0f, root * 2.0f, 2.05f, 0.065f, pan = 0f, delay = 0.11f)
        if (harmonicChain >= 2) {
            // Radiant fifth-above-octave crystalline shimmer for Harmonic Bloom combos
            enqueueVoice(VoiceKind.CELESTA, root * 2.5f, root * 2.5f, 2.10f, 0.095f, pan = pan * 0.6f, delay = 0.15f)
        }
    }

    fun playLevelComplete() {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val scale = scaleFor(musicContextRef.get().theme)
        val arpeggio = intArrayOf(0, 2, 3, 5, 7, 9)
        arpeggio.forEachIndexed { i, scaleIndex ->
            val freq = scale[scaleIndex]
            val pan = -0.35f + (i.toFloat() / arpeggio.lastIndex) * 0.70f
            enqueueVoice(
                kind = if (i % 2 == 0) VoiceKind.CHIME else VoiceKind.HARP_PLUCK,
                baseFreq = freq,
                endFreq = freq,
                duration = 2.35f,
                gain = 0.145f,
                pan = pan,
                delay = i * 0.105f
            )
        }
    }

    fun playUiTap() {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        enqueueVoice(VoiceKind.UI_TAP, 510f, 360f, 0.075f, 0.105f, pan = 0f)
    }

    private fun enqueueVoice(
        kind: VoiceKind,
        baseFreq: Float,
        endFreq: Float,
        duration: Float,
        gain: Float,
        pan: Float = 0f,
        delay: Float = 0f,
        isMusicLayer: Boolean = false
    ) {
        if (spawnQueue.size > 28) return
        spawnQueue.offer(
            PendingVoice(
                kind = kind,
                baseFreq = baseFreq,
                endFreq = endFreq,
                duration = duration,
                gain = gain,
                pan = pan.coerceIn(-1f, 1f),
                delay = delay,
                isMusicLayer = isMusicLayer
            )
        )
    }

    private fun activateVoiceOnAudioThread(p: PendingVoice) {
        activateRawVoiceOnAudioThread(
            kind = p.kind,
            baseFreq = p.baseFreq,
            endFreq = p.endFreq,
            duration = p.duration,
            gain = p.gain,
            pan = p.pan,
            delay = p.delay,
            isMusicLayer = p.isMusicLayer
        )
    }

    // Allocation-free helper used directly inside the audio loop for adaptive melodic notes
    private fun activateRawVoiceOnAudioThread(
        kind: VoiceKind,
        baseFreq: Float,
        endFreq: Float,
        duration: Float,
        gain: Float,
        pan: Float,
        delay: Float,
        isMusicLayer: Boolean
    ) {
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
        target.kind = kind
        target.baseFreq = baseFreq
        target.endFreq = endFreq
        target.durationSeconds = duration
        target.gain = gain
        target.pan = pan.coerceIn(-1f, 1f)
        target.ageSeconds = 0f
        target.phase = 0f
        target.phase2 = 0f
        target.phase3 = 0f
        target.delaySeconds = delay
        target.isMusicLayer = isMusicLayer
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

        // Stereo cross-fed warm courtyard reverb delay buffers (zero allocations after init)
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

        // Adaptive 4-voice wide stereo harmonic pad + upper bloom & tension voices
        var padPhaseA = 0f
        var padPhaseB = 0f
        var padPhaseC = 0f
        var padPhaseD = 0f
        var padPhaseDetune = 0f
        var padPhaseTension = 0f

        var chordTimer = 2.0f
        var melodyTimer = 1.6f
        var chordIndex = 0
        var lastFamily = -1
        var lastCelebration = false

        var targetA = 146.83f
        var targetB = 220.00f
        var targetC = 329.63f
        var targetD = 440.00f
        var curA = targetA
        var curB = targetB
        var curC = targetC
        var curD = targetD

        // Smooth adaptive musical dimensions (zero discontinuities)
        var smoothedBloom = 0f
        var smoothedActivity = 0f
        var smoothedTension = 0f
        var smoothedSubdued = 0f
        var smoothedCelebration = 0f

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

                val ctx = musicContextRef.get()
                val family = harmonicFamilyFor(ctx.theme)
                val activeScale = when (family) {
                    0 -> sunlitScale
                    1 -> duskScale
                    else -> nocturnalScale
                }

                // Trigger smooth harmonic pivot immediately on theme switch or celebration bloom
                if (family != lastFamily || (ctx.isCelebration && !lastCelebration)) {
                    lastFamily = family
                    lastCelebration = ctx.isCelebration
                    chordIndex = 0
                    chordTimer = 0.01f
                } else if (!ctx.isCelebration && lastCelebration) {
                    lastCelebration = false
                }

                val allowMusic = s.audioMode == AudioMode.MUSIC_AND_EFFECTS && s.musicVolume > 0.01f
                val allowSfx = s.audioMode == AudioMode.MUSIC_AND_EFFECTS && s.sfxVolume > 0.01f
                val ambientGain = s.ambientVolume * 0.095f
                val musicGainBase = if (allowMusic) s.musicVolume * 0.086f else 0f
                val sfxScale = if (allowSfx) s.sfxVolume else 0f
                val musicVoiceScale = if (allowMusic) s.musicVolume else 0f

                val targetSubdued = if (ctx.isSubdued) 1f else 0f
                val targetCeleb = if (ctx.isCelebration) 1f else 0f

                for (f in 0 until frameCount) {
                    ambientClock += dt
                    var dryL = 0f
                    var dryR = 0f
                    var reverbSendL = 0f
                    var reverbSendR = 0f

                    // Velvety exponential smoothing of live gameplay telemetry
                    smoothedBloom += (ctx.bloomProgress - smoothedBloom) * 0.00025f
                    smoothedActivity += (ctx.pondActivity - smoothedActivity) * 0.00035f
                    smoothedTension += (ctx.harmonicTension - smoothedTension) * 0.00050f
                    smoothedSubdued += (targetSubdued - smoothedSubdued) * 0.00030f
                    smoothedCelebration += (targetCeleb - smoothedCelebration) * 0.00035f

                    // 1. Stereo ambient soundscape bed (water softens subtly when pond is calm, shimmers gently with flow)
                    if (ambientGain > 0.0005f) {
                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        val baseCutoff = when (s.soundscapeStyle) {
                            SoundscapeStyle.SPRING_RAIN -> 0.085f
                            SoundscapeStyle.FROST_HARP -> 0.062f
                            SoundscapeStyle.BAMBOO_CHIMES -> 0.036f
                            SoundscapeStyle.TRANQUIL_POND -> 0.042f
                        }
                        val cutoff = baseCutoff + smoothedActivity * 0.018f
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
                            activateRawVoiceOnAudioThread(
                                VoiceKind.WATER_SKIM, rainFreq, rainFreq * 1.45f,
                                0.14f, 0.055f * s.ambientVolume, rainPan, 0f, isMusicLayer = false
                            )
                        }
                    }

                    // 2. Gameplay-adaptive 4-voice harmonic pad + flowing procedural counterpoint
                    if (musicGainBase > 0.0005f) {
                        chordTimer -= dt
                        if (chordTimer <= 0f) {
                            chordTimer = (7.4f - smoothedActivity * 2.4f).coerceIn(4.6f, 8.2f) + rng.nextFloat() * 2.2f
                            chordIndex = if (ctx.isCelebration) 0 else (chordIndex + 1 + rng.nextInt(2)) % 4
                            when (family) {
                                0 -> when (chordIndex) { // Sunlit C Lydian / Major
                                    0 -> { targetA = 130.81f; targetB = 196.00f; targetC = 293.66f; targetD = 329.63f } // Cmaj9
                                    1 -> { targetA = 196.00f; targetB = 246.94f; targetC = 329.63f; targetD = 440.00f } // G6/9
                                    2 -> { targetA = 174.61f; targetB = 220.00f; targetC = 329.63f; targetD = 392.00f } // Fmaj9
                                    else -> { targetA = 110.00f; targetB = 164.81f; targetC = 246.94f; targetD = 329.63f } // Am9
                                }
                                1 -> when (chordIndex) { // Warm Dusk D Dorian / F Major
                                    0 -> { targetA = 146.83f; targetB = 220.00f; targetC = 261.63f; targetD = 329.63f } // Dm9
                                    1 -> { targetA = 116.54f; targetB = 174.61f; targetC = 220.00f; targetD = 293.66f } // Bbmaj7
                                    2 -> { targetA = 174.61f; targetB = 220.00f; targetC = 261.63f; targetD = 329.63f } // Fmaj7
                                    else -> { targetA = 130.81f; targetB = 196.00f; targetC = 261.63f; targetD = 329.63f } // Cmaj
                                }
                                else -> when (chordIndex) { // Moonlit A Aeolian / E Minor
                                    0 -> { targetA = 110.00f; targetB = 164.81f; targetC = 246.94f; targetD = 329.63f } // Am9
                                    1 -> { targetA = 174.61f; targetB = 220.00f; targetC = 261.63f; targetD = 329.63f } // Fmaj7
                                    2 -> { targetA = 164.81f; targetB = 246.94f; targetC = 293.66f; targetD = 392.00f } // Em7
                                    else -> { targetA = 196.00f; targetB = 246.94f; targetC = 293.66f; targetD = 392.00f } // G6
                                }
                            }
                        }

                        // Horizontal adaptive phrasing: flows gently with ripples & seed motion, breathes slowly in stillness
                        melodyTimer -= dt
                        if (melodyTimer <= 0f) {
                            val activeBoost = (1f - smoothedSubdued * 0.72f)
                            val baseInterval = when (s.soundscapeStyle) {
                                SoundscapeStyle.BAMBOO_CHIMES -> 3.6f
                                SoundscapeStyle.FROST_HARP -> 3.9f
                                else -> 5.2f
                            }
                            val dynamicSpan = (baseInterval - smoothedActivity * 2.1f - smoothedBloom * 0.85f + smoothedSubdued * 2.0f)
                                .coerceIn(1.85f, 6.8f)
                            melodyTimer = dynamicSpan + rng.nextFloat() * 1.9f

                            val bellPan = (rng.nextFloat() - 0.5f) * 0.86f
                            val layerGain = (0.046f + smoothedBloom * 0.028f + smoothedActivity * 0.022f) * activeBoost
                            if (layerGain > 0.01f) {
                                // Choose upper harmonic register as flowers bloom!
                                val minNoteIdx = if (smoothedBloom > 0.45f) 3 else 1
                                val maxNoteIdx = if (smoothedBloom > 0.30f || smoothedCelebration > 0.3f) activeScale.size else 7
                                val noteIdx = rng.nextInt(minNoteIdx, maxNoteIdx.coerceAtLeast(minNoteIdx + 1))
                                val noteFreq = activeScale[noteIdx]

                                when (s.soundscapeStyle) {
                                    SoundscapeStyle.BAMBOO_CHIMES -> {
                                        activateRawVoiceOnAudioThread(
                                            VoiceKind.HARP_PLUCK, noteFreq, noteFreq,
                                            1.45f, layerGain * 1.35f, bellPan, 0f, isMusicLayer = true
                                        )
                                    }
                                    SoundscapeStyle.FROST_HARP -> {
                                        activateRawVoiceOnAudioThread(
                                            VoiceKind.CELESTA, noteFreq, noteFreq,
                                            2.15f, layerGain * 1.15f, bellPan, 0f, isMusicLayer = true
                                        )
                                    }
                                    else -> {
                                        val voiceKind = if (smoothedActivity > 0.32f || smoothedBloom > 0.45f) {
                                            VoiceKind.HARP_PLUCK
                                        } else {
                                            VoiceKind.SEED_SHIMMER
                                        }
                                        activateRawVoiceOnAudioThread(
                                            voiceKind, noteFreq, noteFreq,
                                            2.15f, layerGain * 1.2f, bellPan, 0f, isMusicLayer = true
                                        )
                                    }
                                }

                                // Soft answering harmonic counterpoint note when pond is blooming or active!
                                if ((smoothedBloom > 0.35f || smoothedActivity > 0.42f || smoothedCelebration > 0.4f) &&
                                    smoothedSubdued < 0.5f && rng.nextFloat() < 0.62f
                                ) {
                                    val answerIdx = (noteIdx + 2).coerceAtMost(activeScale.size - 1)
                                    val answerFreq = activeScale[answerIdx]
                                    activateRawVoiceOnAudioThread(
                                        VoiceKind.CELESTA, answerFreq, answerFreq,
                                        1.85f, layerGain * 0.78f, -bellPan * 0.7f, 0.36f, isMusicLayer = true
                                    )
                                }
                            }
                        }

                        // Smooth chord frequency glide
                        curA += (targetA - curA) * 0.00055f
                        curB += (targetB - curB) * 0.00055f
                        curC += (targetC - curC) * 0.00055f
                        curD += (targetD - curD) * 0.00055f

                        padPhaseA = (padPhaseA + twoPi * curA * dt) % twoPi
                        padPhaseB = (padPhaseB + twoPi * curB * dt) % twoPi
                        padPhaseC = (padPhaseC + twoPi * curC * dt) % twoPi
                        padPhaseD = (padPhaseD + twoPi * curD * dt) % twoPi
                        padPhaseDetune = (padPhaseDetune + twoPi * (curB * 1.0032f) * dt) % twoPi
                        padPhaseTension = (padPhaseTension + twoPi * (curD * 1.5f) * dt) % twoPi

                        val breatheSpeed = 0.26f + smoothedActivity * 0.14f
                        val breathe = 0.64f + 0.36f * sin(ambientClock * breatheSpeed)
                        val bloomLayerWeight = (0.08f + smoothedBloom * 0.24f + smoothedCelebration * 0.16f) * (1f - smoothedSubdued * 0.5f)
                        val tensionShimmer = smoothedTension * 0.12f * (1f - smoothedSubdued)
                        val effectiveMusicGain = musicGainBase * (1f - smoothedSubdued * 0.24f + smoothedCelebration * 0.14f)

                        val padL = (sin(padPhaseA) * 0.42f +
                            sin(padPhaseB) * 0.27f +
                            sin(padPhaseC) * 0.21f +
                            sin(padPhaseD) * bloomLayerWeight +
                            sin(padPhaseTension) * tensionShimmer) * breathe * effectiveMusicGain
                        val padR = (sin(padPhaseA) * 0.42f +
                            sin(padPhaseDetune) * 0.27f +
                            sin(padPhaseC) * 0.21f +
                            sin(padPhaseD + 0.45f) * bloomLayerWeight +
                            sin(padPhaseTension + 0.9f) * tensionShimmer) * breathe * effectiveMusicGain

                        dryL += padL
                        dryR += padR
                        reverbSendL += padL * 0.18f
                        reverbSendR += padR * 0.18f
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
                            val volScale = if (v.isMusicLayer) musicVoiceScale else sfxScale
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
                                    tone * v.gain * volScale
                                }
                                VoiceKind.WATER_SKIM -> {
                                    val freq = v.baseFreq + (v.endFreq - v.baseFreq) * t
                                    v.phase += twoPi * freq * dt
                                    val env = (t / 0.12f).coerceAtMost(1f) * exp(-t * 6.0f)
                                    sin(v.phase) * env * v.gain * (if (volScale > 0.01f) volScale else 0.7f)
                                }
                                VoiceKind.CHIME -> {
                                    v.phase += twoPi * v.baseFreq * dt
                                    v.phase2 += twoPi * (v.baseFreq * 2.0f) * dt
                                    v.phase3 += twoPi * (v.baseFreq * 3.0f) * dt
                                    val env = (t / 0.012f).coerceAtMost(1f) * exp(-t * 2.9f)
                                    val tone = sin(v.phase) * 0.72f +
                                        sin(v.phase2) * 0.20f * exp(-t * 4.2f) +
                                        sin(v.phase3) * 0.08f * exp(-t * 7.0f)
                                    tone * env * v.gain * volScale
                                }
                                VoiceKind.HARP_PLUCK -> {
                                    v.phase += twoPi * v.baseFreq * dt
                                    v.phase2 += twoPi * (v.baseFreq * 2.0f) * dt
                                    v.phase3 += twoPi * (v.baseFreq * 3.0f) * dt
                                    val attack = (t / 0.008f).coerceAtMost(1f)
                                    val tone = sin(v.phase) * 0.68f * exp(-t * 3.4f) +
                                        sin(v.phase2) * 0.24f * exp(-t * 6.2f) +
                                        sin(v.phase3) * 0.08f * exp(-t * 10.5f)
                                    tone * attack * v.gain * volScale
                                }
                                VoiceKind.CELESTA -> {
                                    v.phase += twoPi * v.baseFreq * dt
                                    v.phase2 += twoPi * (v.baseFreq * 2.004f) * dt
                                    val env = (t / 0.018f).coerceAtMost(1f) * exp(-t * 3.2f)
                                    val tone = sin(v.phase) * 0.78f + sin(v.phase2) * 0.22f * exp(-t * 5.0f)
                                    tone * env * v.gain * volScale
                                }
                                VoiceKind.SEED_SHIMMER -> {
                                    v.phase += twoPi * v.baseFreq * dt
                                    val env = (t / 0.06f).coerceAtMost(1f) * exp(-t * 2.5f)
                                    val scaleFactor = if (v.isMusicLayer) musicVoiceScale else 1f
                                    sin(v.phase) * env * v.gain * scaleFactor
                                }
                                VoiceKind.UI_TAP -> {
                                    val freq = v.baseFreq + (v.endFreq - v.baseFreq) * t
                                    v.phase += twoPi * freq * dt
                                    val env = (t / 0.06f).coerceAtMost(1f) * exp(-t * 8.0f)
                                    sin(v.phase) * env * v.gain * volScale
                                }
                            }

                            val gainL = (1f - v.pan) * 0.5f + 0.25f
                            val gainR = (1f + v.pan) * 0.5f + 0.25f
                            val vL = monoSample * gainL
                            val vR = monoSample * gainR
                            dryL += vL
                            dryR += vR

                            if (v.kind != VoiceKind.UI_TAP) {
                                reverbSendL += vL * 0.46f
                                reverbSendR += vR * 0.46f
                            }
                        }
                    }

                    // 4. Cross-fed warm low-pass stereo courtyard reverb
                    val delayedL = revBufL[revIdxL]
                    val delayedR = revBufR[revIdxR]
                    revLpL += 0.24f * (delayedL - revLpL)
                    revLpR += 0.24f * (delayedR - revLpR)
                    revBufL[revIdxL] = (reverbSendL + revLpR * 0.45f).coerceIn(-0.9f, 0.9f)
                    revBufR[revIdxR] = (reverbSendR + revLpL * 0.45f).coerceIn(-0.9f, 0.9f)
                    revIdxL = (revIdxL + 1) % reverbLenL
                    revIdxR = (revIdxR + 1) % reverbLenR

                    val outL = (dryL + revLpL * 0.48f).coerceIn(-0.92f, 0.92f)
                    val outR = (dryR + revLpR * 0.48f).coerceIn(-0.92f, 0.92f)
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
