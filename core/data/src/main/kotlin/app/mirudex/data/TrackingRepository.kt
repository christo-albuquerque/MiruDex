package app.mirudex.data

import androidx.room.withTransaction
import app.mirudex.data.db.MiruDatabase
import app.mirudex.data.db.TrackingDao
import app.mirudex.data.db.TrackedEntity
import app.mirudex.data.db.WatchedEpisodeEntity
import app.mirudex.data.db.WatchedMovieEntity
import app.mirudex.data.db.WatchEventEntity
import app.mirudex.model.Episode
import app.mirudex.model.EpisodeKey
import app.mirudex.model.MediaType
import app.mirudex.model.MediaKey
import app.mirudex.model.NextEpisodeEngine
import app.mirudex.model.TitleDetail
import app.mirudex.model.TrackedTitle
import app.mirudex.model.TrackingRules
import app.mirudex.model.WatchStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Everything the detail screen needs to draw tracking state, read from the database only. */
data class TrackedState(
    val tracked: TrackedTitle?,
    val watched: Set<EpisodeKey>,
    val watchedMovie: Boolean,
    val progress: Float,
    val nextEpisode: Episode?,
)

/** Numbers for the Settings "About your library" row and the stats card. */
data class LibraryStats(
    val tracked: Int,
    val watchedEpisodes: Int,
    val watchedMovies: Int,
)

/**
 * All user state. Every mutation runs in one transaction that also recomputes the title's next
 * episode, so the denormalised pointer and the watched set can never disagree.
 */
