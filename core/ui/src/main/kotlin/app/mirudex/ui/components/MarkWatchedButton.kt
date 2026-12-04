package app.mirudex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.mirudex.ui.theme.LocalMiruColors

/**
 * The one-tap "watched" control on a Home card. Dark scrim so it reads over any artwork, and a
 * spinner while the transaction runs so a double tap cannot mark two episodes.
 */
@Composable
fun MarkWatchedButton(
    title: String,
    pending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiruColors.current
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(colors.scrim)
            .clickable(enabled = !pending, onClick = onClick)
            .semantics { contentDescription = "Mark $title watched" },
        contentAlignment = Alignment.Center,
    ) {
        if (pending) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = colors.text,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
