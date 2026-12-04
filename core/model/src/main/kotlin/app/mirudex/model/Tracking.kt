package app.mirudex.model

/** One season of a show, with its episodes when they have been fetched. */
data class Season(
    val mediaType: MediaType,
    val tmdbId: Int,
    val seasonNumber: Int,
    val name: String,
    val overview: String,
    val posterPath: String?,
    val episodeCount: Int,
    val airDate: String?,
    val episodes: List<Episode> = emptyList(),
)

/** One episode. [airDate] is an ISO `yyyy-MM-dd` date, or null when TMDB has not announced one. */
data class Episode(
    val mediaType: MediaType,
    val tmdbId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val overview: String,
    val airDate: String?,
    val runtimeMinutes: Int?,
    val stillPath: String?,
    val episodeType: String?,
)

/** A stable key for a watched episode. */
data class EpisodeKey(val season: Int, val episode: Int) {
    companion object {
        fun of(episode: Episode): EpisodeKey =
            EpisodeKey(episode.seasonNumber, episode.episodeNumber)
    }
}

/** A stable key for a title, used to look up watchlist membership. */
data class MediaKey(val mediaType: MediaType, val tmdbId: Int)

/**
 * A title the user tracks. The `next*` fields are a denormalised cache recomputed in the same
 * transaction as every mark/unmark, so the Home rails never have to walk every episode.
 */
data class TrackedTitle(
    val mediaType: MediaType,
    val tmdbId: Int,
    val status: WatchStatus,
    val addedAt: Long,
    val lastWatchedAt: Long?,
    val nextSeason: Int?,
    val nextEpisode: Int?,
    val nextAirDate: String?,
)
