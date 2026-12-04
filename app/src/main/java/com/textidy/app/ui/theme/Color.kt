package com.textidy.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * Textidy colour tokens. See DESIGN.md for how each one is meant to be used.
 *
 * One confident accent (a clear sky blue) on calm graphite neutrals. Surfaces are told apart by
 * tone (surfaceContainer*), not by shadows. Elevation tint is switched off so neutrals stay
 * neutral. Text on every accent pair meets WCAG AA (4.5:1).
 */

// ---- Brand ----------------------------------------------------------------------------------
object Brand {
    /** Light-theme accent: buttons, selected tabs, your bubbles. 4.7:1 with white text. */
    val Sky = Color(0xFF1474D0)
    /** Lighter step: start of the icon and hero gradient. */
    val SkyBright = Color(0xFF2B93EC)
    /** Deeper step: end of the gradient. */
    val SkyDeep = Color(0xFF0F5BAE)
    /** Dark-theme accent: a soft pastel sky that stays calm on near-black. */
    val SkySoft = Color(0xFF8DC5FF)
}

// ---- Light ----------------------------------------------------------------------------------
internal val LightScheme: ColorScheme = lightColorScheme(
    primary = Brand.Sky,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFC),
    onPrimaryContainer = Color(0xFF0A2A4D),
    inversePrimary = Brand.SkySoft,
    secondary = Color(0xFF4E5D70),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3ECF6),
    onSecondaryContainer = Color(0xFF13212F),
    tertiary = Color(0xFF4F55C8),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE3E2FF),
    onTertiaryContainer = Color(0xFF14105E),
    error = Color(0xFFC4302B),
    onError = Color.White,
    errorContainer = Color(0xFFFFE1DD),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBFCFD),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFBFCFD),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE2E6EC),
    onSurfaceVariant = Color(0xFF5B6471),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF242A33),
    inverseOnSurface = Color(0xFFEFF2F6),
    outline = Color(0xFF8B94A1),
    outlineVariant = Color(0xFFDDE2E8),
    scrim = Color.Black,
    surfaceBright = Color(0xFFFBFCFD),
    surfaceDim = Color(0xFFDBE0E7),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F5F8),
    surfaceContainer = Color(0xFFEEF1F5),
    surfaceContainerHigh = Color(0xFFE8EBF0),
    surfaceContainerHighest = Color(0xFFE2E6EC),
)

// ---- Dark -----------------------------------------------------------------------------------
internal val DarkScheme: ColorScheme = darkColorScheme(
    primary = Brand.SkySoft,
    onPrimary = Color(0xFF00315C),
    primaryContainer = Color(0xFF104A84),
    onPrimaryContainer = Color(0xFFD6E9FF),
    inversePrimary = Brand.Sky,
    secondary = Color(0xFFB9C6D6),
    onSecondary = Color(0xFF223040),
    secondaryContainer = Color(0xFF26303C),
    onSecondaryContainer = Color(0xFFD8E3F0),
    tertiary = Color(0xFFB9B8FF),
    onTertiary = Color(0xFF21197A),
    tertiaryContainer = Color(0xFF2E2C6B),
    onTertiaryContainer = Color(0xFFE3E2FF),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF5C0D07),
    errorContainer = Color(0xFF5A1A16),
    onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF0E1013),
    onBackground = Color(0xFFE6E9EE),
    surface = Color(0xFF0E1013),
    onSurface = Color(0xFFE6E9EE),
    surfaceVariant = Color(0xFF272B32),
    onSurfaceVariant = Color(0xFFA3ABB6),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFFE6E9EE),
    inverseOnSurface = Color(0xFF1B1E23),
    outline = Color(0xFF6E7682),
    outlineVariant = Color(0xFF2C3138),
    scrim = Color.Black,
    surfaceBright = Color(0xFF2C3036),
    surfaceDim = Color(0xFF0E1013),
    surfaceContainerLowest = Color(0xFF090A0C),
    surfaceContainerLow = Color(0xFF16191D),
    surfaceContainer = Color(0xFF1A1D22),
    surfaceContainerHigh = Color(0xFF20242A),
    surfaceContainerHighest = Color(0xFF272B32),
)

/**
 * Colours Material 3 has no slot for. Read them with `TextidyTheme.colors`.
 * Most are derived from the active [ColorScheme] so wallpaper colours (dynamic colour) still work.
 */
@Immutable
data class TextidyColors(
    val isDark: Boolean,
    val bubbleOutgoing: Color,
    val onBubbleOutgoing: Color,
    val bubbleIncoming: Color,
    val onBubbleIncoming: Color,
    /** Starred messages. */
    val star: Color,
    val success: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    /** Hairline separators inside grouped cards. */
    val hairline: Color,
    /** Hero surfaces (onboarding, About). Always paired with white content. */
    val brandGradient: List<Color>,
    /** (background, content) pairs for letter avatars. */
    val avatars: List<Pair<Color, Color>>,
)

private val LightAvatars = listOf(
    Color(0xFFD5F2EC) to Color(0xFF0B6157), // teal
    Color(0xFFDCE8FF) to Color(0xFF1F4FB8), // blue
    Color(0xFFE9E1FF) to Color(0xFF5A35B5), // violet
    Color(0xFFFFDFE8) to Color(0xFFA3204F), // rose
    Color(0xFFFFE4D1) to Color(0xFFA44A0A), // orange
    Color(0xFFDDF3DD) to Color(0xFF2B6A2B), // green
    Color(0xFFD6EFF7) to Color(0xFF0D5E78), // cyan
    Color(0xFFFCEBC4) to Color(0xFF7A5300), // amber
)

private val DarkAvatars = listOf(
    Color(0xFF12403A) to Color(0xFF8FE5D7),
    Color(0xFF1B2D52) to Color(0xFFA9C4FF),
    Color(0xFF2C2152) to Color(0xFFCBB8FF),
    Color(0xFF4A1A2C) to Color(0xFFFFB1C8),
    Color(0xFF4A2611) to Color(0xFFFFBE8F),
    Color(0xFF1B3A1D) to Color(0xFFA6DFA6),
    Color(0xFF11394A) to Color(0xFF9ADCF2),
    Color(0xFF43320C) to Color(0xFFF5D27D),
)

internal fun textidyColors(scheme: ColorScheme, dark: Boolean) = TextidyColors(
    isDark = dark,
    bubbleOutgoing = if (dark) scheme.primaryContainer else scheme.primary,
    onBubbleOutgoing = if (dark) scheme.onPrimaryContainer else scheme.onPrimary,
    bubbleIncoming = scheme.surfaceContainerHigh,
    onBubbleIncoming = scheme.onSurface,
    star = if (dark) Color(0xFFFFC94D) else Color(0xFFE2A100),
    success = if (dark) Color(0xFF5FD39A) else Color(0xFF1E8E5A),
    warning = if (dark) Color(0xFFFFB95C) else Color(0xFFB86E00),
    warningContainer = if (dark) Color(0xFF3A2A10) else Color(0xFFFFF1DB),
    onWarningContainer = if (dark) Color(0xFFFFDDB0) else Color(0xFF3D2400),
    hairline = scheme.outlineVariant.copy(alpha = if (dark) 0.7f else 0.9f),
    brandGradient = listOf(Brand.SkyBright, Brand.Sky, Brand.SkyDeep),
    avatars = if (dark) DarkAvatars else LightAvatars,
)
