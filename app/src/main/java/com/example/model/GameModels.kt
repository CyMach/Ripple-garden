package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class Vec2(val x: Float = 0f, val y: Float = 0f)

enum class GameMode {
    PUZZLE,
    FREE_POND,
    ENDLESS,
    DAILY_POND,
    MULTIPLAYER
}

enum class GameWorld(
    val displayName: String,
    val gameTitle: String,
    val tagline: String,
    val badgeLabel: String,
    val description: String,
    val isArcadeWorld: Boolean
) {
    ROCKET_TOYBOX(
        displayName = "Rocket Toybox",
        gameTitle = "Turbo Rocket Bounce!",
        tagline = "Bounce toy rockets to the star pads!",
        badgeLabel = "Kids & Adults",
        description = "Playful rockets, yellow toy submarines, splash rings & star launchpads for kids and grown-ups.",
        isArcadeWorld = true
    ),
    RETRO_CAVERN(
        displayName = "Retro Cavern",
        gameTitle = "Retro Cavern",
        tagline = "Blast gems into the golden trophy!",
        badgeLabel = "16-Bit Arcade",
        description = "Classic red-brick dungeon cavern, pixel diamonds, golden chalices & 8-bit shockwaves.",
        isArcadeWorld = true
    ),
    NIGHT_OWL(
        displayName = "Night Owl",
        gameTitle = "Night Owl Sonar",
        tagline = "Send sonar waves across the midnight sky!",
        badgeLabel = "Noir Patrol",
        description = "Rainy art-deco rooftops, clocktower searchlights, stealth owl gliders & electric sonar beacons.",
        isArcadeWorld = true
    ),
    SPACE_PINBALL(
        displayName = "Cosmic Pinball",
        gameTitle = "Cosmic Pinball",
        tagline = "Launch chrome spheres into warp bumpers!",
        badgeLabel = "Neon Arcade",
        description = "Retro starfighter arena with chrome orbs, neon bumpers & hyper-warp rings.",
        isArcadeWorld = true
    ),
    CLASSIC_GARDEN(
        displayName = "Classic Garden",
        gameTitle = "Ripple Garden",
        tagline = "Guide each little light home",
        badgeLabel = "Base Edition",
        description = "The original serene koi pond with blooming lotus flowers and calm ripples.",
        isArcadeWorld = false
    );

    companion object {
        /**
         * v1.0 launches exclusively with Classic Garden for a cohesive zen sanctuary identity.
         * Flip to `true` in v1.1 to re-enable alternate visual worlds and the Worlds Hub.
         */
        const val ENABLE_EXTRA_WORLDS: Boolean = false
        val DEFAULT: GameWorld = CLASSIC_GARDEN
    }
}

enum class PondTheme(
    val displayName: String,
    val subtitle: String,
    val unlockPetalsRequired: Int = 0,
    val requiredProduct: StoreProduct? = null
) {
    MORNING(
        displayName = "Morning Pond",
        subtitle = "Warm sunrise, sage teal & soft gold"
    ),
    TWILIGHT(
        displayName = "Twilight Pond",
        subtitle = "Muted lavender, pale cyan & dusk indigo"
    ),
    MOONLIT(
        displayName = "Moonlit Pond",
        subtitle = "Deep midnight navy, silver & luminous bloom"
    ),
    SAKURA_SPRING(
        displayName = "Sakura Spring",
        subtitle = "Misty jade water & cherry blossom mist",
        requiredProduct = StoreProduct.SAKURA_SPRING_PACK
    ),
    AUTUMN_MAPLE(
        displayName = "Autumn Maple",
        subtitle = "Warm amber sunset & cedar-gold ripples",
        requiredProduct = StoreProduct.AUTUMN_MAPLE_PACK
    ),
    WINTER_LANTERNS(
        displayName = "Winter Lanterns",
        subtitle = "Frosted indigo water & lantern glow",
        requiredProduct = StoreProduct.WINTER_LANTERNS_PACK
    );

    val isSeasonal: Boolean
        get() = requiredProduct != null
}

