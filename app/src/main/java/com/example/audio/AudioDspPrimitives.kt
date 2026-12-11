package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure, zero-allocation DSP primitives for the Harmonic Sanctuary acoustic engine:
 * - Band-limited additive wavetables (zero aliasing, zero transcendental calls per sample)
 * - Fast xorshift PRNG for organic water-stream & rain ambience + TPDF dithering
 * - Unconditionally stable one-pole lowpass & 2-pole State-Variable filters
 * - Schroeder Allpass + 4-channel Hadamard FDN Silk Hall Reverb (zero slapback echoes)
 * - 100%-linear-below-threshold C2-smooth studio limiter (zero low-level intermodulation grit)
 */
internal object AudioDspPrimitives {

    const val TABLE_SIZE = 4096
    const val TABLE_MASK = TABLE_SIZE - 1
    const val TABLE_SIZE_DOUBLE = TABLE_SIZE.toDouble()

    // Pre-computed band-limited single-cycle wavetables (each has 1 guard sample for branchless lerp)
    val WAVE_SINE: FloatArray = buildHarmonicTable(floatArrayOf(1.0f))

    // Warm studio felt-hammer piano spectrum (rich low-mids, velvety upper roll-off)
    val WAVE_FELT_PIANO: FloatArray = buildHarmonicTable(
        floatArrayOf(1.00f, 0.34f, 0.13f, 0.042f, 0.014f)
    )

    // Velvet bowed cello/viola ensemble pad spectrum
    val WAVE_WARM_PAD: FloatArray = buildHarmonicTable(
        floatArrayOf(1.00f, 0.24f, 0.095f, 0.028f)
    )

    // Plucked acoustic harp / koto body (paired with decaying low-pass filter per voice)
    val WAVE_PLUCK_STRING: FloatArray = buildHarmonicTable(
        floatArrayOf(1.00f, 0.46f, 0.22f, 0.095f, 0.038f, 0.014f)
    )

    // Resonant Tibetan singing bowl core
    val WAVE_SINGING_BOWL: FloatArray = buildHarmonicTable(
        floatArrayOf(1.00f, 0.15f, 0.045f)
    )

    // Hollow wooden bamboo marimba (emphasizes warm odd harmonics)
    val WAVE_BAMBOO_WOOD: FloatArray = buildHarmonicTable(
        floatArrayOf(1.00f, 0.08f, 0.16f, 0.035f)
    )

    // Band-limited 8-bit/16-bit square wave (classic DOS/NES chiptune lead — crisp odd harmonics, zero aliasing)
    val WAVE_CHIP_SQUARE: FloatArray = buildHarmonicTable(
        floatArrayOf(1.00f, 0.0f, 0.33f, 0.0f, 0.19f, 0.0f, 0.12f, 0.0f, 0.075f, 0.0f, 0.045f)
    )

    // Band-limited 25% pulse wave (nostalgic arcade harmony & fast chiptune arpeggios)
    val WAVE_CHIP_PULSE: FloatArray = buildHarmonicTable(
        floatArrayOf(1.00f, 0.68f, 0.32f, 0.0f, 0.18f, 0.13f, 0.09f, 0.0f, 0.055f)
    )

    // Band-limited warm analog sawtooth (80s synthwave leads, Moog bass, dramatic cinema string ostinatos)
    val WAVE_SYNTH_SAW: FloatArray = buildHarmonicTable(
        floatArrayOf(1.00f, 0.50f, 0.33f, 0.25f, 0.19f, 0.15f, 0.11f, 0.085f, 0.06f, 0.04f)
    )

    // Heroic orchestral French horn / dark cinema brass (strong 2nd & 3rd formants)
    val WAVE_HERO_BRASS: FloatArray = buildHarmonicTable(
        floatArrayOf(0.85f, 1.00f, 0.62f, 0.34f, 0.18f, 0.09f, 0.045f)
    )

    // Bright playful cartoon toy xylophone / marimba sparkle
    val WAVE_TOY_MALLET: FloatArray = buildHarmonicTable(
        floatArrayOf(1.00f, 0.22f, 0.14f, 0.28f, 0.06f, 0.03f)
    )

