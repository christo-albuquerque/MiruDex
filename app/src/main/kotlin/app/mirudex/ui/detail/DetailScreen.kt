package app.mirudex.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import app.mirudex.model.Episode
import app.mirudex.model.EpisodeKey
import app.mirudex.model.ImageConfig
import app.mirudex.model.MediaType
import app.mirudex.model.Season
import app.mirudex.model.TitleDetail
import app.mirudex.model.WatchAvailability
import app.mirudex.model.WatchProvider
import app.mirudex.model.WatchStatus
import app.mirudex.ui.components.ErrorCard
import app.mirudex.ui.lists.AddToListSheet
import app.mirudex.ui.lists.listMembershipLabel
import app.mirudex.ui.theme.LocalMiruColors
import coil3.compose.AsyncImage
import java.util.Locale

/**
 * Detail: metadata, availability, and the whole tracking surface. Seasons expand in place, every
 * episode has a check, and the header shows what is next. Nothing here rewrites state directly; each
 * tap goes through the ViewModel to the database and comes back as a new render.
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
    val snackbarHost = remember { SnackbarHostState() }
    var addToListOpen by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHost.showSnackbar(message)
        viewModel.clearMessage()
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.page)) {
        when {
            state.detail != null -> DetailContent(
                state = state,
                config = config,
                onBack = onBack,
                onToggleWatchlist = viewModel::toggleWatchlist,
                onMarkNext = viewModel::markNext,
                onUnmarkMovie = viewModel::unmarkMovie,
                onStatus = viewModel::setStatus,
                onToggleEpisode = viewModel::toggleEpisode,
                onMarkSeason = viewModel::markSeason,
                onMarkThrough = viewModel::markThrough,
                onEnsureSeason = viewModel::ensureSeasonLoaded,
                onAddToList = {
                    viewModel.clearListNotice()
                    addToListOpen = true
                },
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

        SnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        )
    }

    val detail = state.detail
    if (addToListOpen && detail != null) {
        AddToListSheet(
            title = detail.title,
            lists = state.lists,
            selected = state.listIds,
            notice = state.listNotice,
            onToggle = viewModel::toggleList,
            onCreate = viewModel::createList,
            onDismiss = {
                addToListOpen = false
                viewModel.clearListNotice()
            },
        )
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
    state: DetailUiState,
    config: ImageConfig?,
    onBack: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onMarkNext: () -> Unit,
    onUnmarkMovie: () -> Unit,
    onStatus: (WatchStatus) -> Unit,
    onToggleEpisode: (Int, Int) -> Unit,
    onMarkSeason: (Int) -> Unit,
    onMarkThrough: (Int, Int) -> Unit,
    onEnsureSeason: (Int) -> Unit,
    onAddToList: () -> Unit,
) {
    val detail = state.detail ?: return
    val colors = LocalMiruColors.current
    val expandedSeasons = remember(detail.mediaType, detail.tmdbId) { mutableStateMapOf<Int, Boolean>() }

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
            TrackingHeader(
                state = state,
                onToggleWatchlist = onToggleWatchlist,
                onMarkNext = onMarkNext,
                onUnmarkMovie = onUnmarkMovie,
                onStatus = onStatus,
                onAddToList = onAddToList,
            )

            Spacer(Modifier.height(18.dp))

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

            detail.availability?.takeIf { !it.isEmpty }?.let { availability ->
                AvailabilitySection(availability, config)
                Spacer(Modifier.height(20.dp))
            }

            if (detail.mediaType == MediaType.TV && detail.seasons.isNotEmpty()) {
                SeasonsSection(
                    detail = detail,
                    watched = state.watched,
                    nextEpisode = state.nextEpisode,
                    expanded = expandedSeasons,
                    onToggleExpand = { season ->
                        expandedSeasons[season] = !(expandedSeasons[season] ?: false)
                        if (expandedSeasons[season] == true) onEnsureSeason(season)
                    },
                    onToggleEpisode = onToggleEpisode,
                    onMarkSeason = onMarkSeason,
                    onMarkThrough = onMarkThrough,
                )
                Spacer(Modifier.height(24.dp))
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
private fun TrackingHeader(
    state: DetailUiState,
    onToggleWatchlist: () -> Unit,
    onMarkNext: () -> Unit,
    onUnmarkMovie: () -> Unit,
    onStatus: (WatchStatus) -> Unit,
    onAddToList: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val detail = state.detail ?: return
    val isMovie = detail.mediaType == MediaType.MOVIE

    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = onToggleWatchlist,
            enabled = !state.addingToWatchlist,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.onWatchlist) colors.raised else colors.accent,
                contentColor = if (state.onWatchlist) colors.text else colors.onAccent,
            ),
        ) {
            if (state.addingToWatchlist) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = colors.onAccent,
                )
                Spacer(Modifier.width(10.dp))
                Text("Adding\u2026")
            } else {
                Icon(
                    imageVector = if (state.onWatchlist) Icons.Rounded.Check else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(if (state.onWatchlist) "On your watchlist" else "Add to watchlist")
            }
        }

        if (state.onWatchlist) {
            Spacer(Modifier.width(10.dp))
            val canMark = if (isMovie) !state.watchedMovie else state.nextEpisode != null
            OutlinedButton(
                onClick = { if (isMovie && state.watchedMovie) onUnmarkMovie() else onMarkNext() },
                enabled = canMark || (isMovie && state.watchedMovie),
                modifier = Modifier.height(48.dp),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    when {
                        isMovie && state.watchedMovie -> "Watched"
                        isMovie -> "Mark watched"
                        else -> "Mark next"
                    },
                    color = colors.text,
                )
            }
        }
    }

    Spacer(Modifier.height(10.dp))
    OutlinedButton(
        onClick = onAddToList,
        modifier = Modifier.fillMaxWidth().height(44.dp),
        shape = RoundedCornerShape(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Bookmarks,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = colors.text,
        )
        Spacer(Modifier.width(8.dp))
        Text(listMembershipLabel(state.listIds.size), color = colors.text)
    }

    if (state.addingToWatchlist) {
        val (done, total) = state.seasonProgress ?: (0 to 0)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else done.toFloat() / total },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
            color = colors.accent,
            trackColor = colors.raised,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (total == 0) {
                "Caching this title for offline use\u2026"
            } else {
                "Caching seasons \u00B7 $done of $total"
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }

    if (state.onWatchlist) {
        Spacer(Modifier.height(14.dp))
        StatusRow(current = state.tracked?.status, onStatus = onStatus)

        when {
            // A film has no percentage: it is either watched or it is not.
            isMovie -> {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (state.watchedMovie) {
                        "Watched on this phone \u00B7 tap Watched to undo."
                    } else {
                        "Not watched yet."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }

            state.progress > 0f -> {
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    color = colors.accent,
                    trackColor = colors.raised,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = progressLabel(state),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }

            else -> {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = nextLabel(state),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun StatusRow(current: WatchStatus?, onStatus: (WatchStatus) -> Unit) {
    val colors = LocalMiruColors.current
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            text = statusLabel(current) + "  \u25BE",
            style = MaterialTheme.typography.labelLarge,
            color = colors.accent,
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.accentSoft())
                .clickable { open = true }
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            WatchStatus.entries.forEach { status ->
                DropdownMenuItem(
                    text = { Text(statusLabel(status), color = colors.text) },
                    onClick = {
                        open = false
                        onStatus(status)
                    },
                )
            }
        }
    }
}

@Composable
private fun SeasonsSection(
    detail: TitleDetail,
    watched: Set<EpisodeKey>,
    nextEpisode: Episode?,
    expanded: MutableMap<Int, Boolean>,
    onToggleExpand: (Int) -> Unit,
    onToggleEpisode: (Int, Int) -> Unit,
    onMarkSeason: (Int) -> Unit,
    onMarkThrough: (Int, Int) -> Unit,
) {
    val colors = LocalMiruColors.current
    val nextKey = nextEpisode?.let(EpisodeKey::of)
    val mainSeasons = detail.seasons.filter { it.seasonNumber > 0 }
    val specials = detail.seasons.filter { it.seasonNumber <= 0 }

    Text(
        text = "Seasons",
        style = MaterialTheme.typography.titleMedium,
        color = colors.text,
    )
    Spacer(Modifier.height(10.dp))

    (mainSeasons + specials).forEach { season ->
        SeasonCard(
            season = season,
            isExpanded = expanded[season.seasonNumber] ?: false,
            watched = watched,
            nextKey = nextKey,
            colours = colors,
            onToggleExpand = { onToggleExpand(season.seasonNumber) },
            onToggleEpisode = onToggleEpisode,
            onMarkSeason = { onMarkSeason(season.seasonNumber) },
            onMarkThrough = onMarkThrough,
        )
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun SeasonCard(
    season: Season,
    isExpanded: Boolean,
    watched: Set<EpisodeKey>,
    nextKey: EpisodeKey?,
    colours: app.mirudex.ui.theme.MiruColors,
    onToggleExpand: () -> Unit,
    onToggleEpisode: (Int, Int) -> Unit,
    onMarkSeason: () -> Unit,
    onMarkThrough: (Int, Int) -> Unit,
) {
    val watchedInSeason = season.episodes.count { EpisodeKey.of(it) in watched }
    val isSpecial = season.seasonNumber <= 0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colours.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isSpecial) "Specials" else season.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colours.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        season.episodes.isNotEmpty() ->
                            "$watchedInSeason of ${season.episodes.size} watched"

                        season.episodeCount > 0 ->
                            "${season.episodeCount} ${episodeWord(season.episodeCount)} \u00B7 not cached"

                        else -> "No episodes announced yet"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colours.textSecondary,
                )
            }
            if (!isSpecial && season.episodes.isNotEmpty()) {
                TextButton(onClick = onMarkSeason) {
                    Text("Mark season", color = colours.accent)
                }
            }
            Icon(
                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (isExpanded) "Collapse season" else "Expand season",
                tint = colours.textSecondary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(6.dp))
        }

        if (isExpanded) {
            if (season.episodes.isEmpty()) {
                Text(
                    text = if (season.episodeCount > 0) {
                        "Fetching episodes\u2026"
                    } else {
                        "No episodes announced yet."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colours.textSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            } else {
                season.episodes.forEach { episode ->
                    EpisodeRow(
                        episode = episode,
                        watched = EpisodeKey.of(episode) in watched,
                        isNext = nextKey == EpisodeKey.of(episode),
                        colours = colours,
                        onToggle = { onToggleEpisode(episode.seasonNumber, episode.episodeNumber) },
                        onMarkThrough = {
                            onMarkThrough(episode.seasonNumber, episode.episodeNumber)
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: Episode,
    watched: Boolean,
    isNext: Boolean,
    colours: app.mirudex.ui.theme.MiruColors,
    onToggle: () -> Unit,
    onMarkThrough: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (watched) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (watched) "Mark unwatched" else "Mark watched",
            tint = if (watched) colours.accent else colours.textSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${episode.episodeNumber}. ${episode.title}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (watched) colours.textSecondary else colours.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = episodeMeta(episode)
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = colours.textSecondary.copy(alpha = 0.85f),
                )
            }
        }
        if (isNext) {
            Text(
                text = "NEXT",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colours.onAccent,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(colours.accent)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                Text("\u22EE", color = colours.textSecondary)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Mark all before this", color = colours.text) },
                    onClick = {
                        menuOpen = false
                        onMarkThrough()
                    },
                )
            }
        }
    }
}

@Composable
private fun AvailabilitySection(availability: WatchAvailability, config: ImageConfig?) {
    val colors = LocalMiruColors.current
    Text(
        text = "Where to watch",
        style = MaterialTheme.typography.titleMedium,
        color = colors.text,
    )
    Spacer(Modifier.height(10.dp))
    val groups = buildList {
        if (availability.flatrate.isNotEmpty()) add("Stream" to availability.flatrate)
        if (availability.rent.isNotEmpty()) add("Rent" to availability.rent)
        if (availability.buy.isNotEmpty()) add("Buy" to availability.buy)
    }
    groups.forEach { (label, providers) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.width(48.dp),
            )
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 6.dp),
            ) {
                items(providers.take(8), key = { "$label-${it.id}" }) { provider ->
                    ProviderChip(provider, config)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    Text(
        text = "Availability data by JustWatch",
        style = MaterialTheme.typography.bodySmall,
        color = colors.textSecondary.copy(alpha = 0.7f),
    )
}

@Composable
private fun ProviderChip(provider: WatchProvider, config: ImageConfig?) {
    val colors = LocalMiruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.raised)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        val logo = config?.logo(provider.logoPath)
        if (logo != null) {
            AsyncImage(
                model = logo,
                contentDescription = provider.name,
                modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = provider.name,
            style = MaterialTheme.typography.labelMedium,
            color = colors.text,
            maxLines = 1,
        )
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

private fun statusLabel(status: WatchStatus?): String = when (status) {
    WatchStatus.WATCHING -> "Watching"
    WatchStatus.PLAN_TO_WATCH -> "Plan to watch"
    WatchStatus.PAUSED -> "Paused"
    WatchStatus.COMPLETED -> "Completed"
    null -> "Not tracked"
}

private fun progressLabel(state: DetailUiState): String {
    val percent = (state.progress * 100).toInt()
    val next = state.nextEpisode
    return if (next != null) {
        "$percent% watched \u00B7 up next S${next.seasonNumber} E${next.episodeNumber}"
    } else {
        "$percent% watched \u00B7 all caught up"
    }
}

private fun nextLabel(state: DetailUiState): String {
    val next = state.nextEpisode ?: return "Nothing to mark yet."
    return "Up next \u00B7 S${next.seasonNumber} E${next.episodeNumber} \u00B7 ${next.title}"
}

private fun episodeWord(count: Int): String = if (count == 1) "episode" else "episodes"

private fun episodeMeta(episode: Episode): String {    val parts = mutableListOf<String>()
    episode.airDate?.takeIf { it.length >= 10 }?.let { parts += it }
    episode.runtimeMinutes?.let { parts += runtimeLabel(it) }
    return parts.joinToString("  \u00B7  ")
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
