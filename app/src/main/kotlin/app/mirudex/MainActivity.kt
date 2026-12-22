package app.mirudex

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mirudex.ui.theme.MiruTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val container = (application as MiruDexApp).container

        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.factory(container.themePreferences))
            val prefs by viewModel.themePrefs.collectAsStateWithLifecycle()
            val current = prefs
            if (current == null) {
                // DataStore is still reading. Black, not a coloured flash.
                Box(Modifier.fillMaxSize().background(ComposeColor.Black))
            } else {
                MiruTheme(current) {
                    MiruDexRoot(
                        prefs = current,
                        container = container,
                        onAccent = viewModel::setAccent,
                        onCustomAccent = viewModel::setCustomAccent,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as MiruDexApp).container.updater.maybeAutoCheck()
    }
}
