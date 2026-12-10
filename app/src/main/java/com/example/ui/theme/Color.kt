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

    PondTheme.SAKURA_SPRING -> PondVisualPalette(
        waterTop = Color(0xFF28555C),
        waterMid = Color(0xFF1C3F4A),
        waterDeep = Color(0xFF122833),
        atmosphericGlow = Color(0x42F9C4D6),
        causticHighlight = Color(0x20FCE4EC),
        rippleColor = Color(0xFFFADCE7),
        stoneDark = Color(0xFF3F464F),
        stoneMid = Color(0xFF606872),
        stoneHighlight = Color(0xFF99A1AA),
        lilyPadBase = Color(0xFF467D6A),
        lilyPadVein = Color(0xFF79B39B),
        leafTints = listOf(Color(0xFFF6C2D4), Color(0xFFFBE0EA), Color(0xFFE59BB6)),
        currentTint = Color(0x6AFAD2E1),
        glowPlantCore = Color(0xFFFFDCE8),
        moteColor = Color(0xFFFFD6E5)
    )

    PondTheme.AUTUMN_MAPLE -> PondVisualPalette(
        waterTop = Color(0xFF3C3536),
        waterMid = Color(0xFF28262E),
        waterDeep = Color(0xFF171620),
        atmosphericGlow = Color(0x44F4B06D),
        causticHighlight = Color(0x1FFDE0B6),
        rippleColor = Color(0xFFF6D7A8),
        stoneDark = Color(0xFF3A302C),
        stoneMid = Color(0xFF5C4B43),
        stoneHighlight = Color(0xFF917A6D),
        lilyPadBase = Color(0xFF5C583B),
        lilyPadVein = Color(0xFF8E8255),
        leafTints = listOf(Color(0xFFD96E4B), Color(0xFFE8A452), Color(0xFFB5493E)),
        currentTint = Color(0x6AF3CA8F),
        glowPlantCore = Color(0xFFFFD48C),
        moteColor = Color(0xFFFFD99B)
    )

    PondTheme.WINTER_LANTERNS -> PondVisualPalette(
        waterTop = Color(0xFF192B3F),
        waterMid = Color(0xFF101E2F),
        waterDeep = Color(0xFF08111E),
        atmosphericGlow = Color(0x3AF7CA82),
        causticHighlight = Color(0x20DCEFF8),
        rippleColor = Color(0xFFDFF3FC),
        stoneDark = Color(0xFF283444),
        stoneMid = Color(0xFF43556B),
        stoneHighlight = Color(0xFF869EB5),
        lilyPadBase = Color(0xFF294A57),
        lilyPadVein = Color(0xFF5E8999),
        leafTints = listOf(Color(0xFFA7C6D8), Color(0xFFD6E8F2), Color(0xFF7B9EB5)),
        currentTint = Color(0x6CD3EEFA),
        glowPlantCore = Color(0xFFFFDE9E),
        moteColor = Color(0xFFF0F8FF)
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
