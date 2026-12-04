package app.mirudex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.mirudex.ui.theme.LocalMiruColors

/**
 * The one-tap watchlist toggle that sits on a poster. It is deliberately small and dark so it reads
 * over both bright and dark artwork, and it never covers the title badge in the opposite corner.
 */
@Composable
fun WatchlistButton(
    tracked: Boolean,
    pending: Boolean,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiruColors.current
    val label = if (tracked) "Remove $title from watchlist" else "Add $title to watchlist"
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (tracked) colors.accent else colors.scrim)
            .clickable(enabled = !pending, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        when {
            pending -> CircularProgressIndicator(
                modifier = Modifier.size(16.dp).align(androidx.compose.ui.Alignment.Center),
                strokeWidth = 2.dp,
                color = colors.text,
            )

            tracked -> Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(18.dp).align(androidx.compose.ui.Alignment.Center),
            )

            else -> Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier.size(18.dp).align(androidx.compose.ui.Alignment.Center),
            )
        }
    }
}
