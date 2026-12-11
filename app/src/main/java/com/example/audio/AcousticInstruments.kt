package com.example.audio

import kotlin.math.PI
import kotlin.math.exp

/**
 * Expressive acoustic instrument voices for Ripple Garden:
 * - FELT_PIANO: Warm upright felt piano with soft wooden hammer transient & dynamic tone decay
 * - KOTO_HARP: Plucked acoustic string with bright-to-warm harmonic damping
 * - SINGING_BOWL: Tibetan meditation bowl with slow organic beat-pair shimmer
 * - BAMBOO_MARIMBA: Hollow resonant woody marimba / bamboo wind chime
 * - GLASS_CELESTA: Delicate crystalline celesta / frost glass harp
 * - WATER_DROPLET: Musical pentatonic kalimba-droplet hybrid (NO cartoon laser sweeps!)
 * - WATER_BRUSH: Filtered silk water-surface swish for skimming & gentle rain
 * - SOFT_UI_TAP: Barely-there warm wooden tap
 */
internal enum class InstrumentKind {
    // Original Classic Garden instruments (preserved identically)
    FELT_PIANO,
    KOTO_HARP,
    SINGING_BOWL,
    BAMBOO_MARIMBA,
    GLASS_CELESTA,
    WATER_DROPLET,
    WATER_BRUSH,
    SOFT_UI_TAP,

    // Rocket Toybox (playful kid + adult toy-pool adventure)
    TOY_XYLOPHONE,
    TOY_BASS,

    // Retro Dave (early-2000s DOS / 16-bit chiptune arcade)
    CHIP_SQUARE,
    CHIP_PULSE,
    CHIP_BASS,

    // Dark Knight (cinematic nocturnal Gotham orchestral)
    HERO_BRASS,
    DARK_STRINGS,

    // Space Pinball (80s Outrun synthwave & cosmic neon arcade)
    SYNTH_LEAD,
    COSMIC_ARP,
    SYNTH_BASS,

    // Multi-genre rhythmic percussion (kick/timpani, snare/pop, shaker/hat)
    PERC_KICK,
    PERC_SNARE,
    PERC_HAT
}

/**
 * Pre-allocated expressive polyphonic voice (zero heap allocations on the audio thread).
 * Each voice owns its own per-voice lowpass brightness envelope so plucked strings and
 * felt piano notes naturally darken as they sustain, just like real acoustic instruments.
 */
internal class AcousticVoice {
    var active = false
    var releasing = false
    var kind = InstrumentKind.FELT_PIANO
    var isMusicLayer = false

    var delaySamples = 0
    var remainingSamples = 0
    var totalSamples = 1
    var tailStartRemaining = 0

    // Wavetable oscillator phases [0.0, TABLE_SIZE)
    var phase1 = 0.0
    var phase2 = 0.0
    var phaseInc1 = 0.0
    var phaseInc2 = 0.0

    // Short subtle pitch inflection for WATER_DROPLET cavity resonance (lasts only ~18ms)
    var curFreq = 440f
    var targetFreq = 440f
    var freqGlideCoeff = 0f
    var hasPitchInflection = false

    // Smooth click-free attack + dual-stage exponential acoustic decay
    var attack = 0f
    var attackStep = 0.002f
    var envMain = 1f
    var decayMain = 0.9996f
    var envOver = 1f
    var decayOver = 0.9985f
    var envTransient = 1f
    var decayTransient = 0.992f
    var releaseGain = 1f

    // Per-voice dynamic acoustic tone low-pass filter (bright on attack -> warm on sustain)
    var lpState = 0f
    var lpCutoffStart = 0.35f
    var lpCutoffEnd = 0.08f
    var lpEnv = 1f
    var lpDecay = 0.9992f

    // Bandpass state for WATER_BRUSH (organic water skim / raindrop mist)
    val brushFilter = StateVariableFilter()
    var brushFreqCoeff = 0.08f
    var brushDamp = 0.9f

    var gainL = 0.1f
    var gainR = 0.1f
    var reverbSend = 0.32f
    var ageOrder = 0L

