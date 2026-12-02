package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SevaFlowDarkColorScheme = darkColorScheme(
    primary = SevaEmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = SevaEmeraldContainer,
    onPrimaryContainer = SevaMintAccent,
    secondary = SevaSaffronOrange,
    onSecondary = Color.White,
    secondaryContainer = SevaSaffronContainer,
    onSecondaryContainer = Color(0xFFFFD8B0),
    tertiary = SevaMintAccent,
    onTertiary = Color(0xFF03281F),
    tertiaryContainer = Color(0xFF0D332B),
    onTertiaryContainer = SevaMintAccent,
    background = SevaObsidianBg,
    onBackground = SevaTextPrimary,
    surface = SevaCardSurface,
    onSurface = SevaTextPrimary,
    surfaceVariant = SevaInputSurface,
    onSurfaceVariant = SevaTextSecondary,
    outline = SevaHairlineBorder,
    outlineVariant = SevaHairlineBorder,
    error = SevaCrimsonHeart,
    onError = Color.White,
)

private val SevaFlowLightColorScheme = lightColorScheme(
    primary = SevaEmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0F0E8),
    onPrimaryContainer = Color(0xFF022B22),
    secondary = SevaSaffronOrange,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5CC),
    onSecondaryContainer = Color(0xFF472000),
    tertiary = SevaNavyHand,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD8E4F8),
    onTertiaryContainer = SevaNavyHand,
    background = LightPorcelainBg,
    onBackground = LightTextPrimary,
    surface = LightCardWhite,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceMuted,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorderSoft,
    outlineVariant = LightBorderSoft,
    error = SevaCrimsonHeart,
    onError = Color.White,
)

val HeartShieldShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun HeartShieldTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) SevaFlowDarkColorScheme else SevaFlowLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = HeartShieldTypography,
        shapes = HeartShieldShapes,
        content = content,
    )
}
