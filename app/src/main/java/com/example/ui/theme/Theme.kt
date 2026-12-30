package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = PrimaryViolet,
    onPrimary = TextPrimary,
    primaryContainer = BgGradientTop,
    onPrimaryContainer = AccentLavender,
    secondary = PrimaryBlue,
    onSecondary = TextPrimary,
    secondaryContainer = SurfaceCardElevated,
    onSecondaryContainer = AccentCyan,
    tertiary = AccentCyan,
    onTertiary = BgGradientBottom,
    background = BgGradientBottom,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCardElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderStroke,
    outlineVariant = BorderStrokeStrong,
    error = StatusDanger,
    onError = TextPrimary,
    errorContainer = StatusDangerBg,
    onErrorContainer = StatusDanger
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object StudioBrushes {
    val backgroundGradient = Brush.verticalGradient(
        colors = listOf(BgGradientTop, BgGradientMid, BgGradientBottom)
    )

    val primaryGradient = Brush.horizontalGradient(
        colors = listOf(PrimaryViolet, PrimaryBlue)
    )

    val primaryDiagonalGradient = Brush.linearGradient(
        colors = listOf(PrimaryViolet, PrimaryBlue)
    )

    val cardShimmerGradient = Brush.horizontalGradient(
        colors = listOf(SurfaceCard, SurfaceCardElevated, SurfaceCard)
    )
}

@Composable
fun SocialPostMakerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
