package app.mirudex.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mirudex.model.CastMember
import app.mirudex.model.ImageConfig
import app.mirudex.model.TitleDetail
import app.mirudex.ui.components.ErrorCard
import app.mirudex.ui.theme.LocalMiruColors
import coil3.compose.AsyncImage
import java.util.Locale

/**
 * Metadata-only detail. Tracking, seasons and episode rows arrive with the Room batch; this screen
 * proves the search result opens, reads well and survives rotation without refetching.
 */
@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val config by viewModel.imageConfig.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize().background(colors.page)) {
        when {
            state.detail != null -> DetailContent(
                detail = state.detail!!,
                config = config,
                onBack = onBack,
            )

            state.error != null -> Column(modifier = Modifier.fillMaxSize()) {
                DetailTopBar(onBack = onBack)
                ErrorCard(
                    error = state.error!!,
                    onRetry = viewModel::load,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.padding(18.dp),
                )
            }

            else -> {
                DetailSkeleton()
                DetailTopBar(onBack = onBack, overlay = true)
            }
        }
    }
}

@Composable
private fun DetailTopBar(onBack: () -> Unit, overlay: Boolean = false) {
    val colors = LocalMiruColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (overlay) Modifier else Modifier.background(colors.page)),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 6.dp, top = 6.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(if (overlay) colors.scrim else Color.Transparent),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = colors.text,
            )
        }
    }
}

@Composable
private fun DetailContent(
    detail: TitleDetail,
    config: ImageConfig?,
    onBack: () -> Unit,
) {
    val colors = LocalMiruColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
        ) {
            AsyncImage(
                model = config?.backdrop(detail.backdropPath) ?: config?.poster(detail.posterPath),
                contentDescription = detail.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().background(colors.raised),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to colors.page.copy(alpha = 0.10f),
                            0.55f to colors.page.copy(alpha = 0.55f),
                            1f to colors.page,
                        ),
                    ),
            )
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 6.dp, top = 6.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(colors.scrim),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.text,
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                    color = colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = metaLine(detail),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }

        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
            val tagline = detail.tagline
            if (!tagline.isNullOrBlank()) {
                Text(
                    text = tagline,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accent,
                )
                Spacer(Modifier.height(12.dp))
            }

            if (detail.genres.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(detail.genres, key = { it.id }) { genre ->
                        Text(
                            text = genre.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.text,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.raised)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            if (detail.overview.isNotBlank()) {
                Text(
                    text = "Overview",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = detail.overview,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(20.dp))
            }

            if (detail.cast.isNotEmpty()) {
                Text(
                    text = "Cast",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(end = 18.dp),
                ) {
                    items(detail.cast, key = { it.id }) { member ->
                        CastCard(member, config)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            Text(
                text = "Metadata provided by TMDB.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary.copy(alpha = 0.75f),
            )
        }
    }
}

@Composable
private fun CastCard(member: CastMember, config: ImageConfig?) {
    val colors = LocalMiruColors.current
    Column(modifier = Modifier.width(84.dp)) {
        AsyncImage(
            model = config?.profile(member.profilePath),
            contentDescription = member.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.raised),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = member.name,
            style = MaterialTheme.typography.labelLarge,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val character = member.character
        if (!character.isNullOrBlank()) {
            Text(
                text = character,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DetailSkeleton() {
    val colors = LocalMiruColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(colors.raised),
        )
        Column(modifier = Modifier.padding(18.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(colors.raised),
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.raised),
            )
            Spacer(Modifier.height(24.dp))
            repeat(4) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(11.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.raised),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp,
                color = colors.accent,
            )
        }
    }
}

private fun metaLine(detail: TitleDetail): String {
    val parts = mutableListOf<String>()
    detail.year?.let { parts += it.toString() }
    detail.seasonCount?.let { count ->
        parts += if (count == 1) "1 season" else "$count seasons"
    }
    if (detail.seasonCount == null) {
        detail.runtimeMinutes?.let { parts += runtimeLabel(it) }
    }
    if (detail.rating > 0.0) {
        parts += "\u2605 " + String.format(Locale.US, "%.1f", detail.rating)
    }
    return parts.joinToString("  \u00B7  ")
}

private fun runtimeLabel(minutes: Int): String {
    if (minutes < 60) return "${minutes}m"
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0) "${hours}h" else "${hours}h ${rest}m"
}
