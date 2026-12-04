package com.textidy.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.textidy.app.data.ThemeMode

private val LocalTextidyColors = staticCompositionLocalOf { textidyColors(LightScheme, dark = false) }

/** True when times should be shown on the 24-hour clock (the user's choice, or the phone's). */
val LocalHour24 = staticCompositionLocalOf { false }

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun TextidyTheme(
    theme: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    pureBlack: Boolean = false,
    textScale: Float = 1f,
    hour24: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = theme.isDark()
    val context = LocalContext.current
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            // Keep the calm, untinted look even with wallpaper colours.
            (if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context))
                .copy(surfaceTint = Color.Transparent)
        dark -> DarkScheme
        else -> LightScheme
    }
    val scheme = if (dark && pureBlack) base.pureBlack() else base
    val extended = remember(scheme, dark) { textidyColors(scheme, dark) }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalTextidyColors provides extended,
        LocalHour24 provides hour24,
        LocalDensity provides Density(density.density, density.fontScale * textScale),
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = TextidyTypography,
            shapes = TextidyShapes,
            content = content,
        )
    }
}

/** Design tokens that Material 3 has no slot for. */
object TextidyTheme {
    val colors: TextidyColors
        @Composable @ReadOnlyComposable
        get() = LocalTextidyColors.current
}

/** Black page and near-black cards, for OLED screens. Accent colours are kept. */
private fun androidx.compose.material3.ColorScheme.pureBlack() = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0C0C0C),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceContainerHighest = Color(0xFF222222),
    surfaceDim = Color.Black,
    surfaceBright = Color(0xFF222222),
)
