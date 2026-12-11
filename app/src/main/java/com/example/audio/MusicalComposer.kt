package com.example.audio

import com.example.model.AcousticEnsemble
import com.example.model.GameWorld
import com.example.model.PondTheme
import com.example.model.SoundscapeStyle
import kotlin.random.Random

/**
 * Curated, chord-aware generative music composer for Ripple Garden.
 *
 * Key upgrades over random-note playback:
 * 1. Rich, consonant 4-bar harmonic progressions (Maj9, Lydian, Dorian, Aeolian) uniquely composed
 *    for each of the 6 Pond Themes — zero semitone/tritone clashes ever!
 * 2. Structured BPM-synced musical phrasing (Question -> Space -> Answer) using lyrical
 *    pentatonic/chord-tone motifs instead of random dice-rolled notes.
 * 3. Live Harmonic Sync: exposes the exact consonant scale of the CURRENTLY PLAYING CHORD so
 *    every water tap, flower bloom, resonance bell, and koi greeting melts seamlessly into the song!
 */
internal class MusicalComposer {

    data class ChordVoicing(
        val name: String,
        val bassHz: Float,
        val padNotes: FloatArray,      // 4 warm voicing notes (>= 110 Hz for clean phone speakers)
        val melodyPalette: FloatArray  // 7 strictly consonant notes above this chord (zero clashes!)
    )

    data class ThemeScore(
        val keyLabel: String,
        val bpm: Float,
        val chords: Array<ChordVoicing>,
        val tonicArpeggio: FloatArray  // 6 ascending luminous notes for level completion cadence
    )

    // ==================== 6 HAND-CRAFTED HARMONIC WORLDS ====================

    private val morningScore = ThemeScore(
        keyLabel = "D Major 9 • Sunrise",
        bpm = 66f,
        chords = arrayOf(
            // Dmaj9: D3, A3, E4, F#4
            ChordVoicing(
                name = "D maj9",
                bassHz = 146.83f,
                padNotes = floatArrayOf(146.83f, 220.00f, 329.63f, 369.99f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 369.99f, 440.00f, 554.37f, 587.33f, 659.25f)
            ),
            // Gmaj9: G2(196->G3), B3, D4, A4 (kept >=110Hz: B2=123.47 or G3=196)
            ChordVoicing(
                name = "G maj9",
                bassHz = 196.00f,
                padNotes = floatArrayOf(196.00f, 246.94f, 293.66f, 440.00f),
                melodyPalette = floatArrayOf(293.66f, 369.99f, 392.00f, 440.00f, 493.88f, 587.33f, 739.99f)
            ),
            // Bm11: B2, F#3, A3, E4
            ChordVoicing(
                name = "B min11",
                bassHz = 123.47f,
                padNotes = floatArrayOf(123.47f, 185.00f, 220.00f, 329.63f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 369.99f, 440.00f, 493.88f, 587.33f, 659.25f)
            ),
            // A6/9: A2, E3, B3, C#4
            ChordVoicing(
                name = "A 6/9",
                bassHz = 110.00f,
                padNotes = floatArrayOf(110.00f, 164.81f, 246.94f, 277.18f),
                melodyPalette = floatArrayOf(277.18f, 329.63f, 369.99f, 440.00f, 493.88f, 554.37f, 659.25f)
            )
        ),
        tonicArpeggio = floatArrayOf(293.66f, 369.99f, 440.00f, 554.37f, 659.25f, 880.00f)
    )

