package app.mirudex.data.backup

import app.mirudex.model.MediaType
import app.mirudex.model.WatchStatus
import kotlinx.serialization.Serializable

const val BACKUP_FORMAT = "mirudex-backup"
const val BACKUP_FORMAT_VERSION = 1

/**
 * The whole library in one JSON document. Catalogue rows travel with the tracking rows so a
 * restored phone draws Home offline before it talks to TMDB again. Nothing secret is here: no
 * TMDB key and no SAF folder URI.
 *
 * Lists nest their items because the list ids are database-local and meaningless on another
 * phone; the name is the stable key.
 */
@Serializable
data class BackupEnvelope(
    val format: String = BACKUP_FORMAT,
    val formatVersion: Int = BACKUP_FORMAT_VERSION,
    val appVersion: String = "",
    val exportedAt: String = "",
    val settings: BackupSettings = BackupSettings(),
    val titles: List<BackupTitle> = emptyList(),
    val seasons: List<BackupSeason> = emptyList(),
    val episodes: List<BackupEpisode> = emptyList(),
    val tracked: List<BackupTracked> = emptyList(),
    val watchedEpisodes: List<BackupWatchedEpisode> = emptyList(),
    val watchedMovies: List<BackupWatchedMovie> = emptyList(),
    val watchEvents: List<BackupWatchEvent> = emptyList(),
    val lists: List<BackupList> = emptyList(),
) {
    val isEmpty: Boolean
        get() = tracked.isEmpty() &&
            watchedEpisodes.isEmpty() &&
            watchedMovies.isEmpty() &&
            watchEvents.isEmpty() &&
            lists.isEmpty()
}

/** Preferences worth carrying; appearance, language and the Home layout, never the key or folder. */
@Serializable
data class BackupSettings(
    val language: String = "en-US",
    val region: String = "AUTO",
    val accent: String = "CRIMSON",
    val customAccent: Long = 0L,
    /** Encoded Home layout; blank in backups made before the layout existed. */
    val homeOrder: String = "",
    val homeHidden: String = "",
    val homeCollapsed: String = "",
)

@Serializable
data class BackupTitle(
    val mediaType: String,
    val tmdbId: Int,
    val title: String,
    val originalTitle: String? = null,
    val tagline: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val logoPath: String? = null,
    val overview: String = "",
    val year: Int? = null,
    val releaseDate: String? = null,
    val showStatus: String? = null,
    val totalSeasons: Int? = null,
    val episodeCount: Int? = null,
    val runtimeMinutes: Int? = null,
    val rating: Double = 0.0,
    val voteCount: Int = 0,
    /** Delimiter-encoded with the database converters, so the JSON stays flat and readable. */
    val genres: String = "",
    val cast: String = "",
    val availability: String? = null,
    val lastFetchedAt: Long = 0,
    val lastAccessedAt: Long = 0,
)

@Serializable
data class BackupSeason(
    val mediaType: String,
    val tmdbId: Int,
    val seasonNumber: Int,
    val name: String,
    val overview: String = "",
    val posterPath: String? = null,
    val episodeCount: Int = 0,
    val airDate: String? = null,
    val lastFetchedAt: Long = 0,
)

@Serializable
data class BackupEpisode(
    val mediaType: String,
    val tmdbId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val overview: String = "",
    val airDate: String? = null,
    val runtimeMinutes: Int? = null,
    val stillPath: String? = null,
    val episodeType: String? = null,
)

@Serializable
data class BackupTracked(
    val mediaType: String,
    val tmdbId: Int,
    val status: String,
    val addedAt: Long,
    val lastWatchedAt: Long? = null,
    val nextSeason: Int? = null,
    val nextEpisode: Int? = null,
    val nextAirDate: String? = null,
)

@Serializable
data class BackupWatchedEpisode(
    val mediaType: String,
    val tmdbId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val watchedAt: Long,
)

