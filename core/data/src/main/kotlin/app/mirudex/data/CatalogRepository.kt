package app.mirudex.data

import app.mirudex.data.db.CatalogDao
import app.mirudex.data.db.EpisodeEntity
import app.mirudex.data.db.MiruDatabase
import app.mirudex.data.db.SeasonEntity
import app.mirudex.data.db.TitleEntity
import app.mirudex.model.Episode
import app.mirudex.model.MediaType
import app.mirudex.model.Season
import app.mirudex.model.TitleDetail
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * The on-device copy of every TMDB record the app has seen. Tracking never reads the network: it
 * works from these rows, which is what makes the app usable with the radio off.
 */
class CatalogRepository internal constructor(
    private val db: MiruDatabase,
) {

    private val dao: CatalogDao = db.catalogDao()

    /** Caches a detail payload. Seasons arrive as summaries here; episodes come with [cacheSeason]. */
    suspend fun cacheDetail(detail: TitleDetail, now: Long = System.currentTimeMillis()) {
        db.withTransaction {
            dao.upsertTitle(detail.toEntity(now))
            if (detail.seasons.isNotEmpty()) {
                dao.upsertSeasons(detail.seasons.map { it.toEntity(now) })
                val episodes = detail.seasons.flatMap { it.episodes }.map { it.toEntity() }
                if (episodes.isNotEmpty()) dao.upsertEpisodes(episodes)
            }
        }
    }

    /** Caches a full season with its episodes. */
    suspend fun cacheSeason(season: Season, now: Long = System.currentTimeMillis()) {
        db.withTransaction {
            dao.upsertSeasons(listOf(season.toEntity(now)))
            dao.upsertEpisodes(season.episodes.map { it.toEntity() })
        }
    }

    suspend fun detail(mediaType: MediaType, tmdbId: Int): TitleDetail? {
        val title = dao.title(mediaType, tmdbId) ?: return null
        val seasons = dao.seasons(mediaType, tmdbId)
        val episodes = dao.episodes(mediaType, tmdbId).groupBy { it.seasonNumber }
        return title.toModel(
            seasons.map { season ->
                season.toModel(episodes[season.seasonNumber].orEmpty().map { it.toModel() })
            },
        )
    }

    fun observeDetail(mediaType: MediaType, tmdbId: Int): Flow<TitleDetail?> =
        combine(
            dao.observeTitle(mediaType, tmdbId),
            dao.observeEpisodes(mediaType, tmdbId),
        ) { title, _ ->
            if (title == null) null else detail(mediaType, tmdbId)
        }

    suspend fun episodes(mediaType: MediaType, tmdbId: Int): List<Episode> =
        dao.episodes(mediaType, tmdbId).map { it.toModel() }

    fun observeEpisodes(mediaType: MediaType, tmdbId: Int): Flow<List<Episode>> =
        dao.observeEpisodes(mediaType, tmdbId).map { list -> list.map { it.toModel() } }

    suspend fun cachedSeasonCount(mediaType: MediaType, tmdbId: Int): Int =
        dao.seasons(mediaType, tmdbId).size

    /** Marks the row as recently seen, so eviction leaves actively opened titles alone. */
    suspend fun touch(mediaType: MediaType, tmdbId: Int, now: Long = System.currentTimeMillis()) {
        dao.touch(mediaType, tmdbId, now)
    }

    /** Drops untracked titles nobody has opened for [ttlMillis]. Returns how many were removed. */
    suspend fun evictStale(now: Long, ttlMillis: Long): Int {
        val cutoff = now - ttlMillis
        val expired = dao.expiredKeys(cutoff)
        var removed = 0
        db.withTransaction {
            expired.forEach { key ->
                dao.deleteEpisodes(key.mediaType, key.tmdbId)
                dao.deleteSeasons(key.mediaType, key.tmdbId)
                dao.deleteTitle(key.mediaType, key.tmdbId)
                removed++
            }
        }
        return removed
    }

    suspend fun drop(mediaType: MediaType, tmdbId: Int) {
        db.withTransaction {
            dao.deleteEpisodes(mediaType, tmdbId)
            dao.deleteSeasons(mediaType, tmdbId)
            dao.deleteTitle(mediaType, tmdbId)
        }
    }
}

private fun TitleDetail.toEntity(now: Long): TitleEntity = TitleEntity(
    mediaType = mediaType,
    tmdbId = tmdbId,
    title = title,
    originalTitle = originalTitle,
    tagline = tagline,
    posterPath = posterPath,
    backdropPath = backdropPath,
    logoPath = logoPath,
    overview = overview,
    year = year,
    releaseDate = releaseDate,
    showStatus = status,
    totalSeasons = seasonCount,
    episodeCount = episodeCount,
    runtimeMinutes = runtimeMinutes,
    rating = rating,
    voteCount = voteCount,
    genres = genres,
    cast = cast,
    availability = availability,
    lastFetchedAt = now,
    lastAccessedAt = now,
)

private fun TitleEntity.toModel(seasons: List<Season>): TitleDetail = TitleDetail(
    mediaType = mediaType,
    tmdbId = tmdbId,
    title = title,
    originalTitle = originalTitle,
    tagline = tagline,
    overview = overview,
    posterPath = posterPath,
    backdropPath = backdropPath,
    logoPath = logoPath,
    year = year,
    releaseDate = releaseDate,
    rating = rating,
    voteCount = voteCount,
    runtimeMinutes = runtimeMinutes,
    seasonCount = totalSeasons,
    episodeCount = episodeCount,
    status = showStatus,
    genres = genres,
    cast = cast,
    availability = availability,
    seasons = seasons,
)

private fun Season.toEntity(now: Long): SeasonEntity = SeasonEntity(
    mediaType = mediaType,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    name = name,
    overview = overview,
    posterPath = posterPath,
    episodeCount = episodeCount,
    airDate = airDate,
    lastFetchedAt = now,
)

private fun SeasonEntity.toModel(episodes: List<Episode>): Season = Season(
    mediaType = mediaType,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    name = name,
    overview = overview,
    posterPath = posterPath,
    episodeCount = episodeCount,
    airDate = airDate,
    episodes = episodes,
)

private fun Episode.toEntity(): EpisodeEntity = EpisodeEntity(
    mediaType = mediaType,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    title = title,
    overview = overview,
    airDate = airDate,
    runtimeMinutes = runtimeMinutes,
    stillPath = stillPath,
    episodeType = episodeType,
)

private fun EpisodeEntity.toModel(): Episode = Episode(
    mediaType = mediaType,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    title = title,
    overview = overview,
    airDate = airDate,
    runtimeMinutes = runtimeMinutes,
    stillPath = stillPath,
    episodeType = episodeType,
)
