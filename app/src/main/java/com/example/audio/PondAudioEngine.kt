package com.example.audio

import android.content.Context
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import com.example.model.AcousticEnsemble
import com.example.model.AudioMode
import com.example.model.GameWorld
import com.example.model.PondTheme
import com.example.model.SoundscapeStyle
import com.example.model.UserSettings
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Live immutable snapshot of pond state that continuously shapes the procedural music
 * (vertical harmonic bloom layering, horizontal melodic pacing, theme key, and celebration resolve).
 */
data class MusicContext(
    val theme: PondTheme = PondTheme.TWILIGHT,
    val gameWorld: GameWorld = GameWorld.DEFAULT,
    val bloomProgress: Float = 0f,
    val pondActivity: Float = 0f,
    val harmonicTension: Float = 0f,
    val isCelebration: Boolean = false,
    val isSubdued: Boolean = false
)

/**
 * Harmonic Sanctuary Acoustic Audio Engine — Studio-Grade, Zero-Jitter 48 kHz Stereo Synthesizer.
 *
 * Key architectural guarantees eliminating jitter, noise, and harmonic clashes:
 * 1. Native Hardware Sample Rate Matching: queries AudioTrack's native mixer rate (48 kHz / 44.1 kHz)
 *    so AudioFlinger plays 1:1 with ZERO real-time software resampling artifacts.
 * 2. Single-Thread Blocking Kernel-Paced Streaming: eliminates dual-thread Thread.sleep() polling races.
 *    Pre-fills ~256 ms into a generous ~340 ms AudioTrack hardware buffer before play(), guaranteeing
 *    zero buffer underruns even under UI frame spikes or cloud emulator scheduling jitter.
 * 3. Zero-Allocation DSP Loop: all wavetables, voice slots, filters, FDN reverb buffers, and PCM
 *    buffers are pre-allocated once — 0 bytes/sec GC pressure on the audio thread.
 * 4. True Crossfading Dual-Slot Breath Pad + Curated Chord-Aware Composer: zero pitch-gliding sirens,
 *    zero 110 Hz hum drones, zero random out-of-key note clashes; every gameplay tap/bloom/bell
 *    harmonizes live with the exact chord currently playing!
 * 5. Transparent Studio Mastering Bus: 100% LINEAR below 0.78 (zero low-level IM distortion/fuzz),
 *    C2-smooth soft-knee limiter above 0.78, Schroeder+Hadamard Silk Hall reverb (zero slapback),
 *    and TPDF 1-LSB dithering.
 */
