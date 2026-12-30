package dev.soul.support.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.AppearanceMode
import dev.soul.support.ui.theme.CatppuccinThemePresets
import dev.soul.support.ui.theme.CoreThemePresets
import dev.soul.support.ui.theme.CustomThemeConfig
import dev.soul.support.ui.theme.ExpressiveConnectedToggle
import dev.soul.support.ui.theme.ExpressiveDimens
import dev.soul.support.ui.theme.ExpressiveIconCircle
import dev.soul.support.ui.theme.JetBrainsMonoFontFamily
import dev.soul.support.ui.theme.SupportTheme
import dev.soul.support.ui.theme.ThemePreset
import dev.soul.support.ui.theme.argbLongToColor
import dev.soul.support.ui.theme.expressiveGroupShape
import dev.soul.support.ui.theme.parseHexColorArgb
import dev.soul.support.ui.theme.toArgbLong
import dev.soul.support.ui.theme.toHexRgb
import kotlin.math.roundToInt

private enum class ColorSlot(val label: String, val subtitle: String) {
    PRIMARY("Primary accent", "Buttons, links, active states"),
    BACKGROUND("Background", "Main window canvas"),
    SURFACE("Cards & bars", "Panels, inputs, chips"),
    OUTGOING("Outgoing bubble", "Staff reply bubble"),
    INCOMING("Incoming bubble", "Player message bubble"),
    FROST("Frost accent", "AI messages & whispers"),
    NOTE("Internal note", "Staff-only notes"),
}

