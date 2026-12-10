package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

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

private val RippleGardenShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun RippleGardenTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RippleGardenColorScheme,
        typography = RippleGardenTypography,
        shapes = RippleGardenShapes,
        content = content
    )
}