    fun configure(
        sampleRate: Int,
        kind: InstrumentKind,
        freqHz: Float,
        durationSec: Float,
        gain: Float,
        pan: Float,
        delaySec: Float,
        isMusicLayer: Boolean,
        serial: Long
    ) {
        val freqToInc = AudioDspPrimitives.TABLE_SIZE_DOUBLE / sampleRate
        val safeDur = durationSec.coerceIn(0.05f, 4.8f)
        val totalSamp = (safeDur * sampleRate).toInt().coerceAtLeast(1024)
        val safeFreq = freqHz.coerceIn(68f, 3200f)
        val clampedPan = pan.coerceIn(-0.78f, 0.78f)

        // Smooth equal-power-style stereo panning
        val angle = (clampedPan + 1f) * 0.5f // [0, 1]
        val panL = kotlin.math.cos(angle * PI * 0.5).toFloat() * gain * 1.15f
        val panR = kotlin.math.sin(angle * PI * 0.5).toFloat() * gain * 1.15f

        this.kind = kind
        this.isMusicLayer = isMusicLayer
        this.delaySamples = (delaySec.coerceAtLeast(0f) * sampleRate).toInt()
        this.totalSamples = totalSamp
        this.remainingSamples = totalSamp
        this.tailStartRemaining = (totalSamp * 0.18f).toInt().coerceAtLeast(384)

        this.phase1 = 0.0
        this.phase2 = 0.0
        this.curFreq = safeFreq
        this.targetFreq = safeFreq
        this.freqGlideCoeff = 0f
        this.hasPitchInflection = false

        this.attack = 0f
        this.envMain = 1f
        this.envOver = 1f
        this.envTransient = 1f
        this.releaseGain = 1f
        this.releasing = false

        this.lpState = 0f
        this.lpEnv = 1f
        this.brushFilter.reset()

        this.gainL = panL
        this.gainR = panR
        this.ageOrder = serial

        when (kind) {
            InstrumentKind.FELT_PIANO -> {
                // Soft felt-hammer attack (~10ms), warm singing sustain, subtle unison shimmer
                val atkSamp = (sampleRate * 0.011f).coerceAtLeast(320f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                // Slight natural piano string pair detuning (+1.6 cents)
                phaseInc2 = (safeFreq * 1.00095) * freqToInc
                decayMain = exp(-3.1 / totalSamp).toFloat()
                decayOver = exp(-6.8 / totalSamp).toFloat()
                decayTransient = exp(-36.0 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 4.5f / sampleRate * 2f * PI.toFloat()).coerceIn(0.10f, 0.55f)
                lpCutoffEnd = (safeFreq * 1.45f / sampleRate * 2f * PI.toFloat()).coerceIn(0.03f, 0.22f)
                lpDecay = exp(-4.2 / totalSamp).toFloat()
                reverbSend = 0.36f
            }

            InstrumentKind.KOTO_HARP -> {
                // Crisp silk pluck (~6ms) with bright initial harmonics warming swiftly
                val atkSamp = (sampleRate * 0.0065f).coerceAtLeast(240f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 2.0).coerceAtMost(2900.0) * freqToInc
                decayMain = exp(-3.5 / totalSamp).toFloat()
                decayOver = exp(-8.2 / totalSamp).toFloat()
                decayTransient = exp(-48.0 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 6.0f / sampleRate * 2f * PI.toFloat()).coerceIn(0.15f, 0.68f)
                lpCutoffEnd = (safeFreq * 1.35f / sampleRate * 2f * PI.toFloat()).coerceIn(0.035f, 0.20f)
                lpDecay = exp(-5.8 / totalSamp).toFloat()
                reverbSend = 0.42f
            }

            InstrumentKind.SINGING_BOWL -> {
                // Velvet slow bloom (~28ms) + hypnotic organic beating overtone
                val atkSamp = (sampleRate * 0.028f).coerceAtLeast(700f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                // Classic gentle bowl beating (~0.85 Hz slow meditative shimmer)
                phaseInc2 = (safeFreq * 2.0028).coerceAtMost(2800.0) * freqToInc
                decayMain = exp(-2.4 / totalSamp).toFloat()
                decayOver = exp(-4.1 / totalSamp).toFloat()
                decayTransient = exp(-18.0 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 3.8f / sampleRate * 2f * PI.toFloat()).coerceIn(0.09f, 0.48f)
                lpCutoffEnd = (safeFreq * 1.3f / sampleRate * 2f * PI.toFloat()).coerceIn(0.03f, 0.18f)
                lpDecay = exp(-3.0 / totalSamp).toFloat()
                reverbSend = 0.50f
            }

            InstrumentKind.BAMBOO_MARIMBA -> {
                // Warm hollow wooden resonance (~7ms attack)
                val atkSamp = (sampleRate * 0.007f).coerceAtLeast(240f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 3.0).coerceAtMost(3100.0) * freqToInc
                decayMain = exp(-4.6 / totalSamp).toFloat()
                decayOver = exp(-11.0 / totalSamp).toFloat()
                decayTransient = exp(-55.0 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 4.2f / sampleRate * 2f * PI.toFloat()).coerceIn(0.12f, 0.52f)
                lpCutoffEnd = (safeFreq * 1.4f / sampleRate * 2f * PI.toFloat()).coerceIn(0.04f, 0.18f)
                lpDecay = exp(-6.5 / totalSamp).toFloat()
                reverbSend = 0.34f
            }

            InstrumentKind.GLASS_CELESTA -> {
                // Delicate translucent shimmer (~9ms attack)
                val atkSamp = (sampleRate * 0.009f).coerceAtLeast(280f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 2.0012).coerceAtMost(3000.0) * freqToInc
                decayMain = exp(-3.0 / totalSamp).toFloat()
                decayOver = exp(-5.4 / totalSamp).toFloat()
                decayTransient = exp(-40.0 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 4.6f / sampleRate * 2f * PI.toFloat()).coerceIn(0.14f, 0.58f)
                lpCutoffEnd = (safeFreq * 1.6f / sampleRate * 2f * PI.toFloat()).coerceIn(0.05f, 0.24f)
                lpDecay = exp(-4.0 / totalSamp).toFloat()
                reverbSend = 0.46f
            }

            InstrumentKind.WATER_DROPLET -> {
                // Organic water droplet merged with a musical wooden kalimba tone tuned to the chord!
                // Very brief, subtle natural bubble rise (from 0.90x -> 1.00x in 18ms) — NEVER a laser sweep!
                val atkSamp = (sampleRate * 0.0075f).coerceAtLeast(260f)
                attackStep = 1f / atkSamp
                curFreq = (safeFreq * 0.90f).coerceAtLeast(110f)
                targetFreq = safeFreq
                hasPitchInflection = true
                val glideSamples = (sampleRate * 0.018f).coerceAtLeast(400f)
                freqGlideCoeff = (1.0 - exp(-3.8 / glideSamples)).toFloat()
                phaseInc1 = curFreq * freqToInc
                phaseInc2 = (safeFreq * 2.0).coerceAtMost(2600.0) * freqToInc
                decayMain = exp(-5.2 / totalSamp).toFloat()
                decayOver = exp(-12.5 / totalSamp).toFloat()
                decayTransient = exp(-32.0 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 3.2f / sampleRate * 2f * PI.toFloat()).coerceIn(0.09f, 0.42f)
                lpCutoffEnd = (safeFreq * 1.3f / sampleRate * 2f * PI.toFloat()).coerceIn(0.04f, 0.18f)
                lpDecay = exp(-6.2 / totalSamp).toFloat()
                reverbSend = 0.34f
            }

            InstrumentKind.WATER_BRUSH -> {
                // Soft silk water-surface swish using filtered noise (no chirpy sine blips!)
                val atkSamp = (sampleRate * 0.025f).coerceAtLeast(600f)
                attackStep = 1f / atkSamp
                decayMain = exp(-4.8 / totalSamp).toFloat()
                brushFreqCoeff = (safeFreq.coerceIn(380f, 1600f) * 2f * PI.toFloat() / sampleRate).coerceIn(0.03f, 0.24f)
                brushDamp = 0.85f
                reverbSend = 0.26f
            }

            InstrumentKind.SOFT_UI_TAP -> {
                // Subtle warm wooden marimba tick (5ms attack, zero harsh click)
                val atkSamp = (sampleRate * 0.0055f).coerceAtLeast(200f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 1.5).coerceAtMost(2000.0) * freqToInc
                decayMain = exp(-7.5 / totalSamp).toFloat()
                decayOver = exp(-14.0 / totalSamp).toFloat()
                lpCutoffStart = 0.24f
                lpCutoffEnd = 0.08f
                lpDecay = exp(-8.0 / totalSamp).toFloat()
                reverbSend = 0.08f
            }

            // ==================== ROCKET TOYBOX ====================
            InstrumentKind.TOY_XYLOPHONE -> {
                // Bright, cheerful wooden xylophone + glockenspiel shimmer
                val atkSamp = (sampleRate * 0.006f).coerceAtLeast(240f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 2.0).coerceAtMost(2600.0) * freqToInc
                decayMain = exp(-5.2 / totalSamp).toFloat()
                decayOver = exp(-10.5 / totalSamp).toFloat()
                decayTransient = exp(-42.0 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 4.2f / sampleRate * 2f * PI.toFloat()).coerceIn(0.14f, 0.38f)
                lpCutoffEnd = (safeFreq * 1.6f / sampleRate * 2f * PI.toFloat()).coerceIn(0.05f, 0.20f)
                lpDecay = exp(-6.8 / totalSamp).toFloat()
                reverbSend = 0.24f
            }

            InstrumentKind.TOY_BASS -> {
                // Bouncy cartoon plucky bass (round, punchy, fun!)
                val atkSamp = (sampleRate * 0.006f).coerceAtLeast(220f)
                attackStep = 1f / atkSamp
                curFreq = (safeFreq * 1.09f).coerceAtMost(600f)
                targetFreq = safeFreq
                hasPitchInflection = true
                val glideSamples = (sampleRate * 0.022f).coerceAtLeast(450f)
                freqGlideCoeff = (1.0 - exp(-4.2 / glideSamples)).toFloat()
                phaseInc1 = curFreq * freqToInc
                phaseInc2 = (safeFreq * 2.0).coerceAtMost(1400.0) * freqToInc
                decayMain = exp(-4.4 / totalSamp).toFloat()
                decayOver = exp(-11.0 / totalSamp).toFloat()
                lpCutoffStart = 0.26f
                lpCutoffEnd = 0.075f
                lpDecay = exp(-7.0 / totalSamp).toFloat()
                reverbSend = 0.12f
            }

            // ==================== RETRO DAVE (CHIPTUNE) ====================
            InstrumentKind.CHIP_SQUARE -> {
                // Authentic early-2000s / 16-bit DOS square lead with crisp retro vibrato-detune
                val atkSamp = (sampleRate * 0.006f).coerceAtLeast(220f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 1.0032) * freqToInc
                decayMain = exp(-2.2 / totalSamp).toFloat()
                decayOver = exp(-4.5 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 4.6f / sampleRate * 2f * PI.toFloat()).coerceIn(0.16f, 0.36f)
                lpCutoffEnd = (safeFreq * 2.4f / sampleRate * 2f * PI.toFloat()).coerceIn(0.10f, 0.28f)
                lpDecay = exp(-2.6 / totalSamp).toFloat()
                reverbSend = 0.14f
            }

            InstrumentKind.CHIP_PULSE -> {
                // Tight 25%-duty retro arcade pulse pluck for fast broken-chord arpeggios
                val atkSamp = (sampleRate * 0.006f).coerceAtLeast(220f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 2.0).coerceAtMost(2400.0) * freqToInc
                decayMain = exp(-4.8 / totalSamp).toFloat()
                decayOver = exp(-8.5 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 4.4f / sampleRate * 2f * PI.toFloat()).coerceIn(0.16f, 0.36f)
                lpCutoffEnd = (safeFreq * 2.0f / sampleRate * 2f * PI.toFloat()).coerceIn(0.08f, 0.24f)
                lpDecay = exp(-5.0 / totalSamp).toFloat()
                reverbSend = 0.12f
            }

            InstrumentKind.CHIP_BASS -> {
                // Punchy driving retro arcade octave-pumping bassline
                val atkSamp = (sampleRate * 0.0055f).coerceAtLeast(200f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 2.0).coerceAtMost(1600.0) * freqToInc
                decayMain = exp(-3.4 / totalSamp).toFloat()
                decayOver = exp(-7.5 / totalSamp).toFloat()
                lpCutoffStart = 0.26f
                lpCutoffEnd = 0.095f
                lpDecay = exp(-4.5 / totalSamp).toFloat()
                reverbSend = 0.08f
            }

            // ==================== DARK KNIGHT (CINEMATIC GOTHAM) ====================
            InstrumentKind.HERO_BRASS -> {
                // Majestic, brooding French horn / superhero cinema brass swell
                val atkSamp = (sampleRate * 0.045f).coerceAtLeast(1200f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                // Rich orchestral horn unison detuning (+3.5 cents)
                phaseInc2 = (safeFreq * 1.0020) * freqToInc
                decayMain = exp(-1.8 / totalSamp).toFloat()
                decayOver = exp(-3.0 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 4.2f / sampleRate * 2f * PI.toFloat()).coerceIn(0.14f, 0.38f)
                lpCutoffEnd = (safeFreq * 1.8f / sampleRate * 2f * PI.toFloat()).coerceIn(0.06f, 0.22f)
                lpDecay = exp(-2.2 / totalSamp).toFloat()
                reverbSend = 0.52f
            }

            InstrumentKind.DARK_STRINGS -> {
                // Tight rhythmic cello / viola marcato ostinato (classic action thriller pulse!)
                val atkSamp = (sampleRate * 0.012f).coerceAtLeast(360f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 0.9982) * freqToInc
                decayMain = exp(-4.8 / totalSamp).toFloat()
                decayOver = exp(-7.8 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 3.8f / sampleRate * 2f * PI.toFloat()).coerceIn(0.12f, 0.36f)
                lpCutoffEnd = (safeFreq * 1.5f / sampleRate * 2f * PI.toFloat()).coerceIn(0.05f, 0.18f)
                lpDecay = exp(-5.4 / totalSamp).toFloat()
                reverbSend = 0.36f
            }

            // ==================== SPACE PINBALL (80s SYNTHWAVE) ====================
            InstrumentKind.SYNTH_LEAD -> {
                // Lush detuned Outrun analog polysynth lead
                val atkSamp = (sampleRate * 0.010f).coerceAtLeast(300f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 1.0046) * freqToInc
                decayMain = exp(-2.5 / totalSamp).toFloat()
                decayOver = exp(-5.2 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 4.4f / sampleRate * 2f * PI.toFloat()).coerceIn(0.16f, 0.38f)
                lpCutoffEnd = (safeFreq * 1.8f / sampleRate * 2f * PI.toFloat()).coerceIn(0.07f, 0.22f)
                lpDecay = exp(-3.6 / totalSamp).toFloat()
                reverbSend = 0.44f
            }

            InstrumentKind.COSMIC_ARP -> {
                // Sparkling neon arcade FM-bell / crystal synth arpeggiator
                val atkSamp = (sampleRate * 0.006f).coerceAtLeast(220f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 2.0).coerceAtMost(2400.0) * freqToInc
                decayMain = exp(-5.0 / totalSamp).toFloat()
                decayOver = exp(-10.0 / totalSamp).toFloat()
                lpCutoffStart = (safeFreq * 4.4f / sampleRate * 2f * PI.toFloat()).coerceIn(0.16f, 0.38f)
                lpCutoffEnd = (safeFreq * 1.7f / sampleRate * 2f * PI.toFloat()).coerceIn(0.06f, 0.22f)
                lpDecay = exp(-6.2 / totalSamp).toFloat()
                reverbSend = 0.38f
            }

            InstrumentKind.SYNTH_BASS -> {
                // Rolling punchy 80s analog Moog-style synthwave bass
                val atkSamp = (sampleRate * 0.0055f).coerceAtLeast(210f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq * freqToInc
                phaseInc2 = (safeFreq * 1.0028) * freqToInc
                decayMain = exp(-4.2 / totalSamp).toFloat()
                decayOver = exp(-8.8 / totalSamp).toFloat()
                lpCutoffStart = 0.28f
                lpCutoffEnd = 0.09f
                lpDecay = exp(-6.4 / totalSamp).toFloat()
                reverbSend = 0.14f
            }

            // ==================== PERCUSSION (ZERO-CLICK STUDIO DRUMS) ====================
            InstrumentKind.PERC_KICK -> {
                // Warm punchy kick / cinema taiko drum (smooth 4.5ms attack + musical pitch drop)
                val atkSamp = (sampleRate * 0.0045f).coerceAtLeast(180f)
                attackStep = 1f / atkSamp
                curFreq = (safeFreq * 2.15f).coerceAtMost(340f)
                targetFreq = safeFreq.coerceIn(68f, 140f)
                hasPitchInflection = true
                val glideSamples = (sampleRate * 0.042f).coerceAtLeast(900f)
                freqGlideCoeff = (1.0 - exp(-4.6 / glideSamples)).toFloat()
                phaseInc1 = curFreq * freqToInc
                phaseInc2 = (targetFreq * 1.5) * freqToInc
                decayMain = exp(-5.6 / totalSamp).toFloat()
                decayOver = exp(-14.0 / totalSamp).toFloat()
                lpCutoffStart = 0.24f
                lpCutoffEnd = 0.08f
                lpDecay = exp(-6.5 / totalSamp).toFloat()
                reverbSend = 0.18f
            }

            InstrumentKind.PERC_SNARE -> {
                // Crisp musical snare / retro arcade clap (bandpass noise + woody body tone)
                val atkSamp = (sampleRate * 0.005f).coerceAtLeast(190f)
                attackStep = 1f / atkSamp
                phaseInc1 = safeFreq.coerceIn(150f, 340f) * freqToInc
                decayMain = exp(-6.8 / totalSamp).toFloat()
                decayOver = exp(-12.5 / totalSamp).toFloat()
                brushFreqCoeff = (safeFreq.coerceIn(850f, 1950f) * 2f * PI.toFloat() / sampleRate).coerceIn(0.08f, 0.26f)
                brushDamp = 0.95f
                lpCutoffStart = 0.42f
                lpCutoffEnd = 0.16f
                lpDecay = exp(-7.5 / totalSamp).toFloat()
                reverbSend = 0.22f
            }

            InstrumentKind.PERC_HAT -> {
                // Light crisp hi-hat / toy shaker (never harsh, silky upper bandpass)
                val atkSamp = (sampleRate * 0.005f).coerceAtLeast(190f)
                attackStep = 1f / atkSamp
                decayMain = exp(-9.2 / totalSamp).toFloat()
                brushFreqCoeff = (safeFreq.coerceIn(1900f, 3100f) * 2f * PI.toFloat() / sampleRate).coerceIn(0.16f, 0.30f)
                brushDamp = 0.92f
                lpCutoffStart = 0.44f
                lpCutoffEnd = 0.18f
                lpDecay = exp(-9.0 / totalSamp).toFloat()
                reverbSend = 0.14f
            }
        }

        this.active = true
    }

    /**
     * Renders one mono voice sample and returns it (caller applies stereo gainL/gainR).
     */
    fun nextSample(sampleRate: Int, noiseRng: FastNoiseRng): Float {
        if (delaySamples > 0) {
            delaySamples--
            return 0f
        }
        remainingSamples--
        if (remainingSamples <= 0) {
            active = false
            return 0f
        }

        if (attack < 1f) {
            attack += attackStep
            if (attack > 1f) attack = 1f
        }

        if (releasing) {
            releaseGain -= 0.0014f // ~15ms silky click-free release
            if (releaseGain <= 0f) {
                active = false
                return 0f
            }
        }

        val tailFade = if (remainingSamples < tailStartRemaining) {
            remainingSamples.toFloat() / tailStartRemaining.toFloat()
        } else {
            1f
        }

        val rawSample = when (kind) {
            InstrumentKind.FELT_PIANO -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                envTransient *= decayTransient
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_FELT_PIANO, phase1) * 0.72f +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.28f
                // Soft felt-hammer thump blended gently into initial 20ms
                val hammer = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase1) * 0.14f * envTransient
                val sig = body * envMain + hammer
                applyDynamicLp(sig)
            }

            InstrumentKind.KOTO_HARP -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_PLUCK_STRING, phase1) * 0.78f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.22f * envOver
                applyDynamicLp(body)
            }

            InstrumentKind.SINGING_BOWL -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINGING_BOWL, phase1) * 0.76f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.24f * envOver
                applyDynamicLp(body)
            }

            InstrumentKind.BAMBOO_MARIMBA -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_BAMBOO_WOOD, phase1) * 0.84f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.16f * envOver
                applyDynamicLp(body)
            }

            InstrumentKind.GLASS_CELESTA -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase1) * 0.76f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.24f * envOver
                applyDynamicLp(body)
            }

            InstrumentKind.WATER_DROPLET -> {
                if (hasPitchInflection) {
                    curFreq += (targetFreq - curFreq) * freqGlideCoeff
                    phaseInc1 = curFreq * (AudioDspPrimitives.TABLE_SIZE_DOUBLE / sampleRate)
                }
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_BAMBOO_WOOD, phase1) * 0.82f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.18f * envOver
                applyDynamicLp(body)
            }

            InstrumentKind.WATER_BRUSH -> {
                envMain *= decayMain
                val n = noiseRng.nextBipolar()
                brushFilter.process(n, brushFreqCoeff, brushDamp)
                brushFilter.bp * envMain * 1.45f
            }

            InstrumentKind.SOFT_UI_TAP -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_BAMBOO_WOOD, phase1) * 0.85f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.15f * envOver
                applyDynamicLp(body)
            }

            InstrumentKind.TOY_XYLOPHONE -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                envTransient *= decayTransient
                val mallet = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_TOY_MALLET, phase1) * 0.74f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.26f * envOver
                val pop = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.16f * envTransient
                applyDynamicLp(mallet + pop)
            }

            InstrumentKind.TOY_BASS -> {
                if (hasPitchInflection) {
                    curFreq += (targetFreq - curFreq) * freqGlideCoeff
                    phaseInc1 = curFreq * (AudioDspPrimitives.TABLE_SIZE_DOUBLE / sampleRate)
                }
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_BAMBOO_WOOD, phase1) * 0.78f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.22f * envOver
                applyDynamicLp(body)
            }

            InstrumentKind.CHIP_SQUARE -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_CHIP_SQUARE, phase1) * 0.72f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_CHIP_PULSE, phase2) * 0.28f * envMain
                applyDynamicLp(body)
            }

            InstrumentKind.CHIP_PULSE -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_CHIP_PULSE, phase1) * 0.80f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.20f * envOver
                applyDynamicLp(body)
            }

            InstrumentKind.CHIP_BASS -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val body = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_CHIP_SQUARE, phase1) * 0.62f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase1) * 0.26f * envMain +
                    AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_CHIP_PULSE, phase2) * 0.12f * envOver
                applyDynamicLp(body)
            }

            InstrumentKind.HERO_BRASS -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val horn1 = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_HERO_BRASS, phase1)
                val horn2 = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SYNTH_SAW, phase2)
                val body = (horn1 * 0.68f + horn2 * 0.32f) * envMain
                applyDynamicLp(body)
            }

            InstrumentKind.DARK_STRINGS -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val s1 = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SYNTH_SAW, phase1)
                val s2 = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_WARM_PAD, phase2)
                val body = (s1 * 0.60f + s2 * 0.40f) * envMain
                applyDynamicLp(body)
            }

            InstrumentKind.SYNTH_LEAD -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val s1 = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SYNTH_SAW, phase1)
                val s2 = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SYNTH_SAW, phase2)
                val body = (s1 * 0.56f + s2 * 0.44f) * envMain
                applyDynamicLp(body)
            }

            InstrumentKind.COSMIC_ARP -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val s1 = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_CHIP_PULSE, phase1) * 0.72f * envMain
                val s2 = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.28f * envOver
                applyDynamicLp(s1 + s2)
            }

            InstrumentKind.SYNTH_BASS -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val s1 = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SYNTH_SAW, phase1) * 0.58f * envMain
                val s2 = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase2) * 0.42f * envMain
                applyDynamicLp(s1 + s2)
            }

            InstrumentKind.PERC_KICK -> {
                if (hasPitchInflection) {
                    curFreq += (targetFreq - curFreq) * freqGlideCoeff
                    phaseInc1 = curFreq * (AudioDspPrimitives.TABLE_SIZE_DOUBLE / sampleRate)
                }
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                phase2 = AudioDspPrimitives.advancePhase(phase2, phaseInc2)
                envMain *= decayMain
                envOver *= decayOver
                val sub = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase1) * 0.86f * envMain
                val punch = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_BAMBOO_WOOD, phase2) * 0.14f * envOver
                applyDynamicLp(sub + punch)
            }

            InstrumentKind.PERC_SNARE -> {
                phase1 = AudioDspPrimitives.advancePhase(phase1, phaseInc1)
                envMain *= decayMain
                envOver *= decayOver
                val n = noiseRng.nextBipolar()
                brushFilter.process(n, brushFreqCoeff, brushDamp)
                val snap = brushFilter.bp * 0.78f * envMain
                val tone = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phase1) * 0.34f * envOver
                applyDynamicLp(snap + tone)
            }

            InstrumentKind.PERC_HAT -> {
                envMain *= decayMain
                val n = noiseRng.nextBipolar()
                brushFilter.process(n, brushFreqCoeff, brushDamp)
                applyDynamicLp(brushFilter.bp * 0.68f * envMain)
            }
        }

        // Smooth squared attack curve (zero corner derivative at t=0!)
        val smoothAttack = attack * attack
        return rawSample * smoothAttack * tailFade * releaseGain
    }

    private inline fun applyDynamicLp(input: Float): Float {
        lpEnv *= lpDecay
        val coeff = (lpCutoffEnd + (lpCutoffStart - lpCutoffEnd) * lpEnv).coerceIn(0.025f, 0.72f)
        lpState = AudioDspPrimitives.flushDenormal(lpState + coeff * (input - lpState))
        return lpState
    }
}

