package dev.soul.support.ui.theme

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
    val outgoingBubble: Color,
    val incomingBubble: Color,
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
    outgoingBubble = LightSelected,
    incomingBubble = LightSurfaceAlt,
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
    outgoingBubble = DarkSelected,
    incomingBubble = DarkSurfaceAlt,
    isDark = true,
)

val LocalSupportColors = staticCompositionLocalOf { LightSemanticColors }
val LocalThemeConfig = staticCompositionLocalOf { CustomThemeConfig() }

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
    themeConfig: CustomThemeConfig = CustomThemeConfig(),
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeConfig.appearanceMode) {
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }

    val resolved = androidx.compose.runtime.remember(themeConfig, darkTheme) {
        val preset = findThemePreset(themeConfig.presetId)
        val baseBg = when {
            themeConfig.backgroundArgb != null -> argbLongToColor(themeConfig.backgroundArgb)
            darkTheme && themeConfig.amoledBlack -> Color(0xFF000000)
            darkTheme -> preset.darkBackground
            else -> preset.lightBackground
        }
        val baseSurface = when {
            themeConfig.surfaceAltArgb != null -> argbLongToColor(themeConfig.surfaceAltArgb)
            darkTheme && themeConfig.amoledBlack -> Color(0xFF14171D)
            darkTheme -> preset.darkSurface
            else -> preset.lightSurface
        }
        val primary = when {
            themeConfig.primaryArgb != null -> argbLongToColor(themeConfig.primaryArgb)
            darkTheme -> preset.darkPrimary
            else -> preset.lightPrimary
        }
        val onPrimary = readableOnColor(primary)
        val ink = if (darkTheme) DarkInk else LightInk
        val muted = if (darkTheme) {
            blendColors(baseBg, DarkMuted, 0.85f)
        } else {
            blendColors(baseBg, LightMuted, 0.88f)
        }
        val divider = if (darkTheme) {
            blendColors(baseSurface, Color.White, 0.12f)
        } else {
            blendColors(baseSurface, Color.Black, 0.10f)
        }
        val outline = if (darkTheme) {
            blendColors(baseSurface, Color.White, 0.24f)
        } else {
            blendColors(baseSurface, Color.Black, 0.20f)
        }
        val selectedSurface = if (darkTheme) {
            blendColors(baseBg, primary, 0.24f)
        } else {
            blendColors(baseBg, primary, 0.14f)
        }
        val selectedInk = if (darkTheme) {
            blendColors(primary, Color.White, 0.26f)
        } else {
            blendColors(primary, Color.Black, 0.22f)
        }

        val frostInk = when {
            themeConfig.frostArgb != null -> argbLongToColor(themeConfig.frostArgb)
            darkTheme -> preset.darkFrost
            else -> preset.lightFrost
        }
        val frostSurface = if (darkTheme) {
            blendColors(baseBg, frostInk, 0.22f)
        } else {
            blendColors(baseBg, frostInk, 0.14f)
        }

        val noteInk = when {
            themeConfig.noteArgb != null -> argbLongToColor(themeConfig.noteArgb)
            darkTheme -> DarkNoteInk
            else -> LightNoteInk
        }
        val noteSurface = if (darkTheme) {
            blendColors(baseBg, noteInk, 0.20f)
        } else {
            blendColors(baseBg, noteInk, 0.16f)
        }

        val outgoingBubble = themeConfig.outgoingBubbleArgb?.let(::argbLongToColor) ?: selectedSurface
        val incomingBubble = themeConfig.incomingBubbleArgb?.let(::argbLongToColor) ?: baseSurface

        val semantics = SupportSemanticColors(
            noteSurface = noteSurface,
            noteInk = noteInk,
            frostSurface = frostSurface,
            frostInk = frostInk,
            successSurface = if (darkTheme) DarkSuccessSurface else LightSuccessSurface,
            successInk = if (darkTheme) DarkSuccessInk else LightSuccessInk,
            dangerSurface = if (darkTheme) DarkErrorSurface else LightErrorSurface,
            dangerInk = if (darkTheme) DarkErrorInk else LightErrorInk,
            selectedSurface = selectedSurface,
            selectedInk = selectedInk,
            mutedInk = muted,
            divider = divider,
            surfaceAlt = baseSurface,
            outgoingBubble = outgoingBubble,
            incomingBubble = incomingBubble,
            isDark = darkTheme,
        )

        val containerHigh = if (darkTheme) blendColors(baseSurface, Color.White, 0.06f) else blendColors(baseSurface, Color.Black, 0.05f)
        val containerLowest = if (darkTheme) blendColors(baseBg, Color.Black, 0.35f) else baseBg

        val scheme = if (darkTheme) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = selectedSurface,
                onPrimaryContainer = selectedInk,
                secondary = muted,
                onSecondary = baseBg,
                secondaryContainer = baseSurface,
                onSecondaryContainer = ink,
                tertiary = frostInk,
                onTertiary = baseBg,
                tertiaryContainer = frostSurface,
                onTertiaryContainer = frostInk,
                background = baseBg,
                onBackground = ink,
                surface = baseBg,
                onSurface = ink,
                surfaceVariant = baseSurface,
                onSurfaceVariant = muted,
                surfaceContainerLowest = containerLowest,
                surfaceContainerLow = blendColors(baseBg, baseSurface, 0.65f),
                surfaceContainer = baseSurface,
                surfaceContainerHigh = containerHigh,
                surfaceContainerHighest = divider,
                outline = outline,
                outlineVariant = divider,
                error = DarkErrorInk,
                onError = baseBg,
                errorContainer = DarkErrorSurface,
                onErrorContainer = DarkErrorInk,
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = selectedSurface,
                onPrimaryContainer = selectedInk,
                secondary = muted,
                onSecondary = Color.White,
                secondaryContainer = baseSurface,
                onSecondaryContainer = ink,
                tertiary = frostInk,
                onTertiary = Color.White,
                tertiaryContainer = frostSurface,
                onTertiaryContainer = frostInk,
                background = baseBg,
                onBackground = ink,
                surface = baseBg,
                onSurface = ink,
                surfaceVariant = baseSurface,
                onSurfaceVariant = muted,
                surfaceContainerLowest = containerLowest,
                surfaceContainerLow = baseSurface,
                surfaceContainer = baseSurface,
                surfaceContainerHigh = containerHigh,
                surfaceContainerHighest = divider,
                outline = outline,
                outlineVariant = divider,
                error = LightErrorInk,
                onError = Color.White,
                errorContainer = LightErrorSurface,
                onErrorContainer = LightErrorInk,
            )
        }

        val scale = themeConfig.fontScale.coerceIn(0.85f, 1.25f)
        val scaledTypography = if (scale == 1.0f) {
            PolyfrostTypography
        } else {
            PolyfrostTypography.copy(
                displayLarge = PolyfrostTypography.displayLarge.copy(fontSize = PolyfrostTypography.displayLarge.fontSize * scale),
                displayMedium = PolyfrostTypography.displayMedium.copy(fontSize = PolyfrostTypography.displayMedium.fontSize * scale),
                headlineLarge = PolyfrostTypography.headlineLarge.copy(fontSize = PolyfrostTypography.headlineLarge.fontSize * scale),
                headlineMedium = PolyfrostTypography.headlineMedium.copy(fontSize = PolyfrostTypography.headlineMedium.fontSize * scale),
                titleLarge = PolyfrostTypography.titleLarge.copy(fontSize = PolyfrostTypography.titleLarge.fontSize * scale),
                titleMedium = PolyfrostTypography.titleMedium.copy(fontSize = PolyfrostTypography.titleMedium.fontSize * scale),
                titleSmall = PolyfrostTypography.titleSmall.copy(fontSize = PolyfrostTypography.titleSmall.fontSize * scale),
                bodyLarge = PolyfrostTypography.bodyLarge.copy(fontSize = PolyfrostTypography.bodyLarge.fontSize * scale),
                bodyMedium = PolyfrostTypography.bodyMedium.copy(fontSize = PolyfrostTypography.bodyMedium.fontSize * scale),
                bodySmall = PolyfrostTypography.bodySmall.copy(fontSize = PolyfrostTypography.bodySmall.fontSize * scale),
                labelLarge = PolyfrostTypography.labelLarge.copy(fontSize = PolyfrostTypography.labelLarge.fontSize * scale),
                labelMedium = PolyfrostTypography.labelMedium.copy(fontSize = PolyfrostTypography.labelMedium.fontSize * scale),
                labelSmall = PolyfrostTypography.labelSmall.copy(fontSize = PolyfrostTypography.labelSmall.fontSize * scale),
            )
        }

        val shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp),
            small = RoundedCornerShape((themeConfig.bubbleRadiusDp - 8).coerceAtLeast(6).dp),
            medium = RoundedCornerShape(themeConfig.bubbleRadiusDp.dp),
            large = RoundedCornerShape((themeConfig.bubbleRadiusDp + 4).coerceAtMost(26).dp),
            extraLarge = RoundedCornerShape(28.dp),
        )
        Triple(semantics, scheme, scaledTypography to shapes)
    }

    CompositionLocalProvider(
        LocalSupportColors provides resolved.first,
        LocalThemeConfig provides themeConfig,
    ) {
        MaterialTheme(
            colorScheme = resolved.second,
            typography = resolved.third.first,
            shapes = resolved.third.second,
            content = content,
        )
    }
}

object SupportTheme {
    val colors: SupportSemanticColors
        @Composable
        get() = LocalSupportColors.current

    val config: CustomThemeConfig
        @Composable
        get() = LocalThemeConfig.current
}
