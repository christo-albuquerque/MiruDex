package app.mirudex

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mirudex.model.AccentPref
import app.mirudex.model.MediaType
import app.mirudex.model.MiruThemePrefs
import app.mirudex.ui.detail.DetailScreen
import app.mirudex.ui.detail.DetailViewModel
import app.mirudex.ui.home.HomeScreen
import app.mirudex.ui.home.HomeViewModel
import app.mirudex.ui.lists.ListDetailScreen
import app.mirudex.ui.lists.ListDetailViewModel
import app.mirudex.ui.lists.ListsScreen
import app.mirudex.ui.lists.ListsViewModel
import app.mirudex.ui.search.SearchScreen
import app.mirudex.ui.search.SearchViewModel
import app.mirudex.ui.settings.HomeLayoutScreen
import app.mirudex.ui.settings.HomeLayoutViewModel
import app.mirudex.ui.settings.LicencesScreen
import app.mirudex.ui.settings.SettingsScreen
import app.mirudex.ui.settings.SettingsViewModel
import app.mirudex.ui.stats.StatsScreen
import app.mirudex.ui.stats.StatsViewModel
import app.mirudex.update.UpdatePromptDialog

/** The whole navigation model: a small stack, no route graph. */
sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data object HomeLayout : Screen
    data object Search : Screen
    data object Stats : Screen
    data object Licences : Screen
    data object Lists : Screen
    data class ListDetail(val listId: Long) : Screen
    data class Detail(val mediaType: MediaType, val tmdbId: Int) : Screen
}

@Composable
fun MiruDexRoot(
    prefs: MiruThemePrefs,
    container: AppContainer,
    onAccent: (AccentPref) -> Unit,
    onCustomAccent: (Long) -> Unit,
) {
    // Saved across process death: reopening the app returns you to the screen you were on, and a
    // restored detail sheet renders from Room if the radio is off.
    val stack = rememberSaveable(saver = StackSaver) { mutableStateListOf<Screen>(Screen.Home) }
    val pop: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    val current = stack.lastOrNull() ?: Screen.Home
    // Detail is a bottom sheet over whatever was on screen, so the base stays put while it is open.
    val base = stack.lastOrNull { it !is Screen.Detail } ?: Screen.Home

    // The sheet owns its back and pull-down dismissal; this covers the pushed screens underneath.
    BackHandler(enabled = stack.size > 1 && current !is Screen.Detail) { pop() }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = base,
            transitionSpec = {
                val from = depth(initialState)
                val to = depth(targetState)
                when {
                    to > from -> (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 6 } + fadeOut())

                    to < from -> (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 3 } + fadeOut())

                    else -> fadeIn() togetherWith fadeOut()
                }
            },
            label = "screen",
        ) { screen ->
            when (screen) {
                Screen.Home -> {
                    val homeViewModel: HomeViewModel = viewModel(
                        factory = HomeViewModel.factory(
                            library = container.libraryRepository,
                            repository = container.tmdbRepository,
                            home = container.homePreferences,
                        ),
                    )
                    HomeScreen(
                        viewModel = homeViewModel,
                        onOpenSearch = { stack.add(Screen.Search) },
                        onOpenSettings = { stack.add(Screen.Settings) },
                        onOpenStats = { stack.add(Screen.Stats) },
                        onOpenLists = { stack.add(Screen.Lists) },
                        onOpenList = { stack.add(Screen.ListDetail(it)) },
                        onOpenDetail = { mediaType, tmdbId ->
                            stack.add(Screen.Detail(mediaType, tmdbId))
                        },
                    )
                }

                Screen.Search -> {
                    val searchViewModel: SearchViewModel = viewModel(
                        factory = SearchViewModel.factory(
                            repository = container.tmdbRepository,
                            library = container.libraryRepository,
                        ),
                    )
                    SearchScreen(
                        viewModel = searchViewModel,
                        onBack = pop,
                        onOpenSettings = { stack.add(Screen.Settings) },
                        onOpenDetail = { mediaType, tmdbId ->
                            stack.add(Screen.Detail(mediaType, tmdbId))
                        },
                    )
                }

                Screen.Settings -> {
                    val settingsViewModel: SettingsViewModel = viewModel(
                        factory = SettingsViewModel.factory(
                            repository = container.tmdbRepository,
                            library = container.libraryRepository,
                            storage = container.storageRepository,
                            backups = container.backupManager,
                        ),
                    )
                    val tmdbState by settingsViewModel.state.collectAsStateWithLifecycle()
                    val dataState by settingsViewModel.data.collectAsStateWithLifecycle()
                    val backupState by settingsViewModel.backup.collectAsStateWithLifecycle()
                    SettingsScreen(
                        prefs = prefs,
                        versionName = BuildConfig.VERSION_NAME,
                        tmdbState = tmdbState,
                        dataState = dataState,
                        backupState = backupState,
                        updater = container.updater,
                        debugBuild = BuildConfig.DEBUG,
                        onSaveKey = settingsViewModel::saveKey,
                        onClearKey = settingsViewModel::clearKey,
                        onDismissKeyStatus = settingsViewModel::dismissKeyStatus,
                        onLanguage = settingsViewModel::setLanguage,
                        onRegion = settingsViewModel::setRegion,
                        onAccent = onAccent,
                        onCustomAccent = onCustomAccent,
                        onOpenHomeLayout = { stack.add(Screen.HomeLayout) },
                        onOpenStats = { stack.add(Screen.Stats) },
                        onOpenLicences = { stack.add(Screen.Licences) },
                        onClearCache = settingsViewModel::clearCache,
                        onClearAll = settingsViewModel::clearAll,
                        onLoadDemo = settingsViewModel::loadDemo,
                        onDismissMessage = settingsViewModel::dismissMessage,
                        suggestedBackupName = settingsViewModel::suggestedBackupName,
                        onExportBackup = settingsViewModel::exportBackup,
                        suggestedCsvName = settingsViewModel::suggestedCsvName,
                        onExportCsv = settingsViewModel::exportCsv,
                        onOpenBackup = settingsViewModel::openBackup,
                        onConfirmRestore = settingsViewModel::confirmRestore,
                        onDismissPreview = settingsViewModel::dismissPreview,
                        onChooseFolder = settingsViewModel::chooseFolder,
                        onClearFolder = settingsViewModel::clearFolder,
                        onRestoreLatest = settingsViewModel::openLatestBackup,
                        onSetAutoBackup = settingsViewModel::setAutoBackup,
                        onBackupNow = settingsViewModel::backupNow,
                        onDismissBackupMessage = settingsViewModel::dismissBackupMessage,
                        onBack = pop,
                    )
                }

                Screen.HomeLayout -> {
                    val homeLayoutViewModel: HomeLayoutViewModel = viewModel(
                        factory = HomeLayoutViewModel.factory(container.homePreferences),
                    )
                    HomeLayoutScreen(viewModel = homeLayoutViewModel, onBack = pop)
                }

                Screen.Stats -> {
                    val statsViewModel: StatsViewModel = viewModel(
                        factory = StatsViewModel.factory(container.libraryRepository),
                    )
                    StatsScreen(
                        viewModel = statsViewModel,
                        onBack = pop,
                        onBrowse = { stack.add(Screen.Search) },
                    )
                }

                Screen.Licences -> LicencesScreen(
                    versionName = BuildConfig.VERSION_NAME,
                    onBack = pop,
                )

                Screen.Lists -> {
                    val listsViewModel: ListsViewModel = viewModel(
                        factory = ListsViewModel.factory(container.libraryRepository),
                    )
                    ListsScreen(
                        viewModel = listsViewModel,
                        onBack = pop,
                        onOpenList = { stack.add(Screen.ListDetail(it)) },
                    )
                }

                is Screen.ListDetail -> {
                    val listViewModel: ListDetailViewModel = viewModel(
                        key = "list-${screen.listId}",
                        factory = ListDetailViewModel.factory(
                            library = container.libraryRepository,
                            listId = screen.listId,
                        ),
                    )
                    ListDetailScreen(
                        viewModel = listViewModel,
                        onBack = pop,
                        onBrowse = { stack.add(Screen.Search) },
                        onOpenDetail = { mediaType, tmdbId ->
                            stack.add(Screen.Detail(mediaType, tmdbId))
                        },
                    )
                }

                // Never the base: details are drawn as a sheet over the current screen below.
                is Screen.Detail -> Unit
            }
        }

        if (current is Screen.Detail) {
            val detailViewModel: DetailViewModel = viewModel(
                key = "detail-${current.mediaType.wire}-${current.tmdbId}",
                factory = DetailViewModel.factory(
                    library = container.libraryRepository,
                    mediaType = current.mediaType,
                    tmdbId = current.tmdbId,
                ),
            )
            DetailScreen(
                viewModel = detailViewModel,
                onDismiss = pop,
                onOpenSettings = { stack.add(Screen.Settings) },
            )
        }

        UpdatePromptDialog(container.updater)
    }
}

