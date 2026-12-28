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

@Immutable
data class SupportSemanticColors(
    val noteSurface: Color,
    val noteInk: Color,
    val frostSurface: Color,
    val frostInk: Color,
    val successSurface: Color,
    val successInk: Color,
    val dangerSurface: Color,
    val dangerInk: Color,
    val selectedSurface: Color,
    val selectedInk: Color,
    val mutedInk: Color,
    val divider: Color,
    val surfaceAlt: Color,
    val isDark: Boolean,
)

private val LightSemanticColors = SupportSemanticColors(
    noteSurface = LightNoteSurface,
    noteInk = LightNoteInk,
    frostSurface = LightFrostSurface,
    frostInk = LightFrostInk,
    successSurface = LightSuccessSurface,
    successInk = LightSuccessInk,
    dangerSurface = LightErrorSurface,
    dangerInk = LightErrorInk,
    selectedSurface = LightSelected,
    selectedInk = LightOnSelected,
    mutedInk = LightMuted,
    divider = LightDivider,
    surfaceAlt = LightSurfaceAlt,
    isDark = false,
)

private val DarkSemanticColors = SupportSemanticColors(
    noteSurface = DarkNoteSurface,
    noteInk = DarkNoteInk,
    frostSurface = DarkFrostSurface,
    frostInk = DarkFrostInk,
    successSurface = DarkSuccessSurface,
    successInk = DarkSuccessInk,
    dangerSurface = DarkErrorSurface,
    dangerInk = DarkErrorInk,
    selectedSurface = DarkSelected,
    selectedInk = DarkOnSelected,
    mutedInk = DarkMuted,
    divider = DarkDivider,
    surfaceAlt = DarkSurfaceAlt,
    isDark = true,
)

val LocalSupportColors = staticCompositionLocalOf { LightSemanticColors }

private val PolyfrostLightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightSelected,
    onPrimaryContainer = LightOnSelected,
    secondary = LightMuted,
    onSecondary = LightOnPrimary,
    secondaryContainer = LightSurfaceAlt,
    onSecondaryContainer = LightInk,
    tertiary = LightFrostInk,
    onTertiary = LightOnPrimary,
    tertiaryContainer = LightFrostSurface,
    onTertiaryContainer = LightFrostInk,
    background = LightWindow,
    onBackground = LightInk,
    surface = LightWindow,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceAlt,
    onSurfaceVariant = LightMuted,
    surfaceContainerLowest = LightWindow,
    surfaceContainerLow = LightSurfaceAlt,
    surfaceContainer = LightSurfaceAlt,
    surfaceContainerHigh = Color(0xFFE5ECF4),
    surfaceContainerHighest = LightDivider,
    outline = LightOutline,
    outlineVariant = LightDivider,
    error = LightErrorInk,
    onError = LightOnPrimary,
    errorContainer = LightErrorSurface,
    onErrorContainer = LightErrorInk,
)

private val PolyfrostDarkScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkSelected,
    onPrimaryContainer = DarkOnSelected,
    secondary = DarkMuted,
    onSecondary = DarkWindow,
    secondaryContainer = DarkSurfaceAlt,
    onSecondaryContainer = DarkInk,
    tertiary = DarkFrostInk,
    onTertiary = DarkWindow,
    tertiaryContainer = DarkFrostSurface,
    onTertiaryContainer = DarkFrostInk,
    background = DarkWindow,
    onBackground = DarkInk,
    surface = DarkWindow,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceAlt,
    onSurfaceVariant = DarkMuted,
    surfaceContainerLowest = Color(0xFF0C141B),
    surfaceContainerLow = Color(0xFF15202B),
    surfaceContainer = DarkSurfaceAlt,
    surfaceContainerHigh = Color(0xFF233140),
    surfaceContainerHighest = DarkDivider,
    outline = DarkOutline,
    outlineVariant = DarkDivider,
    error = DarkErrorInk,
    onError = DarkWindow,
    errorContainer = DarkErrorSurface,
    onErrorContainer = DarkErrorInk,
)

val PolyfrostShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class AppearanceMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

@Composable
fun PolyfrostSupportTheme(
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (appearanceMode) {
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }
    val scheme = if (darkTheme) PolyfrostDarkScheme else PolyfrostLightScheme
    val semantics = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSupportColors provides semantics) {
        MaterialTheme(
            colorScheme = scheme,
            typography = PolyfrostTypography,
            shapes = PolyfrostShapes,
            content = content,
        )
    }
}

object SupportTheme {
    val colors: SupportSemanticColors
        @Composable
        get() = LocalSupportColors.current
}