@Serializable
data class BackupWatchedMovie(
    val mediaType: String,
    val tmdbId: Int,
    val watchedAt: Long,
)

@Serializable
data class BackupWatchEvent(
    val mediaType: String,
    val tmdbId: Int,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val watchedAt: Long,
)

@Serializable
data class BackupList(
    val name: String,
    val color: Long = 0,
    val sortIndex: Int = 0,
    val createdAt: Long = 0,
    val items: List<BackupListItem> = emptyList(),
)

@Serializable
data class BackupListItem(
    val mediaType: String,
    val tmdbId: Int,
    val addedAt: Long = 0,
    val sortIndex: Int = 0,
)

/** Merge keeps what is on the phone and lets the file win where both hold a row. */
enum class RestoreMode { MERGE, REPLACE }

enum class BackupSource { MIRUDEX, WATCHLOOM, CSV }

/** What the import confirmation shows before anything is written. */
data class BackupPreview(
    val source: BackupSource,
    val exportedAt: String?,
    val appVersion: String?,
    val shows: Int,
    val movies: Int,
    val watchedEpisodes: Int,
    val watchedMovies: Int,
    val lists: Int,
) {
    val titles: Int get() = shows + movies
}

data class RestoreOutcome(
    val titles: Int,
    val watchedEpisodes: Int,
    val watchedMovies: Int,
    val lists: Int,
)

sealed interface BackupParse {
    data class Ok(val envelope: BackupEnvelope) : BackupParse
    data object Invalid : BackupParse
    data object Newer : BackupParse
    data object Empty : BackupParse
}

/** A parsed import from any source, reduced to the fields MiruDex can store. */
data class ImportedLibrary(
    val exportedAt: String?,
    val titles: List<ImportedTitle>,
    val lists: List<ImportedList>,
) {
    val preview: BackupPreview
        get() = BackupPreview(
            source = BackupSource.WATCHLOOM,
            exportedAt = exportedAt,
            appVersion = null,
            shows = titles.count { it.mediaType == MediaType.TV },
            movies = titles.count { it.mediaType == MediaType.MOVIE },
            watchedEpisodes = titles.sumOf { it.watchedEpisodes.size },
            watchedMovies = titles.count { it.movieWatchedAt != null },
            lists = lists.size,
        )
}

data class ImportedTitle(
    val mediaType: MediaType,
    val tmdbId: Int,
    val title: String,
    val posterPath: String?,
    val status: WatchStatus,
    val watchedEpisodes: List<ImportedEpisode>,
    val movieWatchedAt: Long?,
    val nextEpisode: ImportedEpisodeRef?,
    /** Present in a CSV; an older export or Watchloom leaves these null. */
    val year: Int? = null,
    val addedAt: Long? = null,
    val lastWatchedAt: Long? = null,
)

data class ImportedEpisode(
    val season: Int,
    val episode: Int,
    val watchedAt: Long,
)

data class ImportedEpisodeRef(val season: Int, val episode: Int)

data class ImportedList(val name: String, val items: List<ImportedListItem>)

/** The title is optional; when present it lets an import show a name before TMDB is reached. */
data class ImportedListItem(
    val mediaType: MediaType,
    val tmdbId: Int,
    val title: String? = null,
)

/**
 * An imported list keeps the order it was written in: CSV rows and Watchloom items are numbered so
 * the list reads top to bottom exactly as the file does, not in database insertion order.
 */
fun ImportedList.toBackupList(sortIndex: Int = 0): BackupList = BackupList(
    name = name,
    sortIndex = sortIndex,
    items = items.mapIndexed { index, item ->
        BackupListItem(
            mediaType = item.mediaType.wire,
            tmdbId = item.tmdbId,
            sortIndex = index,
        )
    },
)

sealed interface WatchloomParse {
    data class Ok(val data: ImportedLibrary) : WatchloomParse
    data object Invalid : WatchloomParse
    data object Newer : WatchloomParse
    data object Empty : WatchloomParse
}
