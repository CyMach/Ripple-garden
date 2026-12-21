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

    // ==================== 4 DISTINCT ARCADE & CINEMATIC WORLD SCORES ====================

    private val rocketToyboxScore = ThemeScore(
        keyLabel = "C Major • Toybox Pop",
        bpm = 114f,
        chords = arrayOf(
            ChordVoicing(
                name = "C maj",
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

    private val retroCavernScore = ThemeScore(
        keyLabel = "A Minor • 16-Bit Quest",
        bpm = 132f,
        chords = arrayOf(
            ChordVoicing(
                name = "A min",
                bassHz = 110.00f,
                padNotes = floatArrayOf(110.00f, 164.81f, 220.00f, 261.63f),
                melodyPalette = floatArrayOf(220.00f, 261.63f, 293.66f, 329.63f, 392.00f, 440.00f, 523.25f)
            ),
            ChordVoicing(
                name = "F maj",
                bassHz = 174.61f,
                padNotes = floatArrayOf(174.61f, 220.00f, 261.63f, 349.23f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 349.23f, 440.00f, 523.25f, 659.25f)
            ),
            ChordVoicing(
                name = "C maj",
                bassHz = 130.81f,
                padNotes = floatArrayOf(130.81f, 196.00f, 261.63f, 329.63f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 329.63f, 392.00f, 493.88f, 523.25f, 659.25f)
            ),
            ChordVoicing(
                name = "E dom",
                bassHz = 164.81f,
                padNotes = floatArrayOf(164.81f, 207.65f, 246.94f, 329.63f),
                melodyPalette = floatArrayOf(246.94f, 293.66f, 329.63f, 415.30f, 493.88f, 587.33f, 659.25f)
            )
        ),
        tonicArpeggio = floatArrayOf(220.00f, 261.63f, 329.63f, 440.00f, 523.25f, 659.25f)
    )

    private val nightOwlScore = ThemeScore(
        keyLabel = "C Minor • Midnight Patrol",
        bpm = 96f,
        chords = arrayOf(
            ChordVoicing(
                name = "C min9",
                bassHz = 130.81f,
                padNotes = floatArrayOf(130.81f, 196.00f, 233.08f, 293.66f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 311.13f, 392.00f, 466.16f, 523.25f, 587.33f)
            ),
            ChordVoicing(
                name = "Ab maj7",
                bassHz = 103.83f,
                padNotes = floatArrayOf(155.56f, 207.65f, 261.63f, 311.13f),
                melodyPalette = floatArrayOf(261.63f, 311.13f, 349.23f, 392.00f, 466.16f, 523.25f, 622.25f)
            ),
            ChordVoicing(
                name = "F min9",
                bassHz = 174.61f,
                padNotes = floatArrayOf(174.61f, 207.65f, 261.63f, 311.13f),
                melodyPalette = floatArrayOf(261.63f, 293.66f, 311.13f, 349.23f, 415.30f, 523.25f, 622.25f)
            ),
            ChordVoicing(
                name = "G sus4",
                bassHz = 146.83f,
                padNotes = floatArrayOf(146.83f, 196.00f, 246.94f, 293.66f),
                melodyPalette = floatArrayOf(246.94f, 293.66f, 349.23f, 392.00f, 493.88f, 587.33f, 698.46f)
            )
        ),
        tonicArpeggio = floatArrayOf(196.00f, 261.63f, 311.13f, 392.00f, 523.25f, 622.25f)
    )

    private val spacePinballScore = ThemeScore(
        keyLabel = "F Lydian • Neon Synthwave",
        bpm = 124f,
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

    // Classic Garden meditative lyrical motifs (preserved identically)
    private val gardenMotifs = arrayOf(
        intArrayOf(0, 2, 4, -1, 3, -1, 2, -1),
        intArrayOf(4, 3, 2, -1, 0, -1, 2, -1),
        intArrayOf(2, 4, 5, -1, 4, 3, -1, -1),
        intArrayOf(1, 3, 2, -1, 4, -1, 6, -1),
        intArrayOf(5, 4, 2, -1, 3, 1, 0, -1),
        intArrayOf(0, -1, 3, 4, -1, 2, -1, -1)
    )

    // Rocket Toybox cheerful bouncy cartoon hooks (4 bars of catchy playground melodies!)
    private val toyboxHooks = arrayOf(
        intArrayOf(2, -1, 3, 5, -1, 4, 3, 2),
        intArrayOf(5, 4, 3, -1, 2, 3, 5, -1),
        intArrayOf(0, 2, 3, 5, 6, -1, 5, 3),
        intArrayOf(3, 5, -1, 4, 2, -1, 3, 0)
    )

    // Retro Cavern heroic 16-bit dungeon adventure melodies (catchy energetic 8-bit phrases!)
    private val retroCavernHooks = arrayOf(
        intArrayOf(0, 3, 4, 5, -1, 4, 3, 1),
        intArrayOf(5, -1, 6, 5, 4, 3, 2, 3),
        intArrayOf(0, 2, 3, 5, 6, 5, 4, -1),
        intArrayOf(4, 3, 1, 0, 1, 3, 4, 5)
    )

    // Night Owl brooding nocturnal brass calls (original dramatic minor intervals)
    private val nightOwlBrassCalls = arrayOf(
        intArrayOf(0, -1, -1, 1, 2, -1, -1, -1),   // C .. D Eb (rising midnight tension)
        intArrayOf(3, -1, -1, -1, 2, -1, 0, -1),  // G .... Eb . C (heroic resolve)
        intArrayOf(2, -1, 3, -1, 5, -1, -1, -1),  // Eb . G . C5 (soaring glide sweep)
        intArrayOf(4, -1, 3, -1, 1, -1, 0, -1)    // Bb . G . D . C (dark cadence)
    )

    // Space Pinball soaring 80s neon synthwave lead hooks + stereo arpeggio pattern
    private val spacePinballHooks = arrayOf(
        intArrayOf(4, -1, 5, -1, 6, -1, 4, 3),
        intArrayOf(6, -1, 5, 4, -1, 3, 2, -1),
        intArrayOf(2, 4, 6, -1, 5, -1, 4, 5),
        intArrayOf(5, -1, 4, 2, 3, -1, 4, -1)
    )
    private val spacePinballArpPattern = intArrayOf(0, 2, 4, 5, 6, 5, 4, 2)

    private val rng = Random(202612)
    private var activeTheme = PondTheme.TWILIGHT
    private var activeWorld = GameWorld.DEFAULT
    private var chordIndex = 0
    private var stepInBar = 0       // 0..7 eighth-note steps per 4/4 bar
    private var barInPhrase = 0     // 0..1 (bars per chord depend on world!)
    private var phraseCounter = 0
    private var motifIndex = 0
    private var beatAccumSec = 0f
    private var isInitialized = false
    private var lastCelebration = false

    @Volatile
    var currentChord: ChordVoicing = twilightScore.chords[0]
        private set

    @Volatile
    var currentKeyLabel: String = twilightScore.keyLabel
        private set

    @Volatile
    var currentBeatPhase: Float = 0f
        private set

    @Volatile
    var currentGlobalBarIndex: Int = 0
        private set

    @Volatile
    var deterministicCycleStep: Int = 0
        private set

    fun totalDeterministicBars(theme: PondTheme, world: GameWorld = GameWorld.CLASSIC_GARDEN): Int {
        val barsPerChord = when (world) {
            GameWorld.ROCKET_TOYBOX,
            GameWorld.RETRO_CAVERN,
            GameWorld.SPACE_PINBALL -> 1
            GameWorld.NIGHT_OWL,
            GameWorld.CLASSIC_GARDEN -> 2
        }
        return scoreFor(theme, world).chords.size * barsPerChord
    }

    fun alignToDeterministicStep(step: Int, theme: PondTheme, world: GameWorld = GameWorld.CLASSIC_GARDEN) {
        val score = scoreFor(theme, world)
        val barsPerChord = when (world) {
            GameWorld.ROCKET_TOYBOX,
            GameWorld.RETRO_CAVERN,
            GameWorld.SPACE_PINBALL -> 1
            GameWorld.NIGHT_OWL,
            GameWorld.CLASSIC_GARDEN -> 2
        }
        val totalBars = score.chords.size * barsPerChord
        val totalSteps = totalBars * 8
        val wrapped = step.mod(totalSteps)
        val globalBar = wrapped / 8
        stepInBar = wrapped % 8
        barInPhrase = globalBar % barsPerChord
        chordIndex = globalBar / barsPerChord
        currentGlobalBarIndex = globalBar
        deterministicCycleStep = wrapped
        currentChord = score.chords[chordIndex]
        beatAccumSec = 0f
    }

    fun scoreFor(theme: PondTheme, world: GameWorld = GameWorld.CLASSIC_GARDEN): ThemeScore = when (world) {
        GameWorld.ROCKET_TOYBOX -> rocketToyboxScore
        GameWorld.RETRO_CAVERN -> retroCavernScore
        GameWorld.NIGHT_OWL -> nightOwlScore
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
     * Advances the musical clock by [blockDtSec] and schedules world-specific music
     * (melody, bassline, arpeggio, percussion, and dual-slot crossfading chord pad).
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
        val eighthSec = 60f / (score.bpm * 2f)

        // Theme/world change or initial boot -> immediately crossfade pad & trigger beat 0!
        if (!isInitialized || theme != activeTheme || world != activeWorld) {
            isInitialized = true
            activeTheme = theme
            activeWorld = world
            chordIndex = 0
            barInPhrase = 0
            stepInBar = 0
            phraseCounter = 0
            beatAccumSec = eighthSec // fire beat 0 immediately so world switch sounds instant!
            motifIndex = 0
            val tonic = score.chords[0]
            currentChord = tonic
            pad.transitionToChord(tonic.padNotes[0], tonic.padNotes[1], tonic.padNotes[2], tonic.padNotes[3])
        }

        // Celebration -> resolve pad home to tonic
        if (isCelebration && !lastCelebration) {
            lastCelebration = true
            chordIndex = 0
            val tonic = score.chords[0]
            currentChord = tonic
            pad.transitionToChord(tonic.padNotes[0], tonic.padNotes[1], tonic.padNotes[2], tonic.padNotes[3])
        } else if (!isCelebration && lastCelebration) {
            lastCelebration = false
        }

        beatAccumSec += blockDtSec
        currentBeatPhase = ((stepInBar + (beatAccumSec / eighthSec)) / 8f).coerceIn(0f, 1f)

        if (beatAccumSec < eighthSec) return
        beatAccumSec -= eighthSec

        if (allowMusic) {
            when (world) {
                GameWorld.ROCKET_TOYBOX -> triggerRocketToyboxStep(
                    score = score,
                    eighthSec = eighthSec,
                    bloomProgress = bloomProgress,
                    pondActivity = pondActivity,
                    subdued = subdued,
                    spawnNote = spawnNote
                )
                GameWorld.RETRO_CAVERN -> triggerRetroCavernStep(
                    score = score,
                    eighthSec = eighthSec,
                    bloomProgress = bloomProgress,
                    pondActivity = pondActivity,
                    subdued = subdued,
                    spawnNote = spawnNote
                )
                GameWorld.NIGHT_OWL -> triggerNightOwlStep(
                    score = score,
                    eighthSec = eighthSec,
                    bloomProgress = bloomProgress,
                    pondActivity = pondActivity,
                    subdued = subdued,
                    spawnNote = spawnNote
                )
                GameWorld.SPACE_PINBALL -> triggerSpacePinballStep(
                    score = score,
                    eighthSec = eighthSec,
                    bloomProgress = bloomProgress,
                    pondActivity = pondActivity,
                    subdued = subdued,
                    spawnNote = spawnNote
                )
                GameWorld.CLASSIC_GARDEN -> triggerClassicGardenStep(
                    score = score,
                    ensemble = ensemble,
                    soundscape = soundscape,
                    bloomProgress = bloomProgress,
                    pondActivity = pondActivity,
                    subdued = subdued,
                    spawnNote = spawnNote
                )
            }
        }

        // Arcade pop/chiptune/synthwave move 1 bar per chord for punchy momentum;
        // Night Owl & Classic Garden breathe 2 bars per chord for epic/meditative sweep.
        val barsPerChord = when (world) {
            GameWorld.ROCKET_TOYBOX,
            GameWorld.RETRO_CAVERN,
            GameWorld.SPACE_PINBALL -> 1
            GameWorld.NIGHT_OWL,
            GameWorld.CLASSIC_GARDEN -> 2
        }

        currentGlobalBarIndex = chordIndex * barsPerChord + barInPhrase
        deterministicCycleStep = currentGlobalBarIndex * 8 + stepInBar

        stepInBar++
        if (stepInBar >= 8) {
            stepInBar = 0
            barInPhrase++
            if (barInPhrase >= barsPerChord) {
                barInPhrase = 0
                phraseCounter++
                chordIndex = if (isCelebration) 0 else (chordIndex + 1) % score.chords.size
                motifIndex = if (world == GameWorld.CLASSIC_GARDEN) {
                    (motifIndex + 1 + rng.nextInt(2)) % gardenMotifs.size
                } else {
                    (chordIndex + (phraseCounter / 4)) % 4
                }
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
        currentGlobalBarIndex = chordIndex * barsPerChord + barInPhrase
        deterministicCycleStep = currentGlobalBarIndex * 8 + stepInBar
    }

    // ==================== 1. ROCKET TOYBOX: PLAYFUL BOUNCY CARTOON POP ====================

    private fun triggerRocketToyboxStep(
        score: ThemeScore,
        eighthSec: Float,
        bloomProgress: Float,
        pondActivity: Float,
        subdued: Float,
        spawnNote: (InstrumentKind, Float, Float, Float, Float, Float) -> Unit
    ) {
        val chord = score.chords[chordIndex]
        val energy = (1f - subdued * 0.34f).coerceIn(0.45f, 1f)

        // 1. Bouncy oom-pah cartoon bassline (root on 0 & 4, bouncy fifth on 3 & 6)
        when (stepInBar) {
            0, 4 -> spawnNote(
                InstrumentKind.TOY_BASS,
                chord.bassHz,
                eighthSec * 1.9f,
                0.155f * energy,
                -0.12f,
                0f
            )
            3, 6 -> spawnNote(
                InstrumentKind.TOY_BASS,
                (chord.bassHz * 1.5f).coerceAtMost(320f),
                eighthSec * 1.35f,
                0.125f * energy,
                -0.08f,
                0f
            )
        }

        // 2. Cheerful toy-box percussion groove (soft pop kick + snappy wood snare + shaker)
        if (stepInBar == 0 || stepInBar == 4) {
            spawnNote(InstrumentKind.PERC_KICK, 106f, 0.19f, 0.14f * energy, 0f, 0f)
        }
        if (stepInBar == 2 || stepInBar == 6) {
            spawnNote(InstrumentKind.PERC_SNARE, 1380f, 0.13f, 0.085f * energy, 0.10f, 0f)
        }
        if (stepInBar % 2 == 1) {
            spawnNote(InstrumentKind.PERC_HAT, 3100f, 0.075f, 0.048f * energy, -0.18f, 0f)
        }

        // 3. Catchy bright wooden xylophone lead hook!
        val hook = toyboxHooks[motifIndex % toyboxHooks.size]
        val slot = hook[stepInBar]
        if (slot >= 0) {
            val freq = chord.melodyPalette[slot.coerceIn(0, chord.melodyPalette.lastIndex)] * 1.0f
            val lift = if ((phraseCounter % 8) >= 4 && slot >= 4) 2f else 1f
            val pan = ((slot / 6f) - 0.5f) * 0.52f
            spawnNote(
                InstrumentKind.TOY_XYLOPHONE,
                (freq * lift).coerceAtMost(1560f),
                eighthSec * 1.85f,
                (0.115f + bloomProgress * 0.024f) * energy,
                pan,
                0f
            )
        }

        // 4. Playful glockenspiel sparkle counter-accent on off-beats when active
        if ((stepInBar == 1 || stepInBar == 5) && (bloomProgress > 0.12f || pondActivity > 0.18f || subdued < 0.2f)) {
            val sparkleHz = chord.melodyPalette[if (stepInBar == 1) 5 else 6] * 2f
            spawnNote(
                InstrumentKind.GLASS_CELESTA,
                sparkleHz.coerceAtMost(1780f),
                eighthSec * 1.6f,
                0.052f * energy,
                if (stepInBar == 1) 0.34f else -0.34f,
                0.012f
            )
        }
    }

    // ==================== 2. RETRO CAVERN: 16-BIT RETRO CHIPTUNE ====================

    private fun triggerRetroCavernStep(
        score: ThemeScore,
        eighthSec: Float,
        bloomProgress: Float,
        pondActivity: Float,
        subdued: Float,
        spawnNote: (InstrumentKind, Float, Float, Float, Float, Float) -> Unit
    ) {
        val chord = score.chords[chordIndex]
        val energy = (1f - subdued * 0.32f).coerceIn(0.48f, 1f)

        // 1. Driving octave-pumping 8-bit chiptune bass on EVERY eighth note!
        val bassMult = when (stepInBar) {
            1, 5 -> 2.0f
            3, 7 -> 1.5f
            else -> 1.0f
        }
        spawnNote(
            InstrumentKind.CHIP_BASS,
            (chord.bassHz * bassMult).coerceAtMost(420f),
            eighthSec * 0.92f,
            (if (stepInBar % 2 == 0) 0.135f else 0.105f) * energy,
            -0.10f,
            0f
        )

        // 2. Classic punchy DOS/NES arcade drums (kick 0, 3, 4; crisp noise snare 2, 6; hats on offbeats)
        if (stepInBar == 0 || stepInBar == 3 || stepInBar == 4) {
            spawnNote(InstrumentKind.PERC_KICK, 96f, 0.15f, 0.15f * energy, 0f, 0f)
        }
        if (stepInBar == 2 || stepInBar == 6) {
            spawnNote(InstrumentKind.PERC_SNARE, 1850f, 0.14f, 0.105f * energy, 0.08f, 0f)
        }
        if (stepInBar == 1 || stepInBar == 5 || stepInBar == 7) {
            spawnNote(InstrumentKind.PERC_HAT, 3400f, 0.065f, 0.055f * energy, 0.22f, 0f)
        }

        // 3. Fast 25%-pulse broken-chord arpeggio shimmer (signature chiptune glue!)
        val arpIdx = when (stepInBar % 4) {
            0 -> 0
            1 -> 2
            2 -> 3
            else -> 1
        }
        val arpFreq = chord.padNotes[arpIdx] * 2f
        spawnNote(
            InstrumentKind.CHIP_PULSE,
            arpFreq.coerceAtMost(1320f),
            eighthSec * 0.85f,
            (0.062f + bloomProgress * 0.018f) * energy,
            if (stepInBar % 2 == 0) -0.34f else 0.34f,
            0f
        )

        // 4. Heroic 8-bit square-wave lead melody!
        val hook = retroCavernHooks[motifIndex % retroCavernHooks.size]
        val slot = hook[stepInBar]
        if (slot >= 0) {
            val leadFreq = chord.melodyPalette[slot.coerceIn(0, chord.melodyPalette.lastIndex)] * 1.0f
            val octaveBoost = if ((phraseCounter % 8) >= 4) 1.0f else 1.0f
            spawnNote(
                InstrumentKind.CHIP_SQUARE,
                (leadFreq * octaveBoost * 1.0f).coerceAtMost(1400f),
                eighthSec * 1.45f,
                (0.110f + pondActivity * 0.018f) * energy,
                0.14f,
                0f
            )
        }
    }

    // ==================== 3. NIGHT OWL: CINEMATIC NOIR ORCHESTRAL SCORE ====================

    private fun triggerNightOwlStep(
        score: ThemeScore,
        eighthSec: Float,
        bloomProgress: Float,
        pondActivity: Float,
        subdued: Float,
        spawnNote: (InstrumentKind, Float, Float, Float, Float, Float) -> Unit
    ) {
        val chord = score.chords[chordIndex]
        val energy = (1f - subdued * 0.34f).coerceIn(0.45f, 1f)

        // 1. Relentless dark string ostinato pulse (accents on 0, 3, 6!)
        val isAccent = stepInBar == 0 || stepInBar == 3 || stepInBar == 6
        val ostinatoFreq = when {
            stepInBar == 6 -> chord.padNotes[1]
            stepInBar == 3 -> chord.padNotes[2] * 0.5f
            else -> chord.bassHz
        }.coerceAtLeast(104f)
        spawnNote(
            InstrumentKind.DARK_STRINGS,
            ostinatoFreq,
            eighthSec * (if (isAccent) 1.35f else 0.95f),
            (if (isAccent) 0.135f else 0.088f) * energy,
            if (stepInBar % 2 == 0) -0.24f else 0.24f,
            0f
        )

        // 2. Deep booming cinema war-drums / timpani
        if (stepInBar == 0 || (barInPhrase == 0 && stepInBar == 3) || (barInPhrase == 1 && (stepInBar == 4 || stepInBar == 6 || stepInBar == 7))) {
            val drumGain = if (stepInBar == 0) 0.185f else 0.135f
            spawnNote(
                InstrumentKind.PERC_KICK,
                if (stepInBar == 7) 92f else 76f,
                0.34f,
                drumGain * energy,
                if (stepInBar == 6) -0.25f else if (stepInBar == 7) 0.25f else 0f,
                0f
            )
        }
        // Subtle dark metallic snare rim on bar 1 beat 3 for tension
        if (barInPhrase == 1 && stepInBar == 4) {
            spawnNote(InstrumentKind.PERC_SNARE, 980f, 0.18f, 0.075f * energy, -0.14f, 0f)
        }

        // 3. Majestic brooding Hero French Horn / Cinema Brass theme!
        val call = nightOwlBrassCalls[chordIndex % nightOwlBrassCalls.size]
        val slot = if (barInPhrase == 0) call[stepInBar] else if (stepInBar == 0) call[0] else -1
        if (slot >= 0) {
            // Keep strictly in-key in the heroic middle-low horn register
            val pureBrassHz = chord.melodyPalette[slot.coerceIn(0, chord.melodyPalette.lastIndex)] *
                if (barInPhrase == 1) 0.5f else 1.0f
            spawnNote(
                InstrumentKind.HERO_BRASS,
                pureBrassHz.coerceAtLeast(130f),
                eighthSec * (if (barInPhrase == 1) 5.5f else 3.4f),
                (0.145f + bloomProgress * 0.028f) * energy,
                if (barInPhrase == 0) 0.18f else -0.18f,
                0f
            )
        }

        // 4. Eerie nocturnal clocktower chime on bar 1 beat 1
        if (barInPhrase == 1 && stepInBar == 0 && (bloomProgress > 0.1f || pondActivity > 0.15f || subdued < 0.2f)) {
            spawnNote(
                InstrumentKind.GLASS_CELESTA,
                chord.melodyPalette[5],
                2.2f,
                0.068f * energy,
                0.36f,
                0.02f
            )
        }
    }

    // ==================== 4. SPACE PINBALL: 80s OUTRUN COSMIC SYNTHWAVE ====================

    private fun triggerSpacePinballStep(
        score: ThemeScore,
        eighthSec: Float,
        bloomProgress: Float,
        pondActivity: Float,
        subdued: Float,
        spawnNote: (InstrumentKind, Float, Float, Float, Float, Float) -> Unit
    ) {
        val chord = score.chords[chordIndex]
        val energy = (1f - subdued * 0.32f).coerceIn(0.48f, 1f)

        // 1. Rolling 80s analog Outrun Moog synthwave bassline on every eighth note!
        val bassOct = if (stepInBar % 2 == 1) 2.0f else 1.0f
        spawnNote(
            InstrumentKind.SYNTH_BASS,
            (chord.bassHz * bassOct).coerceAtMost(420f),
            eighthSec * 1.05f,
            (if (stepInBar % 2 == 0) 0.14f else 0.105f) * energy,
            -0.08f,
            0f
        )

        // 2. Driving neon four-on-the-floor kick + 80s snare + shimmering offbeat hi-hats
        if (stepInBar % 2 == 0) {
            spawnNote(InstrumentKind.PERC_KICK, 90f, 0.20f, 0.145f * energy, 0f, 0f)
        }
        if (stepInBar == 2 || stepInBar == 6) {
            spawnNote(InstrumentKind.PERC_SNARE, 1650f, 0.17f, 0.105f * energy, 0.06f, 0f)
        }
        if (stepInBar % 2 == 1) {
            spawnNote(InstrumentKind.PERC_HAT, 3550f, 0.075f, 0.055f * energy, -0.22f, 0f)
        }

        // 3. Sparkling cosmic stereo arpeggiator cascading across every eighth note!
        val arpSlot = spacePinballArpPattern[stepInBar]
        val arpHz = chord.melodyPalette[arpSlot]
        val arpPan = ((stepInBar % 4) - 1.5f) * 0.28f
        spawnNote(
            InstrumentKind.COSMIC_ARP,
            arpHz,
            eighthSec * 1.25f,
            (0.075f + bloomProgress * 0.022f) * energy,
            arpPan,
            0f
        )

        // 4. Lush soaring retro polysynth lead melody!
        val hook = spacePinballHooks[motifIndex % spacePinballHooks.size]
        val slot = hook[stepInBar]
        if (slot >= 0) {
            val leadHz = chord.melodyPalette[slot.coerceIn(0, chord.melodyPalette.lastIndex)]
            spawnNote(
                InstrumentKind.SYNTH_LEAD,
                leadHz,
                eighthSec * 2.4f,
                (0.112f + pondActivity * 0.020f) * energy,
                0.22f,
                0f
            )
        }
    }

    // ==================== 5. CLASSIC GARDEN: ORIGINAL TRANQUIL HARMONIC SANCTUARY ====================

    private fun triggerClassicGardenStep(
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
            spawnNote(bassInst, chord.bassHz, 3.6f, 0.155f * energy, -0.18f, 0f)
            spawnNote(
                leadInstrument,
                chord.padNotes[2],
                2.8f,
                0.095f * energy,
                0.14f,
                0.055f + rng.nextFloat() * 0.025f
            )
        }

        // 2. Bar 0: Lyrical Question Motif
        if (barInPhrase == 0) {
            val motif = gardenMotifs[motifIndex % gardenMotifs.size]
            val noteSlot = motif[stepInBar]
            if (noteSlot >= 0) {
                val playChance = if (subdued > 0.5f) 0.55f else 0.92f
                if (rng.nextFloat() < playChance) {
                    val freq = chord.melodyPalette[noteSlot.coerceIn(0, chord.melodyPalette.lastIndex)]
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
