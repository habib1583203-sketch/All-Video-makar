package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
import com.example.data.model.AccentColorOption
import com.example.data.model.ThemeMode

@Immutable
data class StudioPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val divider: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val statusOk: Color,
    val statusRisky: Color,
    val statusDanger: Color
)

fun resolveAccentColor(accent: AccentColorOption, isDark: Boolean): Color = when (accent) {
    AccentColorOption.ORANGE -> if (isDark) AccentOrangeDark else AccentOrangeLight
    AccentColorOption.BLUE -> if (isDark) AccentBlueDark else AccentBlueLight
    AccentColorOption.GREEN -> if (isDark) AccentGreenDark else AccentGreenLight
    AccentColorOption.ROSE -> if (isDark) AccentRoseDark else AccentRoseLight
}

fun resolveStudioPalette(
    isDark: Boolean,
    accentColor: AccentColorOption
): StudioPalette {
    val accent = resolveAccentColor(accentColor, isDark)
    return if (isDark) {
        StudioPalette(
            isDark = true,
            bg = DarkBg,
            surface = DarkSurface,
            divider = DarkDivider,
            accent = accent,
            textPrimary = DarkTextPrimary,
            textSecondary = DarkTextSecondary,
            textMuted = DarkTextMuted,
            statusOk = DarkStatusOk,
            statusRisky = DarkStatusRisky,
            statusDanger = DarkStatusDanger
        )
    } else {
        StudioPalette(
            isDark = false,
            bg = LightBg,
            surface = LightSurface,
            divider = LightDivider,
            accent = accent,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            textMuted = LightTextMuted,
            statusOk = LightStatusOk,
            statusRisky = LightStatusRisky,
            statusDanger = LightStatusDanger
        )
    }
}

val LocalStudioPalette = staticCompositionLocalOf {
    resolveStudioPalette(isDark = true, accentColor = AccentColorOption.ORANGE)
}

val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun isResolvedDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun SocialPostMakerTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentColor: AccentColorOption = AccentColorOption.ORANGE,
    content: @Composable () -> Unit
) {
    val isDark = isResolvedDarkTheme(themeMode)
    val palette = resolveStudioPalette(isDark = isDark, accentColor = accentColor)
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            primaryContainer = palette.surface,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.textSecondary,
            onSecondary = palette.bg,
            secondaryContainer = palette.surface,
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.accent,
            onTertiary = Color.White,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
            outlineVariant = palette.divider,
            error = palette.statusDanger,
            onError = Color.White,
            errorContainer = palette.surface,
            onErrorContainer = palette.statusDanger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            primaryContainer = palette.surface,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.textSecondary,
            onSecondary = palette.bg,
            secondaryContainer = palette.surface,
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.accent,
            onTertiary = Color.White,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
            outlineVariant = palette.divider,
            error = palette.statusDanger,
            onError = Color.White,
            errorContainer = palette.surface,
            onErrorContainer = palette.statusDanger
        )
    }

    CompositionLocalProvider(LocalStudioPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StudioTypography,
            shapes = StudioShapes,
            content = content
        )
    }
}