enum class KoiStyle(
    val displayName: String,
    val requiredProduct: StoreProduct? = null
) {
    CLASSIC_POND("Classic Pond"),
    IMPERIAL_CALICO("Imperial Calico", StoreProduct.SAKURA_SPRING_PACK),
    GOLDEN_MONARCH("Golden Monarch", StoreProduct.AUTUMN_MAPLE_PACK),
    CELESTIAL_SILVER("Celestial Silver", StoreProduct.WINTER_LANTERNS_PACK)
}

enum class SoundscapeStyle(
    val displayName: String,
    val subtitle: String,
    val requiredProduct: StoreProduct? = null
) {
    TRANQUIL_POND("Tranquil Pond", "Soft brook & warm harmonic pads"),
    SPRING_RAIN("Spring Rain", "Gentle rain droplets & crystal bells", StoreProduct.SAKURA_SPRING_PACK),
    BAMBOO_CHIMES("Bamboo Chimes", "Breezy pond & woody bamboo chimes", StoreProduct.AUTUMN_MAPLE_PACK),
    FROST_HARP("Frost Harp", "Crisp winter shimmer & glass harp", StoreProduct.WINTER_LANTERNS_PACK)
}

enum class AcousticEnsemble(
    val displayName: String,
    val subtitle: String
) {
    FELT_PIANO("Felt Piano", "Warm studio keys & velvet strings"),
    WATER_HARP("Water Harp", "Plucked koto strings & sunlit chimes"),
    SINGING_BOWLS("Singing Bowls", "Resonant temple bowls & stillness")
}

enum class FlowerStyle(
    val displayName: String,
    val unlockPetalsRequired: Int
) {
    LOTUS("Classic Lotus", 0),
    STARLIGHT_LILY("Starlight Lily", 9),
    WATER_CAMELLIA("Water Camellia", 24),
    IMPERIAL_PEONY("Imperial Peony", 60)
}

enum class ParticleStyle(
    val displayName: String,
    val unlockPetalsRequired: Int
) {
    FIREFLIES("Pond Fireflies", 0),
    BLOSSOM_PETALS("Drifting Petals", 15),
    STARLIGHT_MOTES("Starlight Motes", 36),
    LANTERN_SPARKS("Lantern Sparks", 90)
}

enum class SeedColor(val label: String, val symbolIndex: Int) {
    WARM_GOLD("Amber Light", 0),
    SOFT_PINK("Blossom", 1),
    PALE_CYAN("Dewdrop", 2),
    MUTED_LAVENDER("Wisteria", 3)
}

enum class AudioMode {
    MUSIC_AND_EFFECTS,
    AMBIENT_ONLY,
    SILENT
}

enum class FreePondTool {
    RIPPLE,
    SEED,
    FLOWER,
    STONE,
    CURRENT,
    EDDY,
    GLOW_PLANT,
    BELL
}

@Immutable
data class SeedConfig(
    val id: Int,
    val x: Float,
    val y: Float,
    val color: SeedColor,
    val targetFlowerId: Int,
    val mass: Float = 1.0f,
    val damping: Float = 0.978f,
    val maxSpeed: Float = 0.68f
)

@Immutable
data class FlowerConfig(
    val id: Int,
    val x: Float,
    val y: Float,
    val color: SeedColor,
    val captureRadius: Float = 0.088f,
    val isMoonFlower: Boolean = false
)

@Immutable
data class StoneConfig(
    val x: Float,
    val y: Float,
    val radius: Float,
    val seedAngle: Float = 0f
)

@Immutable
data class CurrentZoneConfig(
    val x: Float,
    val y: Float,
    val radius: Float,
    val dirX: Float,
    val dirY: Float,
    val strength: Float = 0.24f,
    val swirl: Float = 0f // 0 = linear stream, +1 = clockwise swirling eddy, -1 = counter-clockwise
)