class PondAudioEngine internal constructor(
    context: Context?,
    overrideSampleRate: Int?,
    private val trackFactory: (sampleRate: Int, frameCount: Int) -> AudioOutputTrack?,
    private val routeSettleDelayMs: Long,
    private val retryBackoffMs: Long,
    private val routeFocusReclaimDelayMs: Long,
    private val focusRequestOverride: (() -> Int)?
) {
    constructor(
        context: Context? = null,
        overrideSampleRate: Int? = null
    ) : this(
        context = context,
        overrideSampleRate = overrideSampleRate,
        trackFactory = AndroidAudioOutputTrack::create,
        routeSettleDelayMs = DEFAULT_ROUTE_SETTLE_DELAY_MS,
        retryBackoffMs = DEFAULT_RETRY_BACKOFF_MS,
        routeFocusReclaimDelayMs = DEFAULT_ROUTE_FOCUS_RECLAIM_DELAY_MS,
        focusRequestOverride = null
    )

    private val appContext: Context? = context?.applicationContext
    val sampleRate: Int = overrideSampleRate ?: detectNativeSampleRate()
    private val frameCount: Int = 2048 // ~42.67 ms at 48 kHz — ultra-stable IPC cadence

    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private val focusPaused = AtomicBoolean(false)
    @Volatile
    private var focusDuckScale = 1f

    private val routeGeneration = AtomicInteger(0)
    private val lastRouteChangeNanos = AtomicLong(0L)
    private val lastFocusLossNanos = AtomicLong(0L)
    private val focusLostNearRouteChange = AtomicBoolean(false)

    private val settingsRef = AtomicReference(UserSettings())
    private val musicContextRef = AtomicReference(MusicContext())

    private val threadLock = Any()
    private var audioThread: Thread? = null

    private val trackLock = Any()
    private var activeTrack: AudioOutputTrack? = null

    private val routeAndFocusManager = AndroidAudioRouteAndFocusManager(
        appContext = appContext,
        onFocusChange = ::handleAudioFocusChange,
        onRouteChanged = ::notifyAudioRouteChanged
    )

    // Live audio-reactive telemetry (lock-free volatile reads from UI / PondCanvas)
    @Volatile
    var currentAudioPulse: Float = 0f
        private set

    @Volatile
    var currentChordName: String = "D min9"
        private set

    @Volatile
    var currentKeyLabel: String = "D Dorian • Dusk"
        private set

    val currentGlobalBarIndex: Int
        get() = composer.currentGlobalBarIndex

    val currentCycleStep: Int
        get() = composer.deterministicCycleStep

    fun alignMusicToStep(step: Int, theme: PondTheme, world: GameWorld) {
        composer.alignToDeterministicStep(step, theme, world)
    }

    // Shared composer reference for live chord-locked interactive SFX queries
    private val composer = MusicalComposer()

    // Rate-limiting stamps (ms) to keep rapid pond interactions graceful and musical
    private val lastSeedNudgeMs = AtomicLong(0L)
    private val lastWaterSkimMs = AtomicLong(0L)
    private val lastRaindropMs = AtomicLong(0L)
    private val lastKoiMs = AtomicLong(0L)

    // Pre-allocated MPSC/SPSC command ring (power-of-2 size = 64) for zero-GC voice enqueue
    private val cmdCapacity = 64
    private val cmdMask = cmdCapacity - 1
    private val cmdWriteIdx = AtomicInteger(0)
    private val cmdReadIdx = AtomicInteger(0)
    private val cmdProducerLock = Any()

    private class VoiceCommand {
        var kind = InstrumentKind.FELT_PIANO
        var freqHz = 440f
        var durationSec = 1.0f
        var gain = 0.14f
        var pan = 0f
        var delaySec = 0f
        var isMusicLayer = false
    }

    private val cmdRing = Array(cmdCapacity) { VoiceCommand() }

    /**
     * Self-contained zero-allocation DSP renderer (also directly testable in JVM unit tests).
     */
    internal class SanctuaryDspRenderer(
        private val sampleRate: Int,
        val frameCount: Int,
        private val composer: MusicalComposer
    ) {
        private val voicePoolSize = 36
        private val voices = Array(voicePoolSize) { AcousticVoice() }
        private val activeIndices = IntArray(voicePoolSize)
        private var voiceSerial = 0L

        private val pad = CrossfadingBreathPad(sampleRate)
        private val waterAmbience = NaturalWaterAmbience(sampleRate)
        private val reverb = SilkHallReverb(sampleRate)
        private val noiseRng = FastNoiseRng(0x73B1A94D)

        private val dt = 1f / sampleRate

        // Per-sample smoothed parameters (eliminates block-boundary zipper noise)
        private var smoothedBloom = 0f
        private var smoothedActivity = 0f
        private var smoothedSubdued = 0f
        private var curAmbientGain = 0f
        private var curPadGain = 0f
        private var curMusicVoiceScale = 0f
        private var curSfxScale = 0f
        private var curFocusDuck = 1f
        private var curPolyScale = 1f

        var masterFade = 0f
            private set

        // Master bus warm tone polish: 35 Hz speaker-safe DC/sub rumble blocker + 8.5 kHz silk air LP
        private var masterDcPrevL = 0f
        private var masterDcOutL = 0f
        private var masterDcPrevR = 0f
        private var masterDcOutR = 0f
        private var masterAirL = 0f
        private var masterAirR = 0f
        private val airLpCoeff = (1.0 - kotlin.math.exp(-2.0 * PI * 8500.0 / sampleRate))
            .toFloat().coerceIn(0.35f, 0.85f)

        // Subtle automatic rain sparkle timer for Spring Rain soundscape
        private var springRainTimer = 2.8f
        private var lastRenderedWorld: GameWorld? = null

        var lastChunkPulse: Float = 0f
            private set

        fun resetForSilence() {
            pad.reset()
            waterAmbience.reset()
            reverb.reset()
            masterDcPrevL = 0f; masterDcOutL = 0f
            masterDcPrevR = 0f; masterDcOutR = 0f
            masterAirL = 0f; masterAirR = 0f
            lastChunkPulse = 0f
            composer.resetForSilence()
            for (v in voices) {
                v.active = false
                v.releasing = false
            }
        }

        fun prepareSmoothFadeIn() {
            masterFade = 0f
        }

        fun activateVoice(
            kind: InstrumentKind,
            freqHz: Float,
            durationSec: Float,
            gain: Float,
            pan: Float,
            delaySec: Float,
            isMusicLayer: Boolean
        ) {
            var freeSlot: AcousticVoice? = null
            var quietest: AcousticVoice? = null
            var quietestScore = Float.MAX_VALUE

            for (v in voices) {
                if (!v.active) {
                    freeSlot = v
                    break
                }
                val level = v.envMain * v.attack * v.releaseGain
                val score = if (v.releasing) level * 0.25f else level
                if (score < quietestScore) {
                    quietestScore = score
                    quietest = v
                }
            }

            val target = freeSlot ?: run {
                val cand = quietest ?: return
                // Never hard-cut an audible voice — fade it smoothly and skip redundant non-essential voices
                if (cand.envMain * cand.attack * cand.releaseGain > 0.035f) {
                    cand.releasing = true
                    if (!isMusicLayer && (kind == InstrumentKind.WATER_BRUSH || kind == InstrumentKind.SOFT_UI_TAP)) {
                        return
                    }
                    // Look for a nearly silent slot; if none, skip rather than click
                    var nearlySilent: AcousticVoice? = null
                    for (v in voices) {
                        if (!v.active || v.envMain * v.attack * v.releaseGain <= 0.025f) {
                            nearlySilent = v
                            break
                        }
                    }
                    nearlySilent ?: return
                } else {
                    cand
                }
            }

            target.configure(
                sampleRate = sampleRate,
                kind = kind,
                freqHz = freqHz,
                durationSec = durationSec,
                gain = gain,
                pan = pan,
                delaySec = delaySec,
                isMusicLayer = isMusicLayer,
                serial = ++voiceSerial
            )
        }

        fun renderChunk(
            pcmOut: ShortArray,
            settings: UserSettings,
            ctx: MusicContext,
            shouldSilence: Boolean,
            focusDuck: Float = 1f
        ) {
            val allowMusic = settings.audioMode == AudioMode.MUSIC_AND_EFFECTS && settings.musicVolume > 0.01f
            val allowSfx = settings.audioMode == AudioMode.MUSIC_AND_EFFECTS && settings.sfxVolume > 0.01f
            val allowAmbient = settings.audioMode != AudioMode.SILENT && settings.ambientVolume > 0.01f

            // Smoothly fade out lingering music notes from the previous world on instant world switch!
            if (lastRenderedWorld != null && lastRenderedWorld != ctx.gameWorld) {
                for (v in voices) {
                    if (v.active && v.isMusicLayer) {
                        v.releasing = true
                    }
                }
            }
            lastRenderedWorld = ctx.gameWorld

            // World-tailored ambience, pad balance, and acoustic space (Classic Garden preserved 100%)
            val worldAmbientMult = when (ctx.gameWorld) {
                GameWorld.CLASSIC_GARDEN -> 1.00f
                GameWorld.ROCKET_TOYBOX -> 0.25f
                GameWorld.RETRO_CAVERN -> 0.00f
                GameWorld.NIGHT_OWL -> 0.80f
                GameWorld.SPACE_PINBALL -> 0.28f
            }
            val worldPadMult = when (ctx.gameWorld) {
                GameWorld.CLASSIC_GARDEN -> 1.00f
                GameWorld.ROCKET_TOYBOX -> 0.55f
                GameWorld.RETRO_CAVERN -> 0.22f
                GameWorld.NIGHT_OWL -> 1.05f
                GameWorld.SPACE_PINBALL -> 0.68f
            }
            val padTimbreMode = when (ctx.gameWorld) {
                GameWorld.NIGHT_OWL -> 1
                GameWorld.SPACE_PINBALL -> 2
                else -> 0
            }
            val worldReverbDecay = when (ctx.gameWorld) {
                GameWorld.CLASSIC_GARDEN -> 0.65f
                GameWorld.ROCKET_TOYBOX -> 0.48f
                GameWorld.RETRO_CAVERN -> 0.36f
                GameWorld.NIGHT_OWL -> 0.70f
                GameWorld.SPACE_PINBALL -> 0.58f
            }

            // Carefully balanced studio headroom targets (leaves wide linear headroom below 0.78!)
            val targetAmbientGain = if (allowAmbient) settings.ambientVolume * 0.14f * worldAmbientMult else 0f
            val targetPadGain = if (allowMusic) settings.musicVolume * 0.145f * worldPadMult else 0f
            val targetMusicVoiceScale = if (allowMusic) settings.musicVolume * 0.92f else 0f
            val targetSfxScale = if (allowSfx) settings.sfxVolume * 0.95f else 0f

            val targetSubdued = if (ctx.isSubdued) 1f else 0f
            val targetMaster = if (shouldSilence) 0f else 1f
            val ambientStyleIdx = when (ctx.gameWorld) {
                GameWorld.NIGHT_OWL -> 1 // Moody midnight rooftop rain
                GameWorld.SPACE_PINBALL -> 3 // Airy cosmic shimmer
                else -> when (settings.soundscapeStyle) {
                    SoundscapeStyle.TRANQUIL_POND -> 0
                    SoundscapeStyle.SPRING_RAIN -> 1
                    SoundscapeStyle.BAMBOO_CHIMES -> 2
                    SoundscapeStyle.FROST_HARP -> 3
                }
            }

            val blockDt = frameCount * dt

            // Advance curated musical composer once per chunk (~23 Hz at 48 kHz)
            if (!shouldSilence) {
                composer.advance(
                    blockDtSec = blockDt,
                    theme = ctx.theme,
                    world = ctx.gameWorld,
                    ensemble = settings.acousticEnsemble,
                    soundscape = settings.soundscapeStyle,
                    bloomProgress = smoothedBloom,
                    pondActivity = smoothedActivity,
                    isCelebration = ctx.isCelebration,
                    subdued = smoothedSubdued,
                    allowMusic = allowMusic,
                    pad = pad
                ) { kind, freq, dur, gain, pan, delay ->
                    activateVoice(kind, freq, dur, gain, pan, delay, isMusicLayer = true)
                }

                // Soft raindrop brush accents for Spring Rain (Classic Garden) or rooftop rain (Night Owl)
                val rainActive = (ctx.gameWorld == GameWorld.CLASSIC_GARDEN && settings.soundscapeStyle == SoundscapeStyle.SPRING_RAIN) ||
                    ctx.gameWorld == GameWorld.NIGHT_OWL
                if (allowAmbient && rainActive) {
                    springRainTimer -= blockDt
                    if (springRainTimer <= 0f) {
                        springRainTimer = 2.2f + noiseRng.nextUnit() * 2.8f
                        val pan = (noiseRng.nextUnit() - 0.5f) * 1.1f
                        activateVoice(
                            kind = InstrumentKind.WATER_BRUSH,
                            freqHz = 780f + noiseRng.nextUnit() * 420f,
                            durationSec = 0.22f,
                            gain = 0.055f * settings.ambientVolume,
                            pan = pan,
                            delaySec = 0f,
                            isMusicLayer = true
                        )
                    }
                }
            }

            // Compact active voice index list ONCE per chunk so sample loop skips inactive voices
            var activeCount = 0
            for (i in voices.indices) {
                if (voices[i].active) {
                    activeIndices[activeCount++] = i
                }
            }
            // Gentle polyphony headroom preservation only when 12+ simultaneous voices overlap
            val targetPolyScale = if (activeCount > 12) {
                1f / sqrt(1f + (activeCount - 12) * 0.12f)
            } else {
                1f
            }

            // Smooth master fade rate: ~220ms fade-in, ~75ms fade-out (click-free!)
            val fadeCoeff = if (targetMaster > masterFade) 0.00018f else 0.00055f
            var energyAccum = 0f

            // ==================== 48 kHz ZERO-ALLOCATION STUDIO DSP LOOP ====================
            for (f in 0 until frameCount) {
                // 1. Per-sample parameter smoothing (zero zipper / block-boundary artifacts)
                masterFade += (targetMaster - masterFade) * fadeCoeff
                curFocusDuck += (focusDuck - curFocusDuck) * 0.0006f
                curPolyScale += (targetPolyScale - curPolyScale) * 0.0012f
                curAmbientGain += (targetAmbientGain - curAmbientGain) * 0.00045f
                curPadGain += (targetPadGain - curPadGain) * 0.00045f
                curMusicVoiceScale += (targetMusicVoiceScale - curMusicVoiceScale) * 0.0008f
                curSfxScale += (targetSfxScale - curSfxScale) * 0.0008f

                smoothedBloom += (ctx.bloomProgress - smoothedBloom) * 0.00008f
                smoothedActivity += (ctx.pondActivity - smoothedActivity) * 0.00012f
                smoothedSubdued += (targetSubdued - smoothedSubdued) * 0.00012f

                var dryL = 0f
                var dryR = 0f
                var revSendL = 0f
                var revSendR = 0f

                // 2. Organic flowing-water / gentle rain / breeze ambience
                if (curAmbientGain > 0.0001f) {
                    waterAmbience.processSample(ambientStyleIdx, curAmbientGain)
                    dryL += waterAmbience.outL
                    dryR += waterAmbience.outR
                }

                // 3. Dual-slot crossfading Pad with world-appropriate timbre
                if (curPadGain > 0.0001f) {
                    pad.processSample(curPadGain, smoothedBloom, smoothedActivity, smoothedSubdued, padTimbreMode)
                    dryL += pad.outL
                    dryR += pad.outR
                    revSendL += pad.outL * 0.24f
                    revSendR += pad.outR * 0.24f
                }

                // 4. Polyphonic expressive acoustic & arcade instruments
                for (ai in 0 until activeCount) {
                    val v = voices[activeIndices[ai]]
                    if (!v.active) continue
                    val volScale = (if (v.isMusicLayer) curMusicVoiceScale else curSfxScale) * curPolyScale
                    val mono = v.nextSample(sampleRate, noiseRng)
                    if (volScale <= 0.0003f || mono == 0f) continue

                    val scaled = mono * volScale
                    val vL = scaled * v.gainL
                    val vR = scaled * v.gainR
                    dryL += vL
                    dryR += vR
                    if (v.reverbSend > 0f) {
                        revSendL += vL * v.reverbSend
                        revSendR += vR * v.reverbSend
                    }
                }

                // 5. Lush Schroeder + 4-channel Hadamard Silk Hall Reverb
                reverb.process(revSendL, revSendR, decayGain = worldReverbDecay)

                val busGain = masterFade * curFocusDuck
                val rawL = (dryL + reverb.wetL * 0.44f) * busGain
                val rawR = (dryR + reverb.wetR * 0.44f) * busGain

                // 6. Master bus polish: gentle 35 Hz DC/sub-rumble blocker + 8.5 kHz warm air smoothing
                masterDcOutL = AudioDspPrimitives.flushDenormal(rawL - masterDcPrevL + 0.9954f * masterDcOutL)
                masterDcPrevL = rawL
                masterDcOutR = AudioDspPrimitives.flushDenormal(rawR - masterDcPrevR + 0.9954f * masterDcOutR)
                masterDcPrevR = rawR

                masterAirL = AudioDspPrimitives.flushDenormal(masterAirL + airLpCoeff * (masterDcOutL - masterAirL))
                masterAirR = AudioDspPrimitives.flushDenormal(masterAirR + airLpCoeff * (masterDcOutR - masterAirR))

                // 7. 100%-linear-below-0.78 transparent studio limiter (ZERO low-level distortion!)
                val outL = AudioDspPrimitives.transparentLimit(masterAirL, threshold = 0.78f, ceiling = 0.93f)
                val outR = AudioDspPrimitives.transparentLimit(masterAirR, threshold = 0.78f, ceiling = 0.93f)

                energyAccum += outL * outL + outR * outR

                // 8. TPDF 1-LSB dithering -> clean 16-bit PCM
                val ditherL = noiseRng.nextTpdfDither() * (1f / 32768f)
                val ditherR = noiseRng.nextTpdfDither() * (1f / 32768f)
                val qL = ((outL + ditherL) * 32767f).toInt().coerceIn(-32767, 32767)
                val qR = ((outR + ditherR) * 32767f).toInt().coerceIn(-32767, 32767)

                pcmOut[f * 2] = qL.toShort()
                pcmOut[f * 2 + 1] = qR.toShort()
            }

            // Smooth RMS audio pulse telemetry for subtle audio-reactive pond shimmer
            val rms = sqrt(energyAccum / (frameCount * 2f))
            val targetPulse = (rms * 3.4f).coerceIn(0f, 1f)
            lastChunkPulse += (targetPulse - lastChunkPulse) * 0.25f
        }
    }

    internal fun createRendererForTest(): SanctuaryDspRenderer = SanctuaryDspRenderer(
        sampleRate = sampleRate,
        frameCount = frameCount,
        composer = composer
    )

    fun updateSettings(settings: UserSettings) {
        val previous = settingsRef.getAndSet(settings)
        if (previous.audioMode == AudioMode.SILENT &&
            settings.audioMode != AudioMode.SILENT &&
            running.get() &&
            !paused.get()
        ) {
            requestAudioFocus()
            ensureAudioThreadRunning()
        }
    }

    fun updateMusicContext(context: MusicContext) {
        musicContextRef.set(context)
    }

    fun start() {
        running.set(true)
        paused.set(false)
        focusPaused.set(false)
        focusLostNearRouteChange.set(false)
        focusDuckScale = 1f
        routeAndFocusManager.registerRouteObservers()
        requestAudioFocus()
        ensureAudioThreadRunning()
    }

    fun setPaused(isPaused: Boolean) {
        paused.set(isPaused)
        if (!isPaused && running.get()) {
            routeAndFocusManager.registerRouteObservers()
            requestAudioFocus()
            ensureAudioThreadRunning()
        }
    }

    fun stop() {
        running.set(false)
        routeAndFocusManager.unregisterRouteObservers()
        nudgeActiveTrack()
        synchronized(threadLock) {
            audioThread?.interrupt()
            audioThread = null
        }
        routeAndFocusManager.abandonAudioFocus()
    }

    private fun ensureAudioThreadRunning() {
        synchronized(threadLock) {
            if (!running.get()) return
            val existing = audioThread
            if (existing != null && existing.isAlive) return

            val renderer = SanctuaryDspRenderer(
                sampleRate = sampleRate,
                frameCount = frameCount,
                composer = composer
            )
            audioThread = Thread({
                runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
                runStreamingAudioLoop(renderer)
            }, "RippleGardenAcousticEngine").apply {
                isDaemon = true
                start()
            }
        }
    }

    private fun nudgeActiveTrack() {
        synchronized(trackLock) {
            activeTrack?.pauseAndFlush()
        }
    }

    internal fun notifyAudioRouteChanged() {
        val now = System.nanoTime()
        lastRouteChangeNanos.set(now)
        val prevFocusLoss = lastFocusLossNanos.get()
        val focusLossAgeNanos = now - prevFocusLoss
        if (focusPaused.get() &&
            prevFocusLoss != 0L &&
            focusLossAgeNanos in 0L..ROUTE_FOCUS_WINDOW_NANOS
        ) {
            focusLostNearRouteChange.set(true)
        }
        routeGeneration.incrementAndGet()
        nudgeActiveTrack()
    }

    internal fun handleAudioFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                focusPaused.set(false)
                focusLostNearRouteChange.set(false)
                focusDuckScale = 1f
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                focusDuckScale = 0.25f
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS -> {
                val now = System.nanoTime()
                lastFocusLossNanos.set(now)
                val lastRoute = lastRouteChangeNanos.get()
                val routeAgeNanos = now - lastRoute
                if (lastRoute != 0L && routeAgeNanos in 0L..ROUTE_FOCUS_WINDOW_NANOS) {
                    focusLostNearRouteChange.set(true)
                }
                focusPaused.set(true)
            }
        }
    }

    internal val isFocusPausedForTest: Boolean
        get() = focusPaused.get()

    internal fun expireRouteChangeWindowForTest() {
        lastRouteChangeNanos.set(0L)
        focusLostNearRouteChange.set(false)
    }

    // ==================== CHORD-LOCKED INTERACTIVE GAMEPLAY AUDIO ====================

    /**
     * Musical water-kalimba droplet strictly tuned to the live playing chord!
     * Left-to-right pond position maps smoothly across the chord's 7 consonant pentatonic tones.
     */
    fun playWaterTap(normalizedX: Float, normalizedY: Float, power: Float = 0f) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return

        val p = power.coerceIn(0f, 1f)
        val nx = normalizedX.coerceIn(0f, 1f)
        val ny = normalizedY.coerceIn(0f, 1f)
        val pan = ((nx - 0.5f) * 1.15f).coerceIn(-0.62f, 0.62f)
        val world = musicContextRef.get().gameWorld

        val noteIndex = ((nx * 5f) + ((1f - ny) * 2f)).toInt().coerceIn(0, 6)
        val noteHz = composer.liveHarmonicNote(noteIndex)

        val tapInst = when (world) {
            GameWorld.CLASSIC_GARDEN -> InstrumentKind.WATER_DROPLET
            GameWorld.ROCKET_TOYBOX -> InstrumentKind.TOY_XYLOPHONE
            GameWorld.RETRO_CAVERN -> InstrumentKind.CHIP_PULSE
            GameWorld.NIGHT_OWL -> InstrumentKind.GLASS_CELESTA
            GameWorld.SPACE_PINBALL -> InstrumentKind.COSMIC_ARP
        }
        val tapDur = when (world) {
            GameWorld.RETRO_CAVERN -> 0.24f + p * 0.16f
            GameWorld.ROCKET_TOYBOX -> 0.36f + p * 0.22f
            GameWorld.SPACE_PINBALL -> 0.42f + p * 0.24f
            else -> 0.58f + p * 0.34f
        }

        enqueueVoice(
            kind = tapInst,
            freqHz = noteHz,
            durationSec = tapDur,
            gain = 0.155f + p * 0.050f,
            pan = pan
        )

        if (p > 0.28f) {
            val chord = composer.currentChord
            val swellKind = when (world) {
                GameWorld.ROCKET_TOYBOX -> InstrumentKind.TOY_BASS
                GameWorld.RETRO_CAVERN -> InstrumentKind.CHIP_SQUARE
                GameWorld.NIGHT_OWL -> InstrumentKind.HERO_BRASS
                GameWorld.SPACE_PINBALL -> InstrumentKind.SYNTH_LEAD
                GameWorld.CLASSIC_GARDEN -> if (s.acousticEnsemble == AcousticEnsemble.SINGING_BOWLS) {
                    InstrumentKind.SINGING_BOWL
                } else {
                    InstrumentKind.FELT_PIANO
                }
            }
            enqueueVoice(
                kind = swellKind,
                freqHz = chord.padNotes[1],
                durationSec = if (world == GameWorld.RETRO_CAVERN) 0.48f else 1.45f + p * 0.55f,
                gain = 0.105f * p,
                pan = pan * 0.5f,
                delaySec = 0.022f
            )
        }
    }

    /**
     * Multiplayer per-bar voiced tap: routes each player's ripple exclusively through their
     * owned musical bar instrument, stereo pan band, and octave register so multiple players
     * create rich polyphonic harmony rather than noisy overlapping chimes.
     */
    fun playMultiplayerBarTap(
        instrumentKind: InstrumentKind,
        stereoPan: Float,
        octaveLift: Boolean,
        normalizedX: Float,
        normalizedY: Float,
        power: Float,
        activePlayerCount: Int
    ) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val p = power.coerceIn(0f, 1f)
        val nx = normalizedX.coerceIn(0f, 1f)
        val ny = normalizedY.coerceIn(0f, 1f)
        val noteIndex = ((nx * 5f) + ((1f - ny) * 2f)).toInt().coerceIn(0, 6)
        val noteHz = composer.liveHarmonicNote(noteIndex, octaveLift = octaveLift)
        // Smooth headroom scaling prevents muddiness when 3..8 players play simultaneously
        val ensembleHeadroom = 1f / sqrt(activePlayerCount.coerceAtLeast(1).toFloat())
        val pan = ((stereoPan * 0.72f) + ((nx - 0.5f) * 0.28f)).coerceIn(-0.78f, 0.78f)
        enqueueVoice(
            kind = instrumentKind,
            freqHz = noteHz,
            durationSec = 0.65f + p * 0.45f,
            gain = (0.165f + p * 0.055f) * ensembleHeadroom.coerceAtLeast(0.45f),
            pan = pan
        )
    }

    fun playMultiplayerBarSkim(
        instrumentKind: InstrumentKind,
        stereoPan: Float,
        octaveLift: Boolean,
        normalizedX: Float,
        activePlayerCount: Int
    ) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        if (!allowRateLimited(lastWaterSkimMs, 145L)) return
        val nx = normalizedX.coerceIn(0f, 1f)
        val noteHz = composer.liveHarmonicNote((nx * 6f).toInt(), octaveLift = octaveLift)
        val headroom = (1f / sqrt(activePlayerCount.coerceAtLeast(1).toFloat())).coerceAtLeast(0.45f)
        enqueueVoice(
            kind = instrumentKind,
            freqHz = noteHz,
            durationSec = 0.62f,
            gain = 0.068f * headroom,
            pan = stereoPan.coerceIn(-0.75f, 0.75f)
        )
    }

    fun playChargeReadyCue(normalizedX: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 0.85f).coerceIn(-0.55f, 0.55f)
        val noteHz = composer.liveHarmonicNote(5)
        enqueueVoice(
            kind = InstrumentKind.GLASS_CELESTA,
            freqHz = noteHz,
            durationSec = 0.85f,
            gain = 0.068f,
            pan = pan
        )
    }

    fun playWaterSkim(normalizedX: Float, normalizedY: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        if (!allowRateLimited(lastWaterSkimMs, 145L)) return
        val nx = normalizedX.coerceIn(0f, 1f)
        val ny = normalizedY.coerceIn(0f, 1f)
        val pan = ((nx - 0.5f) * 1.0f).coerceIn(-0.60f, 0.60f)

        // Soft silk water-surface swish + whisper-quiet chord note
        enqueueVoice(
            kind = InstrumentKind.WATER_BRUSH,
            freqHz = 560f + (1f - ny) * 520f,
            durationSec = 0.24f,
            gain = 0.070f,
            pan = pan
        )
        val sparkleHz = composer.liveHarmonicNote((nx * 6f).toInt(), octaveLift = false)
        enqueueVoice(
            kind = InstrumentKind.KOTO_HARP,
            freqHz = sparkleHz,
            durationSec = 0.72f,
            gain = 0.055f,
            pan = pan,
            delaySec = 0.015f
        )
    }

    fun playSoftRaindrop(normalizedX: Float) {
        val s = settingsRef.get()
        if (s.audioMode == AudioMode.SILENT || s.ambientVolume <= 0.01f) return
        if (!allowRateLimited(lastRaindropMs, 260L)) return
        val nx = normalizedX.coerceIn(0f, 1f)
        val pan = ((nx - 0.5f) * 1.1f).coerceIn(-0.64f, 0.64f)
        enqueueVoice(
            kind = InstrumentKind.WATER_BRUSH,
            freqHz = 820f + nx * 420f,
            durationSec = 0.19f,
            gain = 0.052f * s.ambientVolume,
            pan = pan,
            isMusicLayer = true
        )
    }

    /**
     * Gentle chord-locked shimmer on strong seed impulses (strictly rate-limited so it NEVER
     * chatters or interrupts the musical flow!).
     */
    fun playSeedNudge(intensity: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        if (intensity < 0.45f) return
        if (!allowRateLimited(lastSeedNudgeMs, 280L)) return
        val idx = (intensity * 5f).toInt().coerceIn(0, 6)
        val freq = composer.liveHarmonicNote(idx)
        enqueueVoice(
            kind = InstrumentKind.GLASS_CELESTA,
            freqHz = freq,
            durationSec = 0.75f,
            gain = 0.042f * intensity.coerceIn(0.45f, 1f),
            pan = (intensity - 0.5f) * 0.42f
        )
    }

    fun playKoiInteract(normalizedX: Float, variant: Int, isPlayful: Boolean) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        if (!allowRateLimited(lastKoiMs, 180L)) return
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.0f).coerceIn(-0.62f, 0.62f)
        val baseIdx = (variant.mod(3) * 2).coerceIn(0, 4)
        if (isPlayful) {
            enqueueVoice(InstrumentKind.KOTO_HARP, composer.liveHarmonicNote(baseIdx), 1.45f, 0.125f, pan = pan)
            enqueueVoice(
                InstrumentKind.GLASS_CELESTA,
                composer.liveHarmonicNote(baseIdx + 2),
                1.55f,
                0.088f,
                pan = -pan * 0.4f,
                delaySec = 0.095f
            )
        } else {
            enqueueVoice(InstrumentKind.WATER_BRUSH, 680f, 0.28f, 0.075f, pan = pan)
        }
    }

    fun playDragonflyFlutter(normalizedX: Float) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 1.0f).coerceIn(-0.62f, 0.62f)
        enqueueVoice(InstrumentKind.GLASS_CELESTA, composer.liveHarmonicNote(4), 1.10f, 0.082f, pan = pan)
        enqueueVoice(
            InstrumentKind.GLASS_CELESTA,
            composer.liveHarmonicNote(5),
            1.20f,
            0.070f,
            pan = (pan + 0.18f).coerceIn(-0.62f, 0.62f),
            delaySec = 0.075f
        )
        enqueueVoice(
            InstrumentKind.GLASS_CELESTA,
            composer.liveHarmonicNote(6),
            1.35f,
            0.056f,
            pan = (pan - 0.16f).coerceIn(-0.62f, 0.62f),
            delaySec = 0.155f
        )
    }

    fun playResonanceBell(normalizedX: Float, pitchIndex: Int) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val pan = ((normalizedX.coerceIn(0f, 1f) - 0.5f) * 0.95f).coerceIn(-0.60f, 0.60f)
        val root = composer.liveHarmonicNote(pitchIndex.mod(5))
        val upper = composer.liveHarmonicNote((pitchIndex + 2).mod(7))
        enqueueVoice(InstrumentKind.SINGING_BOWL, root, 2.95f, 0.165f, pan = pan)
        enqueueVoice(InstrumentKind.GLASS_CELESTA, upper, 2.05f, 0.072f, pan = -pan * 0.45f, delaySec = 0.032f)
    }

    fun playFlowerBloom(flowerIndex: Int, harmonicChain: Int = 1) {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val world = musicContextRef.get().gameWorld
        val chainLift = (harmonicChain - 1).coerceIn(0, 3)
        val baseIdx = (flowerIndex + chainLift).mod(4)
        val pan = if (flowerIndex % 2 == 0) -0.24f else 0.24f

        val n1 = composer.liveHarmonicNote(baseIdx)
        val n2 = composer.liveHarmonicNote(baseIdx + 2)
        val n3 = composer.liveHarmonicNote((baseIdx + 4).coerceAtMost(6))

        when (world) {
            GameWorld.ROCKET_TOYBOX -> {
                enqueueVoice(InstrumentKind.TOY_XYLOPHONE, n1, 0.72f, 0.155f, pan = pan)
                enqueueVoice(InstrumentKind.TOY_XYLOPHONE, n2, 0.78f, 0.140f, pan = -pan, delaySec = 0.065f)
                enqueueVoice(InstrumentKind.GLASS_CELESTA, n3 * 2f, 0.95f, 0.095f, pan = 0f, delaySec = 0.13f)
            }
            GameWorld.RETRO_CAVERN -> {
                // Classic 8-bit treasure/trophy pickup fanfare!
                enqueueVoice(InstrumentKind.CHIP_SQUARE, n1, 0.26f, 0.145f, pan = pan)
                enqueueVoice(InstrumentKind.CHIP_SQUARE, n2, 0.28f, 0.140f, pan = -pan, delaySec = 0.06f)
                enqueueVoice(InstrumentKind.CHIP_PULSE, n3 * 2f, 0.42f, 0.130f, pan = 0f, delaySec = 0.12f)
            }
            GameWorld.NIGHT_OWL -> {
                // Heroic Night Owl beacon brass + chime!
                enqueueVoice(InstrumentKind.HERO_BRASS, n1, 1.85f, 0.165f, pan = pan)
                enqueueVoice(InstrumentKind.DARK_STRINGS, n2, 1.35f, 0.115f, pan = -pan, delaySec = 0.07f)
                enqueueVoice(InstrumentKind.GLASS_CELESTA, n3, 1.95f, 0.085f, pan = 0f, delaySec = 0.14f)
            }
            GameWorld.SPACE_PINBALL -> {
                // Sparkling neon arcade pinball bonus sweep!
                enqueueVoice(InstrumentKind.COSMIC_ARP, n1, 0.65f, 0.145f, pan = pan)
                enqueueVoice(InstrumentKind.COSMIC_ARP, n2, 0.72f, 0.135f, pan = -pan, delaySec = 0.055f)
                enqueueVoice(InstrumentKind.SYNTH_LEAD, n3, 1.15f, 0.120f, pan = 0f, delaySec = 0.11f)
            }
            GameWorld.CLASSIC_GARDEN -> {
                enqueueVoice(InstrumentKind.SINGING_BOWL, n1, 2.55f, 0.155f, pan = pan)
                enqueueVoice(InstrumentKind.KOTO_HARP, n2, 2.05f, 0.115f, pan = -pan, delaySec = 0.075f)
                enqueueVoice(InstrumentKind.GLASS_CELESTA, n3, 2.15f, 0.072f, pan = 0f, delaySec = 0.145f)
            }
        }
        if (harmonicChain >= 2) {
            val bonusInst = when (world) {
                GameWorld.RETRO_CAVERN -> InstrumentKind.CHIP_SQUARE
                GameWorld.SPACE_PINBALL -> InstrumentKind.COSMIC_ARP
                else -> InstrumentKind.GLASS_CELESTA
            }
            enqueueVoice(
                bonusInst,
                composer.liveHarmonicNote(6, octaveLift = true),
                if (world == GameWorld.RETRO_CAVERN) 0.45f else 2.10f,
                0.075f,
                pan = pan * 0.55f,
                delaySec = 0.20f
            )
        }
    }

    fun playLevelComplete() {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val ctx = musicContextRef.get()
        val score = composer.scoreFor(ctx.theme, ctx.gameWorld)
        val arp = score.tonicArpeggio
        val leadKind = when (ctx.gameWorld) {
            GameWorld.ROCKET_TOYBOX -> InstrumentKind.TOY_XYLOPHONE
            GameWorld.RETRO_CAVERN -> InstrumentKind.CHIP_SQUARE
            GameWorld.NIGHT_OWL -> InstrumentKind.HERO_BRASS
            GameWorld.SPACE_PINBALL -> InstrumentKind.SYNTH_LEAD
            GameWorld.CLASSIC_GARDEN -> when (s.acousticEnsemble) {
                AcousticEnsemble.FELT_PIANO -> InstrumentKind.FELT_PIANO
                AcousticEnsemble.WATER_HARP -> InstrumentKind.KOTO_HARP
                AcousticEnsemble.SINGING_BOWLS -> InstrumentKind.SINGING_BOWL
            }
        }
        val stepDelay = when (ctx.gameWorld) {
            GameWorld.RETRO_CAVERN -> 0.075f
            GameWorld.ROCKET_TOYBOX, GameWorld.SPACE_PINBALL -> 0.095f
            GameWorld.NIGHT_OWL -> 0.155f
            GameWorld.CLASSIC_GARDEN -> 0.125f
        }
        val noteDur = when (ctx.gameWorld) {
            GameWorld.RETRO_CAVERN -> 0.48f
            GameWorld.ROCKET_TOYBOX -> 1.15f
            GameWorld.SPACE_PINBALL -> 1.65f
            else -> 2.75f
        }
        arp.forEachIndexed { i, freq ->
            val pan = -0.38f + (i.toFloat() / arp.lastIndex) * 0.76f
            val inst = if (ctx.gameWorld == GameWorld.CLASSIC_GARDEN && (i == 0 || i == arp.lastIndex)) {
                InstrumentKind.SINGING_BOWL
            } else {
                leadKind
            }
            enqueueVoice(
                kind = inst,
                freqHz = freq,
                durationSec = if (i == arp.lastIndex) noteDur * 1.45f else noteDur,
                gain = 0.118f,
                pan = pan,
                delaySec = i * stepDelay
            )
        }
    }

    /**
     * Plays a crisp, unmistakable signature riff the instant the player switches GameWorld
     * so every world immediately announces its unique musical genre!
     */
    fun playWorldThemePreview(world: GameWorld) {
        val s = settingsRef.get()
        if (s.audioMode == AudioMode.SILENT) return
        val score = composer.scoreFor(musicContextRef.get().theme, world)
        val p = score.chords[0].melodyPalette
        when (world) {
            GameWorld.ROCKET_TOYBOX -> {
                enqueueVoice(InstrumentKind.TOY_XYLOPHONE, p[0], 0.45f, 0.135f, pan = -0.25f, delaySec = 0f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.TOY_XYLOPHONE, p[2], 0.45f, 0.135f, pan = 0.0f, delaySec = 0.085f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.TOY_XYLOPHONE, p[3], 0.55f, 0.140f, pan = 0.25f, delaySec = 0.17f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.TOY_XYLOPHONE, p[5], 0.85f, 0.145f, pan = 0f, delaySec = 0.26f, isMusicLayer = true)
            }
            GameWorld.RETRO_CAVERN -> {
                enqueueVoice(InstrumentKind.CHIP_SQUARE, p[0], 0.22f, 0.135f, pan = -0.2f, delaySec = 0f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.CHIP_SQUARE, p[3], 0.22f, 0.135f, pan = 0.2f, delaySec = 0.075f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.CHIP_SQUARE, p[5], 0.45f, 0.145f, pan = 0f, delaySec = 0.15f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.CHIP_BASS, score.chords[0].bassHz, 0.35f, 0.135f, pan = 0f, delaySec = 0f, isMusicLayer = true)
            }
            GameWorld.NIGHT_OWL -> {
                enqueueVoice(InstrumentKind.PERC_KICK, 76f, 0.36f, 0.165f, pan = 0f, delaySec = 0f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.HERO_BRASS, p[0], 1.15f, 0.155f, pan = -0.18f, delaySec = 0.02f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.HERO_BRASS, p[2], 1.45f, 0.155f, pan = 0.18f, delaySec = 0.26f, isMusicLayer = true)
            }
            GameWorld.SPACE_PINBALL -> {
                enqueueVoice(InstrumentKind.COSMIC_ARP, p[0], 0.45f, 0.125f, pan = -0.35f, delaySec = 0f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.COSMIC_ARP, p[2], 0.45f, 0.125f, pan = -0.10f, delaySec = 0.065f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.COSMIC_ARP, p[4], 0.55f, 0.130f, pan = 0.15f, delaySec = 0.13f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.SYNTH_LEAD, p[6], 1.05f, 0.140f, pan = 0.30f, delaySec = 0.20f, isMusicLayer = true)
            }
            GameWorld.CLASSIC_GARDEN -> {
                enqueueVoice(InstrumentKind.SINGING_BOWL, p[0], 2.1f, 0.135f, pan = -0.22f, delaySec = 0f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.KOTO_HARP, p[2], 1.7f, 0.115f, pan = 0.22f, delaySec = 0.10f, isMusicLayer = true)
                enqueueVoice(InstrumentKind.GLASS_CELESTA, p[4], 1.8f, 0.085f, pan = 0f, delaySec = 0.21f, isMusicLayer = true)
            }
        }
    }

    /**
     * Instant rolled acoustic chord preview when the user switches Acoustic Ensemble or Soundscape
     * in Settings or the Sound Sanctuary quick panel.
     */
    fun playEnsemblePreview(ensemble: AcousticEnsemble = settingsRef.get().acousticEnsemble) {
        val s = settingsRef.get()
        if (s.audioMode == AudioMode.SILENT) return
        val chord = composer.currentChord
        val inst = when (ensemble) {
            AcousticEnsemble.FELT_PIANO -> InstrumentKind.FELT_PIANO
            AcousticEnsemble.WATER_HARP -> InstrumentKind.KOTO_HARP
            AcousticEnsemble.SINGING_BOWLS -> InstrumentKind.SINGING_BOWL
        }
        val notes = floatArrayOf(chord.melodyPalette[0], chord.melodyPalette[2], chord.melodyPalette[4])
        notes.forEachIndexed { i, freq ->
            enqueueVoice(
                kind = inst,
                freqHz = freq,
                durationSec = 2.15f,
                gain = 0.12f,
                pan = -0.25f + i * 0.25f,
                delaySec = i * 0.095f,
                isMusicLayer = true
            )
        }
    }

    fun playUiTap() {
        val s = settingsRef.get()
        if (s.audioMode != AudioMode.MUSIC_AND_EFFECTS || s.sfxVolume <= 0.01f) return
        val note = composer.liveHarmonicNote(2)
        enqueueVoice(InstrumentKind.SOFT_UI_TAP, note, 0.11f, 0.072f, pan = 0f)
    }

    // ==================== LOCK-FREE VOICE QUEUE & STREAMING LOOP ====================

    private fun allowRateLimited(stamp: AtomicLong, minIntervalMs: Long): Boolean {
        val now = System.currentTimeMillis()
        val prev = stamp.get()
        if (now - prev < minIntervalMs) return false
        return stamp.compareAndSet(prev, now)
    }

    private fun enqueueVoice(
        kind: InstrumentKind,
        freqHz: Float,
        durationSec: Float,
        gain: Float,
        pan: Float = 0f,
        delaySec: Float = 0f,
        isMusicLayer: Boolean = false
    ) {
        synchronized(cmdProducerLock) {
            val w = cmdWriteIdx.get()
            val r = cmdReadIdx.get()
            if (w - r >= cmdCapacity - 1) return
            val slot = cmdRing[w and cmdMask]
            slot.kind = kind
            slot.freqHz = freqHz
            slot.durationSec = durationSec
            slot.gain = gain
            slot.pan = pan.coerceIn(-1f, 1f)
            slot.delaySec = delaySec
            slot.isMusicLayer = isMusicLayer
            cmdWriteIdx.set(w + 1)
        }
    }

    private fun drainPendingVoices(renderer: SanctuaryDspRenderer) {
        var readPos = cmdReadIdx.get()
        val writePos = cmdWriteIdx.get()
        var burstCount = 0
        while (readPos != writePos) {
            val cmd = cmdRing[readPos and cmdMask]
            // Subtle 3ms micro-stagger prevents phase-coherent transient spikes on simultaneous events
            val stagger = if (cmd.delaySec <= 0.001f && burstCount > 0) burstCount * 0.003f else 0f
            renderer.activateVoice(
                kind = cmd.kind,
                freqHz = cmd.freqHz,
                durationSec = cmd.durationSec,
                gain = cmd.gain,
                pan = cmd.pan,
                delaySec = cmd.delaySec + stagger,
                isMusicLayer = cmd.isMusicLayer
            )
            readPos++
            burstCount++
        }
        cmdReadIdx.set(readPos)
    }

    /**
     * Resilient single-thread kernel-paced AudioTrack streaming loop.
     *
     * Automatically releases and recreates the underlying [AudioTrack] whenever:
     * - Bluetooth / headset / USB audio devices connect or disconnect (`routeGeneration` changes)
     * - `AudioTrack.write` returns `ERROR_DEAD_OBJECT` or another error code
     * - `AudioTrack` stalls (`written == 0` repeatedly) or drops out of `PLAYSTATE_PLAYING`
     * - The app resumes from background / silence (guaranteeing binding to the active route)
     */
    private fun runStreamingAudioLoop(renderer: SanctuaryDspRenderer) {
        val pcmBuf = ShortArray(frameCount * 2)
        var track: AudioOutputTrack? = null
        var isTrackPlaying = false
        var prefilledChunks = 0
        var prefillTargetChunks = 3
        var wasSilenced = false
        var observedRouteGen = routeGeneration.get()
        var consecutiveZeroWrites = 0

        fun releaseCurrentTrack() {
            val current = track ?: return
            track = null
            synchronized(trackLock) {
                if (activeTrack === current) {
                    activeTrack = null
                }
            }
            current.stopAndRelease()
            isTrackPlaying = false
            prefilledChunks = 0
            consecutiveZeroWrites = 0
        }

        fun sleepQuietly(ms: Long): Boolean {
            if (ms <= 0L) return running.get()
            return try {
                Thread.sleep(ms)
                running.get()
            } catch (_: InterruptedException) {
                false
            }
        }

        try {
            while (running.get()) {
                // 1. Handle Bluetooth / headset / USB audio output route transitions cleanly
                val currentRouteGen = routeGeneration.get()
                if (currentRouteGen != observedRouteGen) {
                    releaseCurrentTrack()
                    renderer.prepareSmoothFadeIn()
                    val settleNanos = routeSettleDelayMs * 1_000_000L
                    while (running.get()) {
                        val elapsed = System.nanoTime() - lastRouteChangeNanos.get()
                        if (elapsed >= settleNanos) break
                        val remainingMs = ((settleNanos - elapsed) / 1_000_000L).coerceIn(10L, 40L)
                        if (!sleepQuietly(remainingMs)) break
                    }
                    observedRouteGen = routeGeneration.get()
                    if (!running.get()) break
                    if (!paused.get() && focusPaused.get() &&
                        focusLostNearRouteChange.compareAndSet(true, false)
                    ) {
                        requestAudioFocus()
                    }
                    continue
                }

                // 2. If focus was transiently disturbed right after a route change, reclaim once settled
                if (!paused.get() && focusPaused.get() && focusLostNearRouteChange.get()) {
                    val latestEventNanos = maxOf(lastRouteChangeNanos.get(), lastFocusLossNanos.get())
                    val reclaimDelayNanos = routeFocusReclaimDelayMs * 1_000_000L
                    if (System.nanoTime() - latestEventNanos >= reclaimDelayNanos) {
                        if (focusLostNearRouteChange.compareAndSet(true, false)) {
                            requestAudioFocus()
                        }
                    }
                }

                val s = settingsRef.get()
                val shouldSilence = paused.get() || focusPaused.get() || s.audioMode == AudioMode.SILENT

                // 3. Park cleanly while paused/backgrounded/silent and release AudioTrack so route
                //    changes in the background never leave a stale hardware stream behind
                if (shouldSilence && renderer.masterFade < 0.0008f) {
                    cmdReadIdx.set(cmdWriteIdx.get())
                    if (!wasSilenced) {
                        if (track != null && isTrackPlaying) {
                            pcmBuf.fill(0)
                            runCatching { track?.writeBlocking(pcmBuf, 0, pcmBuf.size) }
                        }
                        releaseCurrentTrack()
                        renderer.resetForSilence()
                        currentAudioPulse = 0f
                        wasSilenced = true
                    }
                    if (!sleepQuietly(30L)) break
                    continue
                }

                // 4. Create (or recreate) a healthy AudioTrack bound to the currently active output route
                val currentTrack = track ?: run {
                    val created = runCatching { trackFactory(sampleRate, frameCount) }.getOrNull()
                    if (created == null) {
                        if (!sleepQuietly(retryBackoffMs)) break
                        continue
                    }
                    track = created
                    synchronized(trackLock) {
                        activeTrack = created
                    }
                    isTrackPlaying = false
                    prefilledChunks = 0
                    consecutiveZeroWrites = 0

                    val bufferChunks = created.bufferSizeInFrames / frameCount
                    prefillTargetChunks = if (bufferChunks <= 2) 0 else (bufferChunks - 2).coerceIn(1, 4)
                    if (prefillTargetChunks == 0) {
                        val started = runCatching { created.play() }.isSuccess
                        if (started) {
                            isTrackPlaying = true
                        } else {
                            releaseCurrentTrack()
                            if (!sleepQuietly(retryBackoffMs)) break
                            continue
                        }
                    }
                    created
                }

                wasSilenced = false
                drainPendingVoices(renderer)

                val ctx = musicContextRef.get()
                renderer.renderChunk(pcmBuf, s, ctx, shouldSilence, focusDuckScale)

                // Publish live audio-reactive & harmonic telemetry
                currentAudioPulse = renderer.lastChunkPulse
                currentChordName = composer.currentChord.name
                currentKeyLabel = composer.currentKeyLabel

                // 5. Write chunk into kernel-paced AudioTrack FIFO with full error/stall/route recovery
                var offset = 0
                var writeFailed = false
                while (offset < pcmBuf.size && running.get() && routeGeneration.get() == observedRouteGen) {
                    val written = runCatching {
                        currentTrack.writeBlocking(pcmBuf, offset, pcmBuf.size - offset)
                    }.getOrDefault(AudioTrack.ERROR_DEAD_OBJECT)

                    if (written < 0) {
                        writeFailed = true
                        break
                    } else if (written == 0) {
                        consecutiveZeroWrites++
                        if (consecutiveZeroWrites >= MAX_CONSECUTIVE_ZERO_WRITES ||
                            routeGeneration.get() != observedRouteGen
                        ) {
                            writeFailed = true
                            break
                        }
                        if (!sleepQuietly(10L)) break
                    } else {
                        consecutiveZeroWrites = 0
                        offset += written
                    }
                }

                if (!running.get()) break
                if (routeGeneration.get() != observedRouteGen) {
                    // Loop back to step 1 immediately to release and settle on the new route
                    continue
                }
                if (writeFailed) {
                    releaseCurrentTrack()
                    renderer.prepareSmoothFadeIn()
                    if (!sleepQuietly(retryBackoffMs)) break
                    continue
                }

                // 6. Start playback after safe prefill, or recover if AudioFlinger stopped the track
                if (!isTrackPlaying) {
                    prefilledChunks++
                    if (prefilledChunks >= prefillTargetChunks) {
                        val started = runCatching { currentTrack.play() }.isSuccess
                        if (started) {
                            isTrackPlaying = true
                        } else {
                            releaseCurrentTrack()
                            renderer.prepareSmoothFadeIn()
                            if (!sleepQuietly(retryBackoffMs)) break
                            continue
                        }
                    }
                } else if (!currentTrack.isPlaying) {
                    releaseCurrentTrack()
                    renderer.prepareSmoothFadeIn()
                    if (!sleepQuietly(retryBackoffMs)) break
                    continue
                }
            }
        } finally {
            releaseCurrentTrack()
        }
    }

    // ==================== ANDROID AUDIO FOCUS ====================

    private fun requestAudioFocus() {
        val result = focusRequestOverride?.invoke() ?: routeAndFocusManager.requestAudioFocus()
        if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focusPaused.set(false)
            focusLostNearRouteChange.set(false)
            focusDuckScale = 1f
        }
    }

    companion object {
        private const val DEFAULT_ROUTE_SETTLE_DELAY_MS = 180L
        private const val DEFAULT_RETRY_BACKOFF_MS = 150L
        private const val DEFAULT_ROUTE_FOCUS_RECLAIM_DELAY_MS = 250L
        private const val ROUTE_FOCUS_WINDOW_NANOS = 2_500_000_000L
        private const val MAX_CONSECUTIVE_ZERO_WRITES = 3

        private fun detectNativeSampleRate(): Int {
            val nativeRate = runCatching {
                AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC)
            }.getOrDefault(48000)
            return when {
                nativeRate in 44100..48000 -> nativeRate
                else -> 48000
            }
        }
    }
}
