package app.mirudex.storage

import android.content.Context
import app.mirudex.data.LibraryRepository
import coil3.SingletonImageLoader
import java.io.File

/** Bytes of database plus artwork cache, and the row counts shown on the Settings data card. */
data class StorageUsage(
    val databaseBytes: Long,
    val artworkBytes: Long,
    val titles: Int,
    val episodes: Int,
    val tracked: Int,
) {
    val totalBytes: Long get() = databaseBytes + artworkBytes
}

/**
 * Measures and clears what MiruDex keeps on disk. The database lives in the app's private
 * directory and the artwork in Coil's disk cache, so both numbers are cheap local reads.
 */
class StorageRepository(
    private val context: Context,
    private val library: LibraryRepository,
) {

    fun databaseBytes(): Long {
        val base = context.getDatabasePath("mirudex.db")
        return listOf(base, File("${base.path}-wal"), File("${base.path}-shm"))
            .sumOf { if (it.exists()) it.length() else 0L }
    }

    fun artworkBytes(): Long = SingletonImageLoader.get(context).diskCache?.size ?: 0L

    suspend fun usage(): StorageUsage {
        val footprint = library.maintenance.footprint()
        return StorageUsage(
            databaseBytes = databaseBytes(),
            artworkBytes = artworkBytes(),
            titles = footprint.titles,
            episodes = footprint.episodes,
            tracked = footprint.tracked,
        )
    }

    fun clearArtwork() {
        val loader = SingletonImageLoader.get(context)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
    }

    /** Drops cached details for titles not in the library. Returns how many titles left. */
    suspend fun clearCache(): Int {
        val removed = library.maintenance.clearCache()
        clearArtwork()
        return removed
    }

    suspend fun clearAll() {
        library.maintenance.clearAll()
        library.clearRecentSearches()
        clearArtwork()
    }
}
