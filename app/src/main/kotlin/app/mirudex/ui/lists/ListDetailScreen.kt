package app.mirudex.ui.lists

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mirudex.model.ImageConfig
import app.mirudex.model.ListEntry
import app.mirudex.model.MediaType
import app.mirudex.ui.components.PosterCard
import app.mirudex.ui.theme.LocalMiruColors

/** One list: its titles, their order and the actions that change the list itself. */
@Composable
fun ListDetailScreen(
    viewModel: ListDetailViewModel,
    onBack: () -> Unit,
    onBrowse: () -> Unit,
    onOpenDetail: (MediaType, Int) -> Unit,
) {
    val colors = LocalMiruColors.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val imageConfig by viewModel.imageConfig.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var menu by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var colorOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        viewModel.clearMessage()
    }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

    val detail = state.detail
    val list = detail?.list

    Column(modifier = Modifier.fillMaxSize().background(colors.page)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.text,
                )
            }
            if (list != null) {
                ListColorDot(list.color, size = 11.dp)
                Spacer(Modifier.width(9.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = list?.name ?: "List",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (list != null) {
                    Text(
                        text = titleCountLabel(list.itemCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
            if (list != null) {
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "List options",
                            tint = colors.text,
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            onClick = { menu = false; renameOpen = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Colour") },
                            onClick = { menu = false; colorOpen = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete list") },
                            onClick = { menu = false; deleteOpen = true },
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.loading -> ListDetailSkeleton()

                detail == null -> MissingList(onBack)

                detail.items.isEmpty() -> EmptyList(onBrowse)

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 40.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    itemsIndexed(
                        items = detail.items,
                        key = { _, entry -> "${entry.mediaType.wire}:${entry.tmdbId}" },
                    ) { index, entry ->
                        ListEntryCard(
                            entry = entry,
                            imageConfig = imageConfig,
                            canMoveUp = index > 0,
                            canMoveDown = index < detail.items.lastIndex,
                            onOpen = { onOpenDetail(entry.mediaType, entry.tmdbId) },
                            onMove = { delta -> viewModel.move(entry, delta) },
                            onRemove = { viewModel.remove(entry) },
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "Order is saved automatically. Open any poster to see the title, " +
                                "or use its menu to move it or take it out of the list.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
                        )
                    }
                }
            }

            SnackbarHost(
                hostState = snackbar,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            )
        }
    }

    if (list != null && renameOpen) {
        RenameListDialog(
            currentName = list.name,
            onConfirm = { name ->
                viewModel.rename(name)
                renameOpen = false
            },
            onDismiss = { renameOpen = false },
        )
    }

    if (list != null && colorOpen) {
        ListColorDialog(
            currentColor = list.color,
            onConfirm = { color ->
                viewModel.recolor(color)
                colorOpen = false
            },
            onDismiss = { colorOpen = false },
        )
    }

    if (list != null && deleteOpen) {
        DeleteListDialog(
            name = list.name,
            onConfirm = {
                deleteOpen = false
                viewModel.delete()
            },
            onDismiss = { deleteOpen = false },
        )
    }
}

@Composable
private fun ListEntryCard(
    entry: ListEntry,
    imageConfig: ImageConfig?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onOpen: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalMiruColors.current
    var menu by remember(entry.key) { mutableStateOf(false) }

    PosterCard(
        title = entry.displayTitle,
        imageUrl = imageConfig?.poster(entry.posterPath),
        year = entry.year,
        badge = if (entry.mediaType == MediaType.MOVIE) "FILM" else "TV",
        modifier = Modifier.fillMaxWidth(),
        action = {
            Box {
                IconButton(
                    onClick = { menu = true },
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.scrim),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options for ${entry.displayTitle}",
                        tint = colors.text,
                        modifier = Modifier.size(16.dp),
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Move up") },
                        enabled = canMoveUp,
                        onClick = { menu = false; onMove(-1) },
                    )
                    DropdownMenuItem(
                        text = { Text("Move down") },
                        enabled = canMoveDown,
                        onClick = { menu = false; onMove(1) },
                    )
                    DropdownMenuItem(
                        text = { Text("Remove from list", color = colors.negative) },
                        onClick = { menu = false; onRemove() },
                    )
                }
            }
        },
        onClick = onOpen,
    )
}

@Composable
private fun EmptyList(onBrowse: () -> Unit) {
    val colors = LocalMiruColors.current
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(colors.accentSoft(0.16f)),
        ) {
            Icon(
                imageVector = Icons.Rounded.Bookmarks,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Nothing here yet",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Open any title and choose Add to list. This list will be waiting.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onBrowse,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
            ),
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Browse titles")
        }
    }
}

@Composable
private fun MissingList(onBack: () -> Unit) {
    val colors = LocalMiruColors.current
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "This list is gone",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "It may have been deleted or replaced by a restore.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Button(onClick = onBack) { Text("Go back") }
    }
}

@Composable
private fun ListDetailSkeleton() {
    val colors = LocalMiruColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.raised),
                    )
                }
            }
        }
    }
}
