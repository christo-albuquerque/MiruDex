package app.mirudex.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import app.mirudex.model.MediaType
import kotlinx.coroutines.flow.Flow

/** Reads and writes the cached TMDB catalogue. Nothing here touches user tracking state. */
@Dao
interface CatalogDao {

    @Upsert
    suspend fun upsertTitle(entity: TitleEntity)

    @Upsert
    suspend fun upsertTitles(entities: List<TitleEntity>)

    @Upsert
    suspend fun upsertSeasons(entities: List<SeasonEntity>)

    @Upsert
    suspend fun upsertEpisodes(entities: List<EpisodeEntity>)

    @Query("SELECT * FROM title WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun title(mediaType: MediaType, tmdbId: Int): TitleEntity?

    @Query("SELECT * FROM title WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    fun observeTitle(mediaType: MediaType, tmdbId: Int): Flow<TitleEntity?>

    @Query(
        "SELECT * FROM season WHERE mediaType = :mediaType AND tmdbId = :tmdbId " +
            "ORDER BY seasonNumber",
    )
    suspend fun seasons(mediaType: MediaType, tmdbId: Int): List<SeasonEntity>

    @Query(
        "SELECT * FROM episode WHERE mediaType = :mediaType AND tmdbId = :tmdbId " +
            "ORDER BY seasonNumber, episodeNumber",
    )
    suspend fun episodes(mediaType: MediaType, tmdbId: Int): List<EpisodeEntity>

    @Query(
        "SELECT * FROM episode WHERE mediaType = :mediaType AND tmdbId = :tmdbId " +
            "ORDER BY seasonNumber, episodeNumber",
    )
    fun observeEpisodes(mediaType: MediaType, tmdbId: Int): Flow<List<EpisodeEntity>>

    @Query("DELETE FROM episode WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun deleteEpisodes(mediaType: MediaType, tmdbId: Int)

    @Query("DELETE FROM season WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun deleteSeasons(mediaType: MediaType, tmdbId: Int)

    @Query("DELETE FROM title WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    suspend fun deleteTitle(mediaType: MediaType, tmdbId: Int)

    @Query(
        "UPDATE title SET lastAccessedAt = :now " +
            "WHERE mediaType = :mediaType AND tmdbId = :tmdbId",
    )
    suspend fun touch(mediaType: MediaType, tmdbId: Int, now: Long)

    /**
     * Keys older than [cutoff] that are neither tracked nor kept in a custom list; the eviction
     * candidates. List titles are user data, so they stay even when untracked.
     */
    @Query(
        "SELECT mediaType, tmdbId FROM title WHERE lastAccessedAt < :cutoff AND NOT EXISTS (" +
            "SELECT 1 FROM tracked WHERE tracked.mediaType = title.mediaType " +
            "AND tracked.tmdbId = title.tmdbId) AND NOT EXISTS (" +
            "SELECT 1 FROM list_item WHERE list_item.mediaType = title.mediaType " +
            "AND list_item.tmdbId = title.tmdbId)",
    )
    suspend fun expiredKeys(cutoff: Long): List<TitleKey>

    @Query("SELECT COUNT(*) FROM title")
    suspend fun titleCount(): Int
}

/** Projection for eviction, so only the key columns come back. */
data class TitleKey(val mediaType: MediaType, val tmdbId: Int)
