package io.github.devsahinur.keyboard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * App colours from the Figma "Color" variables (Light / Dark modes).
 * Brand green and red come from the Bangladesh flag: #006A4E and #F42A41.
 * To rebrand, change these values and app_name in strings.xml.
 */
@Immutable
data class TnColors(
    val bgCanvas: Color, val bgSurface: Color, val bgSurface2: Color, val bgSurface3: Color,
    val textPrimary: Color, val textSecondary: Color, val textTertiary: Color,
    val borderDefault: Color, val borderStrong: Color,
    val brandPrimary: Color, val brandPrimaryContainer: Color, val brandOnPrimaryContainer: Color,
    val brandSecondary: Color, val brandSecondaryContainer: Color, val brandOnSecondaryContainer: Color,
    val success: Color, val successContainer: Color, val warning: Color, val warningContainer: Color,
    val error: Color, val errorContainer: Color,
)

val LightTn = TnColors(
    Color(0xFFF6F6FA), Color(0xFFFFFFFF), Color(0xFFEEEEF4), Color(0xFFE5E5EE),
    Color(0xFF14141A), Color(0xFF565668), Color(0xFF747487),
    Color(0xFFE5E5EE), Color(0xFFC2C2CF),
    Color(0xFF006A4E), Color(0xFFE6F4EF), Color(0xFF004332),
    Color(0xFFD91A31), Color(0xFFFFECEE), Color(0xFF8A0E1F),
    Color(0xFF137A47), Color(0xFFD7F6E3), Color(0xFFE89B00), Color(0xFFFFF0CC),
    Color(0xFFB3261E), Color(0xFFFFE0DE),
)

val DarkTn = TnColors(
    Color(0xFF0D0D12), Color(0xFF14141A), Color(0xFF1B1B23), Color(0xFF23232D),
    Color(0xFFF6F6FA), Color(0xFFC2C2CF), Color(0xFF9A9AAB),
    Color(0xFF2E2E3A), Color(0xFF565668),
    Color(0xFF57B896), Color(0xFF002B20), Color(0xFFC2E5D7),
    Color(0xFFFF6B7B), Color(0xFF5A0814), Color(0xFFFFD0D5),
    Color(0xFF6FD69F), Color(0xFF0E3B25), Color(0xFFFFC94D), Color(0xFF4A3200),
    Color(0xFFFF8A85), Color(0xFF4D1214),
)

val LocalTn = staticCompositionLocalOf { LightTn }

@Composable
fun TypeNovaTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val tn = if (dark) DarkTn else LightTn
    val scheme = if (dark) darkColorScheme(
        primary = tn.brandPrimary, onPrimary = Color(0xFF14141A),
        primaryContainer = tn.brandPrimaryContainer, onPrimaryContainer = tn.brandOnPrimaryContainer,
        secondary = tn.brandSecondary, onSecondary = Color(0xFF14141A),
        secondaryContainer = tn.brandSecondaryContainer, onSecondaryContainer = tn.brandOnSecondaryContainer,
        background = tn.bgCanvas, onBackground = tn.textPrimary,
        surface = tn.bgSurface, onSurface = tn.textPrimary,
        surfaceVariant = tn.bgSurface2, onSurfaceVariant = tn.textSecondary,
        surfaceContainer = tn.bgSurface, surfaceContainerHigh = tn.bgSurface2, surfaceContainerHighest = tn.bgSurface3,
        surfaceContainerLow = tn.bgSurface, surfaceContainerLowest = tn.bgCanvas,
        outline = tn.borderStrong, outlineVariant = tn.borderDefault,
        error = tn.error, errorContainer = tn.errorContainer,
    ) else lightColorScheme(
        primary = tn.brandPrimary, onPrimary = Color.White,
        primaryContainer = tn.brandPrimaryContainer, onPrimaryContainer = tn.brandOnPrimaryContainer,
        secondary = tn.brandSecondary, onSecondary = Color.White,
        secondaryContainer = tn.brandSecondaryContainer, onSecondaryContainer = tn.brandOnSecondaryContainer,
        background = tn.bgCanvas, onBackground = tn.textPrimary,
        surface = tn.bgSurface, onSurface = tn.textPrimary,
        surfaceVariant = tn.bgSurface2, onSurfaceVariant = tn.textSecondary,
        surfaceContainer = tn.bgSurface, surfaceContainerHigh = tn.bgSurface2, surfaceContainerHighest = tn.bgSurface3,
        surfaceContainerLow = tn.bgSurface, surfaceContainerLowest = tn.bgCanvas,
        outline = tn.borderStrong, outlineVariant = tn.borderDefault,
        error = tn.error, errorContainer = tn.errorContainer,
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalTn provides tn) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
