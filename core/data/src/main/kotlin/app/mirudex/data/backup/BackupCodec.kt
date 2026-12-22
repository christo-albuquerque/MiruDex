package app.mirudex.data.backup

import app.mirudex.model.MediaType
import app.mirudex.model.WatchStatus
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Pure JSON in and out, kept free of Room so the formats are unit-testable on the JVM. The
 * repository only supplies the rows and performs the writes.
 */
object BackupCodec {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encode(envelope: BackupEnvelope): String = json.encodeToString(envelope)

    fun parse(text: String): BackupParse {
        // Check the marker before decoding: every field has a default, so without this any JSON
        // object would look like an empty MiruDex backup.
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull()
        if (root !is JsonObject) return BackupParse.Invalid
        val marker = (root["format"] as? JsonPrimitive)?.contentOrNull
        if (marker != BACKUP_FORMAT) return BackupParse.Invalid
        val envelope = runCatching { json.decodeFromJsonElement<BackupEnvelope>(root) }.getOrNull()
            ?: return BackupParse.Invalid
        if (envelope.formatVersion > BACKUP_FORMAT_VERSION) return BackupParse.Newer
        if (envelope.isEmpty) return BackupParse.Empty
        return BackupParse.Ok(envelope)
    }

    fun preview(envelope: BackupEnvelope): BackupPreview = BackupPreview(
        source = BackupSource.MIRUDEX,
        exportedAt = envelope.exportedAt.ifBlank { null },
        appVersion = envelope.appVersion.ifBlank { null },
        shows = envelope.tracked.count { it.mediaType == MediaType.TV.wire },
        movies = envelope.tracked.count { it.mediaType == MediaType.MOVIE.wire },
        watchedEpisodes = envelope.watchedEpisodes.size,
        watchedMovies = envelope.watchedMovies.size,
        lists = envelope.lists.size,
    )

    // --- Watchloom ----------------------------------------------------------------

    private const val WATCHLOOM_FORMAT = "watchloom-account"
    private const val WATCHLOOM_MAX_VERSION = 2
    private const val MAX_TMDB_ID = 1_000_000_000

    /** Watchloom's export, tolerated field by field: an unknown or missing value is skipped. */
    @Serializable
    private data class RawExport(
        val format: String = "",
        val version: Int = 0,
        val exportedAt: String? = null,
        val tracking: List<RawTracking> = emptyList(),
        val watchedEpisodes: Map<String, List<RawEpisode>> = emptyMap(),
        val watchedMovies: List<RawMovie> = emptyList(),
        val customLists: List<RawList> = emptyList(),
    )

    @Serializable
    private data class RawTracking(
        val id: String? = null,
        val tmdbId: Int? = null,
        val mediaType: String? = null,
        val title: String? = null,
        val posterPath: String? = null,
        val status: String? = null,
        val nextEpisode: RawEpisodeRef? = null,
    )

    @Serializable
    private data class RawEpisode(
        val season: Int? = null,
        val episode: Int? = null,
        val watchedAt: String? = null,
        val lastWatchedAt: String? = null,
    )

    @Serializable
    private data class RawEpisodeRef(
        val season: Int? = null,
        val episode: Int? = null,
    )

    @Serializable
    private data class RawMovie(
        val id: String? = null,
        val tmdbId: Int? = null,
        val lastWatchedAt: String? = null,
        val watchedAt: String? = null,
    )

    @Serializable
    private data class RawList(
        val name: String? = null,
        val order: Int? = null,
        val createdAt: Long? = null,
        val items: List<RawListItem> = emptyList(),
    )

    @Serializable
    private data class RawListItem(
        val tmdbId: Int? = null,
        val mediaType: String? = null,
        val title: String? = null,
    )

    private val trackingId = Regex("^(tv|movie)_(\\d{1,9})$")
    private val posterPath = Regex("^/[\\w.-]{1,100}$")

