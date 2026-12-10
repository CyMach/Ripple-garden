package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.model.PondTheme
import com.example.model.SeedColor

// Shared atmospheric UI palette
val DeepPondSurface = Color(0xFF0B1C26)
val PondCardSurface = Color(0xCC112836)
val PondCardBorder = Color(0x38CBEBF0)
val SoftMistText = Color(0xFFF2F7F8)
val MutedMistText = Color(0xB8CFE3E8)
val WarmGoldAccent = Color(0xFFF3D28F)
val SoftLotusPink = Color(0xFFF2B6C6)
val PaleCyanGlow = Color(0xFFA7E9E6)
val MutedLavenderGlow = Color(0xFFCBB8EB)

@Immutable
data class PondVisualPalette(
    val waterTop: Color,
    val waterMid: Color,
    val waterDeep: Color,
    val atmosphericGlow: Color,
    val causticHighlight: Color,
    val rippleColor: Color,
    val stoneDark: Color,
    val stoneMid: Color,
    val stoneHighlight: Color,
    val lilyPadBase: Color,
    val lilyPadVein: Color,
    val leafTints: List<Color>,
    val currentTint: Color,
    val glowPlantCore: Color,
    val moteColor: Color
)

@Immutable
data class SeedVisualPalette(
    val core: Color,
    val halo: Color,
    val petalOuter: Color,
    val petalInner: Color
)

fun pondPaletteFor(theme: PondTheme): PondVisualPalette = when (theme) {
    PondTheme.MORNING -> PondVisualPalette(
        waterTop = Color(0xFF215A62),
        waterMid = Color(0xFF15424E),
        waterDeep = Color(0xFF0C2A36),
        atmosphericGlow = Color(0x38F8D999),
        causticHighlight = Color(0x1EE5F6EE),
        rippleColor = Color(0xFFC9F2EE),
        stoneDark = Color(0xFF33474D),
        stoneMid = Color(0xFF4F666C),
        stoneHighlight = Color(0xFF839B9E),
        lilyPadBase = Color(0xFF3B7665),
        lilyPadVein = Color(0xFF66A48E),
        leafTints = listOf(Color(0xFF7CA68B), Color(0xFFD6B588), Color(0xFF5D8A78)),
        currentTint = Color(0x70B9F1EA),
        glowPlantCore = Color(0xFFF9E2A8),
        moteColor = Color(0xFFFFEAB5)
    )

    PondTheme.TWILIGHT -> PondVisualPalette(
        waterTop = Color(0xFF233054),
        waterMid = Color(0xFF172442),
        waterDeep = Color(0xFF0D162C),
        atmosphericGlow = Color(0x30CBB4EC),
        causticHighlight = Color(0x18B6E4F0),
        rippleColor = Color(0xFFB5E6F0),
        stoneDark = Color(0xFF2D344E),
        stoneMid = Color(0xFF47506F),
        stoneHighlight = Color(0xFF7C88AB),
        lilyPadBase = Color(0xFF2D5B63),
        lilyPadVein = Color(0xFF5A919B),
        leafTints = listOf(Color(0xFF7B8DB8), Color(0xFFB596C4), Color(0xFF5E8899)),
        currentTint = Color(0x68A7E5EE),
        glowPlantCore = Color(0xFF9DF0EB),
        moteColor = Color(0xFFD8CAFA)
    )

    PondTheme.MOONLIT -> PondVisualPalette(
        waterTop = Color(0xFF102038),
        waterMid = Color(0xFF0A1629),
        waterDeep = Color(0xFF050C18),
        atmosphericGlow = Color(0x2CD1E6FA),
        causticHighlight = Color(0x1ACBE4FA),
        rippleColor = Color(0xFFD4ECFA),
        stoneDark = Color(0xFF1E293B),
        stoneMid = Color(0xFF33445C),
        stoneHighlight = Color(0xFF6C85A3),
        lilyPadBase = Color(0xFF1E4452),
        lilyPadVein = Color(0xFF477888),
        leafTints = listOf(Color(0xFF58768C), Color(0xFF8AA4BC), Color(0xFF466978)),
        currentTint = Color(0x66C7E8FA),
        glowPlantCore = Color(0xFFBAEBF5),
        moteColor = Color(0xFFE6F3FF)
    )
}

fun seedPaletteFor(color: SeedColor): SeedVisualPalette = when (color) {
    SeedColor.WARM_GOLD -> SeedVisualPalette(
        core = Color(0xFFFFF4CC),
        halo = Color(0xFFF5C973),
        petalOuter = Color(0xFFE8B464),
        petalInner = Color(0xFFFFE5A8)
    )

    SeedColor.SOFT_PINK -> SeedVisualPalette(
        core = Color(0xFFFFEEF3),
        halo = Color(0xFFF2A4BC),
        petalOuter = Color(0xFFDF8CA8),
        petalInner = Color(0xFFFBD2DF)
    )

    SeedColor.PALE_CYAN -> SeedVisualPalette(
        core = Color(0xFFE8FFFF),
        halo = Color(0xFF8BE2DF),
        petalOuter = Color(0xFF6BC7C9),
        petalInner = Color(0xFFC2F5F4)
    )

    SeedColor.MUTED_LAVENDER -> SeedVisualPalette(
        core = Color(0xFFF6F0FF),
        halo = Color(0xFFC2A8EB),
        petalOuter = Color(0xFFA68BD4),
        petalInner = Color(0xFFE0D1F7)
    )
}
