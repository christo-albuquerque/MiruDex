package app.mirudex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.mirudex.model.LoadError
import app.mirudex.ui.theme.LocalMiruColors

/**
 * One honest error card for every network state. The copy says what happened and offers exactly
 * one next step instead of a dead end.
 */
@Composable
fun ErrorCard(
    error: LoadError,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiruColors.current
    val icon: ImageVector
    val title: String
    val body: String
    val needsSettings: Boolean

    when (error) {
        LoadError.NoKey -> {
            icon = Icons.Rounded.Key
            title = "Add your TMDB key"
            body = "Search needs a key from themoviedb.org. It is stored encrypted on this phone."
            needsSettings = true
        }

        LoadError.InvalidKey -> {
            icon = Icons.Rounded.Key
            title = "TMDB rejected the key"
            body = "Open Settings and check the key, then try again."
            needsSettings = true
        }

        LoadError.Offline -> {
            icon = Icons.Rounded.CloudOff
            title = "You're offline"
            body = "New titles need a connection. Your library still works offline."
            needsSettings = false
        }

        LoadError.RateLimited -> {
            icon = Icons.Rounded.HourglassEmpty
            title = "One moment"
            body = "TMDB is limiting requests. Try again in a few seconds."
            needsSettings = false
        }

        LoadError.NotFound -> {
            icon = Icons.Rounded.SearchOff
            title = "Nothing found"
            body = "That title is not on TMDB."
            needsSettings = false
        }

        LoadError.Server -> {
            icon = Icons.Rounded.ErrorOutline
            title = "TMDB is unavailable"
            body = "The service did not answer. Try again shortly."
            needsSettings = false
        }
    }

    MiruCard(modifier) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.raised),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = if (needsSettings) onOpenSettings else onRetry,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                ),
                modifier = Modifier.fillMaxWidth().height(42.dp),
            ) {
                Text(
                    text = if (needsSettings) "Open Settings" else "Try again",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
