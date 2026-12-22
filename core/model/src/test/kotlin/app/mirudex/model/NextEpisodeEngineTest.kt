package app.mirudex.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextEpisodeEngineTest {

    private val today = LocalDate.parse("2024-06-01")

    private fun ep(season: Int, number: Int, air: String? = "2024-01-01") = Episode(
        mediaType = MediaType.TV,
        tmdbId = 100,
        seasonNumber = season,
        episodeNumber = number,
        title = "S${season}E$number",
        overview = "",
        airDate = air,
        runtimeMinutes = 45,
        stillPath = null,
        episodeType = "standard",
    )

    private fun keys(vararg pairs: Pair<Int, Int>) =
        pairs.map { EpisodeKey(it.first, it.second) }.toSet()

    @Test
    fun `order excludes specials and sorts by season then episode`() {
        val episodes = listOf(ep(2, 1), ep(1, 2), ep(0, 5), ep(1, 1))
        assertEquals(
            listOf(1 to 1, 1 to 2, 2 to 1),
            NextEpisodeEngine.order(episodes).map { it.seasonNumber to it.episodeNumber },
        )
    }

    @Test
    fun `next episode is the first aired unwatched`() {
        val episodes = listOf(ep(1, 1), ep(1, 2), ep(1, 3))
        assertEquals(
            EpisodeKey(1, 2),
            NextEpisodeEngine.nextEpisode(episodes, keys(1 to 1), today)?.let(EpisodeKey::of),
        )
    }

    @Test
    fun `a gap is filled before later episodes`() {
        val episodes = listOf(ep(1, 1), ep(1, 2), ep(1, 3))
        assertEquals(
            EpisodeKey(1, 2),
            NextEpisodeEngine.nextEpisode(episodes, keys(1 to 1, 1 to 3), today)?.let(EpisodeKey::of),
        )
    }

    @Test
    fun `marking ahead leaves the next unwatched episode`() {
        val episodes = listOf(ep(1, 1), ep(1, 2), ep(1, 3), ep(1, 4))
        assertEquals(
            EpisodeKey(1, 4),
            NextEpisodeEngine.nextEpisode(episodes, keys(1 to 1, 1 to 2, 1 to 3), today)
                ?.let(EpisodeKey::of),
        )
    }

    @Test
    fun `season mark moves the next pointer into the next season`() {
        val episodes = listOf(ep(1, 1), ep(1, 2), ep(2, 1), ep(2, 2))
        val watched = keys(1 to 1, 1 to 2)
        assertEquals(
            EpisodeKey(2, 1),
            NextEpisodeEngine.nextEpisode(episodes, watched, today)?.let(EpisodeKey::of),
        )
    }

    @Test
    fun `episodes before counts aired unwatched only`() {
        val episodes = listOf(
            ep(1, 1, "2024-01-01"),
            ep(1, 2, "2024-01-08"),
            ep(1, 3, "2024-01-15"),
        )
        val before = NextEpisodeEngine.episodesBefore(
            episodes = episodes,
            watched = keys(1 to 1),
            target = EpisodeKey(1, 3),
            today = today,
        )
        assertEquals(listOf(EpisodeKey(1, 2)), before.map(EpisodeKey::of))
    }

    @Test
    fun `episodes in a season skips watched`() {
        val episodes = listOf(ep(1, 1), ep(1, 2), ep(2, 1))
        val season = NextEpisodeEngine.episodesInSeason(episodes, keys(1 to 1), 1, today)
        assertEquals(listOf(EpisodeKey(1, 2)), season.map(EpisodeKey::of))
    }

    @Test
    fun `specials never become the next episode`() {
        val episodes = listOf(ep(0, 1), ep(1, 1))
        assertEquals(
            EpisodeKey(1, 1),
            NextEpisodeEngine.nextEpisode(episodes, keys(0 to 1), today)?.let(EpisodeKey::of),
        )
    }

    @Test
    fun `future episodes are ignored until they air`() {
        val episodes = listOf(
            ep(1, 1, "2024-01-01"),
            ep(1, 2, "2024-12-31"),
        )
        assertEquals(
            EpisodeKey(1, 1),
            NextEpisodeEngine.nextEpisode(episodes, emptySet(), today)?.let(EpisodeKey::of),
        )
        assertFalse(NextEpisodeEngine.hasAired(episodes[1], today))
        assertTrue(NextEpisodeEngine.hasAired(episodes[0], today))
    }

    @Test
    fun `a null air date counts as aired`() {
        val episodes = listOf(ep(1, 1, null))
        assertEquals(
            EpisodeKey(1, 1),
            NextEpisodeEngine.nextEpisode(episodes, emptySet(), today)?.let(EpisodeKey::of),
        )
    }

    @Test
    fun `everything aired watched means no next episode`() {
        val episodes = listOf(ep(1, 1), ep(1, 2))
        assertNull(NextEpisodeEngine.nextEpisode(episodes, keys(1 to 1, 1 to 2), today))
    }

    @Test
    fun `progress is over aired non-special episodes`() {
        val episodes = listOf(
            ep(1, 1, "2024-01-01"),
            ep(1, 2, "2024-01-08"),
            ep(1, 3, "2024-12-31"),
            ep(0, 1, "2024-01-01"),
        )
        val progress = NextEpisodeEngine.progress(episodes, keys(1 to 1), today)
        assertEquals(0.5f, progress, 0.0001f)
    }

    @Test
    fun `progress is zero when nothing has aired`() {
        val episodes = listOf(ep(1, 1, "2024-12-31"))
        assertEquals(0f, NextEpisodeEngine.progress(episodes, emptySet(), today), 0.0001f)
    }

    @Test
    fun `status becomes completed when everything aired is watched`() {
        assertEquals(
            WatchStatus.COMPLETED,
            TrackingRules.statusAfterProgress(anyWatched = true, next = null),
        )
    }

    @Test
    fun `status becomes watching once something is watched`() {
        assertEquals(
            WatchStatus.WATCHING,
            TrackingRules.statusAfterProgress(anyWatched = true, next = ep(1, 2)),
        )
    }

    @Test
    fun `status returns to plan when nothing is watched`() {
        assertEquals(
            WatchStatus.PLAN_TO_WATCH,
            TrackingRules.statusAfterProgress(anyWatched = false, next = ep(1, 1)),
        )
    }

    @Test
    fun `a mark overrides a paused or stopped status`() {
        assertEquals(
            WatchStatus.WATCHING,
            TrackingRules.statusAfterProgress(anyWatched = true, next = ep(1, 2)),
        )
        assertEquals(
            WatchStatus.COMPLETED,
            TrackingRules.statusAfterProgress(anyWatched = true, next = null),
        )
    }

    @Test
    fun `a refresh keeps every manual status except reviving a finished show`() {
        val next = ep(2, 1)
        assertEquals(WatchStatus.PAUSED, TrackingRules.statusAfterRefresh(WatchStatus.PAUSED, next))
        assertEquals(WatchStatus.STOPPED, TrackingRules.statusAfterRefresh(WatchStatus.STOPPED, next))
        assertEquals(
            WatchStatus.PLAN_TO_WATCH,
            TrackingRules.statusAfterRefresh(WatchStatus.PLAN_TO_WATCH, next),
        )
        assertEquals(
            WatchStatus.COMPLETED,
            TrackingRules.statusAfterRefresh(WatchStatus.COMPLETED, next = null),
        )
        assertEquals(
            WatchStatus.WATCHING,
            TrackingRules.statusAfterRefresh(WatchStatus.COMPLETED, next),
        )
    }
}
