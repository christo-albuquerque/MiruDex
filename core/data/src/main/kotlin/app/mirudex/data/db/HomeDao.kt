package app.mirudex.data.db

import androidx.room.Dao
import androidx.room.Query
import app.mirudex.model.MediaType
import app.mirudex.model.WatchStatus
import kotlinx.coroutines.flow.Flow

/**
 * Read-only joins for Home. Rails are assembled from these rows in [app.mirudex.data.HomeRepository]
 * so the screen never has to walk every episode or title itself.
 */
@Dao
interface HomeDao {

    /**
     * Tracked titles with the artwork and the numbers the rails need. Counts exclude specials so a
     * show's progress matches the detail screen, which also ignores season zero.
     */
    @Query(
        """
        SELECT t.mediaType AS mediaType, t.tmdbId AS tmdbId, t.status AS status,
               t.addedAt AS addedAt, t.lastWatchedAt AS lastWatchedAt,
               t.nextSeason AS nextSeason, t.nextEpisode AS nextEpisode,
               t.nextAirDate AS nextAirDate,
               ti.title AS title, ti.year AS year, ti.posterPath AS posterPath,
               ti.backdropPath AS backdropPath,
               (SELECT COUNT(*) FROM watched_episode w
                 WHERE w.mediaType = t.mediaType AND w.tmdbId = t.tmdbId
                   AND w.seasonNumber > 0) AS watchedEpisodes,
               (SELECT COUNT(*) FROM episode e
                 WHERE e.mediaType = t.mediaType AND e.tmdbId = t.tmdbId
                   AND e.seasonNumber > 0 AND e.airDate IS NOT NULL
                   AND e.airDate <= :today) AS airedEpisodes,
               (SELECT COUNT(*) FROM watched_movie wm
                 WHERE wm.mediaType = t.mediaType AND wm.tmdbId = t.tmdbId) AS watchedMovie,
               (SELECT e.title FROM episode e
                 WHERE e.mediaType = t.mediaType AND e.tmdbId = t.tmdbId
                   AND e.seasonNumber = t.nextSeason
                   AND e.episodeNumber = t.nextEpisode) AS nextEpisodeTitle
        FROM tracked t
        INNER JOIN title ti ON ti.mediaType = t.mediaType AND ti.tmdbId = t.tmdbId
        ORDER BY t.addedAt DESC
        """,
    )
    fun observeCards(today: String): Flow<List<HomeCardRow>>

    /** One row per title, using the newest event so a rewatch does not duplicate the rail. */
    @Query(
        """
        SELECT ev.mediaType AS mediaType, ev.tmdbId AS tmdbId,
               MAX(ev.watchedAt) AS watchedAt,
               ti.title AS title, ti.year AS year, ti.posterPath AS posterPath
        FROM watch_event ev
        INNER JOIN title ti ON ti.mediaType = ev.mediaType AND ti.tmdbId = ev.tmdbId
        GROUP BY ev.mediaType, ev.tmdbId
        ORDER BY watchedAt DESC
        LIMIT :limit
        """,
    )
    fun observeRecentWatches(limit: Int): Flow<List<RecentWatchRow>>
}

/** Projection for [HomeDao.observeCards]. */
data class HomeCardRow(
    val mediaType: MediaType,
    val tmdbId: Int,
    val status: WatchStatus,
    val addedAt: Long,
    val lastWatchedAt: Long?,
    val nextSeason: Int?,
    val nextEpisode: Int?,
    val nextAirDate: String?,
    val title: String,
    val year: Int?,
    val posterPath: String?,
    val backdropPath: String?,
    val watchedEpisodes: Int,
    val airedEpisodes: Int,
    val watchedMovie: Int,
    val nextEpisodeTitle: String?,
)

/** Projection for [HomeDao.observeRecentWatches]. */
data class RecentWatchRow(
    val mediaType: MediaType,
    val tmdbId: Int,
    val watchedAt: Long,
    val title: String,
    val year: Int?,
    val posterPath: String?,
)
