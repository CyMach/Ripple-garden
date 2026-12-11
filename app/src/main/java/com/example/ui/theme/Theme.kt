package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.GameWorld

private val RippleGardenColorScheme = darkColorScheme(
    primary = PaleCyanGlow,
    onPrimary = Color(0xFF0A242B),
    primaryContainer = Color(0xFF19424D),
    onPrimaryContainer = Color(0xFFD6F7F5),
    secondary = SoftLotusPink,
    onSecondary = Color(0xFF331520),
    secondaryContainer = Color(0xFF432837),
    onSecondaryContainer = Color(0xFFFCE4EC),
    tertiary = WarmGoldAccent,
    onTertiary = Color(0xFF2F2108),
    background = DeepPondSurface,
    onBackground = SoftMistText,
    surface = Color(0xFF0F232F),
    onSurface = SoftMistText,
    surfaceVariant = Color(0xFF183444),
    onSurfaceVariant = MutedMistText,
    outline = PondCardBorder,
    outlineVariant = Color(0x22CBEBF0)
)

private val RocketToyboxColorScheme = darkColorScheme(
    primary = Color(0xFF38E4FF),
    onPrimary = Color(0xFF07213B),
    primaryContainer = Color(0xFF144B82),
    onPrimaryContainer = Color(0xFFDDF8FF),
    secondary = Color(0xFFFF6B3D),
    onSecondary = Color(0xFF2B0B03),
    secondaryContainer = Color(0xFF5A2516),
    onSecondaryContainer = Color(0xFFFFE5DB),
    tertiary = Color(0xFFFFD43B),
    onTertiary = Color(0xFF241B00),
    background = Color(0xFF0A2850),
    onBackground = Color(0xFFF8FCFF),
    surface = Color(0xFF0F2A4F),
    onSurface = Color(0xFFF8FCFF),
    surfaceVariant = Color(0xFF163D70),
    onSurfaceVariant = Color(0xC8BEE3FF),
    outline = Color(0x664BE8FF),
    outlineVariant = Color(0x334BE8FF)
)

private val RetroDaveColorScheme = darkColorScheme(
    primary = Color(0xFF00F0FF),
    onPrimary = Color(0xFF051822),
    primaryContainer = Color(0xFF1B2B54),
    onPrimaryContainer = Color(0xFFD4FCFF),
    secondary = Color(0xFFFF4242),
    onSecondary = Color(0xFF260505),
    secondaryContainer = Color(0xFF521818),
    onSecondaryContainer = Color(0xFFFFD9D9),
    tertiary = Color(0xFFFFCC00),
    onTertiary = Color(0xFF211600),
    background = Color(0xFF0D1024),
    onBackground = Color(0xFFFFFBF0),
    surface = Color(0xFF131932),
    onSurface = Color(0xFFFFFBF0),
    surfaceVariant = Color(0xFF1E2547),
    onSurfaceVariant = Color(0xC8BAC8F0),
    outline = Color(0x78FFCC00),
    outlineVariant = Color(0x38FFCC00)
)

private val ShadowKnightColorScheme = darkColorScheme(
    primary = Color(0xFF38D9FF),
    onPrimary = Color(0xFF061A24),
    primaryContainer = Color(0xFF182A42),
    onPrimaryContainer = Color(0xFFD6F7FF),
    secondary = Color(0xFFFFD600),
    onSecondary = Color(0xFF1A1400),
    secondaryContainer = Color(0xFF3B320B),
    onSecondaryContainer = Color(0xFFFFF3B8),
    tertiary = Color(0xFFFFD600),
    onTertiary = Color(0xFF141000),
    background = Color(0xFF090D17),
    onBackground = Color(0xFFF3F7FC),
    surface = Color(0xFF101623),
    onSurface = Color(0xFFF3F7FC),
    surfaceVariant = Color(0xFF1B2438),
    onSurfaceVariant = Color(0xBFA9B9D1),
    outline = Color(0x66FFD600),
    outlineVariant = Color(0x30FFD600)
)

private val SpacePinballColorScheme = darkColorScheme(
    primary = Color(0xFF00F5FF),
    onPrimary = Color(0xFF061A26),
    primaryContainer = Color(0xFF1D1A52),
    onPrimaryContainer = Color(0xFFD4FEFF),
    secondary = Color(0xFFFF36A3),
    onSecondary = Color(0xFF2E041A),
    secondaryContainer = Color(0xFF4F133A),
    onSecondaryContainer = Color(0xFFFFD6EE),
    tertiary = Color(0xFFFFE64D),
    onTertiary = Color(0xFF211B00),
    background = Color(0xFF0B0722),
    onBackground = Color(0xFFF6F7FF),
    surface = Color(0xFF141136),
    onSurface = Color(0xFFF6F7FF),
    surfaceVariant = Color(0xFF201A52),
    onSurfaceVariant = Color(0xC2B8BFE8),
    outline = Color(0x6600F5FF),
    outlineVariant = Color(0x3300F5FF)
)

private fun shapesForWorld(world: GameWorld): Shapes = when (world) {
    GameWorld.CLASSIC_GARDEN -> Shapes(
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(36.dp)
    )
    GameWorld.ROCKET_TOYBOX -> Shapes(
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(22.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(36.dp)
    )
    GameWorld.RETRO_DAVE -> Shapes(
        small = RoundedCornerShape(6.dp),
        medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp)
    )
    GameWorld.SHADOW_KNIGHT -> Shapes(
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(22.dp)
    )
    GameWorld.SPACE_PINBALL -> Shapes(
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(26.dp)
    )
}

@Composable
fun RippleGardenTheme(
    gameWorld: GameWorld = GameWorld.CLASSIC_GARDEN,
    content: @Composable () -> Unit
) {
    val worldStyle = remember(gameWorld) { worldStyleFor(gameWorld) }
    val colorScheme = remember(gameWorld) {
        when (gameWorld) {
            GameWorld.CLASSIC_GARDEN -> RippleGardenColorScheme
            GameWorld.ROCKET_TOYBOX -> RocketToyboxColorScheme
            GameWorld.RETRO_DAVE -> RetroDaveColorScheme
            GameWorld.SHADOW_KNIGHT -> ShadowKnightColorScheme
            GameWorld.SPACE_PINBALL -> SpacePinballColorScheme
        }
    }
    val typography = remember(gameWorld) { typographyForWorld(gameWorld) }
    val shapes = remember(gameWorld) { shapesForWorld(gameWorld) }

    CompositionLocalProvider(LocalWorldStyle provides worldStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
