package app.mirudex.data

import android.content.Context
import app.mirudex.data.backup.BackupRepository
import app.mirudex.data.db.MiruDatabase
import java.util.concurrent.TimeUnit

/**
 * The database and the two repositories over it. Opening is lazy, so constructing this on the
 * application object costs nothing until the first query.
 */
class Library internal constructor(
    private val db: MiruDatabase,
    appVersion: String,
) {

    val catalog = CatalogRepository(db)
    val tracking = TrackingRepository(db, catalog)
    val home = HomeRepository(db)
    val lists = ListRepository(db)
    val stats = StatsRepository(db)
    val maintenance = MaintenanceRepository(db)
    val backup = BackupRepository(db, appVersion)

    /**
     * Titles nobody opened for [CACHE_TTL_DAYS] leave the cache, unless they are on the watchlist.
     * Runs once at start-up; it is a handful of indexed queries.
     */
    suspend fun evictStale(): Int = catalog.evictStale(
        now = System.currentTimeMillis(),
        ttlMillis = TimeUnit.DAYS.toMillis(CACHE_TTL_DAYS),
    )

    companion object {
        const val CACHE_TTL_DAYS = 180L

        fun open(context: Context, appVersion: String): Library =
            Library(MiruDatabase.create(context.applicationContext), appVersion)
    }
}
