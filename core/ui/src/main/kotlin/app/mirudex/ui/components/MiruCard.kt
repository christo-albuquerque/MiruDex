package app.mirudex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mirudex.ui.theme.LocalMiruColors

/** Grouped container used by Settings. Flat by design: no elevation, no blur. */
@Composable
fun MiruCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(LocalMiruColors.current.surface),
        content = content,
    )
}

/** Small uppercase heading above a card. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val colors = LocalMiruColors.current
    Text(
        text = text.uppercase(),
        style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
        color = colors.textSecondary,
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

/** A quiet "not yet" badge. Used where a feature is planned but deliberately absent. */
@Composable
fun SoonChip(text: String = "Soon", modifier: Modifier = Modifier) {
    val colors = LocalMiruColors.current
    Text(
        text = text,
        style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
        color = colors.accent,
        modifier = modifier
            .clip(CircleShape)
            .background(colors.accentSoft(0.16f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    )
}

/**
 * One settings row. A null [onClick] draws it disabled but readable, which is how unfinished
 * sections are shown instead of hiding them.
 */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    detail: String? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalMiruColors.current
    val clickable = onClick != null && enabled
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (clickable) {
                    Modifier.clickable(role = Role.Button) { onClick() }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) colors.textSecondary else colors.textSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = when {
                    !enabled -> colors.text.copy(alpha = 0.45f)
                    danger -> colors.negative
                    else -> colors.text
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = if (enabled) colors.textSecondary else colors.textSecondary.copy(alpha = 0.45f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (detail != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = detail,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = if (enabled) colors.textSecondary else colors.textSecondary.copy(alpha = 0.45f),
                maxLines = 1,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** Hairline between rows inside a card. */
@Composable
fun RowDivider(modifier: Modifier = Modifier, startInset: Int = 16) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startInset.dp)
            .height(1.dp)
            .background(LocalMiruColors.current.divider),
    )
}
