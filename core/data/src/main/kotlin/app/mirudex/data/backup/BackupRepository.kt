package app.mirudex.data.backup

import androidx.room.withTransaction
import app.mirudex.data.db.BackupDao
import app.mirudex.data.db.Converters
import app.mirudex.data.db.EpisodeEntity
import app.mirudex.data.db.ListEntity
import app.mirudex.data.db.ListItemEntity
import app.mirudex.data.db.MiruDatabase
import app.mirudex.data.db.SeasonEntity
import app.mirudex.data.db.TitleEntity
import app.mirudex.data.db.TrackedEntity
import app.mirudex.data.db.WatchEventEntity
import app.mirudex.data.db.WatchedEpisodeEntity
import app.mirudex.data.db.WatchedMovieEntity
import app.mirudex.model.MediaKey
import app.mirudex.model.MediaType
import app.mirudex.model.WatchStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Reads the whole library out and writes it back. The JSON shapes live in [BackupCodec]; this
 * class owns the database side and keeps every restore in one transaction.
 */
class BackupRepository internal constructor(
    private val db: MiruDatabase,
    private val appVersion: String,
    private val now: () -> Long = System::currentTimeMillis,
) {

    private val dao: BackupDao = db.backupDao()
    private val converters = Converters()

    // --- Export -------------------------------------------------------------------

    suspend fun export(settings: BackupSettings): String =
        BackupCodec.encode(collect(settings))

    private suspend fun collect(settings: BackupSettings): BackupEnvelope {
        val lists = dao.lists()
        val items = dao.listItems().groupBy { it.listId }
        return BackupEnvelope(
            appVersion = appVersion,
            exportedAt = Instant.ofEpochMilli(now()).toString(),
            settings = settings,
            titles = dao.titles().map { it.toBackup() },
            seasons = dao.seasons().map { it.toBackup() },
            episodes = dao.episodes().map { it.toBackup() },
            tracked = dao.tracked().map { it.toBackup() },
            watchedEpisodes = dao.watchedEpisodes().map { it.toBackup() },
            watchedMovies = dao.watchedMovies().map { it.toBackup() },
            watchEvents = dao.watchEvents().map { it.toBackup() },
            lists = lists.map { list ->
                BackupList(
                    name = list.name,
                    color = list.color,
                    sortIndex = list.sortIndex,
                    createdAt = list.createdAt,
                    items = items[list.id].orEmpty().map { it.toBackup() },
                )
            },
        )
    }

    fun fileName(day: LocalDate = LocalDate.now()): String =
        "mirudex-backup-${day.format(FILE_DATE)}.json"

    fun autoFileName(zone: ZoneId = ZoneId.systemDefault()): String =
        "mirudex-auto-${Instant.ofEpochMilli(now()).atZone(zone).format(FILE_STAMP)}.json"

    fun csvFileName(day: LocalDate = LocalDate.now()): String =
        "mirudex-library-${day.format(FILE_DATE)}.csv"

    // --- CSV ----------------------------------------------------------------------

    /**
     * A flat snapshot for spreadsheets. The newest metadata is not essential here, so this reads
     * only what the library already holds and never calls TMDB.
     */
    suspend fun exportCsv(): String =
        CsvCodec.encode(collectCsvRows(), Instant.ofEpochMilli(now()).toString())

    fun parseCsv(text: String): CsvParse = CsvCodec.parse(text)

    fun previewCsv(rows: List<CsvRow>, exportedAt: String?): BackupPreview = BackupPreview(
        source = BackupSource.CSV,
        exportedAt = exportedAt,
        appVersion = null,
        shows = rows.count { it.mediaType == MediaType.TV },
        movies = rows.count { it.mediaType == MediaType.MOVIE },
        watchedEpisodes = rows.sumOf { it.watchedEpisodes.size },
        watchedMovies = rows.count { it.movieWatchedAt != null },
        lists = rows.flatMap { it.lists }.distinct().size,
    )

    private suspend fun collectCsvRows(): List<CsvRow> {
        val titles = dao.titles().associateBy { MediaKey(it.mediaType, it.tmdbId) }
        val tracked = dao.tracked().associateBy { MediaKey(it.mediaType, it.tmdbId) }
        val watchedEpisodes = dao.watchedEpisodes().groupBy { MediaKey(it.mediaType, it.tmdbId) }
        val watchedMovies = dao.watchedMovies().associateBy { MediaKey(it.mediaType, it.tmdbId) }

        val listNames = LinkedHashMap<MediaKey, MutableList<String>>()
        val listById = dao.lists().associateBy { it.id }
        dao.listItems().sortedBy { it.sortIndex }.forEach { item ->
            val name = listById[item.listId]?.name ?: return@forEach
            val names = listNames.getOrPut(MediaKey(item.mediaType, item.tmdbId)) { mutableListOf() }
            if (name !in names) names += name
        }

        val keys = LinkedHashSet<MediaKey>()
        keys += tracked.keys
        keys += watchedMovies.keys
        keys += watchedEpisodes.keys
        keys += listNames.keys

        return keys.map { key ->
            val title = titles[key]
            val row = tracked[key]
            val watchedMovie = watchedMovies[key]
            val watched = watchedEpisodes[key].orEmpty()
            CsvRow(
                mediaType = key.mediaType,
                tmdbId = key.tmdbId,
                title = title?.title ?: "TMDB #${key.tmdbId}",
                year = title?.year,
                posterPath = title?.posterPath,
                status = row?.status ?: if (watched.isNotEmpty() || watchedMovie != null) {
                    WatchStatus.COMPLETED
                } else {
                    WatchStatus.PLAN_TO_WATCH
                },
                addedAt = row?.addedAt,
                lastWatchedAt = row?.lastWatchedAt,
                nextEpisode = row?.nextEpisode?.let { episode ->
                    row.nextSeason?.let { season -> ImportedEpisodeRef(season, episode) }
                },
                watchedEpisodes = watched
                    .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
                    .map { ImportedEpisode(it.seasonNumber, it.episodeNumber, it.watchedAt) },
                movieWatchedAt = watchedMovie?.watchedAt,
                lists = listNames[key].orEmpty().toList(),
            )
        }
    }

    // --- Restore ------------------------------------------------------------------

    fun parse(text: String): BackupParse = BackupCodec.parse(text)

    fun preview(envelope: BackupEnvelope): BackupPreview = BackupCodec.preview(envelope)

    suspend fun restore(envelope: BackupEnvelope, mode: RestoreMode): RestoreOutcome {
        val existingEpisodes = if (mode == RestoreMode.MERGE) watchedEpisodeKeys() else emptySet()
        val existingMovies = if (mode == RestoreMode.MERGE) watchedMovieKeys() else emptySet()

        db.withTransaction {
            if (mode == RestoreMode.REPLACE) clearAll()
            dao.insertTitles(envelope.titles.map { it.toEntity() })
            dao.insertSeasons(envelope.seasons.map { it.toEntity() })
            dao.insertEpisodes(envelope.episodes.map { it.toEntity() })
            dao.insertTracked(envelope.tracked.map { it.toEntity() })
            dao.insertWatchedEpisodes(envelope.watchedEpisodes.map { it.toEntity() })
            dao.insertWatchedMovies(envelope.watchedMovies.map { it.toEntity() })

            val newEvents = envelope.watchEvents.mapNotNull { event ->
                val episodeKey = event.seasonNumber?.let {
                    EpisodeRef(event.mediaType, event.tmdbId, it, event.episodeNumber ?: 0)
                }
                val movieKey = MovieRef(event.mediaType, event.tmdbId)
                val duplicate = when {
                    episodeKey != null -> episodeKey in existingEpisodes
                    else -> movieKey in existingMovies
                }
                if (duplicate) null else event.toEntity()
            }
            if (newEvents.isNotEmpty()) dao.insertEvents(newEvents)

            restoreLists(envelope.lists)
        }

        return RestoreOutcome(
            titles = envelope.tracked.size,
            watchedEpisodes = envelope.watchedEpisodes.size,
            watchedMovies = envelope.watchedMovies.size,
            lists = envelope.lists.size,
        )
    }

    // --- Watchloom ----------------------------------------------------------------

    fun parseWatchloom(text: String): WatchloomParse = BackupCodec.parseWatchloom(text)

    /** The titles an import created from a name and id alone, capped so a big file cannot stampede TMDB. */
    suspend fun unfetchedTitles(limit: Int = 40): List<Pair<MediaType, Int>> =
        dao.unfetched(limit).map { it.mediaType to it.tmdbId }

    /**
     * Maps a parsed import (Watchloom or CSV) onto the same tables. Titles already on the phone
     * keep their richer metadata; only missing rows are created. In merge mode an existing status
     * is kept, so a second import cannot downgrade a show the user is watching.
     */
    suspend fun importLibrary(data: ImportedLibrary, mode: RestoreMode): RestoreOutcome {
        val existingTracked = if (mode == RestoreMode.MERGE) {
            dao.tracked().associateBy { "${it.mediaType.wire}_${it.tmdbId}" }
        } else {
            emptyMap()
        }
        val existingEpisodes = if (mode == RestoreMode.MERGE) watchedEpisodeKeys() else emptySet()
        val existingMovies = if (mode == RestoreMode.MERGE) watchedMovieKeys() else emptySet()

        var newEpisodes = 0
        var newMovies = 0
        var newTitles = 0

        db.withTransaction {
            if (mode == RestoreMode.REPLACE) clearUserData()

            val ts = now()
            val minimalTitles = data.titles.map { imported ->
                minimalTitle(
                    imported.mediaType,
                    imported.tmdbId,
                    imported.title,
                    imported.posterPath,
                    imported.year,
                    ts,
                )
            }
            dao.insertTitlesIfAbsent(minimalTitles)

            // A Watchloom list can name a title that is not tracked anywhere. Create a placeholder
            // so the list has a name and poster before the background TMDB refresh reaches it.
            val listTitles = data.lists
                .flatMap { it.items }
                .mapNotNull { item ->
                    item.title?.let {
                        minimalTitle(item.mediaType, item.tmdbId, it, null, null, ts)
                    }
                }
            if (listTitles.isNotEmpty()) dao.insertTitlesIfAbsent(listTitles)

            val trackedRows = ArrayList<TrackedEntity>(data.titles.size)
            val episodeRows = ArrayList<WatchedEpisodeEntity>()
            val movieRows = ArrayList<WatchedMovieEntity>()
            val eventRows = ArrayList<WatchEventEntity>()

            data.titles.forEach { imported ->
                val key = "${imported.mediaType.wire}_${imported.tmdbId}"
                val existing = existingTracked[key]
                val status = existing?.status ?: imported.status
                trackedRows += TrackedEntity(
                    mediaType = imported.mediaType,
                    tmdbId = imported.tmdbId,
                    status = status,
                    addedAt = existing?.addedAt ?: imported.addedAt ?: ts,
                    lastWatchedAt = existing?.lastWatchedAt ?: imported.lastWatchedAt,
                    nextSeason = imported.nextEpisode?.season,
                    nextEpisode = imported.nextEpisode?.episode,
                    nextAirDate = null,
                )

                imported.watchedEpisodes.forEach { episode ->
                    val ref = EpisodeRef(
                        imported.mediaType.wire,
                        imported.tmdbId,
                        episode.season,
                        episode.episode,
                    )
                    if (existingEpisodes.contains(ref)) return@forEach
                    newEpisodes++
                    episodeRows += WatchedEpisodeEntity(
                        mediaType = imported.mediaType,
                        tmdbId = imported.tmdbId,
                        seasonNumber = episode.season,
                        episodeNumber = episode.episode,
                        watchedAt = episode.watchedAt,
                    )
                    eventRows += WatchEventEntity(
                        mediaType = imported.mediaType,
                        tmdbId = imported.tmdbId,
                        seasonNumber = episode.season,
                        episodeNumber = episode.episode,
                        watchedAt = episode.watchedAt,
                    )
                }

                val watchedAt = imported.movieWatchedAt
                if (imported.mediaType == MediaType.MOVIE && watchedAt != null) {
                    val ref = MovieRef(imported.mediaType.wire, imported.tmdbId)
                    if (!existingMovies.contains(ref)) {
                        newMovies++
                        movieRows += WatchedMovieEntity(
                            mediaType = imported.mediaType,
                            tmdbId = imported.tmdbId,
                            watchedAt = watchedAt,
                        )
                        eventRows += WatchEventEntity(
                            mediaType = imported.mediaType,
                            tmdbId = imported.tmdbId,
                            watchedAt = watchedAt,
                        )
                    }
                }
            }

            if (trackedRows.isNotEmpty()) dao.insertTracked(trackedRows)
            if (episodeRows.isNotEmpty()) dao.insertWatchedEpisodes(episodeRows)
            if (movieRows.isNotEmpty()) dao.insertWatchedMovies(movieRows)
            if (eventRows.isNotEmpty()) dao.insertEvents(eventRows)
            newTitles = data.titles.size

            restoreLists(
                data.lists.map { list ->
                    BackupList(
                        name = list.name,
                        items = list.items.map {
                            BackupListItem(mediaType = it.mediaType.wire, tmdbId = it.tmdbId)
                        },
                    )
                },
            )
        }

        return RestoreOutcome(
            titles = newTitles,
            watchedEpisodes = newEpisodes,
            watchedMovies = newMovies,
            lists = data.lists.size,
        )
    }

    /**
     * Turns flat CSV rows back into the same shape Watchloom produces, then reuses the one importer.
     * A film marked completed without a date is still treated as watched, which is what someone
     * editing the sheet by hand expects.
     */
    suspend fun importCsv(rows: List<CsvRow>, mode: RestoreMode): RestoreOutcome {
        val ts = now()
        val titles = rows.map { row ->
            ImportedTitle(
                mediaType = row.mediaType,
                tmdbId = row.tmdbId,
                title = row.title,
                posterPath = row.posterPath,
                status = row.status,
                watchedEpisodes = row.watchedEpisodes.map { episode ->
                    ImportedEpisode(
                        season = episode.season,
                        episode = episode.episode,
                        watchedAt = if (episode.watchedAt > 0L) {
                            episode.watchedAt
                        } else {
                            row.lastWatchedAt ?: row.addedAt ?: ts
                        },
                    )
                },
                movieWatchedAt = row.movieWatchedAt ?: if (
                    row.mediaType == MediaType.MOVIE && row.status == WatchStatus.COMPLETED
                ) {
                    row.lastWatchedAt ?: row.addedAt ?: ts
                } else {
                    null
                },
                nextEpisode = row.nextEpisode,
                year = row.year,
                addedAt = row.addedAt,
                lastWatchedAt = row.lastWatchedAt,
            )
        }

        val listNames = LinkedHashSet<String>()
        rows.forEach { row -> row.lists.forEach { if (it.isNotBlank()) listNames += it } }
        val lists = listNames.map { name ->
            ImportedList(
                name = name,
                items = rows.filter { name in it.lists }.map { row ->
                    ImportedListItem(row.mediaType, row.tmdbId, row.title.ifBlank { null })
                },
            )
        }

        return importLibrary(ImportedLibrary(exportedAt = null, titles = titles, lists = lists), mode)
    }

    // --- Shared -------------------------------------------------------------------

    private suspend fun restoreLists(lists: List<BackupList>) {
        if (lists.isEmpty()) return
        val byName = dao.lists().associateBy { it.name }
        lists.forEach { list ->
            val existing = byName[list.name]
            val id = existing?.id ?: dao.insertList(
                ListEntity(
                    name = list.name,
                    color = list.color,
                    sortIndex = list.sortIndex,
                    createdAt = list.createdAt,
                ),
            )
            val rows = list.items.map { item ->
                ListItemEntity(
                    listId = id,
                    mediaType = MediaType.fromWire(item.mediaType) ?: MediaType.MOVIE,
                    tmdbId = item.tmdbId,
                    addedAt = item.addedAt,
                    sortIndex = item.sortIndex,
                )
            }
            if (rows.isNotEmpty()) dao.insertListItems(rows)
        }
    }

    private suspend fun clearAll() {
        dao.clearListItems()
        dao.clearLists()
        dao.clearEvents()
        dao.clearWatchedMovies()
        dao.clearWatchedEpisodes()
        dao.clearTracked()
        dao.clearEpisodes()
        dao.clearSeasons()
        dao.clearTitles()
    }

    private suspend fun clearUserData() {
        dao.clearListItems()
        dao.clearLists()
        dao.clearEvents()
        dao.clearWatchedMovies()
        dao.clearWatchedEpisodes()
        dao.clearTracked()
    }

    private fun minimalTitle(
        mediaType: MediaType,
        tmdbId: Int,
        title: String,
        posterPath: String?,
        year: Int?,
        now: Long,
    ): TitleEntity = TitleEntity(
        mediaType = mediaType,
        tmdbId = tmdbId,
        title = title.ifBlank { "TMDB #$tmdbId" },
        originalTitle = null,
        tagline = null,
        posterPath = posterPath,
        backdropPath = null,
        logoPath = null,
        overview = "",
        year = year,
        releaseDate = null,
        showStatus = null,
        totalSeasons = null,
        episodeCount = null,
        runtimeMinutes = null,
        rating = 0.0,
        voteCount = 0,
        genres = emptyList(),
        cast = emptyList(),
        availability = null,
        lastFetchedAt = 0,
        lastAccessedAt = now,
    )

    private suspend fun watchedEpisodeKeys(): Set<EpisodeRef> =
        dao.watchedEpisodes().map {
            EpisodeRef(it.mediaType.wire, it.tmdbId, it.seasonNumber, it.episodeNumber)
        }.toSet()

    private suspend fun watchedMovieKeys(): Set<MovieRef> =
        dao.watchedMovies().map { MovieRef(it.mediaType.wire, it.tmdbId) }.toSet()

    private data class EpisodeRef(
        val mediaType: String,
        val tmdbId: Int,
        val season: Int,
        val episode: Int,
    )

    private data class MovieRef(val mediaType: String, val tmdbId: Int)

    private companion object {
        val FILE_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
        val FILE_STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
    }
}

