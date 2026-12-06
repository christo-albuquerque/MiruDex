package app.mirudex.data.db

import androidx.room.Dao
import androidx.room.Query

/**
 * Bulk reads and deletes for the Settings data card. Everything here is a whole-table operation,
 * kept out of the repositories that own per-title state.
 */
@Dao
interface MaintenanceDao {

    @Query(
        "SELECT (SELECT COUNT(*) FROM title) AS titles, " +
            "(SELECT COUNT(*) FROM episode) AS episodes, " +
            "(SELECT COUNT(*) FROM tracked) AS tracked",
    )
    suspend fun footprint(): LibraryFootprint

    @Query(
        "SELECT COUNT(*) FROM title WHERE NOT EXISTS (" +
            "SELECT 1 FROM tracked WHERE tracked.mediaType = title.mediaType " +
            "AND tracked.tmdbId = title.tmdbId) AND NOT EXISTS (" +
            "SELECT 1 FROM list_item WHERE list_item.mediaType = title.mediaType " +
            "AND list_item.tmdbId = title.tmdbId)",
    )
    suspend fun untrackedTitleCount(): Int

    @Query(
        "DELETE FROM episode WHERE NOT EXISTS (" +
            "SELECT 1 FROM tracked WHERE tracked.mediaType = episode.mediaType " +
            "AND tracked.tmdbId = episode.tmdbId)",
    )
    suspend fun deleteUntrackedEpisodes()

    @Query(
        "DELETE FROM season WHERE NOT EXISTS (" +
            "SELECT 1 FROM tracked WHERE tracked.mediaType = season.mediaType " +
            "AND tracked.tmdbId = season.tmdbId)",
    )
    suspend fun deleteUntrackedSeasons()

    @Query(
        "DELETE FROM title WHERE NOT EXISTS (" +
            "SELECT 1 FROM tracked WHERE tracked.mediaType = title.mediaType " +
            "AND tracked.tmdbId = title.tmdbId) AND NOT EXISTS (" +
            "SELECT 1 FROM list_item WHERE list_item.mediaType = title.mediaType " +
            "AND list_item.tmdbId = title.tmdbId)",
    )
    suspend fun deleteUntrackedTitles()

    @Query("DELETE FROM list_item")
    suspend fun clearListItems()

    @Query("DELETE FROM list")
    suspend fun clearLists()

    @Query("DELETE FROM watch_event")
    suspend fun clearEvents()

    @Query("DELETE FROM watched_episode")
    suspend fun clearWatchedEpisodes()

    @Query("DELETE FROM watched_movie")
    suspend fun clearWatchedMovies()

    @Query("DELETE FROM tracked")
    suspend fun clearTracked()

    @Query("DELETE FROM episode")
    suspend fun clearEpisodes()

    @Query("DELETE FROM season")
    suspend fun clearSeasons()

    @Query("DELETE FROM title")
    suspend fun clearTitles()
}

/** Row counts for the storage card; byte sizes are measured on the app side. */
data class LibraryFootprint(
    val titles: Int,
    val episodes: Int,
    val tracked: Int,
)