    private fun buildHarmonicTable(amplitudes: FloatArray): FloatArray {
        val raw = FloatArray(TABLE_SIZE + 1)
        var peak = 0f
        for (i in 0 until TABLE_SIZE) {
            val theta = (2.0 * PI * i) / TABLE_SIZE_DOUBLE
            var sum = 0.0
            for (h in amplitudes.indices) {
                sum += amplitudes[h] * sin(theta * (h + 1))
            }
            val v = sum.toFloat()
            raw[i] = v
            val av = abs(v)
            if (av > peak) peak = av
        }
        val norm = if (peak > 1e-6f) 1f / peak else 1f
        for (i in 0 until TABLE_SIZE) {
            raw[i] *= norm
        }
        raw[TABLE_SIZE] = raw[0]
        return raw
    }

    /**
     * Branchless linearly interpolated wavetable lookup (~96 dB SNR on 4096-point table).
     * Expects [phaseTableUnits] >= 0.0.
     */
    inline fun sampleTable(table: FloatArray, phaseTableUnits: Double): Float {
        val iPart = phaseTableUnits.toInt()
        val idx0 = iPart and TABLE_MASK
        val frac = (phaseTableUnits - iPart).toFloat()
        val s0 = table[idx0]
        val s1 = table[idx0 + 1]
        return s0 + (s1 - s0) * frac
    }

    inline fun advancePhase(phase: Double, inc: Double): Double {
        var next = phase + inc
        if (next >= TABLE_SIZE_DOUBLE) {
            next -= TABLE_SIZE_DOUBLE
            if (next >= TABLE_SIZE_DOUBLE) {
                next %= TABLE_SIZE_DOUBLE
            }
        }
        return next
    }

    inline fun flushDenormal(x: Float): Float = if (abs(x) < 1e-20f) 0f else x

    /**
     * Transparent studio soft-knee limiter:
     * - Strictly 100% LINEAR (y == x) for |x| <= threshold (ZERO harmonic/IM distortion on music!)
     * - C2-continuous asymptotic tanh knee above threshold, strictly bounded within (-ceiling, +ceiling).
     */
    fun transparentLimit(x: Float, threshold: Float = 0.78f, ceiling: Float = 0.93f): Float {
        val ax = abs(x)
        if (ax <= threshold) return x
        val headroom = (ceiling - threshold).coerceAtLeast(0.05f)
        val excess = ax - threshold
        val compressed = threshold + headroom * tanh((excess / headroom).toDouble()).toFloat()
        return if (x >= 0f) compressed else -compressed
    }
}

/**
 * Allocation-free fast 32-bit xorshift PRNG for organic water textures & TPDF dither.
 */
internal class FastNoiseRng(initialSeed: Int = 0x51A7F321) {
    private var state: Int = if (initialSeed == 0) 0x6D2B79F5 else initialSeed

    fun nextInt(): Int {
        var x = state
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        state = x
        return x
    }

    /** Uniform float in [-1f, +1f]. */
    fun nextBipolar(): Float = (nextInt() shr 8) * (1f / 8388608f)

    /** Uniform float in [0f, 1f). */
    fun nextUnit(): Float = (nextInt() ushr 8) * (1f / 16777216f)

    /** Triangular Probability Density Function (TPDF) dither in [-1, +1] LSB range. */
    fun nextTpdfDither(): Float = (nextUnit() - nextUnit())
}

/**
 * Unconditionally stable 2-pole Chamberlin State-Variable Filter (low-pass & band-pass outputs).
 * Cutoff coefficient [f] is safely clamped <= 0.45f for rock-solid stability at all sample rates.
 */
internal class StateVariableFilter {
    var lp: Float = 0f
        private set
    var bp: Float = 0f
        private set

    fun reset() {
        lp = 0f
        bp = 0f
    }

