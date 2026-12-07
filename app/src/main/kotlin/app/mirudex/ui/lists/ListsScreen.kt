package app.mirudex.ui.lists

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mirudex.model.CustomList
import app.mirudex.model.ImageConfig
import app.mirudex.ui.components.ListCover
import app.mirudex.ui.theme.LocalMiruColors
import app.mirudex.ui.theme.listColorPresets

/** The grid of custom lists: create, rename, recolour and delete, all without a settings detour. */
@Composable
fun ListsScreen(
    viewModel: ListsViewModel,
    onBack: () -> Unit,
    onOpenList: (Long) -> Unit,
) {
    val colors = LocalMiruColors.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val imageConfig by viewModel.imageConfig.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var createOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<CustomList?>(null) }
    var colorTarget by remember { mutableStateOf<CustomList?>(null) }
    var deleteTarget by remember { mutableStateOf<CustomList?>(null) }
    var reorderOpen by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        viewModel.clearMessage()
    }

    LaunchedEffect(state.createdId) {
        val id = state.createdId ?: return@LaunchedEffect
        viewModel.consumeCreated()
        onOpenList(id)
    }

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
            Text(
                text = "Lists",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.text,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { createOpen = true }) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "New list",
                    tint = colors.text,
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.loading && state.lists.isEmpty() -> ListsSkeleton()

                state.lists.isEmpty() -> EmptyLists(onCreate = { createOpen = true })

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 40.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(state.lists, key = { it.id }) { list ->
                        ListGridCard(
                            list = list,
                            imageConfig = imageConfig,
                            onOpen = { onOpenList(list.id) },
                            onReorder = { reorderOpen = true },
                            onRename = { renameTarget = list },
                            onColor = { colorTarget = list },
                            onDelete = { deleteTarget = list },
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

    if (createOpen) {
        CreateListDialog(
            initialColor = listColorPresets[state.lists.size % listColorPresets.size],
            onConfirm = { name, color ->
                viewModel.create(name, color)
                createOpen = false
            },
            onDismiss = { createOpen = false },
        )
    }

    renameTarget?.let { list ->
        RenameListDialog(
            currentName = list.name,
            onConfirm = { name ->
                viewModel.rename(list, name)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }

    colorTarget?.let { list ->
        ListColorDialog(
            currentColor = list.color,
            onConfirm = { color ->
                viewModel.recolor(list, color)
                colorTarget = null
            },
            onDismiss = { colorTarget = null },
        )
    }

    deleteTarget?.let { list ->
        DeleteListDialog(
            name = list.name,
            onConfirm = {
                viewModel.delete(list)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }

    if (reorderOpen) {
        ReorderListsDialog(
            lists = state.lists,
            onMove = viewModel::move,
            onDismiss = { reorderOpen = false },
        )
    }
}

@Composable
private fun ListGridCard(
    list: CustomList,
    imageConfig: ImageConfig?,
    onOpen: () -> Unit,
    onReorder: () -> Unit,
    onRename: () -> Unit,
    onColor: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val haptics = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onOpen,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onReorder()
                },
            ),
    ) {
        Box {
            ListCover(
                paths = list.posterPaths.mapNotNull { imageConfig?.poster(it) },
                color = list.color,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.32f),
            )
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                IconButton(
                    onClick = { menu = true },
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.scrim),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options for ${list.name}",
                        tint = colors.text,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Reorder lists") },
                        onClick = { menu = false; onReorder() },
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        onClick = { menu = false; onRename() },
                    )
                    DropdownMenuItem(
                        text = { Text("Colour") },
                        onClick = { menu = false; onColor() },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ListColorDot(list.color, size = 9.dp)
            Spacer(Modifier.width(6.dp))
            Text(
                text = list.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = titleCountLabel(list.itemCount),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun ReorderListsDialog(
    lists: List<CustomList>,
    onMove: (CustomList, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMiruColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reorder lists") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                lists.forEachIndexed { index, list ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ListColorDot(list.color, size = 9.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = list.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onMove(list, -1) },
                            enabled = index > 0,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Move ${list.name} up",
                                tint = colors.textSecondary,
                            )
                        }
                        IconButton(
                            onClick = { onMove(list, 1) },
                            enabled = index < lists.lastIndex,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Move ${list.name} down",
                                tint = colors.textSecondary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

@Composable
private fun EmptyLists(onCreate: () -> Unit) {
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
            text = "Make a list for anything",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Comfort rewatches, Halloween films, shows to lend a friend.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onCreate,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent,
            ),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("New list")
        }
    }
}

@Composable
private fun ListsSkeleton() {
    val colors = LocalMiruColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(2) {
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.32f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.raised),
                        )
                        Spacer(Modifier.height(9.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(13.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.raised),
                        )
                    }
                }
            }
        }
    }
}