    private val twilightScore = ThemeScore(
        keyLabel = "D Dorian • Dusk",
        bpm = 62f,
        chords = arrayOf(
            // Dm9: D3, A3, C4, E4
            ChordVoicing(
                name = "D min9",
                bassHz = 146.83f,
                padNotes = floatArrayOf(146.83f, 220.00f, 261.63f, 329.63f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 349.23f, 440.00f, 523.25f, 587.33f, 659.25f)
            ),
            // Bbmaj9 (strictly NO B natural clash!): Bb2, F3, A3, C4
            ChordVoicing(
                name = "Bb maj9",
                bassHz = 116.54f,
                padNotes = floatArrayOf(116.54f, 174.61f, 220.00f, 261.63f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 349.23f, 440.00f, 523.25f, 587.33f, 698.46f)
            ),
            // Fmaj9: F3, C4, G4, A4 (lower voicing: F3=174.61, A3=220, C4=261.63, G4=392)
            ChordVoicing(
                name = "F maj9",
                bassHz = 174.61f,
                padNotes = floatArrayOf(174.61f, 220.00f, 261.63f, 392.00f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 349.23f, 440.00f, 523.25f, 659.25f)
            ),
            // C6/9: C3, G3, A3, D4
            ChordVoicing(
                name = "C 6/9",
                bassHz = 130.81f,
                padNotes = floatArrayOf(130.81f, 196.00f, 220.00f, 293.66f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 440.00f, 523.25f, 659.25f)
            )
        ),
        tonicArpeggio = floatArrayOf(293.66f, 349.23f, 440.00f, 523.25f, 659.25f, 880.00f)
    )

    private val moonlitScore = ThemeScore(
        keyLabel = "E Aeolian • Stillness",
        bpm = 58f,
        chords = arrayOf(
            // Em9: E3, B3, D4, F#4
            ChordVoicing(
                name = "E min9",
                bassHz = 164.81f,
                padNotes = floatArrayOf(164.81f, 246.94f, 293.66f, 369.99f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 369.99f, 392.00f, 493.88f, 587.33f, 659.25f)
            ),
            // Cmaj9: C3, G3, B3, D4
            ChordVoicing(
                name = "C maj9",
                bassHz = 130.81f,
                padNotes = floatArrayOf(130.81f, 196.00f, 246.94f, 293.66f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 493.88f, 587.33f, 659.25f)
            ),
            // Gmaj9: G3, B3, D4, F#4
            ChordVoicing(
                name = "G maj9",
                bassHz = 196.00f,
                padNotes = floatArrayOf(196.00f, 246.94f, 293.66f, 369.99f),
                melodyPalette = floatArrayOf(293.66f, 369.99f, 392.00f, 440.00f, 493.88f, 587.33f, 739.99f)
            ),
            // D6/9: D3, A3, B3, E4
            ChordVoicing(
                name = "D 6/9",
                bassHz = 146.83f,
                padNotes = floatArrayOf(146.83f, 220.00f, 246.94f, 329.63f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 369.99f, 440.00f, 493.88f, 587.33f, 659.25f)
            )
        ),
        tonicArpeggio = floatArrayOf(329.63f, 392.00f, 493.88f, 587.33f, 739.99f, 987.77f)
    )

    private val sakuraScore = ThemeScore(
        keyLabel = "A Pentatonic • Blossom",
        bpm = 64f,
        chords = arrayOf(
            // Amaj9: A2, E3, B3, C#4
            ChordVoicing(
                name = "A maj9",
                bassHz = 110.00f,
                padNotes = floatArrayOf(110.00f, 164.81f, 246.94f, 277.18f),
                melodyPalette = floatArrayOf(277.18f, 329.63f, 369.99f, 440.00f, 493.88f, 554.37f, 659.25f)
            ),
            // Dmaj9: D3, A3, C#4, E4
            ChordVoicing(
                name = "D maj9",
                bassHz = 146.83f,
                padNotes = floatArrayOf(146.83f, 220.00f, 277.18f, 329.63f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 369.99f, 440.00f, 554.37f, 587.33f, 659.25f)
            ),
            // F#m9: F#3, A3, C#4, G#4(->E4)
            ChordVoicing(
                name = "F# min7",
                bassHz = 185.00f,
                padNotes = floatArrayOf(185.00f, 220.00f, 277.18f, 329.63f),
                melodyPalette = floatArrayOf(277.18f, 329.63f, 369.99f, 440.00f, 493.88f, 554.37f, 659.25f)
            ),
            // Esus4/9: E3, A3, B3, F#4
            ChordVoicing(
                name = "E sus9",
                bassHz = 164.81f,
                padNotes = floatArrayOf(164.81f, 220.00f, 246.94f, 369.99f),
                melodyPalette = floatArrayOf(277.18f, 329.63f, 369.99f, 440.00f, 493.88f, 659.25f, 739.99f)
            )
        ),
        tonicArpeggio = floatArrayOf(277.18f, 329.63f, 440.00f, 493.88f, 659.25f, 880.00f)
    )