    fun process(input: Float, f: Float, damp: Float) {
        val safeF = f.coerceIn(0.0005f, 0.44f)
        val safeDamp = damp.coerceIn(0.25f, 2.0f)
        val hp = input - lp - safeDamp * bp
        bp = AudioDspPrimitives.flushDenormal(bp + safeF * hp)
        lp = AudioDspPrimitives.flushDenormal(lp + safeF * bp)
    }
}

/**
 * Organic stereo flowing-water / gentle rain / quiet breeze ambient texture generator.
 * Replaces low-frequency sine hum with silky, filtered natural water movement over stones.
 */
internal class NaturalWaterAmbience(sampleRate: Int) {
    private val rng = FastNoiseRng(0x2F4C8E19)
    private val freqToInc = AudioDspPrimitives.TABLE_SIZE_DOUBLE / sampleRate

    // 3-stage pink/brown noise smoothing per channel (decorrelated stereo)
    private var b0L = 0f
    private var b1L = 0f
    private var b2L = 0f
    private var b0R = 0f
    private var b1R = 0f
    private var b2R = 0f

    // Warm resonant filters shaping brook murmur & soft rain air
    private val brookL = StateVariableFilter()
    private val brookR = StateVariableFilter()
    private val mistL = StateVariableFilter()
    private val mistR = StateVariableFilter()

    // Ultra-slow non-periodic organic swell LFO phases
    private var swellPhaseL = 0.0
    private var swellPhaseR = AudioDspPrimitives.TABLE_SIZE_DOUBLE * 0.31
    private var shimmerPhase = AudioDspPrimitives.TABLE_SIZE_DOUBLE * 0.67

    private val swellIncL = 0.085 * freqToInc
    private val swellIncR = 0.113 * freqToInc
    private val shimmerInc = 0.19 * freqToInc

    private val twoPiOverSr = (2.0 * PI / sampleRate).toFloat()

    var outL: Float = 0f
        private set
    var outR: Float = 0f
        private set

    fun reset() {
        b0L = 0f; b1L = 0f; b2L = 0f
        b0R = 0f; b1R = 0f; b2R = 0f
        brookL.reset(); brookR.reset()
        mistL.reset(); mistR.reset()
        outL = 0f; outR = 0f
    }

    /**
     * Generates one stereo sample of organic water/rain/breeze ambience.
     * @param styleIndex 0 = Tranquil Brook, 1 = Spring Rain, 2 = Bamboo Breeze, 3 = Frost Air
     */
    fun processSample(styleIndex: Int, gain: Float) {
        if (gain <= 0.0001f) {
            outL = 0f
            outR = 0f
            return
        }

        // Decorrelated white noise -> silky pink/brown noise
        val wL = rng.nextBipolar()
        val wR = rng.nextBipolar()
        b0L = AudioDspPrimitives.flushDenormal(0.997f * b0L + wL * 0.029f)
        b1L = AudioDspPrimitives.flushDenormal(0.985f * b1L + wL * 0.032f)
        b2L = AudioDspPrimitives.flushDenormal(0.950f * b2L + wL * 0.048f)
        val pinkL = (b0L + b1L + b2L) * 0.85f

        b0R = AudioDspPrimitives.flushDenormal(0.997f * b0R + wR * 0.029f)
        b1R = AudioDspPrimitives.flushDenormal(0.985f * b1R + wR * 0.032f)
        b2R = AudioDspPrimitives.flushDenormal(0.950f * b2R + wR * 0.048f)
        val pinkR = (b0R + b1R + b2R) * 0.85f

        swellPhaseL = AudioDspPrimitives.advancePhase(swellPhaseL, swellIncL)
        swellPhaseR = AudioDspPrimitives.advancePhase(swellPhaseR, swellIncR)
        shimmerPhase = AudioDspPrimitives.advancePhase(shimmerPhase, shimmerInc)

        val swellL = 0.68f + 0.32f * AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, swellPhaseL)
        val swellR = 0.68f + 0.32f * AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, swellPhaseR)
        val shimmer = 0.5f + 0.5f * AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, shimmerPhase)

        // Shape the spectrum per soundscape style (always velvety, zero heap allocations)
        val brookHzL: Float
        val brookHzR: Float
        val mistHz: Float
        val brookWeight: Float
        val mistWeight: Float
        when (styleIndex) {
            1 -> { // Spring Rain
                brookHzL = 420f + swellL * 140f
                brookHzR = 460f + swellR * 150f
                mistHz = 1450f + shimmer * 320f
                brookWeight = 0.45f
                mistWeight = 0.34f
            }
            2 -> { // Bamboo Breeze
                brookHzL = 280f + swellL * 110f
                brookHzR = 320f + swellR * 120f
                mistHz = 820f + shimmer * 220f
                brookWeight = 0.55f
                mistWeight = 0.22f
            }
            3 -> { // Frost Air
                brookHzL = 340f + swellL * 90f
                brookHzR = 390f + swellR * 95f
                mistHz = 1180f + shimmer * 260f
                brookWeight = 0.42f
                mistWeight = 0.26f
            }
            else -> { // Tranquil Brook
                brookHzL = 310f + swellL * 120f
                brookHzR = 355f + swellR * 125f
                mistHz = 940f + shimmer * 240f
                brookWeight = 0.60f
                mistWeight = 0.20f
            }
        }

        brookL.process(pinkL, brookHzL * twoPiOverSr, 0.95f)
        brookR.process(pinkR, brookHzR * twoPiOverSr, 0.95f)
        mistL.process(pinkL, mistHz * twoPiOverSr, 1.25f)
        mistR.process(pinkR, (mistHz * 1.07f) * twoPiOverSr, 1.25f)

        val shapedL = (brookL.bp * brookWeight + mistL.bp * mistWeight) * swellL
        val shapedR = (brookR.bp * brookWeight + mistR.bp * mistWeight) * swellR

        outL = shapedL * gain
        outR = shapedR * gain
    }
}

