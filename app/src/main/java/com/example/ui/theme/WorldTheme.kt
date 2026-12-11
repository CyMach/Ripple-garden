package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GameWorld
import com.example.model.SeedColor

@Immutable
data class WorldCopy(
    val unitLabel: String,          // Pond / Stage / Mission / Adventure / Sector
    val unitPlural: String,         // ponds / stages / missions / levels / sectors
    val rewardUnit: String,         // Petals / Trophies / Badges / Stars / Cores
    val waveUnit: String,           // Ripples / Pulses / Sonar / Bounces / Waves
    val puzzleModeTitle: String,
    val freeModeTitle: String,
    val freeModeSubtitle: String,
    val endlessModeTitle: String,
    val endlessModeSubtitle: String,
    val dailyModeTitle: String,
    val dailyModeDoneTitle: String,
    val dailyModeSubtitle: String,
    val journalTitle: String,
    val journalSubtitle: String,
    val completeTitle: String,
    val endlessCompleteTitle: String,
    val dailyCompleteTitle: String,
    val harmonicComboLabel: String,
    val perfectBadgeLabel: String,
    val returnHomeLabel: String,
    val pauseSubtitle: String,
    val onboarding1: String,
    val onboarding2: String,
    val onboarding3: String,
    val hintMessage: String,
    val toolWave: String,
    val toolOrb: String,
    val toolTarget: String,
    val toolObstacle: String,
    val toolStream: String,
    val toolVortex: String,
    val toolGlow: String,
    val toolBell: String,
    val toolRain: String
)

@Immutable
data class WorldVisualStyle(
    val world: GameWorld,
    @DrawableRes val bannerRes: Int,
    val emblemIcon: ImageVector,
    val rewardIcon: ImageVector,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val highlightAccent: Color,
    val ctaContainer: Color,
    val ctaContent: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val screenBgTop: Color,
    val screenBgMid: Color,
    val screenBgBottom: Color,
    val cardRadius: Dp,
    val buttonRadius: Dp,
    val copy: WorldCopy
)

val LocalWorldStyle = staticCompositionLocalOf { worldStyleFor(GameWorld.ROCKET_TOYBOX) }

