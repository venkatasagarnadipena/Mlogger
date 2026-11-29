package com.example.mlogger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

private val DarkColorScheme = darkColorScheme(
    primary = AccentCyan,
    onPrimary = DeepBlack,
    primaryContainer = AccentCyanSurface,
    onPrimaryContainer = AccentCyan,
    secondary = AccentOrange,
    onSecondary = DeepBlack,
    secondaryContainer = AccentOrangeSurface,
    onSecondaryContainer = AccentOrange,
    tertiary = AccentPink,
    onTertiary = DeepBlack,
    background = DarkBackground,
    onBackground = TextWhite,
    surface = CardBackground,
    onSurface = TextWhite,
    surfaceVariant = CardBackgroundHighlight,
    onSurfaceVariant = TextSecondary,
    outline = CardBorder
)

@Composable
fun MLoggerTheme(
    content: @Composable () -> Unit
) {
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density * 1.05f,
            fontScale = currentDensity.fontScale * 1.05f
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = DarkColorScheme,
            typography = Typography,
            content = content
        )
    }
}
