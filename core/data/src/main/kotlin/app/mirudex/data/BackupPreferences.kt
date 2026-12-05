package app.mirudex.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Where automatic backups go and when the last one ran. The folder is a persisted SAF tree URI
 * (a Google Drive folder shows up in the system picker); it is never written into a backup file.
 */
class BackupPreferences(context: Context) {

    private val store = context.applicationContext.settingsDataStore

    private val data = store.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val folderUri: Flow<String?> = data.map { it[Keys.FOLDER_URI] }
    val folderName: Flow<String?> = data.map { it[Keys.FOLDER_NAME] }
    val autoEnabled: Flow<Boolean> = data.map { it[Keys.AUTO] ?: false }
    val lastBackupAt: Flow<Long?> = data.map { it[Keys.LAST_AT] }

    suspend fun setFolder(uri: String?, name: String?) {
        store.edit {
            if (uri == null) {
                it.remove(Keys.FOLDER_URI)
                it.remove(Keys.FOLDER_NAME)
            } else {
                it[Keys.FOLDER_URI] = uri
                it[Keys.FOLDER_NAME] = name.orEmpty()
            }
        }
    }

    suspend fun setAutoEnabled(enabled: Boolean) {
        store.edit { it[Keys.AUTO] = enabled }
    }

    suspend fun setLastBackupAt(at: Long) {
        store.edit { it[Keys.LAST_AT] = at }
    }

    private object Keys {
        val FOLDER_URI = stringPreferencesKey("backup_folder_uri")
        val FOLDER_NAME = stringPreferencesKey("backup_folder_name")
        val AUTO = booleanPreferencesKey("backup_auto")
        val LAST_AT = longPreferencesKey("backup_last_at")
    }
}
