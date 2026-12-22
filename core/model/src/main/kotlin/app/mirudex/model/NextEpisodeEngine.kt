package app.mirudex.model

import java.time.LocalDate

/**
 * The next-episode rules, as pure functions. Nothing holds a pointer: every mark, unmark, season
 * mark or "mark all before" ends by recomputing from the watched set, so the state cannot drift.
 *
 * Season 0 (specials) never participates in ordering or progress; it can still be displayed.
 */
object NextEpisodeEngine {

    /** Aired order: season then episode, specials excluded. */
    fun order(episodes: List<Episode>): List<Episode> =
        episodes.asSequence()
            .filter { it.seasonNumber > 0 }
            .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
            .toList()

    /** True when the episode has aired on or before [today]. A null date is treated as aired. */
    fun hasAired(episode: Episode, today: LocalDate): Boolean {
        val date = episode.airDate ?: return true
        val parsed = runCatching { LocalDate.parse(date) }.getOrNull() ?: return true
        return !parsed.isAfter(today)
    }

    /** The first aired, unwatched episode, or null when everything aired is watched. */
    fun nextEpisode(
        episodes: List<Episode>,
        watched: Set<EpisodeKey>,
        today: LocalDate,
    ): Episode? = order(episodes).firstOrNull {
        hasAired(it, today) && EpisodeKey.of(it) !in watched
    }

    /** Air-unwatched episodes before [target] in order, used by "mark all before this episode". */
    fun episodesBefore(
        episodes: List<Episode>,
        watched: Set<EpisodeKey>,
        target: EpisodeKey,
        today: LocalDate,
    ): List<Episode> = order(episodes).filter {
        val key = EpisodeKey.of(it)
        val before = it.seasonNumber < target.season ||
            (it.seasonNumber == target.season && it.episodeNumber < target.episode)
        before && hasAired(it, today) && key !in watched
    }

    /** Aired, unwatched episodes in [season], used by "mark season watched". */
    fun episodesInSeason(
        episodes: List<Episode>,
        watched: Set<EpisodeKey>,
        season: Int,
        today: LocalDate,
    ): List<Episode> = order(episodes).filter {
        it.seasonNumber == season && hasAired(it, today) && EpisodeKey.of(it) !in watched
    }

    /**
     * Watch progress in `0f..1f` over aired, non-special episodes. Returns 0 when nothing has aired.
     */
    fun progress(
        episodes: List<Episode>,
        watched: Set<EpisodeKey>,
        today: LocalDate,
    ): Float {
        val aired = order(episodes).filter { hasAired(it, today) }
        if (aired.isEmpty()) return 0f
        val watchedCount = aired.count { EpisodeKey.of(it) in watched }
        return watchedCount.toFloat() / aired.size
    }
}

/** Status transitions that fall out of the watched set. Manual pause/resume is applied separately. */
object TrackingRules {

    /**
     * Recomputes the status after a mark or unmark. A mark is the one action that overrides a
     * status the user picked by hand, which is what keeps Paused/Stopped from swallowing new
     * progress.
     *
     * - Anything watched with nothing left to watch becomes [WatchStatus.COMPLETED].
     * - Anything watched becomes [WatchStatus.WATCHING].
     * - Otherwise the title is back on the plan to watch.
     */
    fun statusAfterProgress(anyWatched: Boolean, next: Episode?): WatchStatus = when {
        anyWatched && next == null -> WatchStatus.COMPLETED
        anyWatched -> WatchStatus.WATCHING
        else -> WatchStatus.PLAN_TO_WATCH
    }

    /**
     * A metadata refresh only ever revives a finished show. Every other status is the user's
     * choice and survives, so a Paused, Stopped, Planned or hand-completed title is not rewritten
     * just because cached seasons arrived.
     */
    fun statusAfterRefresh(current: WatchStatus, next: Episode?): WatchStatus =
        if (current == WatchStatus.COMPLETED && next != null) WatchStatus.WATCHING else current
}
