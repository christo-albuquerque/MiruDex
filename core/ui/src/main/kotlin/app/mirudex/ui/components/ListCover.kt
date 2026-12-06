package app.mirudex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.mirudex.ui.theme.listColor
import coil3.compose.AsyncImage

/**
 * A list cover made from up to four posters. Missing artwork is a tinted block rather than a hole,
 * so an empty or partly filled list still has a recognisable colour.
 */
@Composable
fun ListCover(
    paths: List<String>,
    color: Long,
    modifier: Modifier = Modifier,
) {
    val tint = listColor(color)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(tint.copy(alpha = 0.18f)),
    ) {
        when {
            paths.isEmpty() -> Icon(
                imageVector = Icons.Rounded.Bookmarks,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.align(Alignment.Center).size(34.dp),
            )

            paths.size == 1 -> CoverCell(paths[0], tint, Modifier.fillMaxSize())

            else -> Row(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.weight(1f)) {
                    CoverCell(paths.getOrNull(0), tint, Modifier.weight(1f))
                    CoverCell(paths.getOrNull(2), tint, Modifier.weight(1f))
                }
                Column(modifier = Modifier.weight(1f)) {
                    CoverCell(paths.getOrNull(1), tint, Modifier.weight(1f))
                    CoverCell(paths.getOrNull(3), tint, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CoverCell(path: String?, tint: Color, modifier: Modifier) {
    if (path == null) {
        Box(modifier.background(tint.copy(alpha = 0.30f)))
    } else {
        AsyncImage(
            model = path,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.background(tint.copy(alpha = 0.15f)),
        )
    }
}