// --- Entity ↔ JSON ---------------------------------------------------------------

private fun TitleEntity.toBackup(): BackupTitle = BackupTitle(
    mediaType = mediaType.wire,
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
    showStatus = showStatus,
    totalSeasons = totalSeasons,
    episodeCount = episodeCount,
    runtimeMinutes = runtimeMinutes,
    rating = rating,
    voteCount = voteCount,
    genres = Converters().genresToString(genres),
    cast = Converters().castToString(cast),
    availability = Converters().availabilityToString(availability),
    lastFetchedAt = lastFetchedAt,
    lastAccessedAt = lastAccessedAt,
)

private fun BackupTitle.toEntity(): TitleEntity = TitleEntity(
    mediaType = MediaType.fromWire(mediaType) ?: MediaType.MOVIE,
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
    showStatus = showStatus,
    totalSeasons = totalSeasons,
    episodeCount = episodeCount,
    runtimeMinutes = runtimeMinutes,
    rating = rating,
    voteCount = voteCount,
    genres = Converters().stringToGenres(genres),
    cast = Converters().stringToCast(cast),
    availability = Converters().stringToAvailability(availability),
    lastFetchedAt = lastFetchedAt,
    lastAccessedAt = lastAccessedAt,
)

private fun SeasonEntity.toBackup(): BackupSeason = BackupSeason(
    mediaType = mediaType.wire,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    name = name,
    overview = overview,
    posterPath = posterPath,
    episodeCount = episodeCount,
    airDate = airDate,
    lastFetchedAt = lastFetchedAt,
)

