package app.mirudex.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.mirudex.model.AccentPref
import app.mirudex.model.MiruThemePrefs
import kotlin.math.max
import kotlin.math.min

/** Netflix-adjacent default. The name is honest: it is a crimson, not Netflix's own red. */
val Crimson = Color(0xFFE50914)

/** Accents offered as swatches. `CUSTOM` is handled separately by the hue slider. */
val accentPresets: List<AccentPref> = listOf(
    AccentPref.CRIMSON,
    AccentPref.BLUE,
    AccentPref.VIOLET,
    AccentPref.GREEN,
    AccentPref.AMBER,
    AccentPref.PINK,
    AccentPref.GRAPHITE,
)

/** The colour a preset stands for, ignoring the custom value. */
fun presetColor(accent: AccentPref): Color = when (accent) {
    AccentPref.CRIMSON -> Crimson
    AccentPref.BLUE -> Color(0xFF3B82F6)
    AccentPref.VIOLET -> Color(0xFF8B5CF6)
    AccentPref.GREEN -> Color(0xFF22C55E)
    AccentPref.AMBER -> Color(0xFFF59E0B)
    AccentPref.PINK -> Color(0xFFEC4899)
    AccentPref.GRAPHITE -> Color(0xFF9CA3AF)
    AccentPref.CUSTOM -> Crimson
}

/** Resolves the saved preference to the colour the UI paints with. */
fun accentColor(prefs: MiruThemePrefs): Color =
    if (prefs.accent == AccentPref.CUSTOM) Color(prefs.customAccent) else presetColor(prefs.accent)

/** Accent without needing the full preference object (swatches, previews). */
fun accentColor(accent: AccentPref, customAccent: Long): Color =
    if (accent == AccentPref.CUSTOM) Color(customAccent) else presetColor(accent)

/** Builds a custom accent from a hue on the 0..360 slider, keeping it vivid on a black page. */
fun customAccentFromHue(hue: Float): Long {
    val color = Color.hsv(hue.coerceIn(0f, 360f), saturation = 0.72f, value = 0.96f)
    return color.toArgb().toLong() and 0xFFFFFFFFL
}

/** Recovers the hue of a stored custom accent so the slider starts where the colour is. */
fun hueOf(argb: Long): Float {
    val red = ((argb shr 16) and 0xFF) / 255f
    val green = ((argb shr 8) and 0xFF) / 255f
    val blue = (argb and 0xFF) / 255f
    val high = max(red, max(green, blue))
    val low = min(red, min(green, blue))
    val delta = high - low
    if (delta == 0f) return 0f
    val raw = when (high) {
        red -> ((green - blue) / delta) % 6f
        green -> (blue - red) / delta + 2f
        else -> (red - green) / delta + 4f
    }
    val hue = raw * 60f
    return if (hue < 0f) hue + 360f else hue
}