private val QuickSwatches = listOf(
    Color(0xFF1359AD), Color(0xFF5865F2), Color(0xFF0E7C5A), Color(0xFF00738A),
    Color(0xFFBA4E16), Color(0xFFB3263E), Color(0xFF6139B8), Color(0xFF39414C),
    Color(0xFFA4CAFF), Color(0xFF8EA1F8), Color(0xFF6CE5B1), Color(0xFF7BE4F5),
    Color(0xFFFFB27D), Color(0xFFFF9BA4), Color(0xFFC6AEFF), Color(0xFFFFD184),
    Color(0xFF000000), Color(0xFF0F141A), Color(0xFF181C24), Color(0xFF232934),
    Color(0xFF2F3545), Color(0xFF1E2D28), Color(0xFF2B223B), Color(0xFFFCFDFF),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeEditorScreen(
    config: CustomThemeConfig,
    onUpdate: (CustomThemeConfig) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    var editingSlot by remember { mutableStateOf<ColorSlot?>(null) }
    val sem = SupportTheme.colors
    val scheme = MaterialTheme.colorScheme

    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("theme_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        "Theme editor",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            onReset()
                            onShowMessage("Theme reset to Polyfrost default.")
                        },
                        modifier = Modifier.testTag("theme_reset_button"),
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset theme")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 680.dp)
                .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThemeLivePreviewCard(config = config)

            // Base mode connected pill toggle
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader("Base mode")
                ExpressiveConnectedToggle(
                    items = AppearanceMode.entries,
                    selectedItem = config.appearanceMode,
                    label = { it.label },
                    onSelect = { mode -> onUpdate(config.copy(appearanceMode = mode)) },
                    testTagPrefix = "theme_mode",
                )
            }

            // AMOLED pure black switch card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ExpressiveDimens.GroupOuterRadius))
                    .background(sem.surfaceAlt)
                    .heightIn(min = 66.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveIconCircle(
                    icon = Icons.Default.DarkMode,
                    backgroundColor = sem.selectedSurface,
                    iconTint = scheme.primary,
                    sizeDp = 38.dp,
                    iconSizeDp = 19.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "AMOLED pure black",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onBackground,
                    )
                    Text(
                        "Use #000000 in dark mode",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.mutedInk,
                    )
                }
                Switch(
                    checked = config.amoledBlack,
                    onCheckedChange = { enabled ->
                        onUpdate(config.copy(amoledBlack = enabled, backgroundArgb = if (enabled) null else config.backgroundArgb))
                    },
                    modifier = Modifier.testTag("theme_amoled_switch"),
                )
            }

            // All color presets (Core 8 incl. Graphite + Catppuccin 4)
            fun selectPreset(preset: ThemePreset) {
                val targetMode = when (preset.id) {
                    "catppuccin_latte" -> AppearanceMode.LIGHT
                    "catppuccin_frappe", "catppuccin_macchiato", "catppuccin_mocha" -> AppearanceMode.DARK
                    else -> config.appearanceMode
                }
                val keepAmoled = if (preset.id == "polyfrost") config.amoledBlack else false
                onUpdate(
                    config.copy(
                        presetId = preset.id,
                        appearanceMode = targetMode,
                        amoledBlack = keepAmoled,
                        primaryArgb = null,
                        backgroundArgb = null,
                        surfaceAltArgb = null,
                        frostArgb = null,
                        noteArgb = null,
                        outgoingBubbleArgb = null,
                        incomingBubbleArgb = null,
                    ),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader("Color presets")
                CoreThemePresets.chunked(4).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPresets.forEach { preset ->
                            PresetSwatchCard(
                                preset = preset,
                                isDark = sem.isDark,
                                selected = config.presetId == preset.id && !config.hasCustomOverrides(),
                                onClick = { selectPreset(preset) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat((4 - rowPresets.size).coerceAtLeast(0)) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                SectionHeader("Catppuccin")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CatppuccinThemePresets.forEach { preset ->
                        PresetSwatchCard(
                            preset = preset,
                            isDark = preset.id != "catppuccin_latte",
                            selected = config.presetId == preset.id && !config.hasCustomOverrides(),
                            onClick = { selectPreset(preset) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Individual color overrides in expressive grouped stack
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionHeader(
                    title = "Custom colors",
                    actionLabel = if (config.hasCustomOverrides()) "Clear" else null,
                    onAction = if (config.hasCustomOverrides()) {
                        {
                            onUpdate(
                                config.copy(
                                    primaryArgb = null,
                                    backgroundArgb = null,
                                    surfaceAltArgb = null,
                                    frostArgb = null,
                                    noteArgb = null,
                                    outgoingBubbleArgb = null,
                                    incomingBubbleArgb = null,
                                ),
                            )
                        }
                    } else null,
                )

                val slots = listOf(
                    ColorSlot.PRIMARY to (config.primaryArgb?.let(::argbLongToColor) ?: scheme.primary),
                    ColorSlot.BACKGROUND to (config.backgroundArgb?.let(::argbLongToColor) ?: scheme.background),
                    ColorSlot.SURFACE to (config.surfaceAltArgb?.let(::argbLongToColor) ?: sem.surfaceAlt),
                    ColorSlot.OUTGOING to (config.outgoingBubbleArgb?.let(::argbLongToColor) ?: sem.outgoingBubble),
                    ColorSlot.INCOMING to (config.incomingBubbleArgb?.let(::argbLongToColor) ?: sem.incomingBubble),
                    ColorSlot.FROST to (config.frostArgb?.let(::argbLongToColor) ?: sem.frostInk),
                    ColorSlot.NOTE to (config.noteArgb?.let(::argbLongToColor) ?: sem.noteInk),
                )
                Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                    slots.forEachIndexed { idx, (slot, color) ->
                        val hasOverride = when (slot) {
                            ColorSlot.PRIMARY -> config.primaryArgb != null
                            ColorSlot.BACKGROUND -> config.backgroundArgb != null
                            ColorSlot.SURFACE -> config.surfaceAltArgb != null
                            ColorSlot.OUTGOING -> config.outgoingBubbleArgb != null
                            ColorSlot.INCOMING -> config.incomingBubbleArgb != null
                            ColorSlot.FROST -> config.frostArgb != null
                            ColorSlot.NOTE -> config.noteArgb != null
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(expressiveGroupShape(idx, slots.size))
                                .background(sem.surfaceAlt)
                                .heightIn(min = 56.dp)
                                .clickable(role = Role.Button) { editingSlot = slot }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(color)
                                    .border(1.dp, sem.divider, RoundedCornerShape(8.dp)),
                            )
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    slot.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                    color = scheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (hasOverride) {
                                    StatusBadge("Custom", Tone.INFO, compact = true)
                                }
                            }
                            Text(
                                color.toHexRgb(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = sem.mutedInk,
                            )
                        }
                    }
                }
            }

            // Shape & Density sliders
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionHeader("Shape & density")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ExpressiveDimens.GroupOuterRadius))
                        .background(sem.surfaceAlt)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SliderRow(
                        label = "Avatar corner style",
                        valueLabel = when {
                            config.avatarRadiusPercent <= 6 -> "Sharp square (${config.avatarRadiusPercent}%)"
                            config.avatarRadiusPercent in 18..32 -> "Minecraft head (${config.avatarRadiusPercent}%)"
                            config.avatarRadiusPercent >= 46 -> "Circle (${config.avatarRadiusPercent}%)"
                            else -> "Rounded (${config.avatarRadiusPercent}%)"
                        },
                        value = config.avatarRadiusPercent.toFloat(),
                        valueRange = 0f..50f,
                        onValueChange = { onUpdate(config.copy(avatarRadiusPercent = it.roundToInt())) },
                    )
                    SliderRow(
                        label = "Message corner radius",
                        valueLabel = "${config.bubbleRadiusDp} dp",
                        value = config.bubbleRadiusDp.toFloat(),
                        valueRange = 4f..24f,
                        onValueChange = { onUpdate(config.copy(bubbleRadiusDp = it.roundToInt())) },
                    )
                    SliderRow(
                        label = "Text scale",
                        valueLabel = "${(config.fontScale * 100).roundToInt()}%",
                        value = config.fontScale,
                        valueRange = 0.85f..1.20f,
                        onValueChange = { v ->
                            val snapped = ((v * 20f).roundToInt() / 20f).coerceIn(0.85f, 1.20f)
                            onUpdate(config.copy(fontScale = snapped))
                        },
                    )
                }
            }

            Text(
                "Changes apply live and are saved automatically on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = sem.mutedInk,
                modifier = Modifier.padding(bottom = 20.dp),
            )
        }
    }

    val activeSlot = editingSlot
    if (activeSlot != null) {
        val current = when (activeSlot) {
            ColorSlot.PRIMARY -> config.primaryArgb?.let(::argbLongToColor) ?: scheme.primary
            ColorSlot.BACKGROUND -> config.backgroundArgb?.let(::argbLongToColor) ?: scheme.background
            ColorSlot.SURFACE -> config.surfaceAltArgb?.let(::argbLongToColor) ?: sem.surfaceAlt
            ColorSlot.OUTGOING -> config.outgoingBubbleArgb?.let(::argbLongToColor) ?: sem.outgoingBubble
            ColorSlot.INCOMING -> config.incomingBubbleArgb?.let(::argbLongToColor) ?: sem.incomingBubble
            ColorSlot.FROST -> config.frostArgb?.let(::argbLongToColor) ?: sem.frostInk
            ColorSlot.NOTE -> config.noteArgb?.let(::argbLongToColor) ?: sem.noteInk
        }
        ColorPickerDialog(
            title = activeSlot.label,
            initial = current,
            onConfirm = { newColor ->
                val argb = newColor.toArgbLong()
                onUpdate(
                    when (activeSlot) {
                        ColorSlot.PRIMARY -> config.copy(primaryArgb = argb)
                        ColorSlot.BACKGROUND -> config.copy(backgroundArgb = argb)
                        ColorSlot.SURFACE -> config.copy(surfaceAltArgb = argb)
                        ColorSlot.OUTGOING -> config.copy(outgoingBubbleArgb = argb)
                        ColorSlot.INCOMING -> config.copy(incomingBubbleArgb = argb)
                        ColorSlot.FROST -> config.copy(frostArgb = argb)
                        ColorSlot.NOTE -> config.copy(noteArgb = argb)
                    },
                )
                editingSlot = null
            },
            onResetSlot = {
                onUpdate(
                    when (activeSlot) {
                        ColorSlot.PRIMARY -> config.copy(primaryArgb = null)
                        ColorSlot.BACKGROUND -> config.copy(backgroundArgb = null)
                        ColorSlot.SURFACE -> config.copy(surfaceAltArgb = null)
                        ColorSlot.OUTGOING -> config.copy(outgoingBubbleArgb = null)
                        ColorSlot.INCOMING -> config.copy(incomingBubbleArgb = null)
                        ColorSlot.FROST -> config.copy(frostArgb = null)
                        ColorSlot.NOTE -> config.copy(noteArgb = null)
                    },
                )
                editingSlot = null
            },
            onDismiss = { editingSlot = null },
        )
    }
}

