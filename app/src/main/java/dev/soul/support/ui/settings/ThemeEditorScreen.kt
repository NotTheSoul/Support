package dev.soul.support.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import dev.soul.support.ui.components.AvatarInitials
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.AppearanceMode
import dev.soul.support.ui.theme.CustomThemeConfig
import dev.soul.support.ui.theme.SupportTheme
import dev.soul.support.ui.theme.ThemePreset
import dev.soul.support.ui.theme.ThemePresets
import dev.soul.support.ui.theme.argbLongToColor
import dev.soul.support.ui.theme.parseHexColorArgb
import dev.soul.support.ui.theme.readableOnColor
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
                expandedHeight = 48.dp,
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
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Live interactive preview card
            ThemeLivePreviewCard(config = config)

            // Appearance mode + AMOLED toggle
            SectionHeader("Base mode")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppearanceMode.entries.forEach { mode ->
                    FilterChip(
                        selected = config.appearanceMode == mode,
                        onClick = { onUpdate(config.copy(appearanceMode = mode)) },
                        label = { Text(mode.label) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("theme_mode_${mode.name.lowercase()}"),
                    )
                }
            }
            Surface(
                color = sem.surfaceAlt,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AMOLED pure black", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                        Text(
                            "Uses #000000 background in dark mode",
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
            }

            // Presets
            SectionHeader("Color presets")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemePresets.forEach { preset ->
                    PresetSwatchCard(
                        preset = preset,
                        isDark = sem.isDark,
                        selected = config.presetId == preset.id && !config.hasCustomOverrides(),
                        onClick = {
                            onUpdate(
                                config.copy(
                                    presetId = preset.id,
                                    primaryArgb = null,
                                    backgroundArgb = null,
                                    surfaceAltArgb = null,
                                    frostArgb = null,
                                    noteArgb = null,
                                    outgoingBubbleArgb = null,
                                    incomingBubbleArgb = null,
                                ),
                            )
                        },
                    )
                }
            }

            // Individual color overrides
            SectionHeader(
                title = "Custom colors",
                actionLabel = if (config.hasCustomOverrides()) "Clear overrides" else null,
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

            Surface(
                color = sem.surfaceAlt,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val slots = listOf(
                        ColorSlot.PRIMARY to (config.primaryArgb?.let(::argbLongToColor) ?: scheme.primary),
                        ColorSlot.BACKGROUND to (config.backgroundArgb?.let(::argbLongToColor) ?: scheme.background),
                        ColorSlot.SURFACE to (config.surfaceAltArgb?.let(::argbLongToColor) ?: sem.surfaceAlt),
                        ColorSlot.OUTGOING to (config.outgoingBubbleArgb?.let(::argbLongToColor) ?: sem.outgoingBubble),
                        ColorSlot.INCOMING to (config.incomingBubbleArgb?.let(::argbLongToColor) ?: sem.incomingBubble),
                        ColorSlot.FROST to (config.frostArgb?.let(::argbLongToColor) ?: sem.frostInk),
                        ColorSlot.NOTE to (config.noteArgb?.let(::argbLongToColor) ?: sem.noteInk),
                    )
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
                                .heightIn(min = 54.dp)
                                .clickable(role = Role.Button) { editingSlot = slot }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(color)
                                    .border(1.dp, sem.divider, RoundedCornerShape(8.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(slot.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                    if (hasOverride) {
                                        StatusBadge("Custom", Tone.INFO, compact = true)
                                    }
                                }
                                Text(slot.subtitle, style = MaterialTheme.typography.bodySmall, color = sem.mutedInk)
                            }
                            Text(
                                color.toHexRgb(),
                                style = MaterialTheme.typography.labelSmall,
                                color = sem.mutedInk,
                            )
                        }
                        if (idx < slots.lastIndex) HorizontalDivider(color = sem.divider)
                    }
                }
            }

            // Shape & Typography sliders
            SectionHeader("Shape & density")
            Surface(
                color = sem.surfaceAlt,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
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
                        valueRange = 4f..22f,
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
                modifier = Modifier.padding(bottom = 16.dp),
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
    val bubbleShape = RoundedCornerShape(config.bubbleRadiusDp.dp)

    Surface(
        color = sem.surfaceAlt,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, sem.divider, RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AvatarInitials(name = "Steve", tone = Tone.INFO, sizeDp = 36)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Live preview",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusBadge("Open", Tone.SUCCESS, compact = true)
                        StatusBadge("Frost", Tone.FROST, compact = true)
                        StatusBadge("Urgent", Tone.DANGER, compact = true)
                    }
                }
                Icon(Icons.Default.Palette, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(scheme.background)
                    .padding(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(color = sem.incomingBubble, shape = bubbleShape, modifier = Modifier.fillMaxWidth(0.76f)) {
                        Text(
                            "Player · Game freezes on startup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onBackground,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Surface(
                        color = sem.outgoingBubble,
                        shape = bubbleShape,
                        modifier = Modifier
                            .align(Alignment.End)
                            .fillMaxWidth(0.74f),
                    ) {
                        Text(
                            "Got it — could you attach latest.log?",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onBackground,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(color = sem.frostSurface, shape = bubbleShape, modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.SmartToy, contentDescription = null, tint = sem.frostInk, modifier = Modifier.size(12.dp))
                                Text("Frost whisper", style = MaterialTheme.typography.labelSmall, color = sem.frostInk, maxLines = 1)
                            }
                        }
                        Surface(color = sem.noteSurface, shape = bubbleShape, modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = sem.noteInk, modifier = Modifier.size(12.dp))
                                Text("Internal note", style = MaterialTheme.typography.labelSmall, color = sem.noteInk, maxLines = 1)
                            }
                        }
                    }
                }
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
) {
    val bg = if (isDark) preset.darkBackground else preset.lightBackground
    val primary = if (isDark) preset.darkPrimary else preset.lightPrimary
    val frost = if (isDark) preset.darkFrost else preset.lightFrost

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = Modifier
            .width(88.dp)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) primary else SupportTheme.colors.divider,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("theme_preset_${preset.id}"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(primary), contentAlignment = Alignment.Center) {
                    if (selected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = readableOnColor(primary), modifier = Modifier.size(12.dp))
                    }
                }
                Box(modifier = Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(frost))
            }
            Text(
                preset.name,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = readableOnColor(bg),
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
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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
                Text(title)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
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
            TextButton(onClick = { onConfirm(picked) }) { Text("Apply") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onResetSlot) { Text("Default") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
