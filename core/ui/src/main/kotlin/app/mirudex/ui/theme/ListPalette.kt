package app.mirudex.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Colours offered for custom lists. They are independent of the app accent: a list keeps its own
 * colour across accent changes and backups.
 */
val listColorPresets: List<Long> = listOf(
    0xFFE50914,
    0xFFF59E0B,
    0xFF22C55E,
    0xFF14B8A6,
    0xFF3B82F6,
    0xFF8B5CF6,
    0xFFEC4899,
    0xFF9CA3AF,
)

fun listColor(value: Long): Color = Color(value)

fun Color.storedArgb(): Long = toArgb().toLong() and 0xFFFFFFFFL
