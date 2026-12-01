package app.mirudex

import android.app.Application
import android.content.Context
import app.mirudex.data.ThemePreferences

/** Hand-wired dependencies; the app is small enough that a DI framework would be noise. */
class AppContainer(context: Context) {
    val themePreferences = ThemePreferences(context)
}

class MiruDexApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
