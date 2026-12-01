package app.mirudex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.mirudex.model.AccentPref
import app.mirudex.ui.theme.LocalMiruColors
import app.mirudex.ui.theme.accentColor
import app.mirudex.ui.theme.accentPresets

/**
 * Preset swatches plus a rainbow "custom" dot, laid out four per row so every choice is visible
 * without a clipped edge or a hidden horizontal scroll.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentSwatches(
    selected: AccentPref,
    customAccent: Long,
    onSelect: (AccentPref) -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries = accentPresets + AccentPref.CUSTOM
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        maxItemsInEachRow = 4,
    ) {
        entries.forEach { entry ->
            key(entry.name) {
                AccentSwatch(
                    entry = entry,
                    selected = entry == selected,
                    customAccent = customAccent,
                    onClick = { onSelect(entry) },
                )
            }
        }
    }
}

@Composable
private fun AccentSwatch(
    entry: AccentPref,
    selected: Boolean,
    customAccent: Long,
    onClick: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val swatch = accentColor(entry, customAccent)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = accentName(entry) }
            .then(
                if (selected) Modifier.border(2.dp, colors.text, CircleShape) else Modifier,
            ),
    ) {
        if (entry == AccentPref.CUSTOM) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFFE50914),
                                Color(0xFFF59E0B),
                                Color(0xFF22C55E),
                                Color(0xFF3B82F6),
                                Color(0xFF8B5CF6),
                                Color(0xFFEC4899),
                            ),
                        ),
                    ),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(swatch),
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = if (entry == AccentPref.CUSTOM || swatch.luminance() > 0.55f) {
                    Color.Black
                } else {
                    Color.White
                },
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private fun accentName(entry: AccentPref): String = when (entry) {
    AccentPref.CRIMSON -> "Crimson"
    AccentPref.BLUE -> "Blue"
    AccentPref.VIOLET -> "Violet"
    AccentPref.GREEN -> "Green"
    AccentPref.AMBER -> "Amber"
    AccentPref.PINK -> "Pink"
    AccentPref.GRAPHITE -> "Graphite"
    AccentPref.CUSTOM -> "Custom colour"
}
