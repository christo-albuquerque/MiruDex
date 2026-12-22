package app.mirudex.ui.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mirudex.model.CastMember
import app.mirudex.model.CustomList
import app.mirudex.model.Episode
import app.mirudex.model.EpisodeKey
import app.mirudex.model.ImageConfig
import app.mirudex.model.LoadError
import app.mirudex.model.MediaType
import app.mirudex.model.Season
import app.mirudex.model.TitleDetail
import app.mirudex.model.WatchAvailability
import app.mirudex.model.WatchProvider
import app.mirudex.model.WatchStatus
import app.mirudex.ui.components.ErrorCard
import app.mirudex.ui.lists.AddToListSheet
import app.mirudex.ui.lists.ListColorDot
import app.mirudex.ui.theme.LocalMiruColors
import coil3.compose.AsyncImage
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Detail as a rounded bottom sheet over whatever screen opened it. The whole thing scrolls as one
 * list and dragging down while it is at the top dismisses it. Every action still goes through the
 * ViewModel to the database and comes back as a new render.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val config by viewModel.imageConfig.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var addToListOpen by remember { mutableStateOf(false) }
    var statusOpen by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHost.showSnackbar(message)
        viewModel.clearMessage()
    }

    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.page,
        contentColor = colors.text,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
            when {
                state.detail != null -> DetailContent(
                    state = state,
                    config = config,
                    onClose = close,
                    onToggleWatchlist = viewModel::toggleWatchlist,
                    onMarkNext = viewModel::markNext,
                    onUnmarkMovie = viewModel::unmarkMovie,
                    onOpenStatus = { if (state.onWatchlist) statusOpen = true },
                    onToggleEpisode = viewModel::toggleEpisode,
                    onMarkSeason = viewModel::markSeason,
                    onMarkThrough = viewModel::markThrough,
                    onEnsureSeason = viewModel::ensureSeasonLoaded,
                    onAddToList = {
                        viewModel.clearListNotice()
                        addToListOpen = true
                    },
                )

                state.error != null -> DetailError(
                    error = state.error!!,
                    onRetry = viewModel::load,
                    onOpenSettings = onOpenSettings,
                    onClose = close,
                )

                else -> DetailSkeleton()
            }

            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding(),
            )
        }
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

    val tracked = state.tracked
    if (statusOpen && tracked != null) {
        StatusSheet(
            current = tracked.status,
            onPick = { status ->
                statusOpen = false
                viewModel.setStatus(status)
            },
            onRemove = {
                statusOpen = false
                viewModel.toggleWatchlist()
            },
            onDismiss = { statusOpen = false },
        )
    }
}

@Composable
private fun DetailContent(
    state: DetailUiState,
    config: ImageConfig?,
    onClose: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onMarkNext: () -> Unit,
    onUnmarkMovie: () -> Unit,
    onOpenStatus: () -> Unit,
    onToggleEpisode: (Int, Int) -> Unit,
    onMarkSeason: (Int) -> Unit,
    onMarkThrough: (Int, Int) -> Unit,
    onEnsureSeason: (Int) -> Unit,
    onAddToList: () -> Unit,
) {
    val detail = state.detail ?: return
    val colors = LocalMiruColors.current
    val expandedSeasons = remember(detail.mediaType, detail.tmdbId) { mutableStateMapOf<Int, Boolean>() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item(key = "hero") {
            DetailHero(detail = detail, config = config, onClose = onClose)
        }

        item(key = "tracking") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(top = 6.dp),
            ) {
                TrackingHeader(
                    state = state,
                    onToggleWatchlist = onToggleWatchlist,
                    onMarkNext = onMarkNext,
                    onUnmarkMovie = onUnmarkMovie,
                    onOpenStatus = onOpenStatus,
                    onAddToList = onAddToList,
                )
            }
        }

        if (detail.overview.isNotBlank()) {
            item(key = "overview") {
                OverviewSection(
                    overview = detail.overview,
                    stateKey = "${detail.mediaType.wire}:${detail.tmdbId}",
                )
            }
        }

        if (detail.mediaType == MediaType.TV && detail.seasons.isNotEmpty()) {
            item(key = "seasons") {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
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
                }
            }
        }

        if (detail.genres.isNotEmpty()) {
            item(key = "genres") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 2.dp),
                    modifier = Modifier.padding(bottom = 20.dp),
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
            }
        }

        if (detail.cast.isNotEmpty()) {
            item(key = "cast") {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                    Text(
                        text = "Cast",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp),
                    ) {
                        items(detail.cast, key = { it.id }) { member ->
                            CastCard(member, config)
                        }
                    }
                }
            }
        }

        detail.availability?.takeIf { it.flatrate.isNotEmpty() }?.let { availability ->
            item(key = "watch") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 24.dp),
                ) {
                    AvailabilitySection(availability, config)
                }
            }
        }
    }
}

@Composable
private fun DetailHero(detail: TitleDetail, config: ImageConfig?, onClose: () -> Unit) {
    val colors = LocalMiruColors.current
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
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.scrim),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close",
                tint = colors.text,
                modifier = Modifier.size(20.dp),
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
            val tagline = detail.tagline
            if (!tagline.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = tagline,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.accent,
                )
            }
        }
    }
}