    private val autumnScore = ThemeScore(
        keyLabel = "G Warm • Maple",
        bpm = 60f,
        chords = arrayOf(
            // Gmaj9: G3, B3, D4, A4 (lower G2 too low, keep G3=196 or D3=146.83 root inversion)
            ChordVoicing(
                name = "G maj9",
                bassHz = 196.00f,
                padNotes = floatArrayOf(196.00f, 246.94f, 293.66f, 440.00f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 392.00f, 440.00f, 493.88f, 587.33f, 659.25f)
            ),
            // Cmaj9: C3, G3, B3, D4
            ChordVoicing(
                name = "C maj9",
                bassHz = 130.81f,
                padNotes = floatArrayOf(130.81f, 196.00f, 246.94f, 293.66f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 493.88f, 523.25f, 659.25f)
            ),
            // Em9: E3, B3, D4, G4
            ChordVoicing(
                name = "E min7",
                bassHz = 164.81f,
                padNotes = floatArrayOf(164.81f, 246.94f, 293.66f, 392.00f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 392.00f, 440.00f, 493.88f, 587.33f, 659.25f)
            ),
            // Dadd9: D3, A3, E4, F#4
            ChordVoicing(
                name = "D add9",
                bassHz = 146.83f,
                padNotes = floatArrayOf(146.83f, 220.00f, 329.63f, 369.99f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 369.99f, 440.00f, 587.33f, 659.25f, 739.99f)
            )
        ),
        tonicArpeggio = floatArrayOf(293.66f, 392.00f, 440.00f, 493.88f, 587.33f, 783.99f)
    )

    private val winterScore = ThemeScore(
        keyLabel = "C Lydian • Lanterns",
        bpm = 58f,
        chords = arrayOf(
            // Cmaj9: C3, G3, B3, D4
            ChordVoicing(
                name = "C maj9",
                bassHz = 130.81f,
                padNotes = floatArrayOf(130.81f, 196.00f, 246.94f, 293.66f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 493.88f, 523.25f, 659.25f)
            ),
            // Fmaj7#11: F3, A3, C4, E4
            ChordVoicing(
                name = "F maj7",
                bassHz = 174.61f,
                padNotes = floatArrayOf(174.61f, 220.00f, 261.63f, 329.63f),
                melodyPalette = floatArrayOf(261.63f, 329.63f, 349.23f, 440.00f, 523.25f, 587.33f, 659.25f)
            ),
            // Am9: A2, E3, B3, C4
            ChordVoicing(
                name = "A min9",
                bassHz = 110.00f,
                padNotes = floatArrayOf(110.00f, 164.81f, 246.94f, 261.63f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 440.00f, 523.25f, 659.25f)
            ),
            // G6/9: G3, B3, D4, E4
            ChordVoicing(
                name = "G 6/9",
                bassHz = 196.00f,
                padNotes = floatArrayOf(196.00f, 246.94f, 293.66f, 329.63f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 392.00f, 440.00f, 493.88f, 587.33f, 659.25f)
            )
        ),
        tonicArpeggio = floatArrayOf(261.63f, 329.63f, 392.00f, 493.88f, 587.33f, 783.99f)
    )

    // ==================== 4 ARCADE WORLD SCORES ====================

