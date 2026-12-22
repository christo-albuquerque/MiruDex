package app.mirudex.model

import java.time.LocalDate

/**
 * One tracked title as Home needs it: artwork and copy joined from the cached title, progress
 * derived from the watched set, and the next episode read from the transactional cache.
 */
data class HomeCard(
    val mediaType: MediaType,
    val tmdbId: Int,
    val title: String,
    val year: Int?,
    val posterPath: String?,
    val backdropPath: String?,
    val status: WatchStatus,
    val addedAt: Long,
    val lastWatchedAt: Long?,
    val nextSeason: Int?,
    val nextEpisode: Int?,
    val nextEpisodeTitle: String?,
    val nextAirDate: String?,
    val progress: Float,
    val watchedEpisodes: Int,
    val airedEpisodes: Int,
    val watchedMovie: Boolean,
) {
    val isMovie: Boolean get() = mediaType == MediaType.MOVIE

    val hasNext: Boolean get() = nextSeason != null && nextEpisode != null

    val episodeLabel: String?
        get() = if (hasNext) "S$nextSeason E$nextEpisode" else null

    val airDate: LocalDate?
        get() = parseAirDate(nextAirDate)

    /** True when the next episode landed in the last week and is still unwatched. */
    fun isNewEpisode(today: LocalDate): Boolean {
        if (status != WatchStatus.WATCHING || progress >= 1f) return false
        val date = airDate ?: return false
        return !date.isBefore(today.minusDays(7)) && !date.isAfter(today)
    }

    /** The next episode has aired and can be marked from a rail. */
    fun isNextAired(today: LocalDate): Boolean {
        if (!hasNext) return false
        val date = airDate ?: return true
        return !date.isAfter(today)
    }
}

/** A row in Recently Watched. [watchedAt] is the newest event for the title. */
data class RecentWatch(
    val mediaType: MediaType,
    val tmdbId: Int,
    val title: String,
    val year: Int?,
    val posterPath: String?,
    val watchedAt: Long,
)

/**
 * Everything Home paints from the database. Rails are already ordered and filtered in the data
 * layer so the screen has no rules of its own to get wrong.
 */
data class HomeFeed(
    /** Every tracked title, whatever its status; the source for counts and the hero fallback. */
    val library: List<HomeCard> = emptyList(),
    val continueWatching: List<HomeCard> = emptyList(),
    /** Shows the user paused by hand, ready to be resumed. */
    val pickItBackUp: List<HomeCard> = emptyList(),
    val upNext: List<HomeCard> = emptyList(),
    val watchlist: List<HomeCard> = emptyList(),
    val airingThisWeek: List<HomeCard> = emptyList(),
    val recentlyWatched: List<RecentWatch> = emptyList(),
) {
    val isEmpty: Boolean get() = library.isEmpty() && recentlyWatched.isEmpty()

    val hero: HomeCard?
        get() = continueWatching.firstOrNull()
            ?: upNext.firstOrNull()
            ?: watchlist.firstOrNull()
            ?: library.firstOrNull()

    val showCount: Int get() = library.count { it.mediaType == MediaType.TV }
    val movieCount: Int get() = library.count { it.mediaType == MediaType.MOVIE }
    val watchedEpisodeCount: Int get() = library.sumOf { it.watchedEpisodes }
}

/** Parses TMDB's ISO date, tolerating an empty or malformed value. */
fun parseAirDate(value: String?): LocalDate? {
    if (value.isNullOrBlank()) return null
    return runCatching { LocalDate.parse(value.take(10)) }.getOrNull()
}