/**
 * Dual-slot Crossfading Velvet String/Breath Pad.
 *
 * Unlike raw pitch-gliding sine chords (which bend out of tune between chords!), this pad
 * maintains TWO independent 4-note chord beds (Slot A and Slot B) and crossfades them with a
 * smooth equal-power cosine-like swell over ~2.2 seconds whenever the harmony changes.
 * Result: Every chord transition is 100% IN TUNE, lush, warm, and completely glitch-free!
 */
internal class CrossfadingBreathPad(private val sampleRate: Int) {
    private val freqToInc = AudioDspPrimitives.TABLE_SIZE_DOUBLE / sampleRate
    private val twoPiOverSr = (2.0 * PI / sampleRate).toFloat()

    private class ChordSlot {
        val freqs = floatArrayOf(146.83f, 220.00f, 293.66f, 369.99f)
        val phases = DoubleArray(5) // 4 chord voices + 1 gentle stereo chorus voice
        var gain = 0f
        var targetGain = 0f
    }

    private val slotA = ChordSlot()
    private val slotB = ChordSlot()
    private var activeIsA = true

    private var breathePhase = 0.0
    private val breatheInc = 0.14 * freqToInc

    private val filterL = StateVariableFilter()
    private val filterR = StateVariableFilter()

    // Crossfade speed (~2.1 seconds smooth bloom)
    private val xfadeStep = 1f / (sampleRate * 2.1f)