fun worldStyleFor(world: GameWorld): WorldVisualStyle = when (world) {
    GameWorld.ROCKET_TOYBOX -> WorldVisualStyle(
        world = world,
        bannerRes = R.drawable.img_world_rocket_toybox_1796946677782,
        emblemIcon = Icons.Rounded.RocketLaunch,
        rewardIcon = Icons.Rounded.Star,
        primaryAccent = Color(0xFF38E4FF),
        secondaryAccent = Color(0xFFFF6B3D),
        highlightAccent = Color(0xFFFFD43B),
        ctaContainer = Color(0xFFFFD43B),
        ctaContent = Color(0xFF142038),
        cardSurface = Color(0xD80F2A4F),
        cardBorder = Color(0x664BE8FF),
        textPrimary = Color(0xFFF8FCFF),
        textMuted = Color(0xC8BEE3FF),
        screenBgTop = Color(0xFF0E3D72),
        screenBgMid = Color(0xFF0A2850),
        screenBgBottom = Color(0xFF071A36),
        cardRadius = 24.dp,
        buttonRadius = 22.dp,
        copy = WorldCopy(
            unitLabel = "Adventure",
            unitPlural = "adventures",
            rewardUnit = "Stars",
            waveUnit = "Splashes",
            puzzleModeTitle = "Adventure Map",
            freeModeTitle = "Toybox Sandbox",
            freeModeSubtitle = "Play freely • rockets, blocks & bouncy waves",
            endlessModeTitle = "Endless Toybox",
            endlessModeSubtitle = "Infinite bouncy toy adventures",
            dailyModeTitle = "Daily Quest",
            dailyModeDoneTitle = "Daily Quest  •  Won!",
            dailyModeSubtitle = "A fresh free star quest every day",
            journalTitle = "Captain's Log",
            journalSubtitle = "Your rocket adventures & shiny star badges",
            completeTitle = "Blast Off!",
            endlessCompleteTitle = "Super Launch!",
            dailyCompleteTitle = "Daily Quest Won!",
            harmonicComboLabel = "Turbo Combo",
            perfectBadgeLabel = "Super Ace!",
            returnHomeLabel = "Back to Toybox",
            pauseSubtitle = "Take a quick snack break anytime!",
            onboarding1 = "Bounce every toy rocket to its matching star pad!",
            onboarding2 = "Tap behind the rocket to make a bouncy splash wave.",
            onboarding3 = "Awesome! Hold briefly for a super mega splash!",
            hintMessage = "Tap inside the glowing target ring to boost!",
            toolWave = "Splash",
            toolOrb = "Rocket",
            toolTarget = "Star Pad",
            toolObstacle = "Block",
            toolStream = "Turbo",
            toolVortex = "Spin",
            toolGlow = "Bumper",
            toolBell = "Ding",
            toolRain = "Bubbles"
        )
    )

    GameWorld.RETRO_DAVE -> WorldVisualStyle(
        world = world,
        bannerRes = R.drawable.img_world_retro_dave_1796946674971,
        emblemIcon = Icons.Rounded.SportsEsports,
        rewardIcon = Icons.Rounded.EmojiEvents,
        primaryAccent = Color(0xFF00F0FF),
        secondaryAccent = Color(0xFFFF4242),
        highlightAccent = Color(0xFFFFCC00),
        ctaContainer = Color(0xFFFFCC00),
        ctaContent = Color(0xFF140D05),
        cardSurface = Color(0xE0131932),
        cardBorder = Color(0x78FFCC00),
        textPrimary = Color(0xFFFFFBF0),
        textMuted = Color(0xC8BAC8F0),
        screenBgTop = Color(0xFF1C2042),
        screenBgMid = Color(0xFF12152E),
        screenBgBottom = Color(0xFF090B1A),
        cardRadius = 10.dp,
        buttonRadius = 10.dp,
        copy = WorldCopy(
            unitLabel = "Stage",
            unitPlural = "stages",
            rewardUnit = "Trophies",
            waveUnit = "Pulses",
            puzzleModeTitle = "Dungeon Stages",
            freeModeTitle = "Arcade Sandbox",
            freeModeSubtitle = "Build caverns • gems, bricks & warp waves",
            endlessModeTitle = "Endless Cavern",
            endlessModeSubtitle = "Infinite retro dungeon chambers",
            dailyModeTitle = "Daily Dungeon",
            dailyModeDoneTitle = "Daily Dungeon  •  Cleared!",
            dailyModeSubtitle = "A fresh free retro stage every day",
            journalTitle = "High Score Vault",
            journalSubtitle = "Your dungeon stages & golden trophies",
            completeTitle = "STAGE CLEARED!",
            endlessCompleteTitle = "CHAMBER CLEARED!",
            dailyCompleteTitle = "DAILY CLEARED!",
            harmonicComboLabel = "ARCADE COMBO",
            perfectBadgeLabel = "PIXEL PERFECT!",
            returnHomeLabel = "Arcade Menu",
            pauseSubtitle = "GAME PAUSED — READY PLAYER ONE",
            onboarding1 = "Push every pixel gem into the golden trophy!",
            onboarding2 = "Tap behind the gem to blast a shockwave!",
            onboarding3 = "Nice shot! Hold to charge a mega pulse!",
            hintMessage = "Tap inside the glowing ring to aim!",
            toolWave = "Pulse",
            toolOrb = "Gem",
            toolTarget = "Trophy",
            toolObstacle = "Brick",
            toolStream = "Belt",
            toolVortex = "Warp",
            toolGlow = "Torch",
            toolBell = "Coin",
            toolRain = "Sparks"
        )
    )

    GameWorld.SHADOW_KNIGHT -> WorldVisualStyle(
        world = world,
        bannerRes = R.drawable.img_world_shadow_knight_1796946674927,
        emblemIcon = Icons.Rounded.Shield,
        rewardIcon = Icons.Rounded.Bolt,
        primaryAccent = Color(0xFF38D9FF),
        secondaryAccent = Color(0xFF7D93B8),
        highlightAccent = Color(0xFFFFD600),
        ctaContainer = Color(0xFFFFD600),
        ctaContent = Color(0xFF0B0E14),
        cardSurface = Color(0xDE101623),
        cardBorder = Color(0x66FFD600),
        textPrimary = Color(0xFFF3F7FC),
        textMuted = Color(0xBFA9B9D1),
        screenBgTop = Color(0xFF151E30),
        screenBgMid = Color(0xFF0D1320),
        screenBgBottom = Color(0xFF060910),
        cardRadius = 14.dp,
        buttonRadius = 12.dp,
        copy = WorldCopy(
            unitLabel = "Mission",
            unitPlural = "missions",
            rewardUnit = "Badges",
            waveUnit = "Sonar",
            puzzleModeTitle = "Night Patrol",
            freeModeTitle = "Bat-Lab Sandbox",
            freeModeSubtitle = "Tactical simulator • sonar, beacons & wind",
            endlessModeTitle = "Endless Night",
            endlessModeSubtitle = "Infinite midnight rooftop patrols",
            dailyModeTitle = "Daily Alert",
            dailyModeDoneTitle = "Daily Alert  •  Secured",
            dailyModeSubtitle = "A fresh free city beacon mission daily",
            journalTitle = "Case Files",
            journalSubtitle = "Secured sectors & tactical commendations",
            completeTitle = "MISSION COMPLETE",
            endlessCompleteTitle = "SECTOR SECURED",
            dailyCompleteTitle = "SIGNAL SECURED",
            harmonicComboLabel = "SONAR CHAIN",
            perfectBadgeLabel = "SHADOW MASTER",
            returnHomeLabel = "Bat-Computer",
            pauseSubtitle = "Patrol standing by on Gotham rooftops.",
            onboarding1 = "Guide each utility core into its matching beacon.",
            onboarding2 = "Tap behind the core to emit a tactical sonar wave.",
            onboarding3 = "Hold briefly to charge a heavy sonar pulse.",
            hintMessage = "Emit a sonar pulse inside the marked ring.",
            toolWave = "Sonar",
            toolOrb = "Core",
            toolTarget = "Beacon",
            toolObstacle = "Pillar",
            toolStream = "Wind",
            toolVortex = "Vortex",
            toolGlow = "Relay",
            toolBell = "Signal",
            toolRain = "Rain"
        )
    )

    GameWorld.SPACE_PINBALL -> WorldVisualStyle(
        world = world,
        bannerRes = R.drawable.img_world_space_pinball_1796946678922,
        emblemIcon = Icons.Rounded.AutoAwesome,
        rewardIcon = Icons.Rounded.Bolt,
        primaryAccent = Color(0xFF00F5FF),
        secondaryAccent = Color(0xFFFF36A3),
        highlightAccent = Color(0xFFFFE64D),
        ctaContainer = Color(0xFF00F5FF),
        ctaContent = Color(0xFF0A0922),
        cardSurface = Color(0xDC141136),
        cardBorder = Color(0x6600F5FF),
        textPrimary = Color(0xFFF6F7FF),
        textMuted = Color(0xC2B8BFE8),
        screenBgTop = Color(0xFF1C1347),
        screenBgMid = Color(0xFF100C2E),
        screenBgBottom = Color(0xFF07051A),
        cardRadius = 16.dp,
        buttonRadius = 14.dp,
        copy = WorldCopy(
            unitLabel = "Sector",
            unitPlural = "sectors",
            rewardUnit = "Cores",
            waveUnit = "Waves",
            puzzleModeTitle = "Galaxy Table",
            freeModeTitle = "Cosmic Sandbox",
            freeModeSubtitle = "Open table • chrome orbs, bumpers & warp",
            endlessModeTitle = "Endless Warp",
            endlessModeSubtitle = "Infinite neon pinball sectors",
            dailyModeTitle = "Daily Table",
            dailyModeDoneTitle = "Daily Table  •  High Score",
            dailyModeSubtitle = "A fresh free cosmic pinball stage daily",
            journalTitle = "Arcade Stats",
            journalSubtitle = "Galaxy sectors cleared & multiplier combos",
            completeTitle = "SECTOR CLEARED!",
            endlessCompleteTitle = "WARP COMPLETE!",
            dailyCompleteTitle = "DAILY HIGH SCORE!",
            harmonicComboLabel = "MULTIPLIER",
            perfectBadgeLabel = "HYPER JACKPOT",
            returnHomeLabel = "Arcade Deck",
            pauseSubtitle = "Warp drive paused — resume launch when ready.",
            onboarding1 = "Launch every chrome orb into its matching warp bumper!",
            onboarding2 = "Tap behind the orb to fire a plasma shockwave!",
            onboarding3 = "Hold briefly to charge a turbo shockwave!",
            hintMessage = "Fire a plasma pulse inside the glowing ring.",
            toolWave = "Pulse",
            toolOrb = "Orb",
            toolTarget = "Bumper",
            toolObstacle = "Asteroid",
            toolStream = "Boost",
            toolVortex = "Vortex",
            toolGlow = "Coil",
            toolBell = "Chime",
            toolRain = "Meteors"
        )
    )

    GameWorld.CLASSIC_GARDEN -> WorldVisualStyle(
        world = world,
        bannerRes = R.drawable.img_world_classic_garden_1796946679441,
        emblemIcon = Icons.Rounded.LocalFlorist,
        rewardIcon = Icons.Rounded.LocalFlorist,
        primaryAccent = PaleCyanGlow,
        secondaryAccent = SoftLotusPink,
        highlightAccent = WarmGoldAccent,
        ctaContainer = PaleCyanGlow.copy(alpha = 0.90f),
        ctaContent = Color(0xFF0A242B),
        cardSurface = PondCardSurface,
        cardBorder = PondCardBorder,
        textPrimary = SoftMistText,
        textMuted = MutedMistText,
        screenBgTop = Color(0xFF173342),
        screenBgMid = Color(0xFF0E212E),
        screenBgBottom = Color(0xFF08141E),
        cardRadius = 22.dp,
        buttonRadius = 24.dp,
        copy = WorldCopy(
            unitLabel = "Pond",
            unitPlural = "ponds",
            rewardUnit = "Petals",
            waveUnit = "Ripples",
            puzzleModeTitle = "Puzzle Garden",
            freeModeTitle = "Free Pond",
            freeModeSubtitle = "Open sandbox • ripples, seeds & calm",
            endlessModeTitle = "Endless Garden",
            endlessModeSubtitle = "Infinite gently shifting ponds",
            dailyModeTitle = "Daily Pond",
            dailyModeDoneTitle = "Daily Pond  •  Bloomed",
            dailyModeSubtitle = "A fresh free pond with lotus bells every day",
            journalTitle = "Garden Journal",
            journalSubtitle = "Your quiet journey across the pond",
            completeTitle = "In Full Bloom",
            endlessCompleteTitle = "Still Waters",
            dailyCompleteTitle = "Daily Pond Bloomed",
            harmonicComboLabel = "Harmonic Bloom",
            perfectBadgeLabel = "Perfect Stillness",
            returnHomeLabel = "Return to Garden",
            pauseSubtitle = "Take a quiet breath whenever you wish.",
            onboarding1 = "Guide each little light home.",
            onboarding2 = "Tap the water behind the seed to create a ripple.",
            onboarding3 = "Every ripple changes the path.",
            hintMessage = "Try a gentle ripple inside the glowing ring.",
            toolWave = "Ripple",
            toolOrb = "Seed",
            toolTarget = "Flower",
            toolObstacle = "Stone",
            toolStream = "Current",
            toolVortex = "Eddy",
            toolGlow = "Glow Plant",
            toolBell = "Bell",
            toolRain = "Soft Rain"
        )
    )
}

