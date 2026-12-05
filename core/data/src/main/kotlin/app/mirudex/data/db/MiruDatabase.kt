package app.mirudex.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Schema version 2. Every table is created up front (including lists) so later features need no
 * migration just to exist. `exportSchema` keeps the JSON under `core/data/schemas` reviewable.
 *
 * v2 adds the cached where-to-watch column, so a show opened once still shows its providers offline.
 */
@Database(
    entities = [
        TitleEntity::class,
        SeasonEntity::class,
        EpisodeEntity::class,
        TrackedEntity::class,
        WatchedEpisodeEntity::class,
        WatchedMovieEntity::class,
        WatchEventEntity::class,
        ListEntity::class,
        ListItemEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
internal abstract class MiruDatabase : RoomDatabase() {

    abstract fun catalogDao(): CatalogDao
    abstract fun trackingDao(): TrackingDao
    abstract fun homeDao(): HomeDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun backupDao(): BackupDao
    abstract fun listDao(): ListDao

    companion object {
        fun create(context: Context): MiruDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                MiruDatabase::class.java,
                "mirudex.db",
            )
                .addMigrations(MIGRATION_1_2)
                .build()

        /** The watch history survives this; only the new nullable column is added. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE title ADD COLUMN availability TEXT")
            }
        }
    }
}
