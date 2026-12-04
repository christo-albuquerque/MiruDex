package app.mirudex.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.mirudex.model.CastMember
import app.mirudex.model.Genre
import app.mirudex.model.MediaType
import app.mirudex.model.WatchAvailability
import app.mirudex.model.WatchProvider
import app.mirudex.model.WatchStatus

/** Cached TMDB metadata for one title. Keyed by both spaces because TV and film ids collide. */
@Entity(tableName = "title", primaryKeys = ["mediaType", "tmdbId"])
data class TitleEntity(
    val mediaType: MediaType,
    val tmdbId: Int,
    val title: String,
    val originalTitle: String?,
    val tagline: String?,
    val posterPath: String?,
    val backdropPath: String?,
    val logoPath: String?,
    val overview: String,
    val year: Int?,
    val releaseDate: String?,
    val showStatus: String?,
    val totalSeasons: Int?,
    val episodeCount: Int?,
    val runtimeMinutes: Int?,
    val rating: Double,
    val voteCount: Int,
    val genres: List<Genre>,
    val cast: List<CastMember>,
    /** Where to watch, as last reported for the user's region. Refreshed on every open. */
    val availability: WatchAvailability?,
    val lastFetchedAt: Long,
    val lastAccessedAt: Long,
)

@Entity(tableName = "season", primaryKeys = ["mediaType", "tmdbId", "seasonNumber"])
data class SeasonEntity(
    val mediaType: MediaType,
    val tmdbId: Int,
    val seasonNumber: Int,
    val name: String,
    val overview: String,
    val posterPath: String?,
    val episodeCount: Int,
    val airDate: String?,
    val lastFetchedAt: Long,
)

@Entity(
    tableName = "episode",
    primaryKeys = ["mediaType", "tmdbId", "seasonNumber", "episodeNumber"],
    indices = [Index(value = ["airDate"])],
)
data class EpisodeEntity(
    val mediaType: MediaType,
    val tmdbId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val overview: String,
    val airDate: String?,
    val runtimeMinutes: Int?,
    val stillPath: String?,
    val episodeType: String?,
)

@Entity(
    tableName = "tracked",
    primaryKeys = ["mediaType", "tmdbId"],
    indices = [Index(value = ["status", "lastWatchedAt"]), Index(value = ["nextAirDate"])],
)
data class TrackedEntity(
    val mediaType: MediaType,
    val tmdbId: Int,
    val status: WatchStatus,
    val addedAt: Long,
    val lastWatchedAt: Long?,
    val nextSeason: Int?,
    val nextEpisode: Int?,
    val nextAirDate: String?,
)

@Entity(
    tableName = "watched_episode",
    primaryKeys = ["mediaType", "tmdbId", "seasonNumber", "episodeNumber"],
    indices = [Index(value = ["tmdbId"])],
)
data class WatchedEpisodeEntity(
    val mediaType: MediaType,
    val tmdbId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val watchedAt: Long,
)

@Entity(tableName = "watched_movie", primaryKeys = ["mediaType", "tmdbId"])
data class WatchedMovieEntity(
    val mediaType: MediaType,
    val tmdbId: Int,
    val watchedAt: Long,
)

@Entity(tableName = "watch_event", indices = [Index(value = ["watchedAt"])])
data class WatchEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaType: MediaType,
    val tmdbId: Int,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val watchedAt: Long,
)

@Entity(tableName = "list")
data class ListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long,
    val sortIndex: Int,
    val createdAt: Long,
)

@Entity(
    tableName = "list_item",
    primaryKeys = ["listId", "mediaType", "tmdbId"],
    indices = [Index(value = ["listId", "sortIndex"])],
)
data class ListItemEntity(
    val listId: Long,
    val mediaType: MediaType,
    val tmdbId: Int,
    val addedAt: Long,
    val sortIndex: Int,
)