/**
 * Vivid, bold, high-contrast orb/target palettes tailored for each Arcade World
 * (so Retro Dave has ruby/sapphire/emerald/gold gems, Dark Knight has gold/cyan/crimson/volt,
 * Rocket Toybox has bright primary toy colors, and Classic Garden preserves pastel lotus tones).
 */
fun seedPaletteForWorld(color: SeedColor, world: GameWorld): SeedVisualPalette = when (world) {
    GameWorld.CLASSIC_GARDEN -> seedPaletteFor(color)

    GameWorld.ROCKET_TOYBOX -> when (color) {
        SeedColor.WARM_GOLD -> SeedVisualPalette(
            core = Color(0xFFFFF7B2),
            halo = Color(0xFFFFCC00),
            petalOuter = Color(0xFFFF9500),
            petalInner = Color(0xFFFFE156)
        )
        SeedColor.SOFT_PINK -> SeedVisualPalette(
            core = Color(0xFFFFE5DC),
            halo = Color(0xFFFF5A36),
            petalOuter = Color(0xFFE6392E),
            petalInner = Color(0xFFFF8863)
        )
        SeedColor.PALE_CYAN -> SeedVisualPalette(
            core = Color(0xFFD9FFFF),
            halo = Color(0xFF00E5FF),
            petalOuter = Color(0xFF0099FF),
            petalInner = Color(0xFF66EEFF)
        )
        SeedColor.MUTED_LAVENDER -> SeedVisualPalette(
            core = Color(0xFFE3FFD6),
            halo = Color(0xFF5CE63E),
            petalOuter = Color(0xFF22B834),
            petalInner = Color(0xFF8CFF6E)
        )
    }

    GameWorld.RETRO_DAVE -> when (color) {
        SeedColor.WARM_GOLD -> SeedVisualPalette(
            core = Color(0xFFFFFFB3),
            halo = Color(0xFFFFCC00),
            petalOuter = Color(0xFFD98A00),
            petalInner = Color(0xFFFFE047)
        )
        SeedColor.SOFT_PINK -> SeedVisualPalette(
            core = Color(0xFFFFD6D6),
            halo = Color(0xFFFF3344),
            petalOuter = Color(0xFFCC1122),
            petalInner = Color(0xFFFF6673)
        )
        SeedColor.PALE_CYAN -> SeedVisualPalette(
            core = Color(0xFFD6FFFF),
            halo = Color(0xFF00E5FF),
            petalOuter = Color(0xFF0088DD),
            petalInner = Color(0xFF5CEBFF)
        )
        SeedColor.MUTED_LAVENDER -> SeedVisualPalette(
            core = Color(0xFFD4FFE0),
            halo = Color(0xFF2BFF7A),
            petalOuter = Color(0xFF00B84C),
            petalInner = Color(0xFF6EFFA3)
        )
    }

    GameWorld.SHADOW_KNIGHT -> when (color) {
        SeedColor.WARM_GOLD -> SeedVisualPalette(
            core = Color(0xFFFFF9C4),
            halo = Color(0xFFFFD600),
            petalOuter = Color(0xFFE6A800),
            petalInner = Color(0xFFFFE54D)
        )
        SeedColor.SOFT_PINK -> SeedVisualPalette(
            core = Color(0xFFFFD9D4),
            halo = Color(0xFFFF4D38),
            petalOuter = Color(0xFFD12617),
            petalInner = Color(0xFFFF7A66)
        )
        SeedColor.PALE_CYAN -> SeedVisualPalette(
            core = Color(0xFFD6F9FF),
            halo = Color(0xFF2BE0FF),
            petalOuter = Color(0xFF008ECC),
            petalInner = Color(0xFF7AEBFF)
        )
        SeedColor.MUTED_LAVENDER -> SeedVisualPalette(
            core = Color(0xFFE0FFE6),
            halo = Color(0xFF4DFF88),
            petalOuter = Color(0xFF17B852),
            petalInner = Color(0xFF8CFFAF)
        )
    }

    GameWorld.SPACE_PINBALL -> when (color) {
        SeedColor.WARM_GOLD -> SeedVisualPalette(
            core = Color(0xFFFFFACC),
            halo = Color(0xFFFFE633),
            petalOuter = Color(0xFFFF9900),
            petalInner = Color(0xFFFFEE75)
        )
        SeedColor.SOFT_PINK -> SeedVisualPalette(
            core = Color(0xFFFFD6F0),
            halo = Color(0xFFFF2E93),
            petalOuter = Color(0xFFC9126F),
            petalInner = Color(0xFFFF6EC0)
        )
        SeedColor.PALE_CYAN -> SeedVisualPalette(
            core = Color(0xFFD6FFFF),
            halo = Color(0xFF00F5FF),
            petalOuter = Color(0xFF008CFF),
            petalInner = Color(0xFF70F9FF)
        )
        SeedColor.MUTED_LAVENDER -> SeedVisualPalette(
            core = Color(0xFFE8FFCC),
            halo = Color(0xFF99FF33),
            petalOuter = Color(0xFF44CC00),
            petalInner = Color(0xFFC2FF7A)
        )
    }
}

