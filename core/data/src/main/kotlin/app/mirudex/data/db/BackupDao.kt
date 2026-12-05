package app.mirudex.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.mirudex.model.MediaType

/**
 * Whole-table reads and writes for backup and restore. Kept apart from the repositories that own
 * per-title behaviour so a restore can be one transaction with predictable order.
 */
@Dao
interface BackupDao {

    @Query("SELECT * FROM title") suspend fun titles(): List<TitleEntity>
    @Query("SELECT * FROM season") suspend fun seasons(): List<SeasonEntity>
    @Query("SELECT * FROM episode") suspend fun episodes(): List<EpisodeEntity>
    @Query("SELECT * FROM tracked") suspend fun tracked(): List<TrackedEntity>
    @Query("SELECT * FROM watched_episode") suspend fun watchedEpisodes(): List<WatchedEpisodeEntity>
    @Query("SELECT * FROM watched_movie") suspend fun watchedMovies(): List<WatchedMovieEntity>
    @Query("SELECT * FROM watch_event") suspend fun watchEvents(): List<WatchEventEntity>
    @Query("SELECT * FROM list ORDER BY sortIndex, id") suspend fun lists(): List<ListEntity>
    @Query("SELECT * FROM list_item") suspend fun listItems(): List<ListItemEntity>

    /** Titles an import created without metadata; they need a TMDB refresh before Home looks right. */
    @Query("SELECT mediaType, tmdbId FROM title WHERE lastFetchedAt = 0 LIMIT :limit")
    suspend fun unfetched(limit: Int): List<TitleKeyRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTitles(rows: List<TitleEntity>)

    /** Imports keep metadata that is already on the phone; only a missing row is added. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTitlesIfAbsent(rows: List<TitleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeasons(rows: List<SeasonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisodes(rows: List<EpisodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracked(rows: List<TrackedEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchedEpisodes(rows: List<WatchedEpisodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchedMovies(rows: List<WatchedMovieEntity>)

    @Insert
    suspend fun insertEvents(rows: List<WatchEventEntity>)

    @Insert
    suspend fun insertList(row: ListEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListItems(rows: List<ListItemEntity>)

    @Query("DELETE FROM list_item") suspend fun clearListItems()
    @Query("DELETE FROM list") suspend fun clearLists()
    @Query("DELETE FROM watch_event") suspend fun clearEvents()
    @Query("DELETE FROM watched_movie") suspend fun clearWatchedMovies()
    @Query("DELETE FROM watched_episode") suspend fun clearWatchedEpisodes()
    @Query("DELETE FROM tracked") suspend fun clearTracked()
    @Query("DELETE FROM episode") suspend fun clearEpisodes()
    @Query("DELETE FROM season") suspend fun clearSeasons()
    @Query("DELETE FROM title") suspend fun clearTitles()
}

/** Projection for [BackupDao.unfetched]. */
data class TitleKeyRow(val mediaType: MediaType, val tmdbId: Int)
