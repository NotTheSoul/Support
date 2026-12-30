package dev.soul.support.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Full user-editable theme configuration persisted as JSON in DataStore.
 */
@Immutable
data class CustomThemeConfig(
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val amoledBlack: Boolean = true,
    val presetId: String = "polyfrost",
    val primaryArgb: Long? = null,
    val backgroundArgb: Long? = null,
    val surfaceAltArgb: Long? = null,
    val frostArgb: Long? = null,
    val noteArgb: Long? = null,
    val outgoingBubbleArgb: Long? = null,
    val incomingBubbleArgb: Long? = null,
    val bubbleRadiusDp: Int = 20,
    val avatarRadiusPercent: Int = 24, // 24% ≈ Minecraft-head rounded square, 0 = sharp, 50 = circle
    val fontScale: Float = 1.0f,
) {
    fun hasCustomOverrides(): Boolean =
        primaryArgb != null ||
            backgroundArgb != null ||
            surfaceAltArgb != null ||
            frostArgb != null ||
            noteArgb != null ||
            outgoingBubbleArgb != null ||
            incomingBubbleArgb != null

    fun toJson(): String = JSONObject().apply {
        put("appearanceMode", appearanceMode.name)
        put("amoledBlack", amoledBlack)
        put("presetId", presetId)
        primaryArgb?.let { put("primaryArgb", it) }
        backgroundArgb?.let { put("backgroundArgb", it) }
        surfaceAltArgb?.let { put("surfaceAltArgb", it) }
        frostArgb?.let { put("frostArgb", it) }
        noteArgb?.let { put("noteArgb", it) }
        outgoingBubbleArgb?.let { put("outgoingBubbleArgb", it) }
        incomingBubbleArgb?.let { put("incomingBubbleArgb", it) }
        put("bubbleRadiusDp", bubbleRadiusDp.coerceIn(4, 24))
        put("avatarRadiusPercent", avatarRadiusPercent.coerceIn(0, 50))
        put("fontScale", fontScale.coerceIn(0.85f, 1.25f).toDouble())
    }.toString()

    companion object {
        fun fromJson(raw: String?): CustomThemeConfig {
            if (raw.isNullOrBlank()) return CustomThemeConfig()
            return runCatching {
                val o = JSONObject(raw)
                val modeName = o.optString("appearanceMode")
                val mode = AppearanceMode.entries.firstOrNull { it.name == modeName } ?: AppearanceMode.SYSTEM
                fun optArgb(key: String): Long? = if (o.has(key) && !o.isNull(key)) o.optLong(key) else null
                CustomThemeConfig(
                    appearanceMode = mode,
                    amoledBlack = o.optBoolean("amoledBlack", false),
                    presetId = o.optString("presetId", "polyfrost").ifBlank { "polyfrost" },
                    primaryArgb = optArgb("primaryArgb"),
                    backgroundArgb = optArgb("backgroundArgb"),
                    surfaceAltArgb = optArgb("surfaceAltArgb"),
                    frostArgb = optArgb("frostArgb"),
                    noteArgb = optArgb("noteArgb"),
                    outgoingBubbleArgb = optArgb("outgoingBubbleArgb"),
                    incomingBubbleArgb = optArgb("incomingBubbleArgb"),
                    bubbleRadiusDp = o.optInt("bubbleRadiusDp", 14).coerceIn(4, 24),
                    avatarRadiusPercent = o.optInt("avatarRadiusPercent", 24).coerceIn(0, 50),
                    fontScale = o.optDouble("fontScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
                )
            }.getOrDefault(CustomThemeConfig())
        }
    }
}

@Immutable
data class ThemePreset(
    val id: String,
    val name: String,
    val darkPrimary: Color,
    val lightPrimary: Color,
    val darkBackground: Color,
    val lightBackground: Color,
    val darkSurface: Color,
    val lightSurface: Color,
    val darkFrost: Color,
    val lightFrost: Color,
)

val ThemePresets: List<ThemePreset> = listOf(
    ThemePreset(
        id = "polyfrost",
        name = "Polyfrost",
        darkPrimary = DarkPrimary,
        lightPrimary = LightPrimary,
        darkBackground = DarkWindow,
        lightBackground = LightWindow,
        darkSurface = DarkSurfaceAlt,
        lightSurface = LightSurfaceAlt,
        darkFrost = DarkFrostInk,
        lightFrost = LightFrostInk,
    ),
    ThemePreset(
        id = "blurple",
        name = "Discord",
        darkPrimary = Color(0xFF8EA1F8),
        lightPrimary = Color(0xFF4E5ED6),
        darkBackground = Color(0xFF1A1C24),
        lightBackground = Color(0xFFF9FAFF),
        darkSurface = Color(0xFF262936),
        lightSurface = Color(0xFFECEFFA),
        darkFrost = Color(0xFFCBB6FF),
        lightFrost = Color(0xFF5D3FD3),
    ),
    ThemePreset(
        id = "emerald",
        name = "Emerald",
        darkPrimary = Color(0xFF6CE5B1),
        lightPrimary = Color(0xFF0E7C5A),
        darkBackground = Color(0xFF0F1A17),
        lightBackground = Color(0xFFF8FCFA),
        darkSurface = Color(0xFF1A2B26),
        lightSurface = Color(0xFFEAF3EF),
        darkFrost = Color(0xFF9CD7FF),
        lightFrost = Color(0xFF2A5E9E),
    ),
    ThemePreset(
        id = "sunset",
        name = "Sunset",
        darkPrimary = Color(0xFFFFB27D),
        lightPrimary = Color(0xFFBA4E16),
        darkBackground = Color(0xFF1C1414),
        lightBackground = Color(0xFFFFFAF7),
        darkSurface = Color(0xFF2C201F),
        lightSurface = Color(0xFFF8ECE6),
        darkFrost = Color(0xFFE0B3FF),
        lightFrost = Color(0xFF6E3EA8),
    ),
    ThemePreset(
        id = "crimson",
        name = "Crimson",
        darkPrimary = Color(0xFFFF9BA4),
        lightPrimary = Color(0xFFB3263E),
        darkBackground = Color(0xFF1A1215),
        lightBackground = Color(0xFFFFF8F9),
        darkSurface = Color(0xFF291D21),
        lightSurface = Color(0xFFF6E9EC),
        darkFrost = Color(0xFFC9BFFF),
        lightFrost = Color(0xFF5744A8),
    ),
    ThemePreset(
        id = "violet",
        name = "Violet",
        darkPrimary = Color(0xFFC6AEFF),
        lightPrimary = Color(0xFF6139B8),
        darkBackground = Color(0xFF15121F),
        lightBackground = Color(0xFFFAF8FF),
        darkSurface = Color(0xFF241F33),
        lightSurface = Color(0xFFEEEAFA),
        darkFrost = Color(0xFFA0E4FF),
        lightFrost = Color(0xFF1A668A),
    ),
    ThemePreset(
        id = "cyan",
        name = "Glacier",
        darkPrimary = Color(0xFF7BE4F5),
        lightPrimary = Color(0xFF00738A),
        darkBackground = Color(0xFF0D171B),
        lightBackground = Color(0xFFF7FCFD),
        darkSurface = Color(0xFF17282F),
        lightSurface = Color(0xFFE6F2F5),
        darkFrost = Color(0xFFCCB8FF),
        lightFrost = Color(0xFF5940A0),
    ),
    ThemePreset(
        id = "mono",
        name = "Graphite",
        darkPrimary = Color(0xFFD6DCE5),
        lightPrimary = Color(0xFF2E3742),
        darkBackground = Color(0xFF121316),
        lightBackground = Color(0xFFFAFAFB),
        darkSurface = Color(0xFF1F2126),
        lightSurface = Color(0xFFECEEF1),
        darkFrost = Color(0xFFBDC7D8),
        lightFrost = Color(0xFF475569),
    ),
    ThemePreset(
        id = "catppuccin_latte",
        name = "Latte",
        darkPrimary = Color(0xFF1E66F5),
        lightPrimary = Color(0xFF1E66F5),
        darkBackground = Color(0xFFEFF1F5),
        lightBackground = Color(0xFFEFF1F5),
        darkSurface = Color(0xFFDCE0E8),
        lightSurface = Color(0xFFDCE0E8),
        darkFrost = Color(0xFF8839EF),
        lightFrost = Color(0xFF8839EF),
    ),
    ThemePreset(
        id = "catppuccin_frappe",
        name = "Frappé",
        darkPrimary = Color(0xFF8CAAEE),
        lightPrimary = Color(0xFF1E66F5),
        darkBackground = Color(0xFF303446),
        lightBackground = Color(0xFFEFF1F5),
        darkSurface = Color(0xFF414559),
        lightSurface = Color(0xFFCCD0DA),
        darkFrost = Color(0xFFCA9EE6),
        lightFrost = Color(0xFF8839EF),
    ),
    ThemePreset(
        id = "catppuccin_macchiato",
        name = "Macchiato",
        darkPrimary = Color(0xFF8AADF4),
        lightPrimary = Color(0xFF1E66F5),
        darkBackground = Color(0xFF24273A),
        lightBackground = Color(0xFFEFF1F5),
        darkSurface = Color(0xFF363A4F),
        lightSurface = Color(0xFFDCE0E8),
        darkFrost = Color(0xFFC6A0F6),
        lightFrost = Color(0xFF8839EF),
    ),
    ThemePreset(
        id = "catppuccin_mocha",
        name = "Mocha",
        darkPrimary = Color(0xFFCBA6F7),
        lightPrimary = Color(0xFF8839EF),
        darkBackground = Color(0xFF1E1E2E),
        lightBackground = Color(0xFFEFF1F5),
        darkSurface = Color(0xFF313244),
        lightSurface = Color(0xFFDCE0E8),
        darkFrost = Color(0xFF89B4FA),
        lightFrost = Color(0xFF1E66F5),
    ),
)

val CoreThemePresets: List<ThemePreset> = ThemePresets.filterNot { it.id.startsWith("catppuccin_") }
val CatppuccinThemePresets: List<ThemePreset> = ThemePresets.filter { it.id.startsWith("catppuccin_") }

fun findThemePreset(id: String): ThemePreset =
    ThemePresets.firstOrNull { it.id == id } ?: ThemePresets.first()

fun Color.toArgbLong(): Long {
    val a = (alpha * 255f).roundToInt().coerceIn(0, 255).toLong()
    val r = (red * 255f).roundToInt().coerceIn(0, 255).toLong()
    val g = (green * 255f).roundToInt().coerceIn(0, 255).toLong()
    val b = (blue * 255f).roundToInt().coerceIn(0, 255).toLong()
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

fun argbLongToColor(argb: Long): Color = Color(argb.toInt())

fun Color.toHexRgb(): String {
    val r = (red * 255f).roundToInt().coerceIn(0, 255)
    val g = (green * 255f).roundToInt().coerceIn(0, 255)
    val b = (blue * 255f).roundToInt().coerceIn(0, 255)
    return String.format("#%02X%02X%02X", r, g, b)
}

fun parseHexColorArgb(hex: String): Long? {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6 && clean.length != 8) return null
    val parsed = clean.toLongOrNull(16) ?: return null
    return if (clean.length == 6) (0xFF000000L or parsed) else parsed
}

fun relativeLuminance(color: Color): Float =
    0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue

fun readableOnColor(bg: Color): Color =
    if (relativeLuminance(bg) > 0.56f) Color(0xFF10161D) else Color(0xFFF6F9FC)

fun blendColors(a: Color, b: Color, fractionB: Float): Color {
    val t = fractionB.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = a.alpha + (b.alpha - a.alpha) * t,
    )
}