@Composable
private fun ThemeLivePreviewCard(config: CustomThemeConfig) {
    val sem = SupportTheme.colors
    val scheme = MaterialTheme.colorScheme
    val r = config.bubbleRadiusDp.dp
    val tail = (config.bubbleRadiusDp * 0.3f).coerceAtLeast(4f).dp
    val inShape = RoundedCornerShape(topStart = r, topEnd = r, bottomEnd = r, bottomStart = tail)
    val outShape = RoundedCornerShape(topStart = r, topEnd = r, bottomStart = r, bottomEnd = tail)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ExpressiveDimens.HeroRadius))
            .background(sem.surfaceAlt)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Live preview",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = scheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            StatusBadge("Open", Tone.SUCCESS, compact = true)
            StatusBadge("Frost", Tone.NEUTRAL, compact = true)
            StatusBadge("Urgent", Tone.DANGER, compact = true)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                color = sem.incomingBubble,
                shape = inShape,
                modifier = Modifier.fillMaxWidth(0.76f),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        "Player",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = sem.mutedInk,
                    )
                    Text(
                        "Game freezes on startup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onBackground,
                    )
                }
            }
            Surface(
                color = sem.selectedSurface,
                shape = outShape,
                modifier = Modifier
                    .align(Alignment.End)
                    .fillMaxWidth(0.78f),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        "Support",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = sem.mutedInk,
                    )
                    Text(
                        "Could you attach latest.log?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onBackground,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StatusBadge("Frost whisper", Tone.INFO, compact = true)
                StatusBadge("Internal note", Tone.NOTE, compact = true)
            }
        }
    }
}

