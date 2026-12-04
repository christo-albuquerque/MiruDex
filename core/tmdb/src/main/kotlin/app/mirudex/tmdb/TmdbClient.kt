package app.mirudex.tmdb

import app.mirudex.model.ImageConfig
import app.mirudex.model.LoadError
import app.mirudex.model.MediaType
import app.mirudex.model.SearchPage
import app.mirudex.model.Season
import app.mirudex.model.TitleDetail
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * One small TMDB client: OkHttp, kotlinx.serialization, typed failures and a request gate.
 *
 * The gate keeps at most [maxConcurrent] calls in flight and spaces request starts by
 * [requestSpacingMs] so a burst of search typing cannot hammer the API. No logging interceptor is
 * installed on purpose: v3 keys travel in the query string.
 */
class TmdbClient(
    private val http: OkHttpClient = OkHttpClient(),
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val json: Json = TmdbJson,
    private val maxConcurrent: Int = 4,
    private val requestSpacingMs: Long = 250L,
    private val maxRetries: Int = 2,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val gate = Semaphore(maxConcurrent)
    private val spacing = Mutex()
    private var lastStart = 0L

    suspend fun configuration(credentials: TmdbCredentials?): TmdbResult<ImageConfig> =
        call(credentials, "configuration") { body ->
            json.decodeFromString<ConfigurationDto>(body).images.toImageConfig()
        }

    suspend fun searchMulti(
        credentials: TmdbCredentials?,
        query: String,
        page: Int = 1,
        language: String = DEFAULT_LANGUAGE,
    ): TmdbResult<SearchPage> = call(
        credentials = credentials,
        path = "search/multi",
        params = mapOf(
            "query" to query,
            "page" to page.toString(),
            "include_adult" to "false",
            "language" to language,
        ),
    ) { body ->
        json.decodeFromString<SearchResponseDto>(body).toSearchPage()
    }

    suspend fun trending(
        credentials: TmdbCredentials?,
        page: Int = 1,
        language: String = DEFAULT_LANGUAGE,
        window: String = "week",
    ): TmdbResult<SearchPage> = call(
        credentials = credentials,
        path = "trending/all/$window",
        params = mapOf(
            "page" to page.toString(),
            "language" to language,
        ),
    ) { body ->
        json.decodeFromString<SearchResponseDto>(body).toSearchPage()
    }

    suspend fun detail(
        credentials: TmdbCredentials?,
        mediaType: MediaType,
        tmdbId: Int,
        language: String = DEFAULT_LANGUAGE,
        region: String? = null,
    ): TmdbResult<TitleDetail> = call(
        credentials = credentials,
        path = "${mediaType.wire}/$tmdbId",
        params = mapOf(
            "append_to_response" to "credits,images,watch/providers",
            "include_image_language" to "en,null",
            "language" to language,
        ),
    ) { body ->
        json.decodeFromString<DetailDto>(body).toTitleDetail(mediaType, region)
    }

    /** One season with its episodes, used when a show is added so all episodes can be cached. */
    suspend fun season(
        credentials: TmdbCredentials?,
        tmdbId: Int,
        seasonNumber: Int,
        language: String = DEFAULT_LANGUAGE,
    ): TmdbResult<Season> = call(
        credentials = credentials,
        path = "tv/$tmdbId/season/$seasonNumber",
        params = mapOf("language" to language),
    ) { body ->
        json.decodeFromString<SeasonDetailDto>(body).toSeason(MediaType.TV, tmdbId)
    }

    private suspend fun <T> call(
        credentials: TmdbCredentials?,
        path: String,
        params: Map<String, String> = emptyMap(),
        decode: (String) -> T,
    ): TmdbResult<T> {
        if (credentials == null) {
            return TmdbResult.Failure(LoadError.NoKey, "Add a TMDB key in Settings.")
        }

        var attempt = 0
        while (true) {
            val request = buildRequest(credentials, path, params)
            val response = try {
                gate.withPermit {
                    spaceRequests()
                    http.newCall(request).execute()
                }
            } catch (error: IOException) {
                return TmdbResult.Failure(LoadError.Offline, error.message)
            }

            response.use { result ->
                if (result.isSuccessful) {
                    val body = result.body?.string().orEmpty()
                    return try {
                        TmdbResult.Success(decode(body))
                    } catch (error: Exception) {
                        TmdbResult.Failure(LoadError.Server, "TMDB returned an unreadable response.")
                    }
                }

                when (result.code) {
                    401, 403 -> return TmdbResult.Failure(LoadError.InvalidKey, "TMDB rejected the key.")
                    404 -> return TmdbResult.Failure(LoadError.NotFound, "That title is not available.")
                    429 -> {
                        if (attempt >= maxRetries) {
                            return TmdbResult.Failure(LoadError.RateLimited, "TMDB is limiting requests.")
                        }
                        delay(retryDelay(result, attempt))
                        attempt++
                    }

                    in 500..599 -> {
                        if (attempt >= maxRetries) {
                            return TmdbResult.Failure(LoadError.Server, "TMDB is unavailable right now.")
                        }
                        delay(retryDelay(result, attempt))
                        attempt++
                    }

                    else -> return TmdbResult.Failure(LoadError.Server, "Request failed (${result.code}).")
                }
            }
        }
    }

    private fun buildRequest(
        credentials: TmdbCredentials,
        path: String,
        params: Map<String, String>,
    ): Request {
        val url = (baseUrl.trimEnd('/') + "/" + path.trimStart('/'))
            .toHttpUrl()
            .newBuilder()
            .apply {
                params.forEach { (name, value) -> addQueryParameter(name, value) }
                if (credentials is TmdbCredentials.ApiKey) {
                    addQueryParameter("api_key", credentials.value)
                }
            }
            .build()

        return Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .apply {
                if (credentials is TmdbCredentials.Bearer) {
                    header("Authorization", "Bearer ${credentials.token}")
                }
            }
            .build()
    }

    /** Serialises request starts so bursts stay inside TMDB's comfort zone. */
    private suspend fun spaceRequests() {
        if (requestSpacingMs <= 0L) return
        spacing.withLock {
            val wait = requestSpacingMs - (now() - lastStart)
            if (wait > 0L) delay(wait)
            lastStart = now()
        }
    }

    private fun retryDelay(response: Response, attempt: Int): Long {
        val retryAfter = response.header("Retry-After")?.toLongOrNull()
        return if (retryAfter != null) {
            retryAfter.coerceIn(0L, 30L) * 1_000L
        } else {
            300L * (1L shl attempt)
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.themoviedb.org/3/"
        const val DEFAULT_LANGUAGE = "en-US"

        val TmdbJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
            coerceInputValues = true
        }
    }
}