/**
 * True stereo Silk Hall Reverb built from:
 * 1. Two cascaded Schroeder allpass diffusers per channel (eliminates discrete slapback echoes)
 * 2. 4-channel orthogonal Hadamard Feedback Delay Network (mutually prime lengths scaled to SR)
 * 3. Per-channel warm acoustic low-pass damping (~2.4 kHz) + DC blockers + denormal flush
 *
 * Mathematically guaranteed stable (unitary mixing matrix * damping < 1.0) with lush,
 * cohesive courtyard reflections and ZERO metallic ringing or stuttering echoes.
 */
internal class SilkHallReverb(sampleRate: Int) {

    private val srScale = sampleRate / 48000.0

    // Short allpass diffuser buffers (~4ms to ~9ms)
    private val apL1 = AllpassUnit((211 * srScale).toInt().coerceAtLeast(64), 0.48f)
    private val apL2 = AllpassUnit((379 * srScale).toInt().coerceAtLeast(96), 0.46f)
    private val apR1 = AllpassUnit((239 * srScale).toInt().coerceAtLeast(64), 0.48f)
    private val apR2 = AllpassUnit((419 * srScale).toInt().coerceAtLeast(96), 0.46f)

    // 4-channel Hadamard FDN delay lines (mutually prime, ~34ms, ~47ms, ~61ms, ~79ms — dense & smooth!)
    private val len0 = (1657 * srScale).toInt().coerceAtLeast(256)
    private val len1 = (2267 * srScale).toInt().coerceAtLeast(320)
    private val len2 = (2927 * srScale).toInt().coerceAtLeast(400)
    private val len3 = (3793 * srScale).toInt().coerceAtLeast(512)

    private val buf0 = FloatArray(len0)
    private val buf1 = FloatArray(len1)
    private val buf2 = FloatArray(len2)
    private val buf3 = FloatArray(len3)
    private var idx0 = 0
    private var idx1 = 0
    private var idx2 = 0
    private var idx3 = 0

    // Warm acoustic air absorption low-pass states (~2.4 kHz damping)
    private var lp0 = 0f
    private var lp1 = 0f
    private var lp2 = 0f
    private var lp3 = 0f
    private val lpCoeff = (1.0 - kotlin.math.exp(-2.0 * PI * 2400.0 / sampleRate)).toFloat().coerceIn(0.08f, 0.45f)