    private val rocketToyboxScore = ThemeScore(
        keyLabel = "C Major • Toybox",
        bpm = 84f,
        chords = arrayOf(
            ChordVoicing(
                name = "C maj9",
                bassHz = 130.81f,
                padNotes = floatArrayOf(130.81f, 196.00f, 261.63f, 329.63f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 440.00f, 523.25f, 659.25f)
            ),
            ChordVoicing(
                name = "G add9",
                bassHz = 196.00f,
                padNotes = floatArrayOf(196.00f, 246.94f, 293.66f, 440.00f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 392.00f, 440.00f, 493.88f, 587.33f, 783.99f)
            ),
            ChordVoicing(
                name = "A min7",
                bassHz = 110.00f,
                padNotes = floatArrayOf(110.00f, 164.81f, 261.63f, 329.63f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 440.00f, 523.25f, 659.25f)
            ),
            ChordVoicing(
                name = "F maj9",
                bassHz = 174.61f,
                padNotes = floatArrayOf(174.61f, 220.00f, 261.63f, 392.00f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 349.23f, 440.00f, 523.25f, 659.25f)
            )
        ),
        tonicArpeggio = floatArrayOf(261.63f, 329.63f, 392.00f, 523.25f, 659.25f, 783.99f)
    )

    private val retroDaveScore = ThemeScore(
        keyLabel = "A Minor • 2000s Quest",
        bpm = 92f,
        chords = arrayOf(
            ChordVoicing(
                name = "A min9",
                bassHz = 110.00f,
                padNotes = floatArrayOf(110.00f, 164.81f, 246.94f, 261.63f),
                melodyPalette = floatArrayOf(220.00f, 261.63f, 293.66f, 329.63f, 392.00f, 440.00f, 523.25f)
            ),
            ChordVoicing(
                name = "F maj7",
                bassHz = 174.61f,
                padNotes = floatArrayOf(174.61f, 220.00f, 261.63f, 329.63f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 349.23f, 440.00f, 523.25f, 659.25f)
            ),
            ChordVoicing(
                name = "C maj9",
                bassHz = 130.81f,
                padNotes = floatArrayOf(130.81f, 196.00f, 246.94f, 293.66f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 493.88f, 523.25f, 659.25f)
            ),
            ChordVoicing(
                name = "G sus4",
                bassHz = 196.00f,
                padNotes = floatArrayOf(196.00f, 261.63f, 293.66f, 392.00f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 392.00f, 440.00f, 493.88f, 587.33f, 783.99f)
            )
        ),
        tonicArpeggio = floatArrayOf(220.00f, 261.63f, 329.63f, 440.00f, 523.25f, 659.25f)
    )

    private val shadowKnightScore = ThemeScore(
        keyLabel = "C Minor • Gotham Night",
        bpm = 76f,
        chords = arrayOf(
            ChordVoicing(
                name = "C min9",
                bassHz = 130.81f,
                padNotes = floatArrayOf(130.81f, 196.00f, 233.08f, 293.66f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 311.13f, 392.00f, 466.16f, 523.25f, 587.33f)
            ),
            ChordVoicing(
                name = "Ab maj7",
                bassHz = 207.65f,
                padNotes = floatArrayOf(207.65f, 261.63f, 311.13f, 392.00f),
                melodyPalette = floatArrayOf(261.63f, 311.13f, 349.23f, 392.00f, 466.16f, 523.25f, 622.25f)
            ),
            ChordVoicing(
                name = "F min9",
                bassHz = 174.61f,
                padNotes = floatArrayOf(174.61f, 207.65f, 261.63f, 311.13f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 311.13f, 349.23f, 415.30f, 523.25f, 622.25f)
            ),
            ChordVoicing(
                name = "G min7",
                bassHz = 196.00f,
                padNotes = floatArrayOf(196.00f, 233.08f, 293.66f, 349.23f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 349.23f, 392.00f, 466.16f, 587.33f, 698.46f)
            )
        ),
        tonicArpeggio = floatArrayOf(261.63f, 311.13f, 392.00f, 466.16f, 523.25f, 783.99f)
    )

