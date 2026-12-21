package com.example.multiplayer

import com.example.audio.InstrumentKind
import com.example.audio.MusicalComposer
import com.example.model.GameWorld
import com.example.model.PondTheme

/**
 * Deterministic musical bar capacity & reverse-recency allocation engine.
 *
 * Max simultaneous players equals the exact deterministic bar count in [MusicalComposer]:
 * - Classic Garden / Night Owl: 4 chords × 2 phrasing bars = 8 bars -> up to 8 players
 * - Rocket Toybox / Retro Cavern / Cosmic Pinball: 4 chords × 1 bar = 4 bars -> up to 4 players
 *
 * Allocation uses reverse recency order (most recently played bar first: newest-to-oldest)
 * with deterministic tie-breaking by join order / peerId so every device computes the EXACT same map.
 */
object BarAllocationEngine {

    private val gardenBarInstruments = listOf(
        Triple("Felt Piano Lead", InstrumentKind.FELT_PIANO, -0.45f),
        Triple("Water Harp Arpeggio", InstrumentKind.KOTO_HARP, 0.45f),
        Triple("Singing Bowl Bass", InstrumentKind.SINGING_BOWL, -0.18f),
        Triple("Glass Celesta High", InstrumentKind.GLASS_CELESTA, 0.62f),
        Triple("Bamboo Marimba", InstrumentKind.BAMBOO_MARIMBA, -0.60f),
        Triple("Harmonic Harp Mid", InstrumentKind.KOTO_HARP, 0.22f),
        Triple("Crystal Chime Air", InstrumentKind.GLASS_CELESTA, -0.32f),
        Triple("Velvet Piano Answer", InstrumentKind.FELT_PIANO, 0.34f)
    )

    private val arcadeBarInstruments = listOf(
        Triple("Lead Voice", InstrumentKind.SYNTH_LEAD, -0.40f),
        Triple("Pulse Harmony", InstrumentKind.COSMIC_ARP, 0.42f),
        Triple("Bass Foundation", InstrumentKind.SYNTH_BASS, -0.15f),
        Triple("Sparkle Counter", InstrumentKind.GLASS_CELESTA, 0.55f)
    )

    fun barsPerChordFor(world: GameWorld): Int = when (world) {
        GameWorld.ROCKET_TOYBOX,
        GameWorld.RETRO_CAVERN,
        GameWorld.SPACE_PINBALL -> 1
        GameWorld.NIGHT_OWL,
        GameWorld.CLASSIC_GARDEN -> 2
    }

    fun maxBarsFor(world: GameWorld, theme: PondTheme = PondTheme.TWILIGHT): Int {
        val score = MusicalComposer().scoreFor(theme, world)
        return (score.chords.size * barsPerChordFor(world)).coerceAtLeast(1)
    }

    fun describeBars(world: GameWorld, theme: PondTheme = PondTheme.TWILIGHT): List<BarSlotInfo> {
        val score = MusicalComposer().scoreFor(theme, world)
        val barsPerChord = barsPerChordFor(world)
        val slots = ArrayList<BarSlotInfo>(score.chords.size * barsPerChord)
        var barIdx = 0
        for (chordIdx in score.chords.indices) {
            val chord = score.chords[chordIdx]
            for (phrase in 0 until barsPerChord) {
                val role = if (barsPerChord == 2) {
                    if (phrase == 0) "Question" else "Answer"
                } else {
                    "Pulse"
                }
                val instTriple = if (world == GameWorld.CLASSIC_GARDEN || world == GameWorld.NIGHT_OWL) {
                    gardenBarInstruments[barIdx % gardenBarInstruments.size]
                } else {
                    arcadeBarInstruments[barIdx % arcadeBarInstruments.size]
                }
                val octaveLift = barIdx == 3 || barIdx == 6
                slots.add(
                    BarSlotInfo(
                        barIndex = barIdx,
                        chordIndex = chordIdx,
                        phraseRole = role,
                        label = "Bar ${barIdx + 1} • ${chord.name} ($role)",
                        instrumentLabel = instTriple.first,
                        instrumentKind = instTriple.second,
                        stereoPan = instTriple.third,
                        octaveLift = octaveLift,
                        color = MultiplayerBarPalette.colorForBar(barIdx)
                    )
                )
                barIdx++
            }
        }
        return slots
    }

    /**
     * Allocates exclusive musical bars to [orderedPeerIds] strictly bounded by [maxBarsFor].
     * Each peer's list in [reverseRecencyByPeer] must be ordered newest-to-oldest (most recently
     * played bar first). Collisions resolve deterministically in join order (earlier peer wins
     * their preferred bar; colliding peer receives their next most-recently-played open bar).
     */
    fun allocateBars(
        world: GameWorld,
        theme: PondTheme,
        orderedPeerIds: List<String>,
        reverseRecencyByPeer: Map<String, List<Int>>
    ): Map<String, Int> {
        val maxBars = maxBarsFor(world, theme)
        val allBars = (0 until maxBars).toList()
        val claimed = linkedSetOf<Int>()
        val result = linkedMapOf<String, Int>()

        val cappedPeers = orderedPeerIds.distinct().take(maxBars)
        for (peerId in cappedPeers) {
            val prefs = reverseRecencyByPeer[peerId].orEmpty()
                .filter { it in 0 until maxBars }
                .distinct()

            val chosen = prefs.firstOrNull { it !in claimed }
                ?: allBars.firstOrNull { it !in claimed }
                ?: (result.size % maxBars)

            claimed.add(chosen)
            result[peerId] = chosen
        }
        return result
    }

    /**
     * Returns a player's single next preferred bar slot in reverse recency order.
     */
    fun preferredBarIndex(
        world: GameWorld,
        theme: PondTheme,
        recencyDesc: List<BarRecencyRecord>,
        fallbackSeed: String
    ): Int {
        val maxBars = maxBarsFor(world, theme)
        val top = recencyDesc
            .sortedByDescending { it.lastPlayedEpochMs }
            .firstOrNull { it.barIndex in 0 until maxBars }
        if (top != null) return top.barIndex
        return (fallbackSeed.hashCode().and(Int.MAX_VALUE)) % maxBars
    }
}