    var outL: Float = 0f
        private set
    var outR: Float = 0f
        private set

    init {
        slotA.gain = 1f
        slotA.targetGain = 1f
        slotB.gain = 0f
        slotB.targetGain = 0f
    }

    fun reset() {
        filterL.reset()
        filterR.reset()
        outL = 0f
        outR = 0f
    }

    /**
     * Smoothly crossfades to a new 4-note chord voicing with ZERO pitch bending!
     */
    fun transitionToChord(n0: Float, n1: Float, n2: Float, n3: Float) {
        val incoming = if (activeIsA) slotB else slotA
        val outgoing = if (activeIsA) slotA else slotB
        incoming.freqs[0] = n0.coerceIn(108f, 600f)
        incoming.freqs[1] = n1.coerceIn(130f, 800f)
        incoming.freqs[2] = n2.coerceIn(180f, 1100f)
        incoming.freqs[3] = n3.coerceIn(220f, 1400f)
        // Keep phase continuous if starting from zero gain; reset cleanly if silent
        if (incoming.gain < 0.005f) {
            incoming.phases.fill(0.0)
        }
        incoming.targetGain = 1f
        outgoing.targetGain = 0f
        activeIsA = !activeIsA
    }

    fun processSample(
        gain: Float,
        bloomProgress: Float,
        pondActivity: Float,
        subdued: Float,
        timbreMode: Int = 0
    ) {
        if (gain <= 0.0001f) {
            outL = 0f
            outR = 0f
            return
        }

        // Linear-to-smoothstep crossfade envelopes (never clicks, never pitch-slurs)
        slotA.gain = stepToward(slotA.gain, slotA.targetGain, xfadeStep)
        slotB.gain = stepToward(slotB.gain, slotB.targetGain, xfadeStep)

        breathePhase = AudioDspPrimitives.advancePhase(breathePhase, breatheInc)
        val breathe = 0.78f + 0.22f * AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, breathePhase)

