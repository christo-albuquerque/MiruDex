package app.mirudex.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mirudex.model.MediaType
import app.mirudex.model.TitleSummary
import app.mirudex.ui.components.ErrorCard
import app.mirudex.ui.components.PosterCard
import app.mirudex.ui.components.PosterSkeleton
import app.mirudex.ui.components.WatchlistButton
import app.mirudex.ui.theme.LocalMiruColors
import app.mirudex.model.MediaKey

private val TitleSummary.key: MediaKey get() = MediaKey(mediaType, tmdbId)

/**
 * Full-screen search. A fixed search pill at the top, then either recent searches plus trending
 * (empty query) or a two-column result grid. Every state — loading, offline, no key, no results —
 * is drawn in place instead of sending the user to a blank screen.
 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDetail: (MediaType, Int) -> Unit,
) {
    val colors = LocalMiruColors.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recentSearches.collectAsStateWithLifecycle()
    val config by viewModel.imageConfig.collectAsStateWithLifecycle()

    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHost.showSnackbar(message)
        viewModel.clearMessage()
    }

    BackHandler {
        keyboard?.hide()
        onBack()
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.page)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SearchTopBar(
                query = state.query,
                focusRequester = focusRequester,
                onQueryChange = viewModel::onQueryChange,
                onSubmit = {
                    keyboard?.hide()
                    viewModel.submit()
                },
                onBack = {
                    keyboard?.hide()
                    onBack()
                },
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 6.dp,
                    bottom = 40.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                val query = state.query.trim()

                state.error?.let { error ->
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ErrorCard(
                            error = error,
                            onRetry = viewModel::retry,
                            onOpenSettings = onOpenSettings,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }

                if (query.isEmpty()) {
                    if (recent.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            SectionHeader(
                                title = "Recent searches",
                                action = {
                                    TextButton(onClick = viewModel::clearRecentSearches) {
                                        Text("Clear", color = colors.textSecondary)
                                    }
                                },
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(recent, key = { it }) { entry ->
                                    RecentChip(text = entry) { viewModel.openRecent(entry) }
                                }
                            }
                        }
                    }

                    when {
                        state.trending.isNotEmpty() -> {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                SectionHeader(title = "Trending this week")
                            }
                            items(
                                items = state.trending,
                                key = { "${it.mediaType.wire}-${it.tmdbId}" },
                            ) { summary ->
                                ResultCard(
                                    summary = summary,
                                    imageUrl = config?.poster(summary.posterPath),
                                    tracked = summary.key in state.trackedKeys,
                                    pending = summary.key in state.pendingKeys,
                                    onToggleWatchlist = { viewModel.toggleWatchlist(summary) },
                                    onOpenDetail = onOpenDetail,
                                )
                            }
                        }

                        state.loadingTrending && state.error == null -> {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                SectionHeader(title = "Trending this week")
                            }
                            items(6) { PosterSkeleton() }
                        }
                    }
                } else {
                    when {
                        state.loading -> {
                            items(6) { PosterSkeleton() }
                        }

                        state.error == null && state.results.isEmpty() -> {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                NoResults(query)
                            }
                        }

                        else -> {
                            items(
                                items = state.results,
                                key = { "${it.mediaType.wire}-${it.tmdbId}" },
                            ) { summary ->
                                ResultCard(
                                    summary = summary,
                                    imageUrl = config?.poster(summary.posterPath),
                                    tracked = summary.key in state.trackedKeys,
                                    pending = summary.key in state.pendingKeys,
                                    onToggleWatchlist = { viewModel.toggleWatchlist(summary) },
                                    onOpenDetail = onOpenDetail,
                                )
                            }
                            if (state.page in 1 until state.totalPages) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    LoadMoreFooter(
                                        page = state.page,
                                        onLoadMore = viewModel::loadMore,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                // Search keeps the keyboard open, so the snackbar has to sit above it.
                .imePadding(),
        )
    }
}

@Composable
private fun SearchTopBar(
    query: String,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalMiruColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = colors.text,
            )
        }
        Surface(
            shape = CircleShape,
            color = colors.raised,
            modifier = Modifier.weight(1f).height(46.dp),
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.text),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxSize().focusRequester(focusRequester),
                decorationBox = { innerTextField ->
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
                        Spacer(Modifier.width(9.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search shows and movies",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = LocalMiruColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
            modifier = Modifier.weight(1f),
        )
        action?.invoke()
    }
}

@Composable
private fun RecentChip(text: String, onClick: () -> Unit) {
    val colors = LocalMiruColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.text,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.raised)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun ResultCard(
    summary: TitleSummary,
    imageUrl: String?,
    tracked: Boolean,
    pending: Boolean,
    onToggleWatchlist: () -> Unit,
    onOpenDetail: (MediaType, Int) -> Unit,
) {
    PosterCard(
        title = summary.title,
        imageUrl = imageUrl,
        year = summary.year,
        badge = if (summary.mediaType == MediaType.TV) "TV" else "Film",
        action = {
            WatchlistButton(
                tracked = tracked,
                pending = pending,
                title = summary.title,
                onClick = onToggleWatchlist,
            )
        },
        onClick = { onOpenDetail(summary.mediaType, summary.tmdbId) },
    )
}

@Composable
private fun NoResults(query: String) {
    val colors = LocalMiruColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Rounded.SearchOff,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(38.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "No results for \u201C$query\u201D",
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Try another spelling or a shorter title.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun LoadMoreFooter(page: Int, onLoadMore: () -> Unit) {
    LaunchedEffect(page) { onLoadMore() }
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp).navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            strokeWidth = 2.dp,
            color = LocalMiruColors.current.accent,
        )
    }
}
