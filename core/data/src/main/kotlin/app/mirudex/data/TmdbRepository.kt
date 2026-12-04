package app.mirudex.data

import app.mirudex.model.ImageConfig
import app.mirudex.model.LoadError
import app.mirudex.model.MediaType
import app.mirudex.model.SearchPage
import app.mirudex.model.Season
import app.mirudex.model.TitleDetail
import app.mirudex.tmdb.TmdbClient
import app.mirudex.tmdb.TmdbCredentials
import app.mirudex.tmdb.TmdbResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * The single door between the UI and TMDB. It owns the encrypted key, reads preferences and turns
 * client results into plain models. Nothing here knows about Compose.
 */
class TmdbRepository(
    private val client: TmdbClient,
    private val keyStore: SecureKeyStore,
    private val prefs: TmdbPreferences,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    val hasKey: Flow<Boolean> = keyStore.hasKey
    val language: Flow<String> = prefs.language
    val region: Flow<String> = prefs.region
    val imageConfig: Flow<ImageConfig?> = prefs.imageConfig
    val recentSearches: Flow<List<String>> = prefs.recentSearches

    /** Validates the key against `/configuration` and only then stores it. */
    suspend fun saveKey(raw: String): TmdbResult<ImageConfig> = withContext(io) {
        val credentials = TmdbCredentials.parse(raw)
            ?: return@withContext TmdbResult.Failure(
                LoadError.InvalidKey,
                "That does not look like a TMDB key. Use the 32-character v3 key or a v4 token.",
            )
        when (val result = client.configuration(credentials)) {
            is TmdbResult.Success -> {
                keyStore.save(raw.trim())
                prefs.setImageConfig(result.value)
                result
            }

            is TmdbResult.Failure -> result
        }
    }

    suspend fun testKey(raw: String): TmdbResult<ImageConfig> = withContext(io) {
        val credentials = TmdbCredentials.parse(raw)
            ?: return@withContext TmdbResult.Failure(
                LoadError.InvalidKey,
                "That does not look like a TMDB key.",
            )
        client.configuration(credentials)
    }

    suspend fun clearKey() = withContext(io) {
        keyStore.clear()
    }

    /**
     * Debug builds read the dev key from the git-ignored `local.properties`. It is only applied
     * when no key is stored, so a key typed by the user always wins.
     */
    suspend fun ensureDevKey(raw: String) = withContext(io) {
        if (raw.isBlank()) return@withContext
        val stored = keyStore.read()
        if (stored != null) {
            if (prefs.imageConfig.first() == null) refreshConfigurationLocked()
            return@withContext
        }
        val credentials = TmdbCredentials.parse(raw) ?: return@withContext
        when (val result = client.configuration(credentials)) {
            is TmdbResult.Success -> {
                keyStore.save(raw.trim())
                prefs.setImageConfig(result.value)
            }

            is TmdbResult.Failure -> Unit
        }
    }

    suspend fun refreshConfiguration() = withContext(io) { refreshConfigurationLocked() }

    private suspend fun refreshConfigurationLocked() {
        val credentials = keyStore.read()?.let(TmdbCredentials::parse) ?: return
        val result = client.configuration(credentials)
        if (result is TmdbResult.Success) prefs.setImageConfig(result.value)
    }

    suspend fun search(query: String, page: Int = 1): TmdbResult<SearchPage> = withContext(io) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            return@withContext TmdbResult.Success(SearchPage(emptyList(), 0, 0))
        }
        val credentials = keyStore.read()?.let(TmdbCredentials::parse)
            ?: return@withContext TmdbResult.Failure(LoadError.NoKey, "Add a TMDB key in Settings.")
        val result = client.searchMulti(credentials, clean, page, prefs.currentLanguage())
        if (result is TmdbResult.Success && page == 1) prefs.addRecentSearch(clean)
        result
    }

    suspend fun trending(page: Int = 1, window: String = "week"): TmdbResult<SearchPage> =
        withContext(io) {
            val credentials = keyStore.read()?.let(TmdbCredentials::parse)
                ?: return@withContext TmdbResult.Failure(
                    LoadError.NoKey,
                    "Add a TMDB key in Settings.",
                )
            client.trending(credentials, page, prefs.currentLanguage(), window)
        }

    suspend fun detail(mediaType: MediaType, tmdbId: Int): TmdbResult<TitleDetail> = withContext(io) {
        val credentials = keyStore.read()?.let(TmdbCredentials::parse)
            ?: return@withContext TmdbResult.Failure(LoadError.NoKey, "Add a TMDB key in Settings.")
        client.detail(
            credentials = credentials,
            mediaType = mediaType,
            tmdbId = tmdbId,
            language = prefs.currentLanguage(),
            region = prefs.currentRegion(),
        )
    }

    suspend fun season(mediaType: MediaType, tmdbId: Int, season: Int): TmdbResult<Season> =
        withContext(io) {
            val credentials = keyStore.read()?.let(TmdbCredentials::parse)
                ?: return@withContext TmdbResult.Failure(LoadError.NoKey, "Add a TMDB key in Settings.")
            client.season(credentials, tmdbId, season, prefs.currentLanguage())
        }

    suspend fun setLanguage(language: String) = withContext(io) {
        prefs.setLanguage(language)
    }

    suspend fun setRegion(region: String) = withContext(io) {
        prefs.setRegion(region)
    }

    suspend fun clearRecentSearches() = withContext(io) {
        prefs.clearRecentSearches()
    }
}
