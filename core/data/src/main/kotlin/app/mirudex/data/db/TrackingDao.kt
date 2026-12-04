package app.mirudex.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import app.mirudex.model.MediaType
import kotlinx.coroutines.flow.Flow

/** Reads and writes user tracking state: the watchlist row, watched marks and the event log. */
@Dao
interface TrackingDao {

    @Upsert
    suspend fun upsertTracked(entity: TrackedEntity)

    @Query("SELECT * FROM tracked WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun tracked(mediaType: MediaType, tmdbId: Int): TrackedEntity?

    @Query("SELECT * FROM tracked WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    fun observeTracked(mediaType: MediaType, tmdbId: Int): Flow<TrackedEntity?>

    @Query("SELECT * FROM tracked")
    fun observeTrackedTitles(): Flow<List<TrackedEntity>>

    @Query("SELECT mediaType, tmdbId FROM tracked")
    fun observeTrackedKeys(): Flow<List<TitleKey>>

    @Query("DELETE FROM tracked WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun deleteTracked(mediaType: MediaType, tmdbId: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchedEpisode(entity: WatchedEpisodeEntity)

    @Query(
        "DELETE FROM watched_episode WHERE mediaType = :mediaType AND tmdbId = :tmdbId " +
            "AND seasonNumber = :seasonNumber AND episodeNumber = :episodeNumber",
    )
    suspend fun deleteWatchedEpisode(
        mediaType: MediaType,
        tmdbId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
    )

    @Query("SELECT * FROM watched_episode WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    fun observeWatchedEpisodes(
        mediaType: MediaType,
        tmdbId: Int,
    ): Flow<List<WatchedEpisodeEntity>>

    @Query("SELECT * FROM watched_episode WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun watchedEpisodes(mediaType: MediaType, tmdbId: Int): List<WatchedEpisodeEntity>

    @Query("DELETE FROM watched_episode WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun deleteWatchedEpisodes(mediaType: MediaType, tmdbId: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchedMovie(entity: WatchedMovieEntity)

    @Query("SELECT * FROM watched_movie WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun watchedMovie(mediaType: MediaType, tmdbId: Int): WatchedMovieEntity?

    @Query("SELECT * FROM watched_movie WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    fun observeWatchedMovie(mediaType: MediaType, tmdbId: Int): Flow<WatchedMovieEntity?>

    @Query("DELETE FROM watched_movie WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun deleteWatchedMovie(mediaType: MediaType, tmdbId: Int)

    @Insert
    suspend fun insertEvent(entity: WatchEventEntity): Long

    @Query(
        "DELETE FROM watch_event WHERE id = (" +
            "SELECT id FROM watch_event WHERE mediaType = :mediaType AND tmdbId = :tmdbId " +
            "AND seasonNumber = :seasonNumber AND episodeNumber = :episodeNumber " +
            "ORDER BY watchedAt DESC, id DESC LIMIT 1)",
    )
    suspend fun deleteNewestEpisodeEvent(
        mediaType: MediaType,
        tmdbId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
    )

    @Query("DELETE FROM watch_event WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun deleteEventsForTitle(mediaType: MediaType, tmdbId: Int)

    @Query("SELECT COUNT(*) FROM watched_episode")
    suspend fun watchedEpisodeCount(): Int

    @Query("SELECT COUNT(*) FROM watched_movie")
    suspend fun watchedMovieCount(): Int

    @Query("SELECT COUNT(*) FROM tracked")
    suspend fun trackedCount(): Int

    @Query("SELECT watchedAt FROM watch_event ORDER BY watchedAt DESC")
    fun observeEventTimes(): Flow<List<Long>>

    /**
     * One row of counters for the stats screen. Sub-selects keep it a single invalidation-tracked
     * query, so the chart and totals update together after any mark.
     */
    @Query(
        "SELECT (SELECT COUNT(*) FROM tracked WHERE mediaType = 'tv') AS shows, " +
            "(SELECT COUNT(*) FROM tracked WHERE mediaType = 'movie') AS movies, " +
            "(SELECT COUNT(*) FROM watched_episode) AS watchedEpisodes, " +
            "(SELECT COUNT(*) FROM watched_movie) AS watchedMovies",
    )
    fun observeStatsCounts(): Flow<StatsCounts>
}

/** Projection for the stats totals. */
data class StatsCounts(
    val shows: Int,
    val movies: Int,
    val watchedEpisodes: Int,
    val watchedMovies: Int,
)