    fun parseWatchloom(text: String): WatchloomParse {
        val raw = runCatching { json.decodeFromString<RawExport>(text) }.getOrNull()
            ?: return WatchloomParse.Invalid
        if (raw.format != WATCHLOOM_FORMAT) return WatchloomParse.Invalid
        if (raw.version > WATCHLOOM_MAX_VERSION) return WatchloomParse.Newer

        val exportedAt = raw.exportedAt?.takeIf(::isIsoDate)
        val fallback = exportedAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: System.currentTimeMillis()

        val movies = HashMap<Int, Long>()
        raw.watchedMovies.forEach { movie ->
            val id = movie.tmdbId
                ?: movie.id?.toIntOrNull()
                ?: idFromKey(movie.id)
            if (id != null && id in 1 until MAX_TMDB_ID) {
                movies[id] = parseTime(movie.lastWatchedAt, movie.watchedAt) ?: fallback
            }
        }

        val titles = ArrayList<ImportedTitle>(raw.tracking.size)
        val seen = HashSet<String>()
        raw.tracking.forEach { entry ->
            val fromId = entry.id?.let { trackingId.matchEntire(it) }
            val mediaType = entry.mediaType?.let(MediaType::fromWire)
                ?: fromId?.groupValues?.get(1)?.let(MediaType::fromWire)
                ?: return@forEach
            val tmdbId = entry.tmdbId?.takeIf(::isTmdbId)
                ?: fromId?.groupValues?.get(2)?.toIntOrNull()?.takeIf(::isTmdbId)
                ?: return@forEach
            val key = "${mediaType.wire}_$tmdbId"
            if (!seen.add(key)) return@forEach

            val status = statusOf(entry.status)
            val watched = if (mediaType == MediaType.TV) {
                (raw.watchedEpisodes[tmdbId.toString()] ?: emptyList()).mapNotNull { episode ->
                    val season = episode.season?.takeIf { it >= 0 } ?: return@mapNotNull null
                    val number = episode.episode?.takeIf { it > 0 } ?: return@mapNotNull null
                    ImportedEpisode(
                        season = season,
                        episode = number,
                        watchedAt = parseTime(episode.watchedAt, episode.lastWatchedAt) ?: fallback,
                    )
                }.distinctBy { it.season to it.episode }
            } else {
                emptyList()
            }

            titles += ImportedTitle(
                mediaType = mediaType,
                tmdbId = tmdbId,
                title = entry.title?.trim()?.take(200).orEmpty(),
                posterPath = entry.posterPath?.takeIf { posterPath.matches(it) },
                status = status,
                watchedEpisodes = watched,
                // Only a watchedMovies row means watched; a planned film is tracked but not watched.
                movieWatchedAt = if (mediaType == MediaType.MOVIE) movies[tmdbId] else null,
                nextEpisode = entry.nextEpisode?.let { ref ->
                    val season = ref.season?.takeIf { it >= 0 }
                    val number = ref.episode?.takeIf { it > 0 }
                    if (season != null && number != null) ImportedEpisodeRef(season, number) else null
                },
            )
        }

        // A watched film with no tracking row still counts.
        movies.keys.forEach { tmdbId ->
            if (seen.add("${MediaType.MOVIE.wire}_$tmdbId")) {
                titles += ImportedTitle(
                    mediaType = MediaType.MOVIE,
                    tmdbId = tmdbId,
                    title = "",
                    posterPath = null,
                    status = WatchStatus.COMPLETED,
                    watchedEpisodes = emptyList(),
                    movieWatchedAt = movies[tmdbId],
                    nextEpisode = null,
                )
            }
        }

        val lists = raw.customLists.mapNotNull { list ->
            val name = list.name?.trim()?.take(80)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val items = list.items.mapNotNull { item ->
                val type = item.mediaType?.let(MediaType::fromWire) ?: return@mapNotNull null
                val id = item.tmdbId?.takeIf(::isTmdbId) ?: return@mapNotNull null
                ImportedListItem(
                    mediaType = type,
                    tmdbId = id,
                    title = item.title?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
                )
            }
            ImportedList(name, items)
        }

        if (titles.isEmpty() && lists.isEmpty()) return WatchloomParse.Empty
        return WatchloomParse.Ok(ImportedLibrary(exportedAt, titles, lists))
    }

    private fun statusOf(raw: String?): WatchStatus = when (raw) {
        "watching", "rewatching" -> WatchStatus.WATCHING
        "plan_to_watch" -> WatchStatus.PLAN_TO_WATCH
        "paused", "paused_rewatch" -> WatchStatus.PAUSED
        "stopped", "dropped" -> WatchStatus.STOPPED
        "completed" -> WatchStatus.COMPLETED
        // No status means the export left progress out; do not claim the user is watching it.
        else -> WatchStatus.PLAN_TO_WATCH
    }

    private fun isTmdbId(id: Int?): Boolean = id != null && id in 1 until MAX_TMDB_ID

    /** `movie_27205` in a watched-film row when the export leaves `tmdbId` out. */
    private fun idFromKey(key: String?): Int? =
        key?.let { trackingId.matchEntire(it) }?.groupValues?.get(2)?.toIntOrNull()

    private fun isIsoDate(value: String): Boolean =
        runCatching { Instant.parse(value) }.isSuccess

    private fun parseTime(vararg values: String?): Long? =
        values.filterNotNull().firstNotNullOfOrNull { value ->
            runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
        }
}