        val table = when (timbreMode) {
            1 -> AudioDspPrimitives.WAVE_HERO_BRASS    // Dark Knight gothic orchestral bed
            2 -> AudioDspPrimitives.WAVE_SYNTH_SAW     // Space Pinball warm analog synth pad
            else -> AudioDspPrimitives.WAVE_WARM_PAD   // Classic Garden / Toybox velvet pad
        }

        var sumL = 0f
        var sumR = 0f

        if (slotA.gain > 0.0005f) {
            val w = smoothCurve(slotA.gain)
            renderSlot(slotA, w, bloomProgress, subdued, table)
            sumL += slotOutL
            sumR += slotOutR
        }
        if (slotB.gain > 0.0005f) {
            val w = smoothCurve(slotB.gain)
            renderSlot(slotB, w, bloomProgress, subdued, table)
            sumL += slotOutL
            sumR += slotOutR
        }

        // World-shaped filter warmth (darker brooding in Gotham, brighter silk in Space Pinball)
        val baseCutoff = when (timbreMode) {
            1 -> 340f
            2 -> 640f
            else -> 460f
        }
        val cutoffHz = (baseCutoff + bloomProgress * 340f + pondActivity * 190f - subdued * 140f)
            .coerceIn(240f, 1450f)
        val fCoeff = (cutoffHz * twoPiOverSr).coerceIn(0.02f, 0.30f)
        filterL.process(sumL, fCoeff, 1.35f)
        filterR.process(sumR, fCoeff, 1.35f)