private fun depth(screen: Screen): Int = when (screen) {
    Screen.Home -> 0
    Screen.Settings, Screen.Search, Screen.Stats, Screen.Licences, Screen.Lists -> 1
    Screen.HomeLayout, is Screen.ListDetail -> 2
    is Screen.Detail -> 3
}

/**
 * Screens are encoded as short strings so the back stack survives the process being killed in the
 * background. Unknown codes are dropped rather than crashing a restore from an older build.
 */
private val StackSaver = listSaver<SnapshotStateList<Screen>, String>(
    save = { stack -> stack.map(::encodeScreen) },
    restore = { codes ->
        mutableStateListOf<Screen>().apply {
            codes.forEach { code -> decodeScreen(code)?.let(::add) }
            if (isEmpty()) add(Screen.Home)
        }
    },
)

private fun encodeScreen(screen: Screen): String = when (screen) {
    Screen.Home -> "home"
    Screen.Settings -> "settings"
    Screen.HomeLayout -> "home-layout"
    Screen.Search -> "search"
    Screen.Stats -> "stats"
    Screen.Licences -> "licences"
    Screen.Lists -> "lists"
    is Screen.ListDetail -> "list:${screen.listId}"
    is Screen.Detail -> "detail:${screen.mediaType.wire}:${screen.tmdbId}"
}

private fun decodeScreen(code: String): Screen? {
    if (code == "home") return Screen.Home
    if (code == "settings") return Screen.Settings
    if (code == "home-layout") return Screen.HomeLayout
    if (code == "search") return Screen.Search
    if (code == "stats") return Screen.Stats
    if (code == "licences") return Screen.Licences
    if (code == "lists") return Screen.Lists
    if (code.startsWith("list:")) {
        return code.removePrefix("list:").toLongOrNull()?.let(Screen::ListDetail)
    }
    val parts = code.split(':')
    if (parts.size != 3 || parts[0] != "detail") return null
    val mediaType = MediaType.fromWire(parts[1]) ?: return null
    val tmdbId = parts[2].toIntOrNull() ?: return null
    return Screen.Detail(mediaType, tmdbId)
}
