package app.mirudex.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.mirudex.model.AccentPref
import app.mirudex.model.MiruThemePrefs
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "mirudex_settings")

/**
 * Local settings. Only appearance for now; the TMDB key (encrypted) and backup folder land in
 * later batches.
 */
class ThemePreferences(context: Context) {

    private val store = context.applicationContext.settingsStore

    val prefs: Flow<MiruThemePrefs> = store.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { stored ->
            MiruThemePrefs(
                dark = stored[Keys.DARK] ?: true,
                accent = stored[Keys.ACCENT]
                    ?.let { name -> AccentPref.entries.firstOrNull { it.name == name } }
                    ?: AccentPref.CRIMSON,
                customAccent = stored[Keys.CUSTOM_ACCENT] ?: MiruThemePrefs().customAccent,
            )
        }

    suspend fun setDark(dark: Boolean) {
        store.edit { it[Keys.DARK] = dark }
    }

    suspend fun setAccent(accent: AccentPref) {
        store.edit { it[Keys.ACCENT] = accent.name }
    }

    suspend fun setCustomAccent(argb: Long) {
        store.edit { it[Keys.CUSTOM_ACCENT] = argb }
    }

    private object Keys {
        val DARK = booleanPreferencesKey("theme_dark")
        val ACCENT = stringPreferencesKey("theme_accent")
        val CUSTOM_ACCENT = longPreferencesKey("theme_custom_accent")
    }
}
