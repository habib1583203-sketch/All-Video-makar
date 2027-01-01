package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

// Dark Flat Base Palette (approved default)
val DarkBg = Color(0xFF111214)
val DarkSurface = Color(0xFF181A1E)
val DarkDivider = Color(0xFF262930)
val DarkTextPrimary = Color(0xFFF4F5F7)
val DarkTextSecondary = Color(0xFFB6BDC8)
val DarkTextMuted = Color(0xFF8E96A4)
val DarkStatusOk = Color(0xFF22C55E)
val DarkStatusRisky = Color(0xFFF59E0B)
val DarkStatusDanger = Color(0xFFEF4444)

// Light Flat Base Palette (high contrast, zero neon)
val LightBg = Color(0xFFF7F8FA)
val LightSurface = Color(0xFFFFFFFF)
val LightDivider = Color(0xFFDDE1E7)
val LightTextPrimary = Color(0xFF111214)
val LightTextSecondary = Color(0xFF4A5260)
val LightTextMuted = Color(0xFF5C6573)
val LightStatusOk = Color(0xFF15803D)
val LightStatusRisky = Color(0xFFB45309)
val LightStatusDanger = Color(0xFFDC2626)

// Accent Swatches (chosen for crisp contrast on white text buttons and dark/light surfaces)
val AccentOrangeDark = Color(0xFFFF5A36)
val AccentOrangeLight = Color(0xFFD94420)
val AccentBlueDark = Color(0xFF3B82F6)
val AccentBlueLight = Color(0xFF2563EB)
val AccentGreenDark = Color(0xFF16A34A)
val AccentGreenLight = Color(0xFF15803D)
val AccentRoseDark = Color(0xFFE11D48)
val AccentRoseLight = Color(0xFFBE123C)

// Platform Brand Accent Colors
val TikTokAccent = Color(0xFF25F4EE)
val TikTokSecondary = Color(0xFFFE2C55)
val YouTubeAccent = Color(0xFFFF4D4D)
val InstagramStart = Color(0xFFF58529)
val InstagramMid = Color(0xFFDD2A7B)
val InstagramEnd = Color(0xFF8134AF)
val FacebookAccent = Color(0xFF3B82F6)
val WhatsAppAccent = Color(0xFF25D366)

// Theme-aware Semantic Status Colors
val StatusOk: Color
    @Composable @ReadOnlyComposable get() = LocalStudioPalette.current.statusOk

val StatusRisky: Color
    @Composable @ReadOnlyComposable get() = LocalStudioPalette.current.statusRisky

val StatusDanger: Color
    @Composable @ReadOnlyComposable get() = LocalStudioPalette.current.statusDanger

// Theme-aware Studio Flat Palette
val PlatformBg: Color
    @Composable @ReadOnlyComposable get() = LocalStudioPalette.current.bg

val PlatformSurface: Color
    @Composable @ReadOnlyComposable get() = LocalStudioPalette.current.surface

val PlatformDivider: Color
    @Composable @ReadOnlyComposable get() = LocalStudioPalette.current.divider

val PlatformAccent: Color
    @Composable @ReadOnlyComposable get() = LocalStudioPalette.current.accent

val PlatformTextPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalStudioPalette.current.textPrimary

val PlatformTextSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalStudioPalette.current.textSecondary

val PlatformTextMuted: Color
    @Composable @ReadOnlyComposable get() = LocalStudioPalette.current.textMuted