@Composable
private fun OverviewSection(overview: String, stateKey: String) {
    val colors = LocalMiruColors.current
    var expanded by rememberSaveable(stateKey) { mutableStateOf(false) }
    var overflowing by remember(stateKey) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(top = 20.dp, bottom = 18.dp),
    ) {
        Text(
            text = "Overview",
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = overview,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (!expanded) overflowing = result.hasVisualOverflow
            },
        )
        if (overflowing || expanded) {
            Text(
                text = if (expanded) "Show less" else "Show more",
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(top = 8.dp, end = 8.dp, bottom = 2.dp),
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
    onOpenStatus: () -> Unit,
    onAddToList: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val detail = state.detail ?: return
    val isMovie = detail.mediaType == MediaType.MOVIE
    val tracked = state.tracked

    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusButton(
            status = tracked?.status,
            adding = state.addingToWatchlist,
            onClick = onToggleWatchlist,
            onLongClick = if (tracked != null) onOpenStatus else null,
            modifier = Modifier.weight(1f).height(48.dp),
        )

        if (tracked != null) {
            Spacer(Modifier.width(10.dp))
            val canMark = if (isMovie) !state.watchedMovie else state.nextEpisode != null
            OutlinedButton(
                onClick = { if (isMovie && state.watchedMovie) onUnmarkMovie() else onMarkNext() },
                enabled = canMark || (isMovie && state.watchedMovie),
                modifier = Modifier.height(48.dp),
                shape = RoundedCornerShape(12.dp),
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

    if (tracked != null) {
        when {
            // A film has no percentage: it is either watched or it is not.
            isMovie -> {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (state.watchedMovie) {
                        "Watched \u00B7 tap Watched to undo."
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

    Spacer(Modifier.height(14.dp))
    ListChipsRow(
        lists = state.lists.filter { it.id in state.listIds },
        onEdit = onAddToList,
    )
    Spacer(Modifier.height(4.dp))
}

/**
 * The one button that carries the watchlist state. A tap adds the title or removes it again;
 * holding it on a tracked title opens the status picker. The tint is the fixed status colour,
 * never the app accent.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatusButton(
    status: WatchStatus?,
    adding: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMiruColors.current
    val tone = colors.statusColor(status)
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(tone.copy(alpha = if (status == null) 0.14f else 0.18f))
            .combinedClickable(
                enabled = !adding,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp),
        ) {
            if (adding) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = colors.onAccent,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Adding\u2026",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.text,
                    maxLines = 1,
                )
            } else {
                Icon(
                    imageVector = statusIcon(status),
                    contentDescription = null,
                    tint = tone,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusLabel(status),
                    style = MaterialTheme.typography.labelLarge,
                    color = tone,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListChipsRow(lists: List<CustomList>, onEdit: () -> Unit) {
    val colors = LocalMiruColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lists.isEmpty()) {
            Text(
                text = "Not in any list",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
        } else {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                lists.forEach { list ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.raised)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        ListColorDot(list.color, size = 8.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = list.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.raised)
                .clickable(onClick = onEdit),
        ) {
            Icon(
                imageVector = Icons.Rounded.Bookmarks,
                contentDescription = "Edit lists",
                tint = colors.text,
                modifier = Modifier.size(20.dp),
            )
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(11.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatusSheet(
    current: WatchStatus,
    onPick: (WatchStatus) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
        ) {
            Text(
                text = "Watch status",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.text,
                modifier = Modifier.padding(start = 8.dp, top = 2.dp, bottom = 8.dp),
            )

            statusPickerOrder.forEach { status ->
                val tone = colors.statusColor(status)
                val selected = status == current
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPick(status) }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = statusIcon(status),
                        contentDescription = null,
                        tint = tone,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = statusLabel(status),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Current status",
                            tint = tone,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = colors.divider)
            Spacer(Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onRemove)
                    .padding(horizontal = 10.dp, vertical = 14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = colors.negative,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Remove from watchlist",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.negative,
                )
            }
        }
    }
}

private val statusPickerOrder = listOf(
    WatchStatus.PLAN_TO_WATCH,
    WatchStatus.WATCHING,
    WatchStatus.PAUSED,
    WatchStatus.STOPPED,
    WatchStatus.COMPLETED,
)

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
    Spacer(Modifier.height(6.dp))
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
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 6.dp),
    ) {
        items(availability.flatrate.take(8), key = { it.id }) { provider ->
            ProviderChip(provider, config)
        }
    }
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
private fun DetailError(
    error: LoadError,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalMiruColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = colors.text,
                )
            }
        }
        ErrorCard(
            error = error,
            onRetry = onRetry,
            onOpenSettings = onOpenSettings,
            modifier = Modifier.padding(18.dp),
        )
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
    WatchStatus.STOPPED -> "Stopped"
    WatchStatus.COMPLETED -> "Completed"
    null -> "Add to Watchlist"
}

private fun statusIcon(status: WatchStatus?): ImageVector = when (status) {
    WatchStatus.WATCHING -> Icons.Rounded.Tv
    WatchStatus.PLAN_TO_WATCH -> Icons.Rounded.Assignment
    WatchStatus.PAUSED -> Icons.Rounded.Pause
    WatchStatus.STOPPED -> Icons.Rounded.Close
    WatchStatus.COMPLETED -> Icons.Rounded.CheckCircle
    null -> Icons.Rounded.Add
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

private fun episodeMeta(episode: Episode): String {
    val parts = mutableListOf<String>()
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
