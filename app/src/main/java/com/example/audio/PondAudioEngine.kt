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
import kotlin.math.abs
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
 * Studio-clean, 100% offline 44.1kHz stereo gameplay-adaptive procedural music & sound engine.
 * Features zero-click voice envelopes, generous jitter-free audio buffering, pure harmonic
 * ambient resonance (zero static/white-noise hiss), and lock-free voice spawning.
 */
class PondAudioEngine {

    private val sampleRate = 44100
    private val frameCount = 1024 // ~23.2ms per write chunk at 44.1kHz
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
        var phase = 0.0
        var phase2 = 0.0
        var phase3 = 0.0
        var delaySeconds = 0f
        var isMusicLayer = false
    }

    // Owned exclusively by the audio thread — zero locking during sample synthesis!
    private val voices = Array(28) { SynthVoice() }
    private val spawnQueue = ConcurrentLinkedQueue<PendingVoice>()

    // 3 Theme-matched harmonic worlds (11 ascending pure scale tones each)
    // 0: Morning & Sakura Spring — Sunlit C Major / Lydian pentatonic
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
            priority = Thread.MAX_PRIORITY - 1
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
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.0f).coerceIn(-0.62f, 0.62f)
        val base = (290f - p * 80f) + (1f - normalizedY.coerceIn(0f, 1f)) * 160f + (normalizedX - 0.5f) * 32f
        enqueueVoice(
            kind = VoiceKind.WATER_DROP,
            baseFreq = base,
            endFreq = base * (1.68f - p * 0.20f),
            duration = 0.34f + p * 0.16f,
            gain = 0.22f + p * 0.08f,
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
                gain = 0.08f * p,
                pan = pan
            )
        }
    }

    fun playChargeReadyCue(normalizedX: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val scale = scaleFor(musicContextRef.get().theme)
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 0.85f).coerceIn(-0.55f, 0.55f)
        enqueueVoice(
            kind = VoiceKind.CELESTA,
            baseFreq = scale[6],
            endFreq = scale[6],
            duration = 0.52f,
            gain = 0.06f,
            pan = pan
        )
    }

    fun playKoiInteract(normalizedX: Float, variant: Int, isPlayful: Boolean) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val scale = scaleFor(musicContextRef.get().theme)
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.05f).coerceIn(-0.65f, 0.65f)
        val baseIdx = (variant.mod(3) * 2 + 1).coerceIn(0, scale.size - 3)
        if (isPlayful) {
            enqueueVoice(VoiceKind.HARP_PLUCK, scale[baseIdx], scale[baseIdx], 1.15f, 0.145f, pan = pan)
            enqueueVoice(VoiceKind.HARP_PLUCK, scale[baseIdx + 2], scale[baseIdx + 2], 1.25f, 0.11f, pan = -pan * 0.35f, delay = 0.085f)
        } else {
            enqueueVoice(VoiceKind.WATER_SKIM, scale[baseIdx + 1], scale[baseIdx] * 0.92f, 0.26f, 0.085f, pan = pan)
        }
    }

    fun playDragonflyFlutter(normalizedX: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val scale = scaleFor(musicContextRef.get().theme)
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.1f).coerceIn(-0.65f, 0.65f)
        enqueueVoice(VoiceKind.CELESTA, scale[7], scale[7], 0.90f, 0.10f, pan = pan)
        enqueueVoice(VoiceKind.CELESTA, scale[9], scale[9], 1.00f, 0.085f, pan = (pan + 0.18f).coerceIn(-0.65f, 0.65f), delay = 0.065f)
        enqueueVoice(VoiceKind.CELESTA, scale[10], scale[10], 1.20f, 0.062f, pan = (pan - 0.15f).coerceIn(-0.65f, 0.65f), delay = 0.135f)
    }

    fun playResonanceBell(normalizedX: Float, pitchIndex: Int) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val scale = scaleFor(musicContextRef.get().theme)
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 0.95f).coerceIn(-0.6f, 0.6f)
        val scaleIdx = (pitchIndex.mod(scale.size - 3) + 1)
        val root = scale[scaleIdx]
        enqueueVoice(VoiceKind.CHIME, root, root, 2.30f, 0.19f, pan = pan)
        enqueueVoice(VoiceKind.CHIME, root * 1.5f, root * 1.5f, 1.65f, 0.082f, pan = -pan * 0.4f, delay = 0.025f)
        enqueueVoice(VoiceKind.SEED_SHIMMER, root * 2.0f, root * 2.0f, 2.00f, 0.048f, pan = pan * 0.5f)
    }

    fun playWaterSkim(normalizedX: Float, normalizedY: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.0f).coerceIn(-0.62f, 0.62f)
        val base = 410f + (1f - normalizedY.coerceIn(0f, 1f)) * 210f
        enqueueVoice(
            kind = VoiceKind.WATER_SKIM,
            baseFreq = base,
            endFreq = base * 1.36f,
            duration = 0.19f,
            gain = 0.095f,
            pan = pan
        )
    }

    fun playSoftRaindrop(normalizedX: Float) {
        val s = settingsRef.get()
        if (s.audioMode == AudioMode.SILENT || s.ambientVolume <= 0.01f) return
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.2f).coerceIn(-0.68f, 0.68f)
        val base = 520f + (normalizedX * 340f)
        enqueueVoice(
            kind = VoiceKind.WATER_SKIM,
            baseFreq = base,
            endFreq = base * 1.44f,
            duration = 0.15f,
            gain = 0.068f * s.ambientVolume,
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
            duration = 0.42f,
            gain = 0.052f * intensity.coerceIn(0.2f, 1f),
            pan = (intensity - 0.5f) * 0.45f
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
        enqueueVoice(VoiceKind.CHIME, root, root, 1.90f, 0.185f, pan = pan)
        enqueueVoice(VoiceKind.HARP_PLUCK, root * 1.5f, root * 1.5f, 1.60f, 0.115f, pan = -pan, delay = 0.06f)
        enqueueVoice(VoiceKind.SEED_SHIMMER, root * 2.0f, root * 2.0f, 1.95f, 0.055f, pan = 0f, delay = 0.11f)
        if (harmonicChain >= 2) {
            enqueueVoice(VoiceKind.CELESTA, root * 2.5f, root * 2.5f, 2.00f, 0.082f, pan = pan * 0.6f, delay = 0.15f)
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
                duration = 2.25f,
                gain = 0.135f,
                pan = pan,
                delay = i * 0.105f
            )
        }
    }

    fun playUiTap() {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        enqueueVoice(VoiceKind.UI_TAP, 510f, 360f, 0.072f, 0.095f, pan = 0f)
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
        target.phase = 0.0
        target.phase2 = 0.0
        target.phase3 = 0.0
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

        // Generous 4x buffer completely eliminates audio thread underrun crackles & pops
        val trackBufferBytes = maxOf(minBufBytes * 4, frameCount * 4 * 4)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(trackBufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        val pcm = ShortArray(frameCount * 2)
        val dt = 1f / sampleRate
        val dtDouble = 1.0 / sampleRate
        val twoPi = 2.0 * PI
        val rng = Random(1337)

        // Warm stereo courtyard reverb delay buffers sized for 44.1kHz (~265ms L, ~365ms R)
        val reverbLenL = 11700
        val reverbLenR = 16100
        val revBufL = FloatArray(reverbLenL)
        val revBufR = FloatArray(reverbLenR)
        var revIdxL = 0
        var revIdxR = 0
        var revLpL = 0f
        var revLpR = 0f
        // Gentle DC blocker on reverb return to prevent sub-audible drift
        var dcPrevL = 0f
        var dcOutL = 0f
        var dcPrevR = 0f
        var dcOutR = 0f

        // Pure harmonic pond ambience (warm low water resonance + occasional soft raindrop) — ZERO static hiss!
        var ambPhase1 = 0.0
        var ambPhase2 = 0.0
        var ambDropTimer = 2.8f
        var ambientClock = 0.0

        // Adaptive 4-voice wide stereo harmonic pad (Double phase accumulators = pure drift-free sines)
        var padPhaseA = 0.0
        var padPhaseB = 0.0
        var padPhaseC = 0.0
        var padPhaseD = 0.0
        var padPhaseDetune = 0.0

        var chordTimer = 2.0f
        var melodyTimer = 1.6f
        var chordIndex = 0
        var lastFamily = -1
        var lastCelebration = false

        var targetA = 146.83f
        var targetB = 220.00f
        var targetC = 261.63f
        var targetD = 329.63f
        var curA = targetA
        var curB = targetB
        var curC = targetC
        var curD = targetD

        // Smooth adaptive musical dimensions & master click-free fade
        var smoothedBloom = 0f
        var smoothedActivity = 0f
        var smoothedTension = 0f
        var smoothedSubdued = 0f
        var smoothedCelebration = 0f
        var masterFade = 0f

        try {
            track.play()
            while (running.get()) {
                val s = settingsRef.get()
                val shouldSilence = paused.get() || s.audioMode == AudioMode.SILENT
                if (shouldSilence && masterFade < 0.001f) {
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
                val ambientGain = s.ambientVolume * 0.045f
                val musicGainBase = if (allowMusic) s.musicVolume * 0.115f else 0f
                val sfxScale = if (allowSfx) s.sfxVolume else 0f
                val musicVoiceScale = if (allowMusic) s.musicVolume else 0f

                val targetSubdued = if (ctx.isSubdued) 1f else 0f
                val targetCeleb = if (ctx.isCelebration) 1f else 0f
                val targetMaster = if (shouldSilence) 0f else 1f

                for (f in 0 until frameCount) {
                    ambientClock += dtDouble
                    var dryL = 0f
                    var dryR = 0f
                    var reverbSendL = 0f
                    var reverbSendR = 0f

                    // Velvety exponential smoothing (calibrated for 44.1kHz)
                    masterFade += (targetMaster - masterFade) * 0.0015f
                    smoothedBloom += (ctx.bloomProgress - smoothedBloom) * 0.00012f
                    smoothedActivity += (ctx.pondActivity - smoothedActivity) * 0.00018f
                    smoothedTension += (ctx.harmonicTension - smoothedTension) * 0.00025f
                    smoothedSubdued += (targetSubdued - smoothedSubdued) * 0.00015f
                    smoothedCelebration += (targetCeleb - smoothedCelebration) * 0.00018f

                    // 1. Pure harmonic pond ambience bed (warm sub-bass water breath + gentle occasional droplets; ZERO white-noise static!)
                    if (ambientGain > 0.0005f) {
                        val rootDrone = curA * 0.5
                        val fifthDrone = curB * 0.5
                        ambPhase1 += twoPi * rootDrone * dtDouble
                        if (ambPhase1 >= twoPi) ambPhase1 -= twoPi
                        ambPhase2 += twoPi * fifthDrone * dtDouble
                        if (ambPhase2 >= twoPi) ambPhase2 -= twoPi

                        val tideL = (0.58 + 0.42 * sin(ambientClock * 0.18)).toFloat()
                        val tideR = (0.58 + 0.42 * sin(ambientClock * 0.18 + 1.1)).toFloat()
                        dryL += (sin(ambPhase1).toFloat() * 0.65f + sin(ambPhase2).toFloat() * 0.35f) * tideL * ambientGain
                        dryR += (sin(ambPhase1).toFloat() * 0.65f + sin(ambPhase2 + 0.5).toFloat() * 0.35f) * tideR * ambientGain

                        // In Spring Rain soundscape, gently dot the pond with pure crystalline water droplets
                        if (s.soundscapeStyle == SoundscapeStyle.SPRING_RAIN) {
                            ambDropTimer -= dt
                            if (ambDropTimer <= 0f) {
                                ambDropTimer = 1.1f + rng.nextFloat() * 2.2f
                                val rainFreq = 540f + rng.nextFloat() * 380f
                                val rainPan = (rng.nextFloat() - 0.5f) * 1.2f
                                activateRawVoiceOnAudioThread(
                                    VoiceKind.WATER_SKIM, rainFreq, rainFreq * 1.42f,
                                    0.15f, 0.055f * s.ambientVolume, rainPan, 0f, isMusicLayer = false
                                )
                            }
                        }
                    }

                    // 2. Gameplay-adaptive 4-voice harmonic pad + flowing procedural counterpoint
                    if (musicGainBase > 0.0005f) {
                        chordTimer -= dt
                        if (chordTimer <= 0f) {
                            chordTimer = (7.4f - smoothedActivity * 2.2f).coerceIn(4.8f, 8.2f) + rng.nextFloat() * 2.2f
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
                                else -> 5.0f
                            }
                            val dynamicSpan = (baseInterval - smoothedActivity * 2.0f - smoothedBloom * 0.85f + smoothedSubdued * 2.0f)
                                .coerceIn(1.95f, 6.6f)
                            melodyTimer = dynamicSpan + rng.nextFloat() * 1.8f

                            val bellPan = (rng.nextFloat() - 0.5f) * 0.82f
                            val layerGain = (0.055f + smoothedBloom * 0.032f + smoothedActivity * 0.024f) * activeBoost
                            if (layerGain > 0.01f) {
                                val minNoteIdx = if (smoothedBloom > 0.45f) 3 else 1
                                val maxNoteIdx = if (smoothedBloom > 0.30f || smoothedCelebration > 0.3f) activeScale.size else 7
                                val noteIdx = rng.nextInt(minNoteIdx, maxNoteIdx.coerceAtLeast(minNoteIdx + 1))
                                val noteFreq = activeScale[noteIdx]

                                when (s.soundscapeStyle) {
                                    SoundscapeStyle.BAMBOO_CHIMES -> {
                                        activateRawVoiceOnAudioThread(
                                            VoiceKind.HARP_PLUCK, noteFreq, noteFreq,
                                            1.45f, layerGain * 1.30f, bellPan, 0f, isMusicLayer = true
                                        )
                                    }
                                    SoundscapeStyle.FROST_HARP -> {
                                        activateRawVoiceOnAudioThread(
                                            VoiceKind.CELESTA, noteFreq, noteFreq,
                                            2.15f, layerGain * 1.15f, bellPan, 0f, isMusicLayer = true
                                        )
                                    }
                                    else -> {
                                        val voiceKind = if (smoothedActivity > 0.30f || smoothedBloom > 0.40f) {
                                            VoiceKind.HARP_PLUCK
                                        } else {
                                            VoiceKind.SEED_SHIMMER
                                        }
                                        activateRawVoiceOnAudioThread(
                                            voiceKind, noteFreq, noteFreq,
                                            2.15f, layerGain * 1.18f, bellPan, 0f, isMusicLayer = true
                                        )
                                    }
                                }

                                // Soft answering harmonic counterpoint note when pond is blooming or active!
                                if ((smoothedBloom > 0.35f || smoothedActivity > 0.40f || smoothedCelebration > 0.4f) &&
                                    smoothedSubdued < 0.5f && rng.nextFloat() < 0.62f
                                ) {
                                    val answerIdx = (noteIdx + 2).coerceAtMost(activeScale.size - 1)
                                    val answerFreq = activeScale[answerIdx]
                                    activateRawVoiceOnAudioThread(
                                        VoiceKind.CELESTA, answerFreq, answerFreq,
                                        1.85f, layerGain * 0.76f, -bellPan * 0.7f, 0.36f, isMusicLayer = true
                                    )
                                }
                            }
                        }

                        // Smooth chord frequency glide (calibrated for 44.1kHz)
                        curA += (targetA - curA) * 0.00028f
                        curB += (targetB - curB) * 0.00028f
                        curC += (targetC - curC) * 0.00028f
                        curD += (targetD - curD) * 0.00028f

                        padPhaseA += twoPi * curA * dtDouble
                        if (padPhaseA >= twoPi) padPhaseA -= twoPi
                        padPhaseB += twoPi * curB * dtDouble
                        if (padPhaseB >= twoPi) padPhaseB -= twoPi
                        padPhaseC += twoPi * curC * dtDouble
                        if (padPhaseC >= twoPi) padPhaseC -= twoPi
                        padPhaseD += twoPi * curD * dtDouble
                        if (padPhaseD >= twoPi) padPhaseD -= twoPi
                        padPhaseDetune += twoPi * (curB * 1.0022) * dtDouble
                        if (padPhaseDetune >= twoPi) padPhaseDetune -= twoPi

                        val breatheSpeed = 0.25 + smoothedActivity * 0.12
                        val breathe = (0.68 + 0.32 * sin(ambientClock * breatheSpeed)).toFloat()
                        val bloomLayerWeight = (0.10f + smoothedBloom * 0.22f + smoothedTension * 0.09f + smoothedCelebration * 0.14f) *
                            (1f - smoothedSubdued * 0.45f)
                        val effectiveMusicGain = musicGainBase * (1f - smoothedSubdued * 0.22f + smoothedCelebration * 0.12f)

                        val sA = sin(padPhaseA).toFloat()
                        val sB = sin(padPhaseB).toFloat()
                        val sC = sin(padPhaseC).toFloat()
                        val sD = sin(padPhaseD).toFloat()
                        val sDet = sin(padPhaseDetune).toFloat()

                        val padL = (sA * 0.40f + sB * 0.26f + sC * 0.20f + sD * bloomLayerWeight) * breathe * effectiveMusicGain
                        val padR = (sA * 0.40f + sDet * 0.26f + sC * 0.20f + sin(padPhaseD + 0.42).toFloat() * bloomLayerWeight) * breathe * effectiveMusicGain

                        dryL += padL
                        dryR += padR
                        reverbSendL += padL * 0.14f
                        reverbSendR += padR * 0.14f
                    }

                    // 3. Spatially panned, click-free polyphonic voices (lock-free!)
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
                            // Smooth zero-crossing tail fade in final 12% of every voice prevents end-of-note clicks
                            val tailFade = if (t > 0.88f) ((1f - t) / 0.12f).coerceIn(0f, 1f) else 1f
                            val volScale = if (v.isMusicLayer) musicVoiceScale else sfxScale

                            val monoSample = when (v.kind) {
                                VoiceKind.WATER_DROP -> {
                                    val freq = v.baseFreq + (v.endFreq - v.baseFreq) * (1f - exp(-t * 4.8f))
                                    v.phase += twoPi * freq * dtDouble
                                    if (v.phase >= twoPi) v.phase -= twoPi
                                    v.phase2 += twoPi * (v.baseFreq * 0.52) * dtDouble
                                    if (v.phase2 >= twoPi) v.phase2 -= twoPi
                                    v.phase3 += twoPi * (freq * 2.01) * dtDouble
                                    if (v.phase3 >= twoPi) v.phase3 -= twoPi
                                    val envMain = (t / 0.035f).coerceAtMost(1f) * exp(-t * 5.2f) * tailFade
                                    val envBody = (t / 0.02f).coerceAtMost(1f) * exp(-t * 8.5f) * tailFade
                                    val tone = sin(v.phase).toFloat() * 0.72f * envMain +
                                        sin(v.phase2).toFloat() * 0.20f * envBody +
                                        sin(v.phase3).toFloat() * 0.08f * envBody
                                    tone * v.gain * volScale
                                }
                                VoiceKind.WATER_SKIM -> {
                                    val freq = v.baseFreq + (v.endFreq - v.baseFreq) * t
                                    v.phase += twoPi * freq * dtDouble
                                    if (v.phase >= twoPi) v.phase -= twoPi
                                    val env = (t / 0.14f).coerceAtMost(1f) * exp(-t * 5.8f) * tailFade
                                    sin(v.phase).toFloat() * env * v.gain * (if (volScale > 0.01f) volScale else 0.7f)
                                }
                                VoiceKind.CHIME -> {
                                    v.phase += twoPi * v.baseFreq * dtDouble
                                    if (v.phase >= twoPi) v.phase -= twoPi
                                    v.phase2 += twoPi * (v.baseFreq * 2.0) * dtDouble
                                    if (v.phase2 >= twoPi) v.phase2 -= twoPi
                                    v.phase3 += twoPi * (v.baseFreq * 3.0) * dtDouble
                                    if (v.phase3 >= twoPi) v.phase3 -= twoPi
                                    val env = (t / 0.016f).coerceAtMost(1f) * exp(-t * 2.8f) * tailFade
                                    val tone = sin(v.phase).toFloat() * 0.74f +
                                        sin(v.phase2).toFloat() * 0.19f * exp(-t * 4.2f) +
                                        sin(v.phase3).toFloat() * 0.07f * exp(-t * 7.0f)
                                    tone * env * v.gain * volScale
                                }
                                VoiceKind.HARP_PLUCK -> {
                                    v.phase += twoPi * v.baseFreq * dtDouble
                                    if (v.phase >= twoPi) v.phase -= twoPi
                                    v.phase2 += twoPi * (v.baseFreq * 2.0) * dtDouble
                                    if (v.phase2 >= twoPi) v.phase2 -= twoPi
                                    v.phase3 += twoPi * (v.baseFreq * 3.0) * dtDouble
                                    if (v.phase3 >= twoPi) v.phase3 -= twoPi
                                    val attack = (t / 0.012f).coerceAtMost(1f) * tailFade
                                    val tone = sin(v.phase).toFloat() * 0.70f * exp(-t * 3.3f) +
                                        sin(v.phase2).toFloat() * 0.22f * exp(-t * 6.0f) +
                                        sin(v.phase3).toFloat() * 0.08f * exp(-t * 10.0f)
                                    tone * attack * v.gain * volScale
                                }
                                VoiceKind.CELESTA -> {
                                    v.phase += twoPi * v.baseFreq * dtDouble
                                    if (v.phase >= twoPi) v.phase -= twoPi
                                    v.phase2 += twoPi * (v.baseFreq * 2.003) * dtDouble
                                    if (v.phase2 >= twoPi) v.phase2 -= twoPi
                                    val env = (t / 0.022f).coerceAtMost(1f) * exp(-t * 3.1f) * tailFade
                                    val tone = sin(v.phase).toFloat() * 0.80f + sin(v.phase2).toFloat() * 0.20f * exp(-t * 5.0f)
                                    tone * env * v.gain * volScale
                                }
                                VoiceKind.SEED_SHIMMER -> {
                                    v.phase += twoPi * v.baseFreq * dtDouble
                                    if (v.phase >= twoPi) v.phase -= twoPi
                                    val env = (t / 0.07f).coerceAtMost(1f) * exp(-t * 2.5f) * tailFade
                                    val scaleFactor = if (v.isMusicLayer) musicVoiceScale else sfxScale
                                    sin(v.phase).toFloat() * env * v.gain * scaleFactor
                                }
                                VoiceKind.UI_TAP -> {
                                    val freq = v.baseFreq + (v.endFreq - v.baseFreq) * t
                                    v.phase += twoPi * freq * dtDouble
                                    if (v.phase >= twoPi) v.phase -= twoPi
                                    val env = (t / 0.08f).coerceAtMost(1f) * exp(-t * 7.5f) * tailFade
                                    sin(v.phase).toFloat() * env * v.gain * volScale
                                }
                            }

                            val gainL = (1f - v.pan) * 0.5f + 0.25f
                            val gainR = (1f + v.pan) * 0.5f + 0.25f
                            val vL = monoSample * gainL
                            val vR = monoSample * gainR
                            dryL += vL
                            dryR += vR

                            if (v.kind != VoiceKind.UI_TAP) {
                                reverbSendL += vL * 0.40f
                                reverbSendR += vR * 0.40f
                            }
                        }
                    }

                    // 4. Warm DC-blocked stereo courtyard reverb
                    val delayedL = revBufL[revIdxL]
                    val delayedR = revBufR[revIdxR]
                    revLpL += 0.14f * (delayedL - revLpL)
                    revLpR += 0.14f * (delayedR - revLpR)
                    dcOutL = revLpL - dcPrevL + 0.995f * dcOutL
                    dcPrevL = revLpL
                    dcOutR = revLpR - dcPrevR + 0.995f * dcOutR
                    dcPrevR = revLpR

                    revBufL[revIdxL] = (reverbSendL + dcOutR * 0.40f).coerceIn(-0.85f, 0.85f)
                    revBufR[revIdxR] = (reverbSendR + dcOutL * 0.40f).coerceIn(-0.85f, 0.85f)
                    revIdxL = (revIdxL + 1) % reverbLenL
                    revIdxR = (revIdxR + 1) % reverbLenR

                    // Warm soft-limiter prevents digital hard clipping
                    val rawL = (dryL + dcOutL * 0.42f) * masterFade
                    val rawR = (dryR + dcOutR * 0.42f) * masterFade
                    val outL = (rawL / (1f + abs(rawL) * 0.35f)).coerceIn(-0.92f, 0.92f)
                    val outR = (rawR / (1f + abs(rawR) * 0.35f)).coerceIn(-0.92f, 0.92f)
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