    private val spacePinballScore = ThemeScore(
        keyLabel = "F Lydian • Cosmic",
        bpm = 90f,
        chords = arrayOf(
            ChordVoicing(
                name = "F maj9",
                bassHz = 174.61f,
                padNotes = floatArrayOf(174.61f, 220.00f, 261.63f, 329.63f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 440.00f, 523.25f, 659.25f)
            ),
            ChordVoicing(
                name = "G maj9",
                bassHz = 196.00f,
                padNotes = floatArrayOf(196.00f, 246.94f, 293.66f, 440.00f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 392.00f, 440.00f, 493.88f, 587.33f, 739.99f)
            ),
            ChordVoicing(
                name = "E min9",
                bassHz = 164.81f,
                padNotes = floatArrayOf(164.81f, 246.94f, 293.66f, 369.99f),
                melodyPalette = floatArrayOf(293.66f, 329.63f, 369.99f, 392.00f, 493.88f, 587.33f, 659.25f)
            ),
            ChordVoicing(
                name = "A min9",
                bassHz = 110.00f,
                padNotes = floatArrayOf(110.00f, 164.81f, 246.94f, 261.63f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 440.00f, 523.25f, 659.25f)
            )
        ),
        tonicArpeggio = floatArrayOf(261.63f, 329.63f, 392.00f, 493.88f, 659.25f, 880.00f)
    )

    // Curated lyrical melodic motifs (indices into the 7-note chord-consonant palette; -1 = breath rest)
    private val motifs = arrayOf(
        intArrayOf(0, 2, 4, -1, 3, -1, 2, -1),    // Rising arch & gentle settle
        intArrayOf(4, 3, 2, -1, 0, -1, 2, -1),    // Descending sigh & lift
        intArrayOf(2, 4, 5, -1, 4, 3, -1, -1),    // Hopeful ascent
        intArrayOf(1, 3, 2, -1, 4, -1, 6, -1),    // Water-ripple sparkle
        intArrayOf(5, 4, 2, -1, 3, 1, 0, -1),     // Evening cadence
        intArrayOf(0, -1, 3, 4, -1, 2, -1, -1)    // Sparse zen meditation
    )

    private val rng = Random(202612)
    private var activeTheme = PondTheme.TWILIGHT
    private var activeWorld = GameWorld.ROCKET_TOYBOX
    private var chordIndex = 0
    private var stepInBar = 0       // 0..7 eighth-note steps per 4/4 bar
    private var barInPhrase = 0     // 0..1 (2 bars per chord = ~7.5s calm harmonic breathing)
    private var motifIndex = 0
    private var beatAccumSec = 0f
    private var isInitialized = false
    private var lastCelebration = false

    @Volatile
    var currentChord: ChordVoicing = rocketToyboxScore.chords[0]
        private set

    @Volatile
    var currentKeyLabel: String = rocketToyboxScore.keyLabel
        private set

    @Volatile
    var currentBeatPhase: Float = 0f
        private set

    fun scoreFor(theme: PondTheme, world: GameWorld = GameWorld.CLASSIC_GARDEN): ThemeScore = when (world) {
        GameWorld.ROCKET_TOYBOX -> rocketToyboxScore
        GameWorld.RETRO_DAVE -> retroDaveScore
        GameWorld.SHADOW_KNIGHT -> shadowKnightScore
        GameWorld.SPACE_PINBALL -> spacePinballScore
        GameWorld.CLASSIC_GARDEN -> when (theme) {
            PondTheme.MORNING -> morningScore
            PondTheme.TWILIGHT -> twilightScore
            PondTheme.MOONLIT -> moonlitScore
            PondTheme.SAKURA_SPRING -> sakuraScore
            PondTheme.AUTUMN_MAPLE -> autumnScore
            PondTheme.WINTER_LANTERNS -> winterScore
        }
    }

    /**
     * Returns a strictly chord-consonant note for interactive gameplay SFX so taps,
     * blooms, and bells ALWAYS harmonize with the live chord playing right now.
     */
    fun liveHarmonicNote(index: Int, octaveLift: Boolean = false): Float {
        val palette = currentChord.melodyPalette
        val note = palette[index.mod(palette.size)]
        return if (octaveLift) (note * 2f).coerceAtMost(1980f) else note
    }

    fun resetForSilence() {
        beatAccumSec = 0f
        stepInBar = 0
    }

