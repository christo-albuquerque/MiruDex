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
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mirudex.model.AccentPref
import app.mirudex.model.MediaType
import app.mirudex.model.MiruThemePrefs
import app.mirudex.ui.detail.DetailScreen
import app.mirudex.ui.detail.DetailViewModel
import app.mirudex.ui.home.HomeScreen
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
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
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
            Screen.Home -> HomeScreen(
                onOpenSearch = { stack.add(Screen.Search) },
                onOpenSettings = { stack.add(Screen.Settings) },
            )

            Screen.Search -> {
                val searchViewModel: SearchViewModel = viewModel(
                    factory = SearchViewModel.factory(container.tmdbRepository),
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
                        repository = container.tmdbRepository,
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
