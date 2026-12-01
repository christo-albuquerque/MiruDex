package app.mirudex

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import app.mirudex.model.AccentPref
import app.mirudex.model.MiruThemePrefs
import app.mirudex.ui.home.HomeScreen
import app.mirudex.ui.settings.SettingsScreen

/** The whole navigation model: a small stack, no route graph. */
sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
}

@Composable
fun MiruDexRoot(
    prefs: MiruThemePrefs,
    onAccent: (AccentPref) -> Unit,
    onCustomAccent: (Long) -> Unit,
) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }

    BackHandler(enabled = stack.size > 1) {
        stack.removeAt(stack.lastIndex)
    }

    AnimatedContent(
        targetState = stack.last(),
        transitionSpec = {
            if (targetState == Screen.Settings) {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 6 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith
                    (slideOutHorizontally { it / 3 } + fadeOut())
            }
        },
        label = "screen",
    ) { screen ->
        when (screen) {
            Screen.Home -> HomeScreen(
                onOpenSettings = { stack.add(Screen.Settings) },
            )

            Screen.Settings -> SettingsScreen(
                prefs = prefs,
                versionName = BuildConfig.VERSION_NAME,
                onAccent = onAccent,
                onCustomAccent = onCustomAccent,
                onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
            )
        }
    }
}
