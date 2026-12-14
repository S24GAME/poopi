package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LifeOsAccents(
    val glassSurface: Color = ObsidianGlass,
    val glassBorder: Color = ObsidianBorder,
    val cyan: Color = ElectricCyan,
    val amber: Color = SolarAmber,
    val emerald: Color = EmeraldGrowth,
    val indigo: Color = IndigoMind,
    val coral: Color = CoralFitness,
    val sky: Color = SkyCareer,
    val violet: Color = VioletDeen,
    val rose: Color = RoseSos,
    val isDark: Boolean = true
)

val LocalLifeOsAccents = staticCompositionLocalOf { LifeOsAccents() }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = SolarAmber,
    onSecondary = ObsidianBg,
    secondaryContainer = SolarAmberContainer,
    onSecondaryContainer = SolarAmber,
    tertiary = IndigoMind,
    onTertiary = ObsidianBg,
    tertiaryContainer = IndigoMindContainer,
    onTertiaryContainer = IndigoMind,
    background = ObsidianBg,
    onBackground = MistText,
    surface = ObsidianSurface,
    onSurface = MistText,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = SlateText,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1E263B),
    error = RoseSos,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF115E59),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF92400E),
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E7FF),
    onTertiaryContainer = Color(0xFF3730A3),
    background = LightBg,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightMuted,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceHigh,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun UpgradingSelfTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val accents = if (darkTheme) {
        LifeOsAccents()
    } else {
        LifeOsAccents(
            glassSurface = Color(0xE6FFFFFF),
            glassBorder = Color(0xFFCBD5E1),
            cyan = LightPrimary,
            amber = LightSecondary,
            emerald = Color(0xFF059669),
            indigo = LightTertiary,
            coral = Color(0xFFE11D48),
            sky = Color(0xFF0284C7),
            violet = Color(0xFF7C3AED),
            rose = Color(0xFFDC2626),
            isDark = false
        )
    }
    CompositionLocalProvider(LocalLifeOsAccents provides accents) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
