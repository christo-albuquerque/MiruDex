package app.mirudex.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.mirudex.model.ImageConfig
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * TMDB preferences: language, watch region, the cached image configuration and recent searches.
 * None of this is secret, so it lives unencrypted next to the theme.
 */
class TmdbPreferences(context: Context) {

    private val store = context.applicationContext.settingsDataStore

    private val data = store.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val language: Flow<String> = data.map { it[Keys.LANGUAGE] ?: DEFAULT_LANGUAGE }

    val region: Flow<String> = data.map { it[Keys.REGION] ?: DEFAULT_REGION }

    val imageConfig: Flow<ImageConfig?> = data.map { stored ->
        stored[Keys.IMAGE_CONFIG]?.let { raw ->
            runCatching {
                json.decodeFromString<StoredImageConfig>(raw).toModel()
            }.getOrNull()
        }
    }

    val recentSearches: Flow<List<String>> = data.map { stored ->
        stored[Keys.RECENT_SEARCHES]?.let { raw ->
            runCatching {
                json.decodeFromString(searchListSerializer, raw)
            }.getOrDefault(emptyList())
        } ?: emptyList()
    }

    suspend fun setLanguage(language: String) {
        store.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setRegion(region: String) {
        store.edit { it[Keys.REGION] = region }
    }

    suspend fun setImageConfig(config: ImageConfig) {
        store.edit { it[Keys.IMAGE_CONFIG] = json.encodeToString(config.toStored()) }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        store.edit { stored ->
            val current = stored[Keys.RECENT_SEARCHES]?.let { raw ->
                runCatching { json.decodeFromString(searchListSerializer, raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) })
                .take(MAX_RECENT)
            stored[Keys.RECENT_SEARCHES] = json.encodeToString(searchListSerializer, updated)
        }
    }

    suspend fun clearRecentSearches() {
        store.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

    suspend fun currentLanguage(): String = data.map { it[Keys.LANGUAGE] ?: DEFAULT_LANGUAGE }.first()

    /**
     * The region used for availability. "AUTO" follows the phone's country, falling back to the
     * United States when the locale does not name one. TMDB expects ISO 3166-1 alpha-2 codes.
     */
    suspend fun currentRegion(): String {
        val stored = data.map { it[Keys.REGION] ?: DEFAULT_REGION }.first()
        if (stored != DEFAULT_REGION) return stored
        val country = java.util.Locale.getDefault().country
        return if (country.length == 2) country.uppercase(java.util.Locale.US) else FALLBACK_REGION
    }

    private object Keys {
        val LANGUAGE = stringPreferencesKey("tmdb_language")
        val REGION = stringPreferencesKey("tmdb_region")
        val IMAGE_CONFIG = stringPreferencesKey("tmdb_image_config")
        val RECENT_SEARCHES = stringPreferencesKey("tmdb_recent_searches")
    }

    private companion object {
        const val DEFAULT_LANGUAGE = "en-US"
        const val DEFAULT_REGION = "AUTO"
        const val FALLBACK_REGION = "US"
        const val MAX_RECENT = 10

        val json = Json { ignoreUnknownKeys = true }
        val searchListSerializer = ListSerializer(String.serializer())
    }
}

@Serializable
private data class StoredImageConfig(
    val baseUrl: String = "",
    val posterSizes: List<String> = emptyList(),
    val backdropSizes: List<String> = emptyList(),
    val logoSizes: List<String> = emptyList(),
    val profileSizes: List<String> = emptyList(),
    val stillSizes: List<String> = emptyList(),
) {
    fun toModel(): ImageConfig = ImageConfig(
        baseUrl = baseUrl,
        posterSizes = posterSizes,
        backdropSizes = backdropSizes,
        logoSizes = logoSizes,
        profileSizes = profileSizes,
        stillSizes = stillSizes,
    )
}

private fun ImageConfig.toStored(): StoredImageConfig = StoredImageConfig(
    baseUrl = baseUrl,
    posterSizes = posterSizes,
    backdropSizes = backdropSizes,
    logoSizes = logoSizes,
    profileSizes = profileSizes,
    stillSizes = stillSizes,
)