    // Gentle DC blockers on wet output
    private var dcPrevL = 0f
    private var dcOutL = 0f
    private var dcPrevR = 0f
    private var dcOutR = 0f

    var wetL: Float = 0f
        private set
    var wetR: Float = 0f
        private set

    fun reset() {
        apL1.reset(); apL2.reset()
        apR1.reset(); apR2.reset()
        buf0.fill(0f); buf1.fill(0f); buf2.fill(0f); buf3.fill(0f)
        idx0 = 0; idx1 = 0; idx2 = 0; idx3 = 0
        lp0 = 0f; lp1 = 0f; lp2 = 0f; lp3 = 0f
        dcPrevL = 0f; dcOutL = 0f
        dcPrevR = 0f; dcOutR = 0f
        wetL = 0f; wetR = 0f
    }

    fun process(inL: Float, inR: Float, decayGain: Float = 0.64f) {
        // 1. Input diffusion (turns sharp transients into velvety silk immediately)
        val diffL = apL2.process(apL1.process(inL))
        val diffR = apR2.process(apR1.process(inR))

        // 2. Read 4 FDN delay taps & apply warm air-damping lowpass
        val r0 = buf0[idx0]
        val r1 = buf1[idx1]
        val r2 = buf2[idx2]
        val r3 = buf3[idx3]

        lp0 = AudioDspPrimitives.flushDenormal(lp0 + lpCoeff * (r0 - lp0))
        lp1 = AudioDspPrimitives.flushDenormal(lp1 + lpCoeff * (r1 - lp1))
        lp2 = AudioDspPrimitives.flushDenormal(lp2 + lpCoeff * (r2 - lp2))
        lp3 = AudioDspPrimitives.flushDenormal(lp3 + lpCoeff * (r3 - lp3))

        // 3. Unitary 4x4 Hadamard feedback mixing matrix (0.5 * H4 * v)
        val fb = decayGain.coerceIn(0.25f, 0.78f) * 0.5f
        val h0 = (lp0 + lp1 + lp2 + lp3) * fb
        val h1 = (lp0 - lp1 + lp2 - lp3) * fb
        val h2 = (lp0 + lp1 - lp2 - lp3) * fb
        val h3 = (lp0 - lp1 - lp2 + lp3) * fb

        // 4. Write diffused input + Hadamard feedback back into delay lines
        buf0[idx0] = h0 + diffL * 0.55f
        buf1[idx1] = h1 + diffR * 0.55f
        buf2[idx2] = h2 + diffL * 0.45f
        buf3[idx3] = h3 + diffR * 0.45f

        if (++idx0 >= len0) idx0 = 0
        if (++idx1 >= len1) idx1 = 0
        if (++idx2 >= len2) idx2 = 0
        if (++idx3 >= len3) idx3 = 0

        // 5. Decorrelated stereo wet sum + gentle DC blocker
        val rawWetL = (lp0 + lp2) * 0.55f + (lp1 - lp3) * 0.18f
        val rawWetR = (lp1 + lp3) * 0.55f + (lp2 - lp0) * 0.18f

        dcOutL = AudioDspPrimitives.flushDenormal(rawWetL - dcPrevL + 0.9965f * dcOutL)
        dcPrevL = rawWetL
        dcOutR = AudioDspPrimitives.flushDenormal(rawWetR - dcPrevR + 0.9965f * dcOutR)
        dcPrevR = rawWetR

        wetL = dcOutL
        wetR = dcOutR
    }

    private class AllpassUnit(length: Int, private val g: Float) {
        private val buf = FloatArray(length)
        private var idx = 0

        fun reset() {
            buf.fill(0f)
            idx = 0
        }

        fun process(input: Float): Float {
            val delayed = buf[idx]
            val v = AudioDspPrimitives.flushDenormal(input + delayed * g)
            buf[idx] = v
            if (++idx >= buf.size) idx = 0
            return delayed - v * g
        }
    }
}
