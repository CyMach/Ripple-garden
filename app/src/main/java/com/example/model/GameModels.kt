package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class Vec2(val x: Float = 0f, val y: Float = 0f)

enum class GameMode {
    PUZZLE,
    FREE_POND,
    ENDLESS
}

enum class PondTheme(
    val displayName: String,
    val subtitle: String,
    val unlockPetalsRequired: Int
) {
    MORNING(
        displayName = "Morning Pond",
        subtitle = "Warm sunrise, sage teal & soft gold",
        unlockPetalsRequired = 0
    ),
    TWILIGHT(
        displayName = "Twilight Pond",
        subtitle = "Muted lavender, pale cyan & dusk indigo",
        unlockPetalsRequired = 0
    ),
    MOONLIT(
        displayName = "Moonlit Pond",
        subtitle = "Deep midnight navy, silver & luminous bloom",
        unlockPetalsRequired = 0
    )
}

enum class FlowerStyle(
    val displayName: String,
    val unlockPetalsRequired: Int
) {
    LOTUS("Classic Lotus", 0),
    STARLIGHT_LILY("Starlight Lily", 9),
    WATER_CAMELLIA("Water Camellia", 24)
}

enum class ParticleStyle(
    val displayName: String,
    val unlockPetalsRequired: Int
) {
    FIREFLIES("Pond Fireflies", 0),
    BLOSSOM_PETALS("Drifting Petals", 15),
    STARLIGHT_MOTES("Starlight Motes", 36)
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
    GLOW_PLANT
}

@Immutable
data class SeedConfig(
    val id: Int,
    val x: Float,
    val y: Float,
    val color: SeedColor,
    val targetFlowerId: Int,
    val mass: Float = 1.0f,
    val damping: Float = 0.972f,
    val maxSpeed: Float = 0.64f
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
    val strength: Float = 0.24f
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
    val hintMessage: String? = null
)

@Immutable
data class UserSettings(
    val audioMode: AudioMode = AudioMode.MUSIC_AND_EFFECTS,
    val musicVolume: Float = 0.55f,
    val sfxVolume: Float = 0.78f,
    val ambientVolume: Float = 0.65f,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
    val batterySaver30Fps: Boolean = false,
    val preferredTheme: PondTheme = PondTheme.TWILIGHT,
    val flowerStyle: FlowerStyle = FlowerStyle.LOTUS,
    val particleStyle: ParticleStyle = ParticleStyle.FIREFLIES
)

@Immutable
data class GameProgress(
    val completedLevels: Map<Int, Int> = emptyMap(), // levelId -> best petals (1..3)
    val currentLevel: Int = 1,
    val highestEndlessStage: Int = 0,
    val onboardingCompleted: Boolean = false,
    val freePondTheme: PondTheme = PondTheme.MORNING
) {
    val totalPetals: Int
        get() = completedLevels.values.sum()

    val highestUnlockedLevel: Int
        get() {
            val maxCompleted = completedLevels.keys.maxOrNull() ?: 0
            return (maxCompleted + 1).coerceIn(1, 30)
        }
}

sealed interface SimulationEvent {
    data class RippleCreated(val x: Float, val y: Float) : SimulationEvent
    data class SeedNudged(val intensity: Float) : SimulationEvent
    data class FlowerBloomed(val flowerIndex: Int, val color: SeedColor) : SimulationEvent
    data class GlowPlantPulsed(val x: Float, val y: Float) : SimulationEvent
    data class LevelCompleted(val ripplesUsed: Int, val petalsEarned: Int) : SimulationEvent
}