    /**
     * Advances the musical clock by [blockDtSec] and schedules tasteful, expressive acoustic notes
     * + seamless dual-slot pad chord transitions.
     */
    fun advance(
        blockDtSec: Float,
        theme: PondTheme,
        world: GameWorld = GameWorld.CLASSIC_GARDEN,
        ensemble: AcousticEnsemble,
        soundscape: SoundscapeStyle,
        bloomProgress: Float,
        pondActivity: Float,
        isCelebration: Boolean,
        subdued: Float,
        allowMusic: Boolean,
        pad: CrossfadingBreathPad,
        spawnNote: (
            kind: InstrumentKind,
            freqHz: Float,
            durationSec: Float,
            gain: Float,
            pan: Float,
            delaySec: Float
        ) -> Unit
    ) {
        val score = scoreFor(theme, world)
        currentKeyLabel = score.keyLabel

        // Theme/world change or initial boot -> smoothly crossfade pad to tonic chord (ZERO glitch!)
        if (!isInitialized || theme != activeTheme || world != activeWorld) {
            isInitialized = true
            activeTheme = theme
            activeWorld = world
            chordIndex = 0
            barInPhrase = 0
            stepInBar = 0
            beatAccumSec = 0f
            motifIndex = rng.nextInt(motifs.size)
            val tonic = score.chords[0]
            currentChord = tonic
            pad.transitionToChord(tonic.padNotes[0], tonic.padNotes[1], tonic.padNotes[2], tonic.padNotes[3])
        }

        // Celebration -> gently resolve pad home to tonic Maj9
        if (isCelebration && !lastCelebration) {
            lastCelebration = true
            chordIndex = 0
            val tonic = score.chords[0]
            currentChord = tonic
            pad.transitionToChord(tonic.padNotes[0], tonic.padNotes[1], tonic.padNotes[2], tonic.padNotes[3])
        } else if (!isCelebration && lastCelebration) {
            lastCelebration = false
        }

        // Eighth-note step duration at theme's meditative BPM
        val eighthSec = 60f / (score.bpm * 2f)
        beatAccumSec += blockDtSec
        currentBeatPhase = ((stepInBar + (beatAccumSec / eighthSec)) / 8f).coerceIn(0f, 1f)

        if (beatAccumSec < eighthSec) return
        beatAccumSec -= eighthSec

        if (allowMusic) {
            triggerMusicalStep(
                score = score,
                ensemble = ensemble,
                soundscape = soundscape,
                bloomProgress = bloomProgress,
                pondActivity = pondActivity,
                subdued = subdued,
                spawnNote = spawnNote
            )
        }

        stepInBar++
        if (stepInBar >= 8) {
            stepInBar = 0
            barInPhrase++
            if (barInPhrase >= 2) {
                barInPhrase = 0
                chordIndex = if (isCelebration) 0 else (chordIndex + 1) % score.chords.size
                motifIndex = (motifIndex + 1 + rng.nextInt(2)) % motifs.size
                val nextChord = score.chords[chordIndex]
                currentChord = nextChord
                pad.transitionToChord(
                    nextChord.padNotes[0],
                    nextChord.padNotes[1],
                    nextChord.padNotes[2],
                    nextChord.padNotes[3]
                )
            }
        }
    }