        val scale = gain * breathe
        outL = filterL.lp * scale
        outR = filterR.lp * scale
    }

    private var slotOutL = 0f
    private var slotOutR = 0f

    private fun renderSlot(slot: ChordSlot, weight: Float, bloom: Float, subdued: Float, tbl: FloatArray) {
        slot.phases[0] = AudioDspPrimitives.advancePhase(slot.phases[0], slot.freqs[0] * freqToInc)
        slot.phases[1] = AudioDspPrimitives.advancePhase(slot.phases[1], slot.freqs[1] * freqToInc)
        slot.phases[2] = AudioDspPrimitives.advancePhase(slot.phases[2], slot.freqs[2] * freqToInc)
        slot.phases[3] = AudioDspPrimitives.advancePhase(slot.phases[3], slot.freqs[3] * freqToInc)
        // Subtle lush stereo ensemble detune on voice 1 (+2.2 cents)
        slot.phases[4] = AudioDspPrimitives.advancePhase(slot.phases[4], (slot.freqs[1] * 1.0013) * freqToInc)

        val v0 = AudioDspPrimitives.sampleTable(tbl, slot.phases[0])
        val v1L = AudioDspPrimitives.sampleTable(tbl, slot.phases[1])
        val v1R = AudioDspPrimitives.sampleTable(tbl, slot.phases[4])
        val v2 = AudioDspPrimitives.sampleTable(tbl, slot.phases[2])
        val v3L = AudioDspPrimitives.sampleTable(tbl, slot.phases[3])
        val v3R = AudioDspPrimitives.sampleTable(
            tbl,
            AudioDspPrimitives.advancePhase(slot.phases[3], 640.0)
        )

        val upperColor = (0.14f + bloom * 0.16f) * (1f - subdued * 0.45f)
        slotOutL = (v0 * 0.36f + v1L * 0.26f + v2 * 0.22f + v3L * upperColor) * weight
        slotOutR = (v0 * 0.36f + v1R * 0.26f + v2 * 0.22f + v3R * upperColor) * weight
    }

    private inline fun stepToward(cur: Float, target: Float, step: Float): Float {
        return when {
            cur < target -> (cur + step).coerceAtMost(target)
            cur > target -> (cur - step).coerceAtLeast(target)
            else -> target
        }
    }

    // Smooth S-curve (3x^2 - 2x^3) so crossfade has zero slope at both ends
    private inline fun smoothCurve(x: Float): Float = x * x * (3f - 2f * x)
}
