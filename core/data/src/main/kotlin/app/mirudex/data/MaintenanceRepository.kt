package app.mirudex.data

import androidx.room.withTransaction
import app.mirudex.data.db.LibraryFootprint
import app.mirudex.data.db.MiruDatabase

/**
 * Destructive operations for Settings. Clearing the cache keeps every tracked title and its
 * progress; clearing everything removes the library but leaves the TMDB key and appearance alone.
 */
class MaintenanceRepository internal constructor(
    private val db: MiruDatabase,
) {

    private val dao = db.maintenanceDao()

    suspend fun footprint(): LibraryFootprint = dao.footprint()

    /** Drops cached details for titles that are not tracked. Returns how many titles left. */
    suspend fun clearCache(): Int = db.withTransaction {
        val removed = dao.untrackedTitleCount()
        dao.deleteUntrackedEpisodes()
        dao.deleteUntrackedSeasons()
        dao.deleteUntrackedTitles()
        removed
    }

    suspend fun clearAll() {
        db.withTransaction {
            dao.clearListItems()
            dao.clearLists()
            dao.clearEvents()
            dao.clearWatchedEpisodes()
            dao.clearWatchedMovies()
            dao.clearTracked()
            dao.clearEpisodes()
            dao.clearSeasons()
            dao.clearTitles()
        }
    }
}
