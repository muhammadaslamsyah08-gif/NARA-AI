package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NaraDarkColorScheme = darkColorScheme(
    primary = BrandIndigoDark,
    onPrimary = ObsidianCanvas,
    primaryContainer = Color(0xFF1E1B4B),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = MistSecondary,
    onSecondary = ObsidianCanvas,
    secondaryContainer = ObsidianSurfaceVariant,
    onSecondaryContainer = SnowPrimary,
    background = ObsidianCanvas,
    onBackground = SnowPrimary,
    surface = ObsidianCanvas,
    onSurface = SnowPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = MistSecondary,
    surfaceContainerLowest = Color(0xFF0C0D10),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = Color(0xFF1C1F26),
    surfaceContainerHigh = ObsidianSurfaceVariant,
    surfaceContainerHighest = Color(0xFF2B2F3A),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF262A34),
    error = ErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

private val NaraLightColorScheme = lightColorScheme(
    primary = BrandIndigoLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEF2FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = InkSecondary,
    onSecondary = Color.White,
    secondaryContainer = IvorySurfaceVariant,
    onSecondaryContainer = InkPrimary,
    background = IvoryCanvas,
    onBackground = InkPrimary,
    surface = IvoryCanvas,
    onSurface = InkPrimary,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = IvorySurface,
    surfaceContainer = Color(0xFFF3F1EC),
    surfaceContainerHigh = IvorySurfaceVariant,
    surfaceContainerHighest = Color(0xFFE5E2DA),
    outline = IvoryOutline,
    outlineVariant = Color(0xFFE6E2D9),
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF991B1B)
)

val NaraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NaraAiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NaraDarkColorScheme else NaraLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NaraTypography,
        shapes = NaraShapes,
        content = content
    )
}
