package com.example.data

import com.example.model.CurrentZoneConfig
import com.example.model.FlowerConfig
import com.example.model.GlowPlantConfig
import com.example.model.LevelDefinition
import com.example.model.LilyPadConfig
import com.example.model.PondTheme
import com.example.model.ResonanceBellConfig
import com.example.model.SeedColor
import com.example.model.SeedConfig
import com.example.model.StoneConfig

/**
 * 60 handcrafted, progressively designed Puzzle Garden ponds across five atmospheric chapters:
 * - Ponds 1–10: Morning Pond (single seed fundamentals, stones, dual seeds)
 * - Ponds 11–20: Twilight Pond (multi-flowers, narrow channels, varied seed weights, moon flowers)
 * - Ponds 21–30: Moonlit Pond (gentle currents, drifting lily pads, creative 3-seed compositions)
 * - Ponds 31–45: Starlight Sanctuary (Resonance Bells, echo chains, currents & harmonic multi-seed ponds)
 * - Ponds 46–60: Whispering Lanterns (Swirling Eddies, orbital slingshots, twin vortices & grand zen finales)
 */
object LevelCatalog {

    val levels: List<LevelDefinition> = listOf(
        // ==================== CHAPTER 1: MORNING POND (1–10) ====================
        LevelDefinition(
            id = 1,
            title = "First Ripple",
            theme = PondTheme.MORNING,
            recommendedRipples = 2,
            seeds = listOf(SeedConfig(1, 0.50f, 1.05f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.50f, 0.45f, SeedColor.WARM_GOLD)),
            lilyPads = listOf(
                LilyPadConfig(0.20f, 0.36f, 0.062f, 0.9f),
                LilyPadConfig(0.82f, 1.15f, 0.066f, 3.8f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.32f, 0.76f), GlowPlantConfig(0.68f, 0.72f))
        ),
        LevelDefinition(
            id = 2,
            title = "Gentle Drift",
            theme = PondTheme.MORNING,
            recommendedRipples = 3,
            seeds = listOf(SeedConfig(1, 0.25f, 1.08f, SeedColor.SOFT_PINK, 1)),
            flowers = listOf(FlowerConfig(1, 0.76f, 0.46f, SeedColor.SOFT_PINK)),
            lilyPads = listOf(
                LilyPadConfig(0.78f, 1.14f, 0.064f, 2.4f),
                LilyPadConfig(0.20f, 0.44f, 0.058f, 5.1f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.50f, 0.78f))
        ),
        LevelDefinition(
            id = 3,
            title = "Sunlit Arc",
            theme = PondTheme.MORNING,
            recommendedRipples = 3,
            seeds = listOf(SeedConfig(1, 0.78f, 0.96f, SeedColor.PALE_CYAN, 1)),
            flowers = listOf(FlowerConfig(1, 0.24f, 0.42f, SeedColor.PALE_CYAN)),
            lilyPads = listOf(
                LilyPadConfig(0.20f, 1.16f, 0.070f, 1.2f),
                LilyPadConfig(0.82f, 0.38f, 0.056f, 4.0f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.54f, 0.68f), GlowPlantConfig(0.36f, 0.88f))
        ),
        LevelDefinition(
            id = 4,
            title = "Long Stillness",
            theme = PondTheme.MORNING,
            recommendedRipples = 4,
            seeds = listOf(SeedConfig(1, 0.50f, 1.28f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.50f, 0.28f, SeedColor.WARM_GOLD)),
            lilyPads = listOf(
                LilyPadConfig(0.18f, 0.76f, 0.062f, 0.4f),
                LilyPadConfig(0.82f, 0.76f, 0.062f, 3.5f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.35f, 0.56f), GlowPlantConfig(0.65f, 0.98f))
        ),
        LevelDefinition(
            id = 5,
            title = "Twin Lights",
            theme = PondTheme.MORNING,
            recommendedRipples = 4,
            seeds = listOf(
                SeedConfig(1, 0.34f, 1.04f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.66f, 1.04f, SeedColor.SOFT_PINK, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.30f, 0.46f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.70f, 0.46f, SeedColor.SOFT_PINK)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.50f, 0.28f, 0.058f, 1.6f),
                LilyPadConfig(0.50f, 1.28f, 0.060f, 4.7f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.50f, 0.75f))
        ),
        LevelDefinition(
            id = 6,
            title = "Stepping Stone",
            theme = PondTheme.MORNING,
            recommendedRipples = 4,
            seeds = listOf(SeedConfig(1, 0.50f, 1.16f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.50f, 0.36f, SeedColor.WARM_GOLD)),
            stones = listOf(StoneConfig(0.50f, 0.76f, 0.105f, 0.4f)),
            lilyPads = listOf(LilyPadConfig(0.16f, 0.34f, 0.055f, 1.0f)),
            glowPlants = listOf(GlowPlantConfig(0.24f, 0.76f), GlowPlantConfig(0.76f, 0.76f))
        ),
        LevelDefinition(
            id = 7,
            title = "River Bend",
            theme = PondTheme.MORNING,
            recommendedRipples = 5,
            seeds = listOf(SeedConfig(1, 0.24f, 1.18f, SeedColor.SOFT_PINK, 1)),
            flowers = listOf(FlowerConfig(1, 0.78f, 0.38f, SeedColor.SOFT_PINK)),
            stones = listOf(
                StoneConfig(0.42f, 0.88f, 0.095f, 1.2f),
                StoneConfig(0.62f, 0.64f, 0.088f, 2.8f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.22f, 0.64f), GlowPlantConfig(0.78f, 0.90f))
        ),
        LevelDefinition(
            id = 8,
            title = "Stone Gate",
            theme = PondTheme.MORNING,
            recommendedRipples = 5,
            seeds = listOf(
                SeedConfig(1, 0.32f, 1.18f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.68f, 1.18f, SeedColor.PALE_CYAN, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.28f, 0.36f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.72f, 0.36f, SeedColor.PALE_CYAN)
            ),
            stones = listOf(
                StoneConfig(0.24f, 0.76f, 0.085f, 0.2f),
                StoneConfig(0.76f, 0.76f, 0.085f, 3.1f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.50f, 0.76f))
        ),
        LevelDefinition(
            id = 9,
            title = "Parting Ways",
            theme = PondTheme.MORNING,
            recommendedRipples = 5,
            seeds = listOf(
                SeedConfig(1, 0.44f, 0.80f, SeedColor.SOFT_PINK, 1),
                SeedConfig(2, 0.56f, 0.80f, SeedColor.WARM_GOLD, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.20f, 0.36f, SeedColor.SOFT_PINK),
                FlowerConfig(2, 0.80f, 1.22f, SeedColor.WARM_GOLD)
            ),
            stones = listOf(
                StoneConfig(0.32f, 0.58f, 0.068f, 1.5f),
                StoneConfig(0.68f, 1.00f, 0.068f, 4.4f)
            ),
            lilyPads = listOf(LilyPadConfig(0.82f, 0.38f, 0.060f, 2.8f))
        ),
        LevelDefinition(
            id = 10,
            title = "Morning Courtyard",
            theme = PondTheme.MORNING,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.24f, 1.18f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.76f, 1.18f, SeedColor.SOFT_PINK, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.76f, 0.36f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.24f, 0.36f, SeedColor.SOFT_PINK)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.76f, 0.092f, 0.8f)
            ),
            glowPlants = listOf(
                GlowPlantConfig(0.22f, 0.76f),
                GlowPlantConfig(0.78f, 0.76f)
            )
        ),

        // ==================== CHAPTER 2: TWILIGHT POND (11–20) ====================
        LevelDefinition(
            id = 11,
            title = "Dusk Passage",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 5,
            seeds = listOf(SeedConfig(1, 0.22f, 1.24f, SeedColor.MUTED_LAVENDER, 1)),
            flowers = listOf(FlowerConfig(1, 0.78f, 0.32f, SeedColor.MUTED_LAVENDER)),
            stones = listOf(
                StoneConfig(0.38f, 0.96f, 0.090f, 0.5f),
                StoneConfig(0.66f, 0.66f, 0.090f, 2.2f),
                StoneConfig(0.32f, 0.52f, 0.078f, 4.1f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.52f, 0.80f))
        ),
        LevelDefinition(
            id = 12,
            title = "Feather & Pebble",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 6,
            seeds = listOf(
                // Light swift seed & steady heavier seed
                SeedConfig(1, 0.30f, 1.14f, SeedColor.PALE_CYAN, 1, mass = 0.75f),
                SeedConfig(2, 0.70f, 1.14f, SeedColor.WARM_GOLD, 2, mass = 1.35f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.30f, 0.34f, SeedColor.PALE_CYAN),
                FlowerConfig(2, 0.70f, 0.34f, SeedColor.WARM_GOLD)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.74f, 0.088f, 1.1f)
            ),
            lilyPads = listOf(LilyPadConfig(0.14f, 0.74f, 0.052f, 0.5f))
        ),
        LevelDefinition(
            id = 13,
            title = "Narrow Strait",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.34f, 1.22f, SeedColor.SOFT_PINK, 1),
                SeedConfig(2, 0.66f, 1.22f, SeedColor.MUTED_LAVENDER, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.28f, 0.32f, SeedColor.SOFT_PINK),
                FlowerConfig(2, 0.72f, 0.32f, SeedColor.MUTED_LAVENDER)
            ),
            stones = listOf(
                StoneConfig(0.18f, 0.78f, 0.115f, 0.2f),
                StoneConfig(0.82f, 0.78f, 0.115f, 3.4f),
                StoneConfig(0.50f, 0.52f, 0.062f, 1.9f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.50f, 0.78f))
        ),
        LevelDefinition(
            id = 14,
            title = "Three Lanterns",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.24f, 1.12f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.50f, 1.20f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.76f, 1.12f, SeedColor.PALE_CYAN, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.24f, 0.38f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.50f, 0.32f, SeedColor.SOFT_PINK),
                FlowerConfig(3, 0.76f, 0.38f, SeedColor.PALE_CYAN)
            ),
            stones = listOf(
                StoneConfig(0.37f, 0.76f, 0.068f, 0.7f),
                StoneConfig(0.63f, 0.76f, 0.068f, 2.5f)
            )
        ),
        LevelDefinition(
            id = 15,
            title = "Whispering Arch",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.50f, 1.24f, SeedColor.MUTED_LAVENDER, 1),
                SeedConfig(2, 0.50f, 0.32f, SeedColor.PALE_CYAN, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.50f, 0.58f, SeedColor.MUTED_LAVENDER, isMoonFlower = true),
                FlowerConfig(2, 0.50f, 0.96f, SeedColor.PALE_CYAN, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.32f, 0.77f, 0.082f, 1.2f),
                StoneConfig(0.68f, 0.77f, 0.082f, 4.1f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.18f, 0.77f), GlowPlantConfig(0.82f, 0.77f))
        ),
        LevelDefinition(
            id = 16,
            title = "Island Garden",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.20f, 0.78f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.80f, 0.78f, SeedColor.SOFT_PINK, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.80f, 0.42f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.20f, 1.14f, SeedColor.SOFT_PINK)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.78f, 0.125f, 0.9f),
                StoneConfig(0.50f, 0.34f, 0.065f, 2.7f),
                StoneConfig(0.50f, 1.22f, 0.065f, 4.8f)
            )
        ),
        LevelDefinition(
            id = 17,
            title = "Evening Alcove",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.26f, 1.24f, SeedColor.PALE_CYAN, 1, mass = 0.82f),
                SeedConfig(2, 0.74f, 1.24f, SeedColor.MUTED_LAVENDER, 2, mass = 1.18f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.74f, 0.36f, SeedColor.PALE_CYAN, isMoonFlower = true),
                FlowerConfig(2, 0.26f, 0.36f, SeedColor.MUTED_LAVENDER, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.32f, 0.88f, 0.072f, 0.4f),
                StoneConfig(0.68f, 0.66f, 0.072f, 2.9f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.50f, 0.77f))
        ),
        LevelDefinition(
            id = 18,
            title = "Petal Triangle",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 8,
            seeds = listOf(
                SeedConfig(1, 0.50f, 0.82f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.36f, 0.98f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.64f, 0.98f, SeedColor.PALE_CYAN, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.50f, 0.28f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.18f, 1.28f, SeedColor.SOFT_PINK),
                FlowerConfig(3, 0.82f, 1.28f, SeedColor.PALE_CYAN)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.56f, 0.068f, 0.6f),
                StoneConfig(0.34f, 1.14f, 0.062f, 2.4f),
                StoneConfig(0.66f, 1.14f, 0.062f, 4.0f)
            )
        ),
        LevelDefinition(
            id = 19,
            title = "Silent Stepping",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.20f, 1.26f, SeedColor.SOFT_PINK, 1),
                SeedConfig(2, 0.20f, 0.34f, SeedColor.WARM_GOLD, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.82f, 0.34f, SeedColor.SOFT_PINK),
                FlowerConfig(2, 0.82f, 1.26f, SeedColor.WARM_GOLD)
            ),
            stones = listOf(
                StoneConfig(0.46f, 0.54f, 0.072f, 1.3f),
                StoneConfig(0.54f, 1.04f, 0.072f, 3.6f),
                StoneConfig(0.50f, 0.79f, 0.056f, 5.1f)
            )
        ),
        LevelDefinition(
            id = 20,
            title = "Twilight Harmony",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 9,
            seeds = listOf(
                SeedConfig(1, 0.22f, 1.20f, SeedColor.MUTED_LAVENDER, 1),
                SeedConfig(2, 0.50f, 0.78f, SeedColor.WARM_GOLD, 2, mass = 0.85f),
                SeedConfig(3, 0.78f, 0.36f, SeedColor.PALE_CYAN, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.78f, 1.20f, SeedColor.MUTED_LAVENDER, isMoonFlower = true),
                FlowerConfig(2, 0.50f, 0.28f, SeedColor.WARM_GOLD),
                FlowerConfig(3, 0.22f, 0.36f, SeedColor.PALE_CYAN, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.36f, 0.56f, 0.068f, 0.8f),
                StoneConfig(0.64f, 1.00f, 0.068f, 2.7f)
            ),
            glowPlants = listOf(
                GlowPlantConfig(0.22f, 0.78f),
                GlowPlantConfig(0.78f, 0.78f)
            )
        ),

        // ==================== CHAPTER 3: MOONLIT POND (21–30) ====================
        LevelDefinition(
            id = 21,
            title = "Silver Stream",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 4,
            seeds = listOf(SeedConfig(1, 0.22f, 1.12f, SeedColor.PALE_CYAN, 1)),
            flowers = listOf(FlowerConfig(1, 0.78f, 0.38f, SeedColor.PALE_CYAN, isMoonFlower = true)),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.75f, 0.24f, 0.65f, -0.76f, 0.24f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.36f, 0.90f), GlowPlantConfig(0.64f, 0.60f))
        ),
        LevelDefinition(
            id = 22,
            title = "Drifting Pads",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 5,
            seeds = listOf(SeedConfig(1, 0.50f, 1.22f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.50f, 0.32f, SeedColor.WARM_GOLD)),
            lilyPads = listOf(
                LilyPadConfig(0.50f, 0.66f, 0.088f, 0.5f, moveRangeX = 0.22f, moveSpeed = 0.75f, isObstacle = true),
                LilyPadConfig(0.50f, 0.92f, 0.084f, 3.2f, moveRangeX = -0.22f, moveSpeed = 0.68f, isObstacle = true)
            ),
            glowPlants = listOf(GlowPlantConfig(0.20f, 0.78f), GlowPlantConfig(0.80f, 0.78f))
        ),
        LevelDefinition(
            id = 23,
            title = "Gentle Eddy",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.24f, 1.18f, SeedColor.SOFT_PINK, 1),
                SeedConfig(2, 0.76f, 0.38f, SeedColor.PALE_CYAN, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.76f, 1.18f, SeedColor.SOFT_PINK),
                FlowerConfig(2, 0.24f, 0.38f, SeedColor.PALE_CYAN)
            ),
            stones = listOf(StoneConfig(0.50f, 0.78f, 0.082f, 1.4f)),
            currents = listOf(
                CurrentZoneConfig(0.50f, 1.16f, 0.18f, 1.0f, 0f, 0.22f),
                CurrentZoneConfig(0.50f, 0.40f, 0.18f, -1.0f, 0f, 0.22f)
            )
        ),
        LevelDefinition(
            id = 24,
            title = "Moonbeam Channel",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.26f, 1.24f, SeedColor.MUTED_LAVENDER, 1),
                SeedConfig(2, 0.74f, 1.24f, SeedColor.WARM_GOLD, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.26f, 0.32f, SeedColor.MUTED_LAVENDER, isMoonFlower = true),
                FlowerConfig(2, 0.74f, 0.32f, SeedColor.WARM_GOLD, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.78f, 0.075f, 0.9f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.24f, 0.78f, 0.16f, 0f, -1f, 0.20f),
                CurrentZoneConfig(0.76f, 0.78f, 0.16f, 0f, 0.6f, 0.16f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.50f, 0.48f), GlowPlantConfig(0.50f, 1.08f))
        ),
        LevelDefinition(
            id = 25,
            title = "Lantern Current",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.20f, 0.96f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.20f, 0.62f, SeedColor.PALE_CYAN, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.80f, 0.40f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.80f, 1.18f, SeedColor.PALE_CYAN)
            ),
            stones = listOf(
                StoneConfig(0.52f, 0.78f, 0.088f, 2.0f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.46f, 0.48f, 0.18f, 0.9f, -0.3f, 0.22f),
                CurrentZoneConfig(0.46f, 1.10f, 0.18f, 0.9f, 0.3f, 0.22f)
            )
        ),
        LevelDefinition(
            id = 26,
            title = "Swaying Sanctuary",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 8,
            seeds = listOf(
                SeedConfig(1, 0.24f, 1.26f, SeedColor.SOFT_PINK, 1),
                SeedConfig(2, 0.50f, 1.26f, SeedColor.WARM_GOLD, 2),
                SeedConfig(3, 0.76f, 1.26f, SeedColor.PALE_CYAN, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.76f, 0.32f, SeedColor.SOFT_PINK, isMoonFlower = true),
                FlowerConfig(2, 0.50f, 0.32f, SeedColor.WARM_GOLD),
                FlowerConfig(3, 0.24f, 0.32f, SeedColor.PALE_CYAN, isMoonFlower = true)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.50f, 0.78f, 0.095f, 1.5f, moveRangeX = 0.26f, moveSpeed = 0.62f, isObstacle = true)
            ),
            glowPlants = listOf(GlowPlantConfig(0.20f, 0.78f), GlowPlantConfig(0.80f, 0.78f))
        ),
        LevelDefinition(
            id = 27,
            title = "Nightfall Spiral",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 8,
            seeds = listOf(
                SeedConfig(1, 0.50f, 0.78f, SeedColor.MUTED_LAVENDER, 1),
                SeedConfig(2, 0.24f, 0.40f, SeedColor.WARM_GOLD, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.80f, 1.26f, SeedColor.MUTED_LAVENDER, isMoonFlower = true),
                FlowerConfig(2, 0.22f, 1.26f, SeedColor.WARM_GOLD)
            ),
            stones = listOf(
                StoneConfig(0.32f, 0.78f, 0.074f, 0.3f),
                StoneConfig(0.68f, 0.78f, 0.074f, 3.1f),
                StoneConfig(0.50f, 1.04f, 0.068f, 1.8f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.76f, 0.54f, 0.17f, 0f, 1f, 0.22f),
                CurrentZoneConfig(0.24f, 1.02f, 0.17f, 0f, 1f, 0.20f)
            )
        ),
        LevelDefinition(
            id = 28,
            title = "Starlit Triad",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 9,
            seeds = listOf(
                SeedConfig(1, 0.20f, 1.18f, SeedColor.PALE_CYAN, 1, mass = 0.82f),
                SeedConfig(2, 0.80f, 1.18f, SeedColor.SOFT_PINK, 2, mass = 0.82f),
                SeedConfig(3, 0.50f, 0.32f, SeedColor.WARM_GOLD, 3, mass = 1.20f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.24f, 0.38f, SeedColor.PALE_CYAN, isMoonFlower = true),
                FlowerConfig(2, 0.76f, 0.38f, SeedColor.SOFT_PINK, isMoonFlower = true),
                FlowerConfig(3, 0.50f, 1.26f, SeedColor.WARM_GOLD, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.36f, 0.78f, 0.066f, 0.9f),
                StoneConfig(0.64f, 0.78f, 0.066f, 4.2f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.78f, 0.16f, 0f, 1f, 0.18f)
            )
        ),
        LevelDefinition(
            id = 29,
            title = "Quiet Cascade",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 9,
            seeds = listOf(
                SeedConfig(1, 0.22f, 0.34f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.50f, 0.34f, SeedColor.MUTED_LAVENDER, 2),
                SeedConfig(3, 0.78f, 0.34f, SeedColor.PALE_CYAN, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.78f, 1.24f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.50f, 1.28f, SeedColor.MUTED_LAVENDER, isMoonFlower = true),
                FlowerConfig(3, 0.22f, 1.24f, SeedColor.PALE_CYAN)
            ),
            stones = listOf(
                StoneConfig(0.34f, 0.66f, 0.072f, 1.2f),
                StoneConfig(0.66f, 0.96f, 0.072f, 3.8f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.66f, 0.64f, 0.17f, -0.7f, 0.7f, 0.20f),
                CurrentZoneConfig(0.34f, 0.96f, 0.17f, 0.7f, 0.7f, 0.20f)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.50f, 0.80f, 0.062f, 0.4f, moveRangeX = 0.14f, moveSpeed = 0.55f, isObstacle = true)
            )
        ),
        LevelDefinition(
            id = 30,
            title = "Garden of Stillness",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 10,
            seeds = listOf(
                SeedConfig(1, 0.22f, 1.22f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.78f, 1.22f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.50f, 0.78f, SeedColor.PALE_CYAN, 3, mass = 0.85f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.76f, 0.34f, SeedColor.WARM_GOLD, isMoonFlower = true),
                FlowerConfig(2, 0.24f, 0.34f, SeedColor.SOFT_PINK, isMoonFlower = true),
                FlowerConfig(3, 0.50f, 1.28f, SeedColor.PALE_CYAN, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.32f, 0.78f, 0.068f, 0.5f),
                StoneConfig(0.68f, 0.78f, 0.068f, 2.9f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.50f, 0.18f, 0f, -0.9f, 0.16f),
                CurrentZoneConfig(0.50f, 1.05f, 0.16f, 0f, 0.9f, 0.16f)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.16f, 0.54f, 0.058f, 1.1f),
                LilyPadConfig(0.84f, 1.02f, 0.058f, 4.2f)
            ),
            glowPlants = listOf(
                GlowPlantConfig(0.20f, 0.78f),
                GlowPlantConfig(0.80f, 0.78f),
                GlowPlantConfig(0.50f, 0.24f)
            )
        ),

        // ==================== CHAPTER 4: STARLIGHT SANCTUARY (31–45) ====================
        LevelDefinition(
            id = 31,
            title = "First Echo",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 3,
            seeds = listOf(SeedConfig(1, 0.50f, 0.96f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.50f, 0.34f, SeedColor.WARM_GOLD)),
            bells = listOf(ResonanceBellConfig(0.50f, 1.16f, pitchIndex = 0)),
            lilyPads = listOf(
                LilyPadConfig(0.18f, 0.44f, 0.058f, 0.9f),
                LilyPadConfig(0.82f, 1.08f, 0.060f, 3.6f)
            ),
            hintMessage = "Ripples that cross a golden lotus bell echo a second wave."
        ),
        LevelDefinition(
            id = 32,
            title = "Temple Chime",
            theme = PondTheme.MORNING,
            recommendedRipples = 4,
            seeds = listOf(SeedConfig(1, 0.24f, 1.12f, SeedColor.SOFT_PINK, 1)),
            flowers = listOf(FlowerConfig(1, 0.78f, 0.38f, SeedColor.SOFT_PINK)),
            stones = listOf(StoneConfig(0.46f, 0.78f, 0.095f, 1.1f)),
            bells = listOf(ResonanceBellConfig(0.22f, 0.72f, pitchIndex = 2)),
            glowPlants = listOf(GlowPlantConfig(0.76f, 0.86f))
        ),
        LevelDefinition(
            id = 33,
            title = "Twin Resonance",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 4,
            seeds = listOf(
                SeedConfig(1, 0.32f, 1.04f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.68f, 1.04f, SeedColor.PALE_CYAN, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.24f, 0.36f, SeedColor.WARM_GOLD, isMoonFlower = true),
                FlowerConfig(2, 0.76f, 0.36f, SeedColor.PALE_CYAN, isMoonFlower = true)
            ),
            bells = listOf(
                ResonanceBellConfig(0.50f, 1.24f, pitchIndex = 1),
                ResonanceBellConfig(0.50f, 0.74f, pitchIndex = 4)
            )
        ),
        LevelDefinition(
            id = 34,
            title = "Around the Alcove",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 5,
            seeds = listOf(SeedConfig(1, 0.22f, 0.78f, SeedColor.MUTED_LAVENDER, 1)),
            flowers = listOf(FlowerConfig(1, 0.80f, 0.78f, SeedColor.MUTED_LAVENDER, isMoonFlower = true)),
            stones = listOf(
                StoneConfig(0.50f, 0.78f, 0.115f, 0.6f),
                StoneConfig(0.50f, 1.18f, 0.072f, 2.8f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.50f, 0.42f, pitchIndex = 3)
            )
        ),
        LevelDefinition(
            id = 35,
            title = "Bronze Bridge",
            theme = PondTheme.MORNING,
            recommendedRipples = 5,
            seeds = listOf(
                SeedConfig(1, 0.24f, 1.20f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.76f, 0.36f, SeedColor.SOFT_PINK, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.76f, 1.20f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.24f, 0.36f, SeedColor.SOFT_PINK)
            ),
            stones = listOf(StoneConfig(0.50f, 0.78f, 0.088f, 1.9f)),
            bells = listOf(
                ResonanceBellConfig(0.18f, 0.92f, pitchIndex = 0),
                ResonanceBellConfig(0.82f, 0.64f, pitchIndex = 5)
            )
        ),
        LevelDefinition(
            id = 36,
            title = "Echo Stream",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 5,
            seeds = listOf(SeedConfig(1, 0.22f, 1.24f, SeedColor.PALE_CYAN, 1, mass = 0.85f)),
            flowers = listOf(FlowerConfig(1, 0.78f, 0.30f, SeedColor.PALE_CYAN, isMoonFlower = true)),
            stones = listOf(
                StoneConfig(0.46f, 0.96f, 0.082f, 0.4f),
                StoneConfig(0.56f, 0.54f, 0.082f, 3.1f)
            ),
            currents = listOf(CurrentZoneConfig(0.76f, 0.78f, 0.17f, 0f, -1f, 0.22f)),
            bells = listOf(ResonanceBellConfig(0.24f, 0.74f, pitchIndex = 4))
        ),
        LevelDefinition(
            id = 37,
            title = "Chime Triad",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.50f, 0.90f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.32f, 0.72f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.68f, 0.72f, SeedColor.PALE_CYAN, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.50f, 1.32f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.20f, 0.32f, SeedColor.SOFT_PINK),
                FlowerConfig(3, 0.80f, 0.32f, SeedColor.PALE_CYAN)
            ),
            bells = listOf(
                ResonanceBellConfig(0.50f, 0.66f, pitchIndex = 2),
                ResonanceBellConfig(0.50f, 1.08f, pitchIndex = 6)
            )
        ),
        LevelDefinition(
            id = 38,
            title = "Drifting Chimes",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.28f, 1.24f, SeedColor.MUTED_LAVENDER, 1),
                SeedConfig(2, 0.72f, 1.24f, SeedColor.WARM_GOLD, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.28f, 0.32f, SeedColor.MUTED_LAVENDER, isMoonFlower = true),
                FlowerConfig(2, 0.72f, 0.32f, SeedColor.WARM_GOLD, isMoonFlower = true)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.50f, 0.78f, 0.088f, 1.2f, moveRangeX = 0.24f, moveSpeed = 0.65f, isObstacle = true)
            ),
            bells = listOf(
                ResonanceBellConfig(0.22f, 0.96f, pitchIndex = 1),
                ResonanceBellConfig(0.78f, 0.96f, pitchIndex = 5)
            )
        ),
        LevelDefinition(
            id = 39,
            title = "Lantern Courtyard",
            theme = PondTheme.MORNING,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.22f, 1.20f, SeedColor.SOFT_PINK, 1),
                SeedConfig(2, 0.78f, 1.20f, SeedColor.WARM_GOLD, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.78f, 0.36f, SeedColor.SOFT_PINK),
                FlowerConfig(2, 0.22f, 0.36f, SeedColor.WARM_GOLD)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.78f, 0.084f, 0.9f),
                StoneConfig(0.20f, 0.78f, 0.066f, 2.3f),
                StoneConfig(0.80f, 0.78f, 0.066f, 4.4f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.50f, 1.12f, pitchIndex = 0),
                ResonanceBellConfig(0.50f, 0.44f, pitchIndex = 3)
            )
        ),
        LevelDefinition(
            id = 40,
            title = "Harmonic Crossing",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.20f, 0.98f, SeedColor.PALE_CYAN, 1, mass = 0.80f),
                SeedConfig(2, 0.80f, 0.58f, SeedColor.WARM_GOLD, 2, mass = 1.22f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.80f, 0.98f, SeedColor.PALE_CYAN, isMoonFlower = true),
                FlowerConfig(2, 0.20f, 0.58f, SeedColor.WARM_GOLD, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.78f, 0.092f, 1.5f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 1.12f, 0.16f, 0.95f, -0.2f, 0.20f),
                CurrentZoneConfig(0.50f, 0.44f, 0.16f, -0.95f, 0.2f, 0.20f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.22f, 0.78f, pitchIndex = 2),
                ResonanceBellConfig(0.78f, 0.78f, pitchIndex = 6)
            )
        ),
        LevelDefinition(
            id = 41,
            title = "Sunken Pagoda",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.24f, 1.24f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.50f, 1.24f, SeedColor.MUTED_LAVENDER, 2),
                SeedConfig(3, 0.76f, 1.24f, SeedColor.PALE_CYAN, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.76f, 0.34f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.50f, 0.30f, SeedColor.MUTED_LAVENDER, isMoonFlower = true),
                FlowerConfig(3, 0.24f, 0.34f, SeedColor.PALE_CYAN)
            ),
            stones = listOf(
                StoneConfig(0.36f, 0.78f, 0.070f, 0.3f),
                StoneConfig(0.64f, 0.78f, 0.070f, 2.7f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.50f, 0.98f, pitchIndex = 1),
                ResonanceBellConfig(0.50f, 0.56f, pitchIndex = 4)
            )
        ),
        LevelDefinition(
            id = 42,
            title = "Wind & Water",
            theme = PondTheme.MORNING,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.20f, 0.40f, SeedColor.SOFT_PINK, 1),
                SeedConfig(2, 0.80f, 1.16f, SeedColor.PALE_CYAN, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.80f, 0.40f, SeedColor.SOFT_PINK),
                FlowerConfig(2, 0.20f, 1.16f, SeedColor.PALE_CYAN)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.44f, 0.18f, 0.85f, 0.4f, 0.22f),
                CurrentZoneConfig(0.50f, 1.12f, 0.18f, -0.85f, -0.4f, 0.22f)
            ),
            stones = listOf(StoneConfig(0.50f, 0.78f, 0.076f, 1.7f)),
            bells = listOf(
                ResonanceBellConfig(0.24f, 0.78f, pitchIndex = 3),
                ResonanceBellConfig(0.76f, 0.78f, pitchIndex = 5)
            )
        ),
        LevelDefinition(
            id = 43,
            title = "Bell Pavilion",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 8,
            seeds = listOf(
                SeedConfig(1, 0.50f, 0.36f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.20f, 1.22f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.80f, 1.22f, SeedColor.MUTED_LAVENDER, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.50f, 1.28f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.78f, 0.40f, SeedColor.SOFT_PINK, isMoonFlower = true),
                FlowerConfig(3, 0.22f, 0.40f, SeedColor.MUTED_LAVENDER, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.78f, 0.088f, 0.8f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.24f, 0.78f, pitchIndex = 0),
                ResonanceBellConfig(0.76f, 0.78f, pitchIndex = 2),
                ResonanceBellConfig(0.50f, 1.04f, pitchIndex = 4)
            )
        ),
        LevelDefinition(
            id = 44,
            title = "Nocturne Echoes",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 9,
            seeds = listOf(
                SeedConfig(1, 0.22f, 1.26f, SeedColor.PALE_CYAN, 1, mass = 0.82f),
                SeedConfig(2, 0.78f, 1.26f, SeedColor.WARM_GOLD, 2, mass = 1.18f),
                SeedConfig(3, 0.50f, 0.78f, SeedColor.SOFT_PINK, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.78f, 0.32f, SeedColor.PALE_CYAN, isMoonFlower = true),
                FlowerConfig(2, 0.22f, 0.32f, SeedColor.WARM_GOLD, isMoonFlower = true),
                FlowerConfig(3, 0.50f, 1.30f, SeedColor.SOFT_PINK, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.32f, 0.60f, 0.068f, 1.1f),
                StoneConfig(0.68f, 0.60f, 0.068f, 3.3f)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.50f, 0.98f, 0.072f, 0.6f, moveRangeX = 0.18f, moveSpeed = 0.58f, isObstacle = true)
            ),
            bells = listOf(
                ResonanceBellConfig(0.20f, 0.88f, pitchIndex = 1),
                ResonanceBellConfig(0.80f, 0.88f, pitchIndex = 5)
            )
        ),
        LevelDefinition(
            id = 45,
            title = "Starlight Sanctuary",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 10,
            seeds = listOf(
                SeedConfig(1, 0.20f, 1.22f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.80f, 1.22f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.50f, 0.32f, SeedColor.PALE_CYAN, 3, mass = 0.85f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.78f, 0.36f, SeedColor.WARM_GOLD, isMoonFlower = true),
                FlowerConfig(2, 0.22f, 0.36f, SeedColor.SOFT_PINK, isMoonFlower = true),
                FlowerConfig(3, 0.50f, 1.28f, SeedColor.PALE_CYAN, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.34f, 0.78f, 0.070f, 0.5f),
                StoneConfig(0.66f, 0.78f, 0.070f, 2.9f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.52f, 0.16f, 0f, -0.85f, 0.16f),
                CurrentZoneConfig(0.50f, 1.04f, 0.16f, 0f, 0.85f, 0.16f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.18f, 0.78f, pitchIndex = 0),
                ResonanceBellConfig(0.82f, 0.78f, pitchIndex = 3),
                ResonanceBellConfig(0.50f, 0.78f, pitchIndex = 6)
            ),
            glowPlants = listOf(
                GlowPlantConfig(0.24f, 0.54f),
                GlowPlantConfig(0.76f, 0.54f),
                GlowPlantConfig(0.24f, 1.02f),
                GlowPlantConfig(0.76f, 1.02f)
            )
        ),

        // ==================== CHAPTER 5: WHISPERING LANTERNS (46–60) ====================
        LevelDefinition(
            id = 46,
            title = "First Vortex",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 3,
            seeds = listOf(SeedConfig(1, 0.24f, 1.06f, SeedColor.WARM_GOLD, 1)),
            flowers = listOf(FlowerConfig(1, 0.78f, 0.42f, SeedColor.WARM_GOLD)),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.76f, 0.22f, 0f, 0f, strength = 0.26f, swirl = 1f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.22f, 0.48f), GlowPlantConfig(0.78f, 1.08f)),
            hintMessage = "Swirling eddies curve seeds gracefully around the water."
        ),
        LevelDefinition(
            id = 47,
            title = "Lantern Orbit",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 4,
            seeds = listOf(SeedConfig(1, 0.78f, 1.12f, SeedColor.PALE_CYAN, 1)),
            flowers = listOf(FlowerConfig(1, 0.22f, 0.36f, SeedColor.PALE_CYAN, isMoonFlower = true)),
            stones = listOf(StoneConfig(0.50f, 0.76f, 0.088f, 0.7f)),
            currents = listOf(
                CurrentZoneConfig(0.72f, 0.76f, 0.19f, 0f, 0f, strength = 0.25f, swirl = -1f)
            ),
            lilyPads = listOf(LilyPadConfig(0.18f, 1.16f, 0.056f, 1.4f))
        ),
        LevelDefinition(
            id = 48,
            title = "Twin Eddies",
            theme = PondTheme.MORNING,
            recommendedRipples = 5,
            seeds = listOf(
                SeedConfig(1, 0.22f, 1.20f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.78f, 1.20f, SeedColor.SOFT_PINK, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.24f, 0.34f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.76f, 0.34f, SeedColor.SOFT_PINK)
            ),
            currents = listOf(
                CurrentZoneConfig(0.32f, 0.78f, 0.18f, 0f, 0f, strength = 0.25f, swirl = 1f),
                CurrentZoneConfig(0.68f, 0.78f, 0.18f, 0f, 0f, strength = 0.25f, swirl = -1f)
            ),
            glowPlants = listOf(GlowPlantConfig(0.50f, 0.56f), GlowPlantConfig(0.50f, 1.00f))
        ),
        LevelDefinition(
            id = 49,
            title = "Whirlpool Bell",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 5,
            seeds = listOf(SeedConfig(1, 0.22f, 0.80f, SeedColor.MUTED_LAVENDER, 1)),
            flowers = listOf(FlowerConfig(1, 0.80f, 0.80f, SeedColor.MUTED_LAVENDER, isMoonFlower = true)),
            stones = listOf(
                StoneConfig(0.50f, 0.80f, 0.098f, 1.6f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.44f, 0.19f, 0f, 0f, strength = 0.26f, swirl = 1f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.50f, 1.18f, pitchIndex = 2)
            )
        ),
        LevelDefinition(
            id = 50,
            title = "Paper Lantern Drift",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.22f, 1.24f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.78f, 0.34f, SeedColor.PALE_CYAN, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.78f, 1.24f, SeedColor.WARM_GOLD, isMoonFlower = true),
                FlowerConfig(2, 0.22f, 0.34f, SeedColor.PALE_CYAN, isMoonFlower = true)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.78f, 0.23f, 0f, 0f, strength = 0.28f, swirl = 1f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.20f, 0.78f, pitchIndex = 0),
                ResonanceBellConfig(0.80f, 0.78f, pitchIndex = 4)
            )
        ),
        LevelDefinition(
            id = 51,
            title = "Silk Spiral",
            theme = PondTheme.MORNING,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.30f, 1.22f, SeedColor.SOFT_PINK, 1, mass = 0.80f),
                SeedConfig(2, 0.70f, 1.22f, SeedColor.WARM_GOLD, 2, mass = 1.22f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.74f, 0.34f, SeedColor.SOFT_PINK),
                FlowerConfig(2, 0.26f, 0.34f, SeedColor.WARM_GOLD)
            ),
            stones = listOf(
                StoneConfig(0.20f, 0.78f, 0.072f, 0.3f),
                StoneConfig(0.80f, 0.78f, 0.072f, 2.9f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.78f, 0.21f, 0f, 0f, strength = 0.27f, swirl = -1f)
            )
        ),
        LevelDefinition(
            id = 52,
            title = "Moonlit Whirlpool",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 6,
            seeds = listOf(
                SeedConfig(1, 0.20f, 0.42f, SeedColor.PALE_CYAN, 1),
                SeedConfig(2, 0.50f, 1.24f, SeedColor.MUTED_LAVENDER, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.80f, 1.18f, SeedColor.PALE_CYAN, isMoonFlower = true),
                FlowerConfig(2, 0.78f, 0.36f, SeedColor.MUTED_LAVENDER, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.46f, 0.62f, 0.076f, 1.1f),
                StoneConfig(0.56f, 0.96f, 0.076f, 4.0f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.24f, 0.86f, 0.18f, 0f, 0f, strength = 0.25f, swirl = 1f),
                CurrentZoneConfig(0.76f, 0.72f, 0.18f, 0f, 0f, strength = 0.25f, swirl = -1f)
            )
        ),
        LevelDefinition(
            id = 53,
            title = "Threefold Gyre",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.22f, 1.22f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.50f, 1.26f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.78f, 1.22f, SeedColor.PALE_CYAN, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.76f, 0.34f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.50f, 0.28f, SeedColor.SOFT_PINK),
                FlowerConfig(3, 0.24f, 0.34f, SeedColor.PALE_CYAN)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.78f, 0.23f, 0f, 0f, strength = 0.26f, swirl = 1f)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.50f, 0.50f, 0.068f, 0.9f, moveRangeX = 0.22f, moveSpeed = 0.58f, isObstacle = true)
            )
        ),
        LevelDefinition(
            id = 54,
            title = "Swaying Gyre",
            theme = PondTheme.MORNING,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.20f, 1.18f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.80f, 1.18f, SeedColor.PALE_CYAN, 2)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.24f, 0.32f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.76f, 0.32f, SeedColor.PALE_CYAN)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.78f, 0.082f, 1.8f)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.50f, 1.04f, 0.072f, 2.2f, moveRangeX = 0.22f, moveSpeed = 0.60f, isObstacle = true),
                LilyPadConfig(0.50f, 0.52f, 0.072f, 5.1f, moveRangeX = -0.22f, moveSpeed = 0.60f, isObstacle = true)
            ),
            currents = listOf(
                CurrentZoneConfig(0.24f, 0.78f, 0.16f, 0f, 0f, strength = 0.24f, swirl = 1f),
                CurrentZoneConfig(0.76f, 0.78f, 0.16f, 0f, 0f, strength = 0.24f, swirl = -1f)
            )
        ),
        LevelDefinition(
            id = 55,
            title = "Resonant Vortex",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 7,
            seeds = listOf(
                SeedConfig(1, 0.22f, 1.24f, SeedColor.MUTED_LAVENDER, 1),
                SeedConfig(2, 0.78f, 1.24f, SeedColor.WARM_GOLD, 2),
                SeedConfig(3, 0.50f, 0.34f, SeedColor.SOFT_PINK, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.22f, 0.36f, SeedColor.MUTED_LAVENDER, isMoonFlower = true),
                FlowerConfig(2, 0.78f, 0.36f, SeedColor.WARM_GOLD, isMoonFlower = true),
                FlowerConfig(3, 0.50f, 1.28f, SeedColor.SOFT_PINK, isMoonFlower = true)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.80f, 0.21f, 0f, 0f, strength = 0.25f, swirl = -1f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.24f, 0.80f, pitchIndex = 1),
                ResonanceBellConfig(0.76f, 0.80f, pitchIndex = 5)
            )
        ),
        LevelDefinition(
            id = 56,
            title = "Lantern Crossing",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 8,
            seeds = listOf(
                SeedConfig(1, 0.20f, 0.98f, SeedColor.WARM_GOLD, 1, mass = 0.82f),
                SeedConfig(2, 0.80f, 0.58f, SeedColor.PALE_CYAN, 2, mass = 0.82f),
                SeedConfig(3, 0.50f, 1.28f, SeedColor.SOFT_PINK, 3, mass = 1.18f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.80f, 0.98f, SeedColor.WARM_GOLD, isMoonFlower = true),
                FlowerConfig(2, 0.20f, 0.58f, SeedColor.PALE_CYAN, isMoonFlower = true),
                FlowerConfig(3, 0.50f, 0.28f, SeedColor.SOFT_PINK)
            ),
            stones = listOf(
                StoneConfig(0.32f, 0.78f, 0.066f, 0.5f),
                StoneConfig(0.68f, 0.78f, 0.066f, 3.2f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.56f, 0.17f, 0f, 0f, strength = 0.24f, swirl = 1f),
                CurrentZoneConfig(0.50f, 1.00f, 0.17f, 0f, 0f, strength = 0.24f, swirl = -1f)
            )
        ),
        LevelDefinition(
            id = 57,
            title = "Amber Current",
            theme = PondTheme.MORNING,
            recommendedRipples = 8,
            seeds = listOf(
                SeedConfig(1, 0.22f, 0.34f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.78f, 0.34f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.50f, 1.26f, SeedColor.PALE_CYAN, 3)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.78f, 1.24f, SeedColor.WARM_GOLD),
                FlowerConfig(2, 0.22f, 1.24f, SeedColor.SOFT_PINK),
                FlowerConfig(3, 0.50f, 0.30f, SeedColor.PALE_CYAN)
            ),
            stones = listOf(
                StoneConfig(0.50f, 0.78f, 0.084f, 1.3f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.24f, 0.78f, 0.17f, 0f, 0.9f, strength = 0.20f, swirl = 0f),
                CurrentZoneConfig(0.76f, 0.78f, 0.17f, 0f, 0f, strength = 0.26f, swirl = 1f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.50f, 0.50f, pitchIndex = 2),
                ResonanceBellConfig(0.50f, 1.06f, pitchIndex = 6)
            )
        ),
        LevelDefinition(
            id = 58,
            title = "Echoing Whirl",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 8,
            seeds = listOf(
                SeedConfig(1, 0.22f, 1.26f, SeedColor.PALE_CYAN, 1),
                SeedConfig(2, 0.78f, 1.26f, SeedColor.MUTED_LAVENDER, 2),
                SeedConfig(3, 0.50f, 0.78f, SeedColor.WARM_GOLD, 3, mass = 0.84f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.78f, 0.32f, SeedColor.PALE_CYAN, isMoonFlower = true),
                FlowerConfig(2, 0.22f, 0.32f, SeedColor.MUTED_LAVENDER, isMoonFlower = true),
                FlowerConfig(3, 0.50f, 1.32f, SeedColor.WARM_GOLD, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.32f, 0.56f, 0.068f, 0.9f),
                StoneConfig(0.68f, 0.56f, 0.068f, 3.6f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.28f, 0.98f, 0.17f, 0f, 0f, strength = 0.25f, swirl = -1f),
                CurrentZoneConfig(0.72f, 0.98f, 0.17f, 0f, 0f, strength = 0.25f, swirl = 1f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.50f, 0.44f, pitchIndex = 3),
                ResonanceBellConfig(0.50f, 1.08f, pitchIndex = 7)
            )
        ),
        LevelDefinition(
            id = 59,
            title = "Celestial Wheel",
            theme = PondTheme.TWILIGHT,
            recommendedRipples = 9,
            seeds = listOf(
                SeedConfig(1, 0.20f, 0.78f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.80f, 0.78f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.50f, 1.28f, SeedColor.PALE_CYAN, 3, mass = 0.85f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.80f, 0.36f, SeedColor.WARM_GOLD, isMoonFlower = true),
                FlowerConfig(2, 0.20f, 1.20f, SeedColor.SOFT_PINK, isMoonFlower = true),
                FlowerConfig(3, 0.50f, 0.28f, SeedColor.PALE_CYAN, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.34f, 0.58f, 0.064f, 0.4f),
                StoneConfig(0.66f, 0.98f, 0.064f, 2.8f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.78f, 0.22f, 0f, 0f, strength = 0.27f, swirl = 1f)
            ),
            lilyPads = listOf(
                LilyPadConfig(0.50f, 0.48f, 0.062f, 1.0f, moveRangeX = 0.18f, moveSpeed = 0.56f, isObstacle = true)
            ),
            bells = listOf(
                ResonanceBellConfig(0.22f, 0.48f, pitchIndex = 1),
                ResonanceBellConfig(0.78f, 1.08f, pitchIndex = 4)
            )
        ),
        LevelDefinition(
            id = 60,
            title = "Whispering Lanterns",
            theme = PondTheme.MOONLIT,
            recommendedRipples = 10,
            seeds = listOf(
                SeedConfig(1, 0.20f, 1.24f, SeedColor.WARM_GOLD, 1),
                SeedConfig(2, 0.80f, 1.24f, SeedColor.SOFT_PINK, 2),
                SeedConfig(3, 0.50f, 0.30f, SeedColor.PALE_CYAN, 3, mass = 0.84f)
            ),
            flowers = listOf(
                FlowerConfig(1, 0.80f, 0.34f, SeedColor.WARM_GOLD, isMoonFlower = true),
                FlowerConfig(2, 0.20f, 0.34f, SeedColor.SOFT_PINK, isMoonFlower = true),
                FlowerConfig(3, 0.50f, 1.30f, SeedColor.PALE_CYAN, isMoonFlower = true)
            ),
            stones = listOf(
                StoneConfig(0.34f, 0.78f, 0.068f, 0.7f),
                StoneConfig(0.66f, 0.78f, 0.068f, 3.1f)
            ),
            currents = listOf(
                CurrentZoneConfig(0.50f, 0.54f, 0.17f, 0f, 0f, strength = 0.26f, swirl = 1f),
                CurrentZoneConfig(0.50f, 1.02f, 0.17f, 0f, 0f, strength = 0.26f, swirl = -1f)
            ),
            bells = listOf(
                ResonanceBellConfig(0.18f, 0.78f, pitchIndex = 0),
                ResonanceBellConfig(0.82f, 0.78f, pitchIndex = 3),
                ResonanceBellConfig(0.50f, 0.78f, pitchIndex = 6)
            ),
            glowPlants = listOf(
                GlowPlantConfig(0.22f, 0.54f),
                GlowPlantConfig(0.78f, 0.54f),
                GlowPlantConfig(0.22f, 1.02f),
                GlowPlantConfig(0.78f, 1.02f)
            )
        )
    )

    fun getLevel(id: Int): LevelDefinition {
        return levels.firstOrNull { it.id == id } ?: levels.first()
    }
}