fun arcadeCanvasPaletteFor(world: GameWorld): PondVisualPalette = when (world) {
    GameWorld.ROCKET_TOYBOX -> PondVisualPalette(
        waterTop = Color(0xFF1576C4),
        waterMid = Color(0xFF0D5599),
        waterDeep = Color(0xFF073466),
        atmosphericGlow = Color(0x4CFFE066),
        causticHighlight = Color(0x2E7DF4FF),
        rippleColor = Color(0xFF66F4FF),
        stoneDark = Color(0xFFC73322),
        stoneMid = Color(0xFFFF5938),
        stoneHighlight = Color(0xFFFFB266),
        lilyPadBase = Color(0xFF28B84E),
        lilyPadVein = Color(0xFF70EB7C),
        leafTints = listOf(Color(0xFFFFD43B), Color(0xFFFF6B3D), Color(0xFF4BE8FF)),
        currentTint = Color(0x8AFFE047),
        glowPlantCore = Color(0xFFFFE156),
        moteColor = Color(0xFFFFF08A)
    )

    GameWorld.RETRO_DAVE -> PondVisualPalette(
        waterTop = Color(0xFF1A1F42),
        waterMid = Color(0xFF11142D),
        waterDeep = Color(0xFF080A1A),
        atmosphericGlow = Color(0x36FF6E30),
        causticHighlight = Color(0x223890FF),
        rippleColor = Color(0xFF00F0FF),
        stoneDark = Color(0xFF6E201C),
        stoneMid = Color(0xFFB33827),
        stoneHighlight = Color(0xFFE66B45),
        lilyPadBase = Color(0xFF754C24),
        lilyPadVein = Color(0xFFB37B44),
        leafTints = listOf(Color(0xFFFFCC00), Color(0xFF00F0FF), Color(0xFFFF4242)),
        currentTint = Color(0x88FFCC00),
        glowPlantCore = Color(0xFFFFAA2B),
        moteColor = Color(0xFFFFE169)
    )

    GameWorld.SHADOW_KNIGHT -> PondVisualPalette(
        waterTop = Color(0xFF131B2E),
        waterMid = Color(0xFF0B1120),
        waterDeep = Color(0xFF050810),
        atmosphericGlow = Color(0x38FFD600),
        causticHighlight = Color(0x1E4CC9FF),
        rippleColor = Color(0xFF38D9FF),
        stoneDark = Color(0xFF1D2638),
        stoneMid = Color(0xFF2E3C54),
        stoneHighlight = Color(0xFF5A7094),
        lilyPadBase = Color(0xFF253147),
        lilyPadVein = Color(0xFFFFD600),
        leafTints = listOf(Color(0xFFFFD600), Color(0xFF38D9FF), Color(0xFF7D93B8)),
        currentTint = Color(0x7C38D9FF),
        glowPlantCore = Color(0xFFFFD600),
        moteColor = Color(0xFFFFE45C)
    )

    GameWorld.SPACE_PINBALL -> PondVisualPalette(
        waterTop = Color(0xFF1B1045),
        waterMid = Color(0xFF0F0A2B),
        waterDeep = Color(0xFF060417),
        atmosphericGlow = Color(0x3BFF2E93),
        causticHighlight = Color(0x2400F5FF),
        rippleColor = Color(0xFF00F5FF),
        stoneDark = Color(0xFF2E2754),
        stoneMid = Color(0xFF4B427D),
        stoneHighlight = Color(0xFF8C82C4),
        lilyPadBase = Color(0xFF272259),
        lilyPadVein = Color(0xFFFF2E93),
        leafTints = listOf(Color(0xFF00F5FF), Color(0xFFFF2E93), Color(0xFFFFE64D)),
        currentTint = Color(0x8500F5FF),
        glowPlantCore = Color(0xFFFF36A3),
        moteColor = Color(0xFF9EFAFF)
    )

    GameWorld.CLASSIC_GARDEN -> pondPaletteFor(com.example.model.PondTheme.TWILIGHT)
}