class TrackingRepository internal constructor(
    private val db: MiruDatabase,
    private val catalog: CatalogRepository,
    private val now: () -> Long = System::currentTimeMillis,
    private val today: () -> LocalDate = LocalDate::now,
) {

    private val dao: TrackingDao = db.trackingDao()

    fun observeTracked(mediaType: MediaType, tmdbId: Int): Flow<TrackedTitle?> =
        dao.observeTracked(mediaType, tmdbId).map { it?.toModel() }

    fun observeTrackedTitles(): Flow<List<TrackedTitle>> =
        dao.observeTrackedTitles().map { list -> list.map { it.toModel() } }

    /** Membership set for search cards and any row that shows a check mark. */
    fun observeTrackedKeys(): Flow<Set<MediaKey>> =
        dao.observeTrackedKeys().map { list ->
            list.map { MediaKey(it.mediaType, it.tmdbId) }.toSet()
        }

    fun observeTrackedState(mediaType: MediaType, tmdbId: Int): Flow<TrackedState> {
        val episodes = catalog.observeEpisodes(mediaType, tmdbId)
        val watched = dao.observeWatchedEpisodes(mediaType, tmdbId)
        val tracked = dao.observeTracked(mediaType, tmdbId)
        val movie = dao.observeWatchedMovie(mediaType, tmdbId)
        return combine(episodes, watched, tracked, movie) { eps, marks, trackedRow, movieRow ->
            val keys = marks.map { EpisodeKey(it.seasonNumber, it.episodeNumber) }.toSet()
            TrackedState(
                tracked = trackedRow?.toModel(),
                watched = keys,
                watchedMovie = movieRow != null,
                progress = if (eps.isEmpty()) {
                    if (movieRow != null) 1f else 0f
                } else {
                    NextEpisodeEngine.progress(eps, keys, today())
                },
                nextEpisode = if (eps.isEmpty()) {
                    null
                } else {
                    NextEpisodeEngine.nextEpisode(eps, keys, today())
                },
            )
        }
    }

    /** Adds a title to the watchlist. Metadata must already be cached by [CatalogRepository]. */
    suspend fun add(detail: TitleDetail, status: WatchStatus = WatchStatus.PLAN_TO_WATCH) {
        val ts = now()
        db.withTransaction {
            upsertTracked(detail.mediaType, detail.tmdbId, status, ts)
        }
    }

    suspend fun remove(mediaType: MediaType, tmdbId: Int) {
        db.withTransaction {
            dao.deleteWatchedEpisodes(mediaType, tmdbId)
            dao.deleteWatchedMovie(mediaType, tmdbId)
            dao.deleteEventsForTitle(mediaType, tmdbId)
            dao.deleteTracked(mediaType, tmdbId)
        }
    }

    /**
     * Manual status change from the detail screen. The choice sticks until the next mark/unmark or
     * until the user picks another status; metadata refreshes leave it alone.
     */
    suspend fun setStatus(mediaType: MediaType, tmdbId: Int, status: WatchStatus) {
        val ts = now()
        db.withTransaction {
            upsertTracked(mediaType, tmdbId, status, ts)
        }
    }

    suspend fun markEpisode(mediaType: MediaType, tmdbId: Int, season: Int, episode: Int) =
        markEpisodes(mediaType, tmdbId, listOf(EpisodeKey(season, episode)))

    suspend fun markEpisodes(mediaType: MediaType, tmdbId: Int, keys: Collection<EpisodeKey>) {
        if (keys.isEmpty()) return
        val ts = now()
        db.withTransaction {
            ensureTracked(mediaType, tmdbId, ts)
            keys.forEach { key ->
                dao.insertWatchedEpisode(
                    WatchedEpisodeEntity(
                        mediaType = mediaType,
                        tmdbId = tmdbId,
                        seasonNumber = key.season,
                        episodeNumber = key.episode,
                        watchedAt = ts,
                    ),
                )
                dao.insertEvent(
                    WatchEventEntity(
                        mediaType = mediaType,
                        tmdbId = tmdbId,
                        seasonNumber = key.season,
                        episodeNumber = key.episode,
                        watchedAt = ts,
                    ),
                )
            }
            recomputeLocked(mediaType, tmdbId, ts, deriveStatus = true)
        }
    }

    suspend fun unmarkEpisode(mediaType: MediaType, tmdbId: Int, season: Int, episode: Int) =
        unmarkEpisodes(mediaType, tmdbId, listOf(EpisodeKey(season, episode)))

    suspend fun unmarkEpisodes(mediaType: MediaType, tmdbId: Int, keys: Collection<EpisodeKey>) {
        if (keys.isEmpty()) return
        val ts = now()
        db.withTransaction {
            keys.forEach { key ->
                dao.deleteWatchedEpisode(mediaType, tmdbId, key.season, key.episode)
                dao.deleteNewestEpisodeEvent(mediaType, tmdbId, key.season, key.episode)
            }
            recomputeLocked(mediaType, tmdbId, ts, deriveStatus = true)
        }
    }

    /** Marks every episode of [season] that has aired and is not watched yet. */
    suspend fun markSeason(mediaType: MediaType, tmdbId: Int, season: Int) {
        val episodes = catalog.episodes(mediaType, tmdbId)
        val watched = watchedKeys(mediaType, tmdbId)
        val keys = NextEpisodeEngine
            .episodesInSeason(episodes, watched, season, today())
            .map(EpisodeKey::of)
        markEpisodes(mediaType, tmdbId, keys)
    }

    /**
     * "Mark all before": everything that aired before [season]/[episode] becomes watched. This is
     * how a user catching up on season three does not tap a hundred times.
     */
    suspend fun markThrough(mediaType: MediaType, tmdbId: Int, season: Int, episode: Int) {
        val episodes = catalog.episodes(mediaType, tmdbId)
        val watched = watchedKeys(mediaType, tmdbId)
        val keys = NextEpisodeEngine
            .episodesBefore(episodes, watched, EpisodeKey(season, episode), today())
            .map(EpisodeKey::of)
        markEpisodes(mediaType, tmdbId, keys)
    }

    suspend fun markMovie(mediaType: MediaType, tmdbId: Int) {
        val ts = now()
        db.withTransaction {
            ensureTracked(mediaType, tmdbId, ts)
            dao.insertWatchedMovie(WatchedMovieEntity(mediaType, tmdbId, ts))
            dao.insertEvent(WatchEventEntity(mediaType = mediaType, tmdbId = tmdbId, watchedAt = ts))
            recomputeLocked(mediaType, tmdbId, ts, deriveStatus = true)
        }
    }

    suspend fun unmarkMovie(mediaType: MediaType, tmdbId: Int) {
        val ts = now()
        db.withTransaction {
            dao.deleteWatchedMovie(mediaType, tmdbId)
            dao.deleteEventsForTitle(mediaType, tmdbId)
            recomputeLocked(mediaType, tmdbId, ts, deriveStatus = true)
        }
    }

    suspend fun stats(): LibraryStats = LibraryStats(
        tracked = dao.trackedCount(),
        watchedEpisodes = dao.watchedEpisodeCount(),
        watchedMovies = dao.watchedMovieCount(),
    )

    suspend fun watchedKeys(mediaType: MediaType, tmdbId: Int): Set<EpisodeKey> =
        dao.watchedEpisodes(mediaType, tmdbId)
            .map { EpisodeKey(it.seasonNumber, it.episodeNumber) }
            .toSet()

    /**
     * Recomputes the next pointer and status for a title from its cached episodes and watched set.
     * Called after metadata changes (new episodes, imported history) and, with [deriveStatus],
     * after every mark/unmark; a plain refresh never overwrites a status the user chose.
     */
    suspend fun recompute(mediaType: MediaType, tmdbId: Int) {
        val ts = now()
        db.withTransaction { recomputeLocked(mediaType, tmdbId, ts, deriveStatus = false) }
    }

    private suspend fun recomputeLocked(
        mediaType: MediaType,
        tmdbId: Int,
        ts: Long,
        deriveStatus: Boolean,
    ) {
        val existing = dao.tracked(mediaType, tmdbId) ?: return
        val episodes = catalog.episodes(mediaType, tmdbId)
        val marks = dao.watchedEpisodes(mediaType, tmdbId)
        val keys = marks.map { EpisodeKey(it.seasonNumber, it.episodeNumber) }.toSet()
        val movieRow = dao.watchedMovie(mediaType, tmdbId)
        val movieWatched = movieRow != null
        val anyWatched = keys.isNotEmpty() || movieWatched

        val next = if (episodes.isEmpty()) {
            null
        } else {
            NextEpisodeEngine.nextEpisode(episodes, keys, today())
        }
        val status = if (deriveStatus) {
            TrackingRules.statusAfterProgress(anyWatched, next)
        } else {
            TrackingRules.statusAfterRefresh(existing.status, next)
        }

        // The newest watched mark, not "now": a refresh must not shuffle a film to the front of
        // Recently Watched or Continue Watching.
        val lastWatched = marks.maxOfOrNull { it.watchedAt } ?: movieRow?.watchedAt
        dao.upsertTracked(
            existing.copy(
                status = status,
                nextSeason = next?.seasonNumber,
                nextEpisode = next?.episodeNumber,
                nextAirDate = next?.airDate,
                lastWatchedAt = lastWatched,
            ),
        )
    }

    private suspend fun upsertTracked(
        mediaType: MediaType,
        tmdbId: Int,
        status: WatchStatus,
        ts: Long,
    ) {
        val existing = dao.tracked(mediaType, tmdbId)
        val episodes = catalog.episodes(mediaType, tmdbId)
        val keys = watchedKeys(mediaType, tmdbId)
        val next = if (episodes.isEmpty()) {
            null
        } else {
            NextEpisodeEngine.nextEpisode(episodes, keys, today())
        }
        val resolved = when {
            existing != null -> existing.copy(status = status)
            else -> TrackedEntity(
                mediaType = mediaType,
                tmdbId = tmdbId,
                status = status,
                addedAt = ts,
                lastWatchedAt = null,
                nextSeason = null,
                nextEpisode = null,
                nextAirDate = null,
            )
        }
        dao.upsertTracked(
            resolved.copy(
                nextSeason = next?.seasonNumber,
                nextEpisode = next?.episodeNumber,
                nextAirDate = next?.airDate,
            ),
        )
    }

    private suspend fun ensureTracked(mediaType: MediaType, tmdbId: Int, ts: Long) {
        if (dao.tracked(mediaType, tmdbId) == null) {
            upsertTracked(mediaType, tmdbId, WatchStatus.PLAN_TO_WATCH, ts)
        }
    }
}

private fun TrackedEntity.toModel(): TrackedTitle = TrackedTitle(
    mediaType = mediaType,
    tmdbId = tmdbId,
    status = status,
    addedAt = addedAt,
    lastWatchedAt = lastWatchedAt,
    nextSeason = nextSeason,
    nextEpisode = nextEpisode,
    nextAirDate = nextAirDate,
)
