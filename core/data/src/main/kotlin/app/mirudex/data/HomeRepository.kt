package app.mirudex.data

import app.mirudex.data.db.HomeCardRow
import app.mirudex.data.db.HomeDao
import app.mirudex.data.db.MiruDatabase
import app.mirudex.data.db.RecentWatchRow
import app.mirudex.model.HomeCard
import app.mirudex.model.HomeFeed
import app.mirudex.model.MediaType
import app.mirudex.model.RecentWatch
import app.mirudex.model.WatchStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Builds the Home rails from the database. All filtering and ordering happens here so the screen
 * is a dumb renderer and a rail can never disagree with the tracked state.
 */
class HomeRepository internal constructor(
    db: MiruDatabase,
    private val today: () -> LocalDate = LocalDate::now,
) {

    private val dao: HomeDao = db.homeDao()

    fun observeFeed(): Flow<HomeFeed> {
        val day = today()
        return combine(
            dao.observeCards(day.toString()),
            dao.observeRecentWatches(RECENT_LIMIT),
        ) { rows, recent ->
            buildHomeFeed(rows, recent, day)
        }
    }

    private companion object {
        const val RECENT_LIMIT = 12
    }
}

/** Visible for tests: the rail rules are the part worth pinning down. */
internal fun buildHomeFeed(
    rows: List<HomeCardRow>,
    recent: List<RecentWatchRow>,
    today: LocalDate,
): HomeFeed {
    val cards = rows.map { it.toCard() }

    // A title leaves Continue Watching when the user paused or stopped it, or finished it. It
    // comes back as soon as a mark is made again, because a mark recomputes the status.
    val continueWatching = cards.filter { card ->
        card.watchedEpisodes > 0 &&
            card.hasNext &&
            card.isNextAired(today) &&
            card.progress < 1f &&
            card.status != WatchStatus.PAUSED &&
            card.status != WatchStatus.STOPPED &&
            card.status != WatchStatus.COMPLETED
    }.sortedWith(
        compareByDescending<HomeCard> { it.lastWatchedAt ?: 0L }
            .thenByDescending { it.addedAt },
    )

    // Paused titles get their own rail instead of disappearing: the newest mark is still the best
    // hint at what the user was in the middle of.
    val pickItBackUp = cards
        .filter { it.status == WatchStatus.PAUSED }
        .sortedWith(
            compareByDescending<HomeCard> { it.lastWatchedAt ?: 0L }
                .thenByDescending { it.addedAt },
        )

    // "Up Next" is the scheduled half: episodes that have not aired yet. The ready-to-watch half
    // is Continue Watching, so the same show never appears in both rails at once.
    val upNext = cards.filter { card ->
        card.status == WatchStatus.WATCHING &&
            card.hasNext &&
            card.airDate?.isAfter(today) == true
    }.sortedBy { it.nextAirDate }

    val watchlist = cards
        .filter { it.status == WatchStatus.PLAN_TO_WATCH }
        .sortedByDescending { it.addedAt }

    val weekEnd = today.plusDays(7)
    val airingThisWeek = cards.filter { card ->
        card.status != WatchStatus.COMPLETED &&
            card.status != WatchStatus.STOPPED &&
            card.hasNext &&
            card.airDate?.let { date -> !date.isBefore(today) && !date.isAfter(weekEnd) } == true
    }.sortedBy { it.nextAirDate }

    return HomeFeed(
        library = cards.sortedByDescending { it.addedAt },
        continueWatching = continueWatching,
        pickItBackUp = pickItBackUp,
        upNext = upNext,
        watchlist = watchlist,
        airingThisWeek = airingThisWeek,
        recentlyWatched = recent.map { it.toModel() },
    )
}

private fun HomeCardRow.toCard(): HomeCard {
    val progress = when {
        mediaType == MediaType.MOVIE -> if (watchedMovie > 0) 1f else 0f
        airedEpisodes <= 0 -> 0f
        else -> (watchedEpisodes.toFloat() / airedEpisodes).coerceIn(0f, 1f)
    }
    return HomeCard(
        mediaType = mediaType,
        tmdbId = tmdbId,
        title = title,
        year = year,
        posterPath = posterPath,
        backdropPath = backdropPath,
        status = status,
        addedAt = addedAt,
        lastWatchedAt = lastWatchedAt,
        nextSeason = nextSeason,
        nextEpisode = nextEpisode,
        nextEpisodeTitle = nextEpisodeTitle,
        nextAirDate = nextAirDate,
        progress = progress,
        watchedEpisodes = watchedEpisodes,
        airedEpisodes = airedEpisodes,
        watchedMovie = watchedMovie > 0,
    )
}

private fun RecentWatchRow.toModel(): RecentWatch = RecentWatch(
    mediaType = mediaType,
    tmdbId = tmdbId,
    title = title,
    year = year,
    posterPath = posterPath,
    watchedAt = watchedAt,
)
