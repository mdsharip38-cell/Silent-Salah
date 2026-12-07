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

private val DarkColorScheme = darkColorScheme(
    primary = MintAccent,
    onPrimary = EmeraldDeep,
    primaryContainer = EmeraldDarkCard,
    onPrimaryContainer = EmeraldLightTint,
    secondary = GoldLuminous,
    onSecondary = Color(0xFF2B1D04),
    secondaryContainer = GoldDarkContainer,
    onSecondaryContainer = GoldSoftContainer,
    tertiary = EmeraldBright,
    onTertiary = Color.White,
    background = EmeraldDarkSurface,
    onBackground = InkLight,
    surface = EmeraldDarkContainer,
    onSurface = InkLight,
    surfaceVariant = EmeraldDarkCard,
    onSurfaceVariant = InkLightMuted,
    outline = Color(0xFF2D4A3F),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldLightTint,
    onPrimaryContainer = EmeraldDeep,
    secondary = GoldWarm,
    onSecondary = Color.White,
    secondaryContainer = GoldSoftContainer,
    onSecondaryContainer = Color(0xFF3E2900),
    tertiary = EmeraldBright,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = InkDark,
    surface = IvorySurface,
    onSurface = InkDark,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = Color(0xFFC5C9C2),
    error = AlertRed,
    onError = Color.White
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun NirobNamazTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