@Immutable
data class LilyPadConfig(
    val x: Float,
    val y: Float,
    val radius: Float,
    val notchAngle: Float = 0.5f,
    val moveRangeX: Float = 0f,
    val moveRangeY: Float = 0f,
    val moveSpeed: Float = 0.5f,
    val isObstacle: Boolean = false
)

@Immutable
data class GlowPlantConfig(
    val x: Float,
    val y: Float,
    val radius: Float = 0.042f
)

@Immutable
data class ResonanceBellConfig(
    val x: Float,
    val y: Float,
    val radius: Float = 0.044f,
    val pitchIndex: Int = 0
)

@Immutable
data class LevelDefinition(
    val id: Int,
    val title: String,
    val theme: PondTheme,
    val recommendedRipples: Int,
    val seeds: List<SeedConfig>,
    val flowers: List<FlowerConfig>,
    val stones: List<StoneConfig> = emptyList(),
    val currents: List<CurrentZoneConfig> = emptyList(),
    val lilyPads: List<LilyPadConfig> = emptyList(),
    val glowPlants: List<GlowPlantConfig> = emptyList(),
    val bells: List<ResonanceBellConfig> = emptyList(),
    val hintMessage: String? = null
)

@Immutable
data class UserSettings(
    val gameWorld: GameWorld = GameWorld.DEFAULT,
    val audioMode: AudioMode = AudioMode.MUSIC_AND_EFFECTS,
    val musicVolume: Float = 0.68f,
    val sfxVolume: Float = 0.78f,
    val ambientVolume: Float = 0.58f,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
    val batterySaver30Fps: Boolean = false,
    val preferredTheme: PondTheme = PondTheme.TWILIGHT,
    val flowerStyle: FlowerStyle = FlowerStyle.LOTUS,
    val particleStyle: ParticleStyle = ParticleStyle.FIREFLIES,
    val koiStyle: KoiStyle = KoiStyle.CLASSIC_POND,
    val soundscapeStyle: SoundscapeStyle = SoundscapeStyle.TRANQUIL_POND,
    val acousticEnsemble: AcousticEnsemble = AcousticEnsemble.FELT_PIANO
)

@Immutable
data class GameProgress(
    val completedLevels: Map<Int, Int> = emptyMap(), // levelId -> best petals (1..3)
    val currentLevel: Int = 1,
    val highestEndlessStage: Int = 0,
    val onboardingCompleted: Boolean = false,
    val freePondTheme: PondTheme = PondTheme.MORNING,
    val lastCompletedDailyKey: String = "",
    val totalDailyBlooms: Int = 0,
    val dailyStreak: Int = 0,
    val harmonicBloomsCount: Int = 0
) {
    val totalPetals: Int
        get() = completedLevels.values.sum()

    val highestUnlockedLevel: Int
        get() {
            val maxCompleted = completedLevels.keys.maxOrNull() ?: 0
            return (maxCompleted + 1).coerceIn(1, 60)
        }
}

sealed interface SimulationEvent {
    data class RippleCreated(val x: Float, val y: Float, val power: Float = 0f) : SimulationEvent
    data class SeedNudged(val intensity: Float) : SimulationEvent
    data class FlowerBloomed(
        val flowerIndex: Int,
        val color: SeedColor,
        val harmonicChain: Int = 1,
        val ownerPeerId: String = "",
        val assistPeerId: String = ""
    ) : SimulationEvent
    data class GlowPlantPulsed(val x: Float, val y: Float) : SimulationEvent
    data class BellChimed(
        val x: Float,
        val y: Float,
        val pitchIndex: Int,
        val ringerPeerId: String = ""
    ) : SimulationEvent
    data class SoftRaindrop(val x: Float, val y: Float) : SimulationEvent
    data class KoiInteracted(val x: Float, val y: Float, val variant: Int, val isPlayful: Boolean) : SimulationEvent
    data class DragonflyFluttered(val x: Float, val y: Float) : SimulationEvent
    data class LevelCompleted(val ripplesUsed: Int, val petalsEarned: Int, val maxHarmonicChain: Int = 1) : SimulationEvent
}
