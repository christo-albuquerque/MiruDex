package app.mirudex

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mirudex.model.AccentPref
import app.mirudex.model.MediaType
import app.mirudex.model.MiruThemePrefs
import app.mirudex.ui.detail.DetailScreen
import app.mirudex.ui.detail.DetailViewModel
import app.mirudex.ui.home.HomeScreen
import app.mirudex.ui.home.HomeViewModel
import app.mirudex.ui.search.SearchScreen
import app.mirudex.ui.search.SearchViewModel
import app.mirudex.ui.settings.SettingsScreen
import app.mirudex.ui.settings.SettingsViewModel

/** The whole navigation model: a small stack, no route graph. */
sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data object Search : Screen
    data class Detail(val mediaType: MediaType, val tmdbId: Int) : Screen
}

@Composable
fun MiruDexRoot(
    prefs: MiruThemePrefs,
    container: AppContainer,
    onAccent: (AccentPref) -> Unit,
    onCustomAccent: (Long) -> Unit,
) {
    // Saved across process death: reopening the app returns you to the title you were reading, and
    // that title renders from Room if the radio is off.
    val stack = rememberSaveable(saver = StackSaver) { mutableStateListOf<Screen>(Screen.Home) }
    val pop: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    BackHandler(enabled = stack.size > 1) { pop() }

    AnimatedContent(
        targetState = stack.last(),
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
                    ),
                )
                HomeScreen(
                    viewModel = homeViewModel,
                    onOpenSearch = { stack.add(Screen.Search) },
                    onOpenSettings = { stack.add(Screen.Settings) },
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
                    factory = SettingsViewModel.factory(container.tmdbRepository),
                )
                val tmdbState by settingsViewModel.state.collectAsStateWithLifecycle()
                SettingsScreen(
                    prefs = prefs,
                    versionName = BuildConfig.VERSION_NAME,
                    tmdbState = tmdbState,
                    onSaveKey = settingsViewModel::saveKey,
                    onClearKey = settingsViewModel::clearKey,
                    onDismissKeyStatus = settingsViewModel::dismissKeyStatus,
                    onLanguage = settingsViewModel::setLanguage,
                    onRegion = settingsViewModel::setRegion,
                    onAccent = onAccent,
                    onCustomAccent = onCustomAccent,
                    onBack = pop,
                )
            }

            is Screen.Detail -> {
                val detailViewModel: DetailViewModel = viewModel(
                    key = "detail-${screen.mediaType.wire}-${screen.tmdbId}",
                    factory = DetailViewModel.factory(
                        library = container.libraryRepository,
                        mediaType = screen.mediaType,
                        tmdbId = screen.tmdbId,
                    ),
                )
                DetailScreen(
                    viewModel = detailViewModel,
                    onBack = pop,
                    onOpenSettings = { stack.add(Screen.Settings) },
                )
            }
        }
    }
}

private fun depth(screen: Screen): Int = when (screen) {
    Screen.Home -> 0
    Screen.Settings, Screen.Search -> 1
    is Screen.Detail -> 2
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
    Screen.Search -> "search"
    is Screen.Detail -> "detail:${screen.mediaType.wire}:${screen.tmdbId}"
}

private fun decodeScreen(code: String): Screen? {
    if (code == "home") return Screen.Home
    if (code == "settings") return Screen.Settings
    if (code == "search") return Screen.Search
    val parts = code.split(':')
    if (parts.size != 3 || parts[0] != "detail") return null
    val mediaType = MediaType.fromWire(parts[1]) ?: return null
    val tmdbId = parts[2].toIntOrNull() ?: return null
    return Screen.Detail(mediaType, tmdbId)
}
