package app.mirudex.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mirudex.model.CustomList
import app.mirudex.model.HomeCard
import app.mirudex.model.HomeFeed
import app.mirudex.model.HomeSection
import app.mirudex.model.ImageConfig
import app.mirudex.model.MediaKey
import app.mirudex.model.MediaType
import app.mirudex.model.RecentWatch
import app.mirudex.model.TitleSummary
import app.mirudex.model.WatchStatus
import app.mirudex.model.parseAirDate
import app.mirudex.ui.components.MarkWatchedButton
import app.mirudex.ui.components.MiruCard
import app.mirudex.ui.components.PosterCard
import app.mirudex.ui.components.PosterSkeleton
import app.mirudex.ui.components.SettingsRow
import app.mirudex.ui.components.ListCover
import app.mirudex.ui.lists.titleCountLabel
import app.mirudex.ui.theme.LocalMiruColors
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val badgeDate: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

/**
 * The single Home page: a hero, the local rails that make the offline library reachable, then the
 * two discovery rails that quietly disappear when there is no key or no network.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenLists: () -> Unit,
    onOpenList: (Long) -> Unit,
    onOpenDetail: (MediaType, Int) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val imageConfig by viewModel.imageConfig.collectAsStateWithLifecycle()
    val colors = LocalMiruColors.current
    val snackbar = remember { SnackbarHostState() }
    val today = remember { LocalDate.now() }

    var seeAll by remember { mutableStateOf<SeeAll?>(null) }
    var showSort by remember { mutableStateOf(false) }
    var sortName by rememberSaveable { mutableStateOf(WatchlistSort.RECENT.name) }
    val sort = WatchlistSort.valueOf(sortName)
    val watchlist = remember(state.feed.watchlist, sort) { sortWatchlist(state.feed.watchlist, sort) }

    val message = state.message
    LaunchedEffect(message, state.undo) {
        if (message == null) return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = message,
            actionLabel = if (state.undo != null) "Undo" else null,
            withDismissAction = true,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undo() else viewModel.clearMessage()
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.page)) {
        Column(modifier = Modifier.fillMaxSize()) {
            HomeTopBar(
                onSearch = onOpenSearch,
                onOpenLists = onOpenLists,
                onOpenSettings = onOpenSettings,
            )

            if (state.loading && state.feed.isEmpty) {
                HomeSkeleton()
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    item(key = "hero") {
                        HeroSection(
                            card = state.feed.hero,
                            imageConfig = imageConfig,
                            today = today,
                            pending = state.pending,
                            onBrowse = onOpenSearch,
                            onOpenDetail = onOpenDetail,
                            onMark = viewModel::markNext,
                        )
                    }

                    if (state.feed.isEmpty) {
                        item(key = "empty") { EmptyLibraryCard(onBrowse = onOpenSearch) }
                    }

                    val layout = state.layout
                    val skeletonHost = listOf(HomeSection.TRENDING, HomeSection.POPULAR)
                        .firstOrNull { !layout.isHidden(it) }

                    layout.visible().forEach { section ->
                        when (section) {
                            HomeSection.CONTINUE_WATCHING -> if (
                                state.feed.continueWatching.isNotEmpty()
                            ) {
                                item(key = section.id) {
                                    if (layout.isCollapsed(section)) {
                                        RailHeader(
                                            title = section.label,
                                            collapsed = true,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                        )
                                    } else {
                                        ContinueRail(
                                            title = section.label,
                                            cards = state.feed.continueWatching,
                                            imageConfig = imageConfig,
                                            today = today,
                                            pending = state.pending,
                                            onOpenDetail = onOpenDetail,
                                            onMark = viewModel::markNext,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                            onSeeAll = if (state.feed.continueWatching.size > 8) {
                                                {
                                                    seeAll = SeeAll.Local(
                                                        section.label,
                                                        state.feed.continueWatching,
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }

                            HomeSection.PICK_IT_BACK_UP -> if (
                                state.feed.pickItBackUp.isNotEmpty()
                            ) {
                                item(key = section.id) {
                                    if (layout.isCollapsed(section)) {
                                        RailHeader(
                                            title = section.label,
                                            collapsed = true,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                        )
                                    } else {
                                        ContinueRail(
                                            title = section.label,
                                            cards = state.feed.pickItBackUp,
                                            imageConfig = imageConfig,
                                            today = today,
                                            pending = state.pending,
                                            onOpenDetail = onOpenDetail,
                                            onMark = viewModel::markNext,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                            onSeeAll = if (state.feed.pickItBackUp.size > 8) {
                                                {
                                                    seeAll = SeeAll.Local(
                                                        section.label,
                                                        state.feed.pickItBackUp,
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }

                            HomeSection.UP_NEXT -> if (state.feed.upNext.isNotEmpty()) {
                                item(key = section.id) {
                                    if (layout.isCollapsed(section)) {
                                        RailHeader(
                                            title = section.label,
                                            collapsed = true,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                        )
                                    } else {
                                        PosterRail(
                                            title = section.label,
                                            cards = state.feed.upNext,
                                            imageConfig = imageConfig,
                                            today = today,
                                            pending = state.pending,
                                            badge = { dateLabel(it.nextAirDate) },
                                            onOpenDetail = onOpenDetail,
                                            onMark = viewModel::markNext,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                            onSeeAll = if (state.feed.upNext.size > 8) {
                                                {
                                                    seeAll = SeeAll.Local(
                                                        section.label,
                                                        state.feed.upNext,
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }

                            HomeSection.WATCHLIST -> if (watchlist.isNotEmpty()) {
                                item(key = section.id) {
                                    if (layout.isCollapsed(section)) {
                                        RailHeader(
                                            title = section.label,
                                            collapsed = true,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                        )
                                    } else {
                                        PosterRail(
                                            title = section.label,
                                            cards = watchlist,
                                            imageConfig = imageConfig,
                                            today = today,
                                            pending = state.pending,
                                            badge = { if (it.isMovie) "FILM" else "TV" },
                                            onOpenDetail = onOpenDetail,
                                            onMark = viewModel::markNext,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                            headerAction = {
                                                IconButton(
                                                    onClick = { showSort = true },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Sort,
                                                        contentDescription = "Sort watchlist",
                                                        tint = colors.textSecondary,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            },
                                            onSeeAll = if (watchlist.size > 8) {
                                                {
                                                    seeAll = SeeAll.Local(
                                                        section.label,
                                                        watchlist,
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }

                            HomeSection.LISTS -> if (state.lists.isNotEmpty()) {
                                item(key = section.id) {
                                    if (layout.isCollapsed(section)) {
                                        RailHeader(
                                            title = section.label,
                                            collapsed = true,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                        )
                                    } else {
                                        ListsRail(
                                            lists = state.lists,
                                            imageConfig = imageConfig,
                                            onOpenList = onOpenList,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                            onSeeAll = onOpenLists,
                                        )
                                    }
                                }
                            }

                            HomeSection.AIRING_THIS_WEEK -> if (
                                state.feed.airingThisWeek.isNotEmpty()
                            ) {
                                item(key = section.id) {
                                    if (layout.isCollapsed(section)) {
                                        RailHeader(
                                            title = section.label,
                                            collapsed = true,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                        )
                                    } else {
                                        PosterRail(
                                            title = section.label,
                                            cards = state.feed.airingThisWeek,
                                            imageConfig = imageConfig,
                                            today = today,
                                            pending = state.pending,
                                            badge = { dateLabel(it.nextAirDate) },
                                            onOpenDetail = onOpenDetail,
                                            onMark = viewModel::markNext,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                            onSeeAll = if (state.feed.airingThisWeek.size > 8) {
                                                {
                                                    seeAll = SeeAll.Local(
                                                        section.label,
                                                        state.feed.airingThisWeek,
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }

                            HomeSection.RECENTLY_WATCHED -> if (
                                state.feed.recentlyWatched.isNotEmpty()
                            ) {
                                item(key = section.id) {
                                    if (layout.isCollapsed(section)) {
                                        RailHeader(
                                            title = section.label,
                                            collapsed = true,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                        )
                                    } else {
                                        RecentRail(
                                            items = state.feed.recentlyWatched,
                                            imageConfig = imageConfig,
                                            today = today,
                                            onOpenDetail = onOpenDetail,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                            onSeeAll = if (state.feed.recentlyWatched.size > 8) {
                                                {
                                                    seeAll = SeeAll.Recent(
                                                        section.label,
                                                        state.feed.recentlyWatched,
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }

                            HomeSection.TRENDING -> if (state.trending.isNotEmpty()) {
                                item(key = section.id) {
                                    if (layout.isCollapsed(section)) {
                                        RailHeader(
                                            title = section.label,
                                            collapsed = true,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                        )
                                    } else {
                                        DiscoveryRail(
                                            title = section.label,
                                            items = state.trending,
                                            imageConfig = imageConfig,
                                            onOpenDetail = onOpenDetail,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                            onSeeAll = {
                                                seeAll = SeeAll.Remote(
                                                    section.label,
                                                    state.trending,
                                                )
                                            },
                                        )
                                    }
                                }
                            } else if (
                                skeletonHost == section &&
                                !layout.isCollapsed(section) &&
                                state.loadingNetwork &&
                                state.popular.isEmpty()
                            ) {
                                item(key = "network-skeleton") { SkeletonRail() }
                            }

                            HomeSection.POPULAR -> if (state.popular.isNotEmpty()) {
                                item(key = section.id) {
                                    if (layout.isCollapsed(section)) {
                                        RailHeader(
                                            title = section.label,
                                            collapsed = true,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                        )
                                    } else {
                                        DiscoveryRail(
                                            title = section.label,
                                            items = state.popular,
                                            imageConfig = imageConfig,
                                            onOpenDetail = onOpenDetail,
                                            onToggle = { viewModel.toggleCollapsed(section) },
                                            onSeeAll = {
                                                seeAll = SeeAll.Remote(
                                                    section.label,
                                                    state.popular,
                                                )
                                            },
                                        )
                                    }
                                }
                            } else if (
                                skeletonHost == section &&
                                !layout.isCollapsed(section) &&
                                state.loadingNetwork &&
                                state.trending.isEmpty()
                            ) {
                                item(key = "network-skeleton") { SkeletonRail() }
                            }

                            HomeSection.SUMMARY -> item(key = section.id) {
                                LibrarySummary(state.feed, onOpenStats)
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        )
    }

    seeAll?.let { data ->
        SeeAllSheet(
            data = data,
            imageConfig = imageConfig,
            today = today,
            pending = state.pending,
            onDismiss = { seeAll = null },
            onOpenDetail = { mediaType, tmdbId ->
                seeAll = null
                onOpenDetail(mediaType, tmdbId)
            },
            onMark = viewModel::markNext,
        )
    }

    if (showSort) {
        SortSheet(
            sort = sort,
            onSelect = { sortName = it.name },
            onDismiss = { showSort = false },
        )
    }
}

@Composable
private fun HomeTopBar(
    onSearch: () -> Unit,
    onOpenLists: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = LocalMiruColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Wordmark()
        Spacer(Modifier.width(12.dp))
        Surface(
            onClick = onSearch,
            shape = CircleShape,
            color = colors.raised,
            modifier = Modifier.weight(1f).height(42.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = onOpenLists, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = Icons.Rounded.Bookmarks,
                contentDescription = "Lists",
                tint = colors.text,
                modifier = Modifier.size(22.dp),
            )
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Settings",
                tint = colors.text,
                modifier = Modifier.size(23.dp),
            )
        }
    }
}

@Composable
private fun Wordmark() {
    val colors = LocalMiruColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(24.dp).clip(CircleShape).background(colors.accent),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.text)) { append("Miru") }
                withStyle(SpanStyle(color = colors.accent)) { append("Dex") }
            },
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Black,
                fontSize = 21.sp,
                letterSpacing = (-0.5).sp,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun HeroSection(
    card: HomeCard?,
    imageConfig: ImageConfig?,
    today: LocalDate,
    pending: Set<MediaKey>,
    onBrowse: () -> Unit,
    onOpenDetail: (MediaType, Int) -> Unit,
    onMark: (HomeCard) -> Unit,
) {
    if (card == null) {
        WelcomeHero(onBrowse = onBrowse)
    } else {
        LibraryHero(
            card = card,
            imageConfig = imageConfig,
            today = today,
            pending = pending,
            onOpenDetail = onOpenDetail,
            onMark = onMark,
        )
    }
}

@Composable
private fun WelcomeHero(onBrowse: () -> Unit) {
    val colors = LocalMiruColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(colors.accentSoft(0.32f), colors.surface, colors.page),
                ),
            )
            .padding(20.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayCircle,
            contentDescription = null,
            tint = colors.accent.copy(alpha = 0.10f),
            modifier = Modifier
                .size(190.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 34.dp, y = 40.dp),
        )
        Column {
            Text(
                text = "YOUR LIBRARY",
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Every episode,\none place.",
                style = MaterialTheme.typography.displaySmall,
                color = colors.text,
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onBrowse,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                modifier = Modifier.height(42.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(text = "Find something to watch", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun LibraryHero(
    card: HomeCard,
    imageConfig: ImageConfig?,
    today: LocalDate,
    pending: Set<MediaKey>,
    onOpenDetail: (MediaType, Int) -> Unit,
    onMark: (HomeCard) -> Unit,
) {
    val colors = LocalMiruColors.current
    val image = imageConfig?.backdrop(card.backdropPath) ?: imageConfig?.poster(card.posterPath)
    val canMark = canMark(card, today)
    val key = MediaKey(card.mediaType, card.tmdbId)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.raised)
            .clickable { onOpenDetail(card.mediaType, card.tmdbId) },
    ) {
        AsyncImage(
            model = image,
            contentDescription = card.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.42f to colors.scrim,
                        1f to colors.page,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Text(
                text = heroLabel(card, today),
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = card.title,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = heroSubtitle(card, today),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!card.isMovie && card.progress > 0f) {
                Spacer(Modifier.height(10.dp))
                HeroProgress(progress = card.progress, modifier = Modifier.fillMaxWidth(0.72f))
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { onOpenDetail(card.mediaType, card.tmdbId) },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            card.status == WatchStatus.WATCHING && card.hasNext -> "Continue"
                            card.status == WatchStatus.PLAN_TO_WATCH -> "Start"
                            else -> "Open"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                if (canMark) {
                    Spacer(Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = { onMark(card) },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (card.isMovie) "Watched" else "Mark ${card.episodeLabel}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
        if (card.isNewEpisode(today)) {
            CardBadge(
                text = "NEW",
                modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
            )
        }
        if (key in pending) {
            MarkWatchedButton(
                title = card.title,
                pending = true,
                onClick = {},
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            )
        }
    }
}

@Composable
private fun ContinueRail(
    title: String,
    cards: List<HomeCard>,
    imageConfig: ImageConfig?,
    today: LocalDate,
    pending: Set<MediaKey>,
    onOpenDetail: (MediaType, Int) -> Unit,
    onMark: (HomeCard) -> Unit,
    onToggle: () -> Unit,
    onSeeAll: (() -> Unit)?,
) {
    RailHeader(title = title, onToggle = onToggle, onSeeAll = onSeeAll)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(cards, key = { "${it.mediaType.wire}:${it.tmdbId}" }) { card ->
            ContinueCard(
                card = card,
                imageConfig = imageConfig,
                today = today,
                pending = MediaKey(card.mediaType, card.tmdbId) in pending,
                onOpen = { onOpenDetail(card.mediaType, card.tmdbId) },
                onMark = { onMark(card) },
            )
        }
    }
}

@Composable
private fun ContinueCard(
    card: HomeCard,
    imageConfig: ImageConfig?,
    today: LocalDate,
    pending: Boolean,
    onOpen: () -> Unit,
    onMark: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val image = imageConfig?.backdrop(card.backdropPath) ?: imageConfig?.poster(card.posterPath)
    Box(
        modifier = Modifier
            .width(248.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.raised)
            .clickable(onClick = onOpen),
    ) {
        AsyncImage(
            model = image,
            contentDescription = card.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.5f to colors.scrim,
                        1f to colors.page.copy(alpha = 0.96f),
                    ),
                ),
        )
        if (card.isNewEpisode(today)) {
            CardBadge(text = "NEW", modifier = Modifier.align(Alignment.TopStart).padding(9.dp))
        }
        if (canMark(card, today)) {
            MarkWatchedButton(
                title = card.title,
                pending = pending,
                onClick = onMark,
                modifier = Modifier.align(Alignment.TopEnd).padding(7.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOfNotNull(card.episodeLabel, card.nextEpisodeTitle)
                .joinToString(" \u00B7 ")
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (card.progress > 0f) {
                Spacer(Modifier.height(8.dp))
                HeroProgress(progress = card.progress, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun PosterRail(
    title: String,
    cards: List<HomeCard>,
    imageConfig: ImageConfig?,
    today: LocalDate,
    pending: Set<MediaKey>,
    badge: (HomeCard) -> String?,
    onOpenDetail: (MediaType, Int) -> Unit,
    onMark: (HomeCard) -> Unit,
    onToggle: () -> Unit,
    headerAction: (@Composable () -> Unit)? = null,
    onSeeAll: (() -> Unit)? = null,
) {
    RailHeader(
        title = title,
        headerAction = headerAction,
        onToggle = onToggle,
        onSeeAll = onSeeAll,
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(cards, key = { "${it.mediaType.wire}:${it.tmdbId}" }) { card ->
            val key = MediaKey(card.mediaType, card.tmdbId)
            val markable = canMark(card, today)
            PosterCard(
                title = card.title,
                imageUrl = imageConfig?.poster(card.posterPath),
                year = card.year,
                badge = badge(card),
                progress = if (!card.isMovie && card.status == WatchStatus.WATCHING) {
                    card.progress
                } else {
                    null
                },
                action = if (markable) {
                    {
                        MarkWatchedButton(
                            title = card.title,
                            pending = key in pending,
                            onClick = { onMark(card) },
                        )
                    }
                } else {
                    null
                },
                onClick = { onOpenDetail(card.mediaType, card.tmdbId) },
                modifier = Modifier.width(118.dp),
            )
        }
    }
}

@Composable
private fun RecentRail(
    items: List<RecentWatch>,
    imageConfig: ImageConfig?,
    today: LocalDate,
    onOpenDetail: (MediaType, Int) -> Unit,
    onToggle: () -> Unit,
    onSeeAll: (() -> Unit)?,
) {
    RailHeader(title = "Recently Watched", onToggle = onToggle, onSeeAll = onSeeAll)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { "${it.mediaType.wire}:${it.tmdbId}" }) { item ->
            PosterCard(
                title = item.title,
                imageUrl = imageConfig?.poster(item.posterPath),
                year = item.year,
                badge = relativeDay(item.watchedAt, today),
                onClick = { onOpenDetail(item.mediaType, item.tmdbId) },
                modifier = Modifier.width(118.dp),
            )
        }
    }
}

@Composable
private fun ListsRail(
    lists: List<CustomList>,
    imageConfig: ImageConfig?,
    onOpenList: (Long) -> Unit,
    onToggle: () -> Unit,
    onSeeAll: () -> Unit,
) {
    val colors = LocalMiruColors.current
    RailHeader(
        title = "My Lists",
        onToggle = onToggle,
        onSeeAll = onSeeAll,
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(lists, key = { it.id }) { list ->
            Column(
                modifier = Modifier
                    .width(150.dp)
                    .clickable { onOpenList(list.id) },
            ) {
                ListCover(
                    paths = list.posterPaths.mapNotNull { imageConfig?.poster(it) },
                    color = list.color,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.4f),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = list.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = titleCountLabel(list.itemCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DiscoveryRail(
    title: String,
    items: List<TitleSummary>,
    imageConfig: ImageConfig?,
    onOpenDetail: (MediaType, Int) -> Unit,
    onToggle: () -> Unit,
    onSeeAll: (() -> Unit)?,
) {
    RailHeader(title = title, onToggle = onToggle, onSeeAll = onSeeAll)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { "${it.mediaType.wire}:${it.tmdbId}" }) { item ->
            PosterCard(
                title = item.title,
                imageUrl = imageConfig?.poster(item.posterPath),
                year = item.year,
                badge = item.rating.takeIf { it > 0.0 }?.let {
                    String.format(Locale.getDefault(), "%.1f", it)
                },
                onClick = { onOpenDetail(item.mediaType, item.tmdbId) },
                modifier = Modifier.width(118.dp),
            )
        }
    }
}

@Composable
private fun RailHeader(
    title: String,
    collapsed: Boolean = false,
    headerAction: (@Composable () -> Unit)? = null,
    onToggle: (() -> Unit)? = null,
    onSeeAll: (() -> Unit)? = null,
) {
    val colors = LocalMiruColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .then(
                    if (onToggle != null) {
                        Modifier.clickable(onClick = onToggle)
                    } else {
                        Modifier
                    },
                )
                .padding(vertical = 4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.text,
            )
            if (onToggle != null) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (collapsed) {
                        Icons.Rounded.ExpandMore
                    } else {
                        Icons.Rounded.ExpandLess
                    },
                    contentDescription = if (collapsed) "Expand $title" else "Collapse $title",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (headerAction != null && !collapsed) headerAction()
        if (onSeeAll != null && !collapsed) {
            Text(
                text = "See all",
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun HeroProgress(progress: Float, modifier: Modifier = Modifier) {
    val colors = LocalMiruColors.current
    Box(
        modifier = modifier
            .height(4.dp)
            .clip(CircleShape)
            .background(colors.text.copy(alpha = 0.24f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(colors.accent),
        )
    }
}

@Composable
private fun CardBadge(text: String, modifier: Modifier = Modifier) {
    val colors = LocalMiruColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = colors.text,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.scrim)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun LibrarySummary(feed: HomeFeed, onOpenStats: () -> Unit) {
    MiruCard(modifier = Modifier.padding(horizontal = 18.dp).clickable(onClick = onOpenStats)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Stat(value = feed.showCount.toString(), label = "Shows", modifier = Modifier.weight(1f))
            StatDivider()
            Stat(value = feed.movieCount.toString(), label = "Movies", modifier = Modifier.weight(1f))
            StatDivider()
            Stat(
                value = feed.watchedEpisodeCount.toString(),
                label = "Episodes",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = LocalMiruColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.text,
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(30.dp)
            .background(LocalMiruColors.current.divider),
    )
}

@Composable
private fun EmptyLibraryCard(onBrowse: () -> Unit) {
    val colors = LocalMiruColors.current
    MiruCard(modifier = Modifier.padding(horizontal = 18.dp)) {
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
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nothing tracked yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Shows and films you add will appear here with the next episode ready.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onBrowse,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier.height(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(text = "Find something to watch", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun HomeSkeleton() {
    val colors = LocalMiruColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.raised),
            )
        }
        item { SkeletonRail() }
        item { SkeletonRail() }
    }
}

@Composable
private fun SkeletonRail() {
    val colors = LocalMiruColors.current
    Column {
        Box(
            modifier = Modifier
                .padding(horizontal = 18.dp)
                .fillMaxWidth(0.4f)
                .height(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.raised),
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(3) {
                PosterSkeleton(modifier = Modifier.width(118.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeeAllSheet(
    data: SeeAll,
    imageConfig: ImageConfig?,
    today: LocalDate,
    pending: Set<MediaKey>,
    onDismiss: () -> Unit,
    onOpenDetail: (MediaType, Int) -> Unit,
    onMark: (HomeCard) -> Unit,
) {
    val colors = LocalMiruColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        contentColor = colors.text,
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.84f)) {
            Text(
                text = data.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.text,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                when (data) {
                    is SeeAll.Local -> gridItems(
                        items = data.cards,
                        key = { "${it.mediaType.wire}:${it.tmdbId}" },
                    ) { card ->
                        val key = MediaKey(card.mediaType, card.tmdbId)
                        PosterCard(
                            title = card.title,
                            imageUrl = imageConfig?.poster(card.posterPath),
                            year = card.year,
                            badge = if (card.isMovie) "FILM" else "TV",
                            progress = if (!card.isMovie && card.status == WatchStatus.WATCHING) {
                                card.progress
                            } else {
                                null
                            },
                            action = if (canMark(card, today)) {
                                {
                                    MarkWatchedButton(
                                        title = card.title,
                                        pending = key in pending,
                                        onClick = { onMark(card) },
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = { onOpenDetail(card.mediaType, card.tmdbId) },
                        )
                    }

                    is SeeAll.Recent -> gridItems(
                        items = data.items,
                        key = { "${it.mediaType.wire}:${it.tmdbId}" },
                    ) { item ->
                        PosterCard(
                            title = item.title,
                            imageUrl = imageConfig?.poster(item.posterPath),
                            year = item.year,
                            badge = relativeDay(item.watchedAt, today),
                            onClick = { onOpenDetail(item.mediaType, item.tmdbId) },
                        )
                    }

                    is SeeAll.Remote -> gridItems(
                        items = data.items,
                        key = { "${it.mediaType.wire}:${it.tmdbId}" },
                    ) { item ->
                        PosterCard(
                            title = item.title,
                            imageUrl = imageConfig?.poster(item.posterPath),
                            year = item.year,
                            badge = item.rating.takeIf { it > 0.0 }?.let {
                                String.format(Locale.getDefault(), "%.1f", it)
                            },
                            onClick = { onOpenDetail(item.mediaType, item.tmdbId) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortSheet(
    sort: WatchlistSort,
    onSelect: (WatchlistSort) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMiruColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        contentColor = colors.text,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
            Text(
                text = "Sort watchlist",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.text,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )
            WatchlistSort.entries.forEach { option ->
                SettingsRow(
                    title = option.label,
                    onClick = {
                        onSelect(option)
                        onDismiss()
                    },
                    trailing = if (sort == option) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

private sealed interface SeeAll {
    val title: String

    data class Local(override val title: String, val cards: List<HomeCard>) : SeeAll

    data class Recent(override val title: String, val items: List<RecentWatch>) : SeeAll

    data class Remote(override val title: String, val items: List<TitleSummary>) : SeeAll
}

private enum class WatchlistSort(val label: String) {
    RECENT("Recently added"),
    TITLE("Title A\u2013Z"),
    YEAR("Newest release"),
}

private fun sortWatchlist(cards: List<HomeCard>, sort: WatchlistSort): List<HomeCard> =
    when (sort) {
        WatchlistSort.RECENT -> cards.sortedByDescending { it.addedAt }
        WatchlistSort.TITLE -> cards.sortedBy { it.title.lowercase(Locale.getDefault()) }
        WatchlistSort.YEAR -> cards.sortedWith(
            compareByDescending<HomeCard> { it.year ?: 0 }.thenBy { it.title },
        )
    }

private fun canMark(card: HomeCard, today: LocalDate): Boolean = when {
    card.isMovie -> !card.watchedMovie
    card.status == WatchStatus.COMPLETED || card.status == WatchStatus.STOPPED -> false
    else -> card.hasNext && card.isNextAired(today)
}

private fun heroLabel(card: HomeCard, today: LocalDate): String = when {
    card.status == WatchStatus.WATCHING && card.isNewEpisode(today) -> "NEW EPISODE"
    card.status == WatchStatus.WATCHING && card.hasNext && card.isNextAired(today) ->
        "CONTINUE WATCHING"
    card.status == WatchStatus.WATCHING -> "UP NEXT"
    card.status == WatchStatus.PLAN_TO_WATCH -> "IN YOUR WATCHLIST"
    card.status == WatchStatus.PAUSED -> "PAUSED"
    card.status == WatchStatus.STOPPED -> "STOPPED"
    else -> "COMPLETED"
}

private fun heroSubtitle(card: HomeCard, today: LocalDate): String {
    if (card.isMovie) {
        return listOfNotNull(
            card.year?.toString(),
            if (card.watchedMovie) "Watched" else null,
        ).joinToString(" \u00B7 ")
    }
    val episode = card.episodeLabel
    val air = card.airDate
    return when {
        episode != null && card.nextEpisodeTitle != null -> "$episode \u00B7 ${card.nextEpisodeTitle}"
        episode != null && air != null && air.isAfter(today) ->
            "$episode \u00B7 airs ${air.format(badgeDate)}"

        episode != null -> episode
        else -> "No episodes announced yet"
    }
}

private fun dateLabel(value: String?): String? =
    parseAirDate(value)?.format(badgeDate)?.uppercase(Locale.getDefault())

private fun relativeDay(watchedAt: Long, today: LocalDate): String {
    val date = Instant.ofEpochMilli(watchedAt).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (date) {
        today -> "TODAY"
        today.minusDays(1) -> "YESTERDAY"
        else -> date.format(badgeDate).uppercase(Locale.getDefault())
    }
}
