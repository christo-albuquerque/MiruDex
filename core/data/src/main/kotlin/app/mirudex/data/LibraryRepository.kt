package app.mirudex.data

import app.mirudex.data.backup.BackupRepository
import app.mirudex.model.MediaType
import app.mirudex.model.TitleDetail
import app.mirudex.model.WatchStatus
import app.mirudex.tmdb.TmdbResult
import kotlinx.coroutines.flow.first

/**
 * Joins the network and the database. Screens call this rather than either half, so "open a title"
 * always means "fetch, cache, then read back from the cache".
 */
class LibraryRepository(
    private val tmdb: TmdbRepository,
    private val library: Library,
) {
    val catalog: CatalogRepository get() = library.catalog
    val tracking: TrackingRepository get() = library.tracking
    val home: HomeRepository get() = library.home
    val lists: ListRepository get() = library.lists
    val stats: StatsRepository get() = library.stats
    val maintenance: MaintenanceRepository get() = library.maintenance
    val backup: BackupRepository get() = library.backup

    val imageConfig get() = tmdb.imageConfig
    val hasKey get() = tmdb.hasKey

    /**
     * An import brings titles and history but no episode rows, so Home has no progress to draw.
     * Refresh the first few from TMDB — detail plus every season — and let the rest fill in when
     * the user opens them. Failures are ignored: the imported library still works offline.
     */
    suspend fun enrichImported(limit: Int = 40) {
        if (!hasKey.first()) return
        library.backup.unfetchedTitles(limit).forEach { (mediaType, tmdbId) ->
            val detail = when (val result = tmdb.detail(mediaType, tmdbId)) {
                is TmdbResult.Success -> result.value
                else -> return@forEach
            }
            catalog.cacheDetail(detail)
            if (mediaType == MediaType.TV) {
                detail.seasons
                    .map { it.seasonNumber }
                    .filter { it > 0 }
                    .forEach { number ->
                        val season = tmdb.season(mediaType, tmdbId, number)
                        if (season is TmdbResult.Success) catalog.cacheSeason(season.value)
                    }
            }
            // The pointer in the file is a hint; once episodes exist the watched set decides it.
            runCatching { tracking.recompute(mediaType, tmdbId) }
        }
    }

    /** Recent searches live in TMDB preferences, but they are part of "clear my data" to the user. */
    suspend fun clearRecentSearches() = tmdb.clearRecentSearches()

    /**
     * Loads a title from TMDB and caches it. When the network fails but the row is on the phone the
     * cached copy is returned instead, which is what lets a tracked show open offline.
     */
    suspend fun openDetail(mediaType: MediaType, tmdbId: Int): TmdbResult<TitleDetail> {
        val cached = catalog.detail(mediaType, tmdbId)
        return when (val remote = tmdb.detail(mediaType, tmdbId)) {
            is TmdbResult.Success -> {
                catalog.cacheDetail(remote.value)
                catalog.touch(mediaType, tmdbId)
                // Read back from the cache so the screen and the database cannot disagree.
                TmdbResult.Success(catalog.detail(mediaType, tmdbId) ?: remote.value)
            }

            is TmdbResult.Failure ->
                if (cached != null) TmdbResult.Success(cached) else remote
        }
    }

    /** Reads straight from the database; the first frame of a cached detail needs no network. */
    suspend fun cachedDetail(mediaType: MediaType, tmdbId: Int): TitleDetail? =
        catalog.detail(mediaType, tmdbId)

    /**
     * Adds a title and pulls in every season so the show is complete offline. Season failures are
     * tolerated: whatever was fetched is kept and the next open fills the gap.
     */
    suspend fun addTitle(
        detail: TitleDetail,
        status: WatchStatus = WatchStatus.PLAN_TO_WATCH,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ) {
        catalog.cacheDetail(detail)
        tracking.add(detail, status)
        if (detail.mediaType == MediaType.TV) {
            fetchMissingSeasons(detail, onProgress)
        }
        tracking.recompute(detail.mediaType, detail.tmdbId)
    }

    /** Adds a search result without waiting for seasons; call [fillSeasons] in the background. */
    suspend fun quickAdd(
        mediaType: MediaType,
        tmdbId: Int,
        status: WatchStatus = WatchStatus.PLAN_TO_WATCH,
    ): TmdbResult<Unit> = when (val detail = tmdb.detail(mediaType, tmdbId)) {
        is TmdbResult.Success -> {
            catalog.cacheDetail(detail.value)
            tracking.add(detail.value, status)
            TmdbResult.Success(Unit)
        }

        is TmdbResult.Failure -> TmdbResult.Failure(detail.error, detail.message)
    }

    /** Caches any season of a tracked show that has no episodes yet. */
    suspend fun fillSeasons(
        mediaType: MediaType,
        tmdbId: Int,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ) {
        val detail = catalog.detail(mediaType, tmdbId) ?: return
        fetchMissingSeasons(detail, onProgress)
        tracking.recompute(mediaType, tmdbId)
    }

    /** Loads one season on demand when the user expands it before an add has finished. */
    suspend fun loadSeason(mediaType: MediaType, tmdbId: Int, seasonNumber: Int): TmdbResult<Unit> {
        val cached = catalog.episodes(mediaType, tmdbId).any { it.seasonNumber == seasonNumber }
        if (cached) return TmdbResult.Success(Unit)
        return when (val season = tmdb.season(mediaType, tmdbId, seasonNumber)) {
            is TmdbResult.Success -> {
                catalog.cacheSeason(season.value)
                TmdbResult.Success(Unit)
            }

            is TmdbResult.Failure -> TmdbResult.Failure(season.error, season.message)
        }
    }

    private suspend fun fetchMissingSeasons(
        detail: TitleDetail,
        onProgress: (done: Int, total: Int) -> Unit,
    ) {
        val seasons = detail.seasons.filter { it.seasonNumber > 0 }
        if (seasons.isEmpty()) return
        val haveEpisodes = catalog.episodes(detail.mediaType, detail.tmdbId)
            .map { it.seasonNumber }
            .toSet()
        val missing = seasons.filter { it.seasonNumber !in haveEpisodes }
        onProgress(0, missing.size)
        missing.forEachIndexed { index, season ->
            val result = tmdb.season(detail.mediaType, detail.tmdbId, season.seasonNumber)
            if (result is TmdbResult.Success) catalog.cacheSeason(result.value)
            onProgress(index + 1, missing.size)
        }
    }
}