private fun BackupSeason.toEntity(): SeasonEntity = SeasonEntity(
    mediaType = MediaType.fromWire(mediaType) ?: MediaType.TV,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    name = name,
    overview = overview,
    posterPath = posterPath,
    episodeCount = episodeCount,
    airDate = airDate,
    lastFetchedAt = lastFetchedAt,
)

private fun EpisodeEntity.toBackup(): BackupEpisode = BackupEpisode(
    mediaType = mediaType.wire,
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

private fun BackupEpisode.toEntity(): EpisodeEntity = EpisodeEntity(
    mediaType = MediaType.fromWire(mediaType) ?: MediaType.TV,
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

private fun TrackedEntity.toBackup(): BackupTracked = BackupTracked(
    mediaType = mediaType.wire,
    tmdbId = tmdbId,
    status = status.name,
    addedAt = addedAt,
    lastWatchedAt = lastWatchedAt,
    nextSeason = nextSeason,
    nextEpisode = nextEpisode,
    nextAirDate = nextAirDate,
)

private fun BackupTracked.toEntity(): TrackedEntity = TrackedEntity(
    mediaType = MediaType.fromWire(mediaType) ?: MediaType.TV,
    tmdbId = tmdbId,
    status = runCatching { WatchStatus.valueOf(status) }.getOrDefault(WatchStatus.PLAN_TO_WATCH),
    addedAt = addedAt,
    lastWatchedAt = lastWatchedAt,
    nextSeason = nextSeason,
    nextEpisode = nextEpisode,
    nextAirDate = nextAirDate,
)

private fun WatchedEpisodeEntity.toBackup(): BackupWatchedEpisode = BackupWatchedEpisode(
    mediaType = mediaType.wire,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    watchedAt = watchedAt,
)

private fun BackupWatchedEpisode.toEntity(): WatchedEpisodeEntity = WatchedEpisodeEntity(
    mediaType = MediaType.fromWire(mediaType) ?: MediaType.TV,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    watchedAt = watchedAt,
)

private fun WatchedMovieEntity.toBackup(): BackupWatchedMovie = BackupWatchedMovie(
    mediaType = mediaType.wire,
    tmdbId = tmdbId,
    watchedAt = watchedAt,
)

private fun BackupWatchedMovie.toEntity(): WatchedMovieEntity = WatchedMovieEntity(
    mediaType = MediaType.fromWire(mediaType) ?: MediaType.MOVIE,
    tmdbId = tmdbId,
    watchedAt = watchedAt,
)

private fun WatchEventEntity.toBackup(): BackupWatchEvent = BackupWatchEvent(
    mediaType = mediaType.wire,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    watchedAt = watchedAt,
)

private fun BackupWatchEvent.toEntity(): WatchEventEntity = WatchEventEntity(
    mediaType = MediaType.fromWire(mediaType) ?: MediaType.MOVIE,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    watchedAt = watchedAt,
)

private fun ListItemEntity.toBackup(): BackupListItem = BackupListItem(
    mediaType = mediaType.wire,
    tmdbId = tmdbId,
    addedAt = addedAt,
    sortIndex = sortIndex,
)
