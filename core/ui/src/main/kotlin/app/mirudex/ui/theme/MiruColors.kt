package app.mirudex.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.mirudex.model.MiruThemePrefs
import app.mirudex.model.WatchStatus

/**
 * The app's palette. Components read only from here, never from constants, so a future light theme
 * is a change in this file rather than a sweep through the UI.
 */
@Immutable
data class MiruColors(
    val dark: Boolean,
    val accent: Color,
    /** Full-screen background. */
    val page: Color,
    /** Cards and grouped rows. */
    val surface: Color,
    /** One step up: chips, pressed states, skeletons. */
    val raised: Color,
    val text: Color,
    val textSecondary: Color,
    val divider: Color,
    val positive: Color,
    val negative: Color,
    /** Gradient scrim over artwork. */
    val scrim: Color,
) {
    /** Readable ink on top of [accent]. */
    val onAccent: Color
        get() = if (accent.luminance() > 0.55f) Color.Black else Color.White

    /** Accent at low opacity, for badges and selected rows. */
    fun accentSoft(alpha: Float = 0.16f): Color = accent.copy(alpha = alpha)

    /**
     * Fixed status colours. They are deliberately independent of [accent] so changing the theme
     * never recolours a status, and each hue stays readable on the dark page.
     */
    fun statusColor(status: WatchStatus?): Color = when (status) {
        null -> Color(0xFF9AA0A6)
        WatchStatus.PLAN_TO_WATCH -> Color(0xFF4C8DFF)
        WatchStatus.WATCHING -> Color(0xFFE8C34A)
        WatchStatus.PAUSED -> Color(0xFFF2994A)
        WatchStatus.STOPPED -> Color(0xFFEB5757)
        WatchStatus.COMPLETED -> Color(0xFF27AE60)
    }
}

fun miruColors(prefs: MiruThemePrefs): MiruColors = miruColors(prefs.dark, accentColor(prefs))

fun miruColors(dark: Boolean, accent: Color): MiruColors = if (dark) {
    MiruColors(
        dark = true,
        accent = accent,
        page = Color(0xFF0A0A0A),
        surface = Color(0xFF141414),
        raised = Color(0xFF1F1F1F),
        text = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFA3A3A3),
        divider = Color(0xFF262626),
        positive = Color(0xFF46D369),
        negative = Color(0xFFE5484D),
        scrim = Color.Black.copy(alpha = 0.55f),
    )
} else {
    MiruColors(
        dark = false,
        accent = accent,
        page = Color(0xFFF4F4F5),
        surface = Color(0xFFFFFFFF),
        raised = Color(0xFFE9E9EC),
        text = Color(0xFF111113),
        textSecondary = Color(0xFF5B5B60),
        divider = Color(0xFFE1E1E5),
        positive = Color(0xFF1E8E4A),
        negative = Color(0xFFC62F36),
        scrim = Color.White.copy(alpha = 0.35f),
    )
}

val LocalMiruColors = staticCompositionLocalOf { miruColors(dark = true, accent = Crimson) }