@Composable
private fun PresetSwatchCard(
    preset: ThemePreset,
    isDark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sem = SupportTheme.colors
    val swatchBg = if (isDark) preset.darkBackground else preset.lightBackground
    val primary = if (isDark) preset.darkPrimary else preset.lightPrimary
    val frost = if (isDark) preset.darkFrost else preset.lightFrost

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) sem.selectedSurface else sem.surfaceAlt,
        modifier = modifier
            .heightIn(min = 78.dp)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("theme_preset_${preset.id}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(swatchBg)
                    .border(0.75.dp, sem.divider, RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(14.dp).clip(RoundedCornerShape(5.dp)).background(primary))
                Box(modifier = Modifier.size(14.dp).clip(RoundedCornerShape(5.dp)).background(frost))
            }
            Text(
                preset.name,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPickerDialog(
    title: String,
    initial: Color,
    onConfirm: (Color) -> Unit,
    onResetSlot: () -> Unit,
    onDismiss: () -> Unit,
) {
    var r by remember { mutableFloatStateOf(initial.red) }
    var g by remember { mutableFloatStateOf(initial.green) }
    var b by remember { mutableFloatStateOf(initial.blue) }
    var hexInput by remember { mutableStateOf(initial.toHexRgb()) }
    val picked = Color(r, g, b, 1f)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SupportTheme.colors.surfaceAlt,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(picked)
                        .border(1.dp, SupportTheme.colors.divider, RoundedCornerShape(8.dp)),
                )
                Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextField(
                    value = hexInput,
                    onValueChange = { next ->
                        hexInput = next.take(9)
                        parseHexColorArgb(next)?.let { argb ->
                            val c = argbLongToColor(argb)
                            r = c.red; g = c.green; b = c.blue
                        }
                    },
                    label = { Text("Hex (#RRGGBB)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QuickSwatches.forEach { sw ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(sw)
                                .border(
                                    width = if (sw.toHexRgb() == picked.toHexRgb()) 2.dp else 0.75.dp,
                                    color = if (sw.toHexRgb() == picked.toHexRgb()) MaterialTheme.colorScheme.primary else SupportTheme.colors.divider,
                                    shape = RoundedCornerShape(7.dp),
                                )
                                .clickable {
                                    r = sw.red; g = sw.green; b = sw.blue
                                    hexInput = sw.toHexRgb()
                                },
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text("R ${(r * 255).roundToInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(value = r, onValueChange = { r = it; hexInput = Color(r, g, b).toHexRgb() })
                Text("G ${(g * 255).roundToInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(value = g, onValueChange = { g = it; hexInput = Color(r, g, b).toHexRgb() })
                Text("B ${(b * 255).roundToInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(value = b, onValueChange = { b = it; hexInput = Color(r, g, b).toHexRgb() })
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(picked) }) { Text("Apply", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onResetSlot) { Text("Default") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
