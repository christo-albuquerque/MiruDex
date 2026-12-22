package app.mirudex.update

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** How often the automatic check runs (it only ever runs while the app is open). */
enum class CheckFrequency(val millis: Long) {
    OnLaunch(10 * 60_000L), // every time the app is opened, at most every 10 minutes
    Daily(24 * 3_600_000L),
    Weekly(7 * 24 * 3_600_000L),
}

data class UpdatePrefs(
    val autoCheck: Boolean = true,
    val frequency: CheckFrequency = CheckFrequency.Daily,
    /** Download and install without asking first (Android may still show its own confirmation). */
    val autoInstall: Boolean = false,
    val lastCheck: Long = 0L,
)

private val Context.updateStore: DataStore<Preferences> by preferencesDataStore("update_prefs")

/**
 * Updater preferences. Kept apart from the app's backup settings on purpose: none of this goes
 * into Backup files. The repo is public, so no GitHub token is stored.
 */
class UpdateSettings(context: Context) {
    private val store = context.applicationContext.updateStore

    private object K {
        val autoCheck = booleanPreferencesKey("auto_check")
        val frequency = stringPreferencesKey("frequency")
        val autoInstall = booleanPreferencesKey("auto_install")
        val lastCheck = longPreferencesKey("last_check")
    }

    val prefs: Flow<UpdatePrefs> = store.data.map { p ->
        val d = UpdatePrefs()
        UpdatePrefs(
            autoCheck = p[K.autoCheck] ?: d.autoCheck,
            frequency = p[K.frequency]?.let { runCatching { CheckFrequency.valueOf(it) }.getOrNull() } ?: d.frequency,
            autoInstall = p[K.autoInstall] ?: d.autoInstall,
            lastCheck = p[K.lastCheck] ?: 0L,
        )
    }

    suspend fun setAutoCheck(v: Boolean) = store.edit { it[K.autoCheck] = v }
    suspend fun setFrequency(v: CheckFrequency) = store.edit { it[K.frequency] = v.name }
    suspend fun setAutoInstall(v: Boolean) = store.edit { it[K.autoInstall] = v }
    suspend fun setLastCheck(t: Long) = store.edit { it[K.lastCheck] = t }
}