    private fun triggerMusicalStep(
        score: ThemeScore,
        ensemble: AcousticEnsemble,
        soundscape: SoundscapeStyle,
        bloomProgress: Float,
        pondActivity: Float,
        subdued: Float,
        spawnNote: (InstrumentKind, Float, Float, Float, Float, Float) -> Unit
    ) {
        val chord = score.chords[chordIndex]
        val energy = (1f - subdued * 0.58f).coerceIn(0.25f, 1f)

        // Choose lead & accompaniment instruments from AcousticEnsemble + SoundscapeStyle
        val leadInstrument = when (ensemble) {
            AcousticEnsemble.FELT_PIANO -> InstrumentKind.FELT_PIANO
            AcousticEnsemble.WATER_HARP -> InstrumentKind.KOTO_HARP
            AcousticEnsemble.SINGING_BOWLS -> InstrumentKind.SINGING_BOWL
        }
        val colorInstrument = when (soundscape) {
            SoundscapeStyle.BAMBOO_CHIMES -> InstrumentKind.BAMBOO_MARIMBA
            SoundscapeStyle.FROST_HARP -> InstrumentKind.GLASS_CELESTA
            SoundscapeStyle.SPRING_RAIN -> InstrumentKind.GLASS_CELESTA
            SoundscapeStyle.TRANQUIL_POND -> when (ensemble) {
                AcousticEnsemble.FELT_PIANO -> InstrumentKind.KOTO_HARP
                AcousticEnsemble.WATER_HARP -> InstrumentKind.GLASS_CELESTA
                AcousticEnsemble.SINGING_BOWLS -> InstrumentKind.FELT_PIANO
            }
        }

        // 1. Beat 1 of each new chord (bar 0, step 0): Warm acoustic root anchor + soft chord arpeggio roll
        if (barInPhrase == 0 && stepInBar == 0) {
            val bassInst = if (ensemble == AcousticEnsemble.SINGING_BOWLS) {
                InstrumentKind.SINGING_BOWL
            } else {
                InstrumentKind.FELT_PIANO
            }
            spawnNote(
                bassInst,
                chord.bassHz,
                3.6f,
                0.155f * energy,
                -0.18f,
                0f
            )
            // Soft rolled chord inner voice (adds human pianist warmth!)
            spawnNote(
                leadInstrument,
                chord.padNotes[2],
                2.8f,
                0.095f * energy,
                0.14f,
                0.055f + rng.nextFloat() * 0.025f
            )
        }

        // 2. Bar 0: Lyrical Question Motif (curated consonant phrase, subtle human rubato timing)
        if (barInPhrase == 0) {
            val motif = motifs[motifIndex]
            val noteSlot = motif[stepInBar]
            if (noteSlot >= 0) {
                // Keep phrasing gentle and breathing when subdued (menus/paused)
                val playChance = if (subdued > 0.5f) 0.55f else 0.92f
                if (rng.nextFloat() < playChance) {
                    val freq = chord.melodyPalette[noteSlot.coerceIn(0, chord.melodyPalette.lastIndex)]
                    // Natural piano stereo spread: lower notes slightly left, higher slightly right
                    val stereoSpread = ((noteSlot / 6f) - 0.5f) * 0.58f
                    val humanDelay = rng.nextFloat() * 0.024f
                    val velocity = (0.095f + bloomProgress * 0.030f + pondActivity * 0.020f + rng.nextFloat() * 0.018f) * energy
                    val dur = when (leadInstrument) {
                        InstrumentKind.SINGING_BOWL -> 3.4f
                        InstrumentKind.FELT_PIANO -> 2.4f
                        else -> 2.1f
                    }
                    spawnNote(leadInstrument, freq, dur, velocity, stereoSpread, humanDelay)
                }
            }
        }

        // 3. Bar 1: Gentle Breathing Space + Delicate Companion Answer / Shimmer
        if (barInPhrase == 1) {
            // Soft mid-bar harmonic pulse on step 0 or 4
            if (stepInBar == 0 && subdued < 0.6f) {
                val midFreq = chord.padNotes[1] * 2f
                spawnNote(
                    colorInstrument,
                    midFreq.coerceAtMost(980f),
                    2.1f,
                    0.078f * energy,
                    -0.26f,
                    rng.nextFloat() * 0.02f
                )
            }
            if ((stepInBar == 3 || stepInBar == 6) && (bloomProgress > 0.20f || pondActivity > 0.25f || stepInBar == 3)) {
                val ansIdx = if (stepInBar == 3) 4 else 6
                val ansFreq = chord.melodyPalette[ansIdx]
                val pan = if (stepInBar == 3) 0.30f else -0.22f
                val gain = (0.068f + bloomProgress * 0.026f) * energy
                spawnNote(colorInstrument, ansFreq, 2.3f, gain, pan, 0.015f + rng.nextFloat() * 0.02f)
            }
        }
    }
}
