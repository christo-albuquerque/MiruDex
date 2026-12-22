package app.mirudex.data

import app.mirudex.data.db.HomeCardRow
import app.mirudex.data.db.RecentWatchRow
import app.mirudex.model.MediaType
import app.mirudex.model.WatchStatus
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rails are the product: these tests pin down which title appears where, and that a stale or
 * future air date cannot move a show into the wrong row.
 */
class HomeFeedTest {

    private val today = LocalDate.of(2026, 12, 5)

    @Test
    fun `continue watching needs progress and an aired next episode`() {
        val ready = row(id = 1, watched = 4, aired = 10, nextAirDate = "2026-12-03")
        val future = row(id = 2, watched = 4, aired = 10, nextAirDate = "2026-12-06")
        val finished = row(
            id = 3,
            watched = 10,
            aired = 10,
            nextSeason = null,
            nextEpisode = null,
            nextAirDate = null,
        )
        val planned = row(id = 4, status = WatchStatus.PLAN_TO_WATCH, watched = 0)

        val feed = buildHomeFeed(listOf(ready, future, finished, planned), emptyList(), today)

        assertEquals(listOf(1), feed.continueWatching.map { it.tmdbId })
        assertEquals(listOf(2), feed.upNext.map { it.tmdbId })
        assertEquals(listOf(4), feed.watchlist.map { it.tmdbId })
        assertEquals(4, feed.library.size)
    }

    @Test
    fun `continue watching is newest first and up next is soonest first`() {
        val older = row(id = 1, watched = 2, lastWatchedAt = 100L, nextAirDate = "2026-12-01")
        val newer = row(id = 2, watched = 3, lastWatchedAt = 300L, nextAirDate = "2026-12-02")
        val soon = row(id = 3, watched = 1, nextAirDate = "2026-12-06")
        val later = row(id = 4, watched = 1, nextAirDate = "2026-12-10")

        val feed = buildHomeFeed(listOf(older, newer, soon, later), emptyList(), today)

        assertEquals(listOf(2, 1), feed.continueWatching.map { it.tmdbId })
        assertEquals(listOf(3, 4), feed.upNext.map { it.tmdbId })
    }

    @Test
    fun `continue watching keeps only unfinished shows and pauses stay out`() {
        val watching = row(id = 1, watched = 2, lastWatchedAt = 100L)
        val paused = row(id = 2, status = WatchStatus.PAUSED, watched = 2, lastWatchedAt = 200L)
        val stopped = row(id = 3, status = WatchStatus.STOPPED, watched = 2, lastWatchedAt = 300L)
        val completed = row(id = 4, status = WatchStatus.COMPLETED, watched = 2, lastWatchedAt = 400L)
        val plannedWithProgress = row(
            id = 5,
            status = WatchStatus.PLAN_TO_WATCH,
            watched = 2,
            lastWatchedAt = 500L,
        )

        val feed = buildHomeFeed(
            listOf(watching, paused, stopped, completed, plannedWithProgress),
            emptyList(),
            today,
        )

        assertEquals(listOf(5, 1), feed.continueWatching.map { it.tmdbId })
        assertEquals(listOf(2), feed.pickItBackUp.map { it.tmdbId })
    }

    @Test
    fun `pick it back up lists paused shows by newest mark`() {
        val older = row(id = 1, status = WatchStatus.PAUSED, watched = 1, lastWatchedAt = 100L)
        val newer = row(id = 2, status = WatchStatus.PAUSED, watched = 4, lastWatchedAt = 500L)
        val stopped = row(id = 3, status = WatchStatus.STOPPED, watched = 2, lastWatchedAt = 900L)

        val feed = buildHomeFeed(listOf(older, newer, stopped), emptyList(), today)

        assertEquals(listOf(2, 1), feed.pickItBackUp.map { it.tmdbId })
        assertTrue(feed.continueWatching.isEmpty())
    }

    @Test
    fun `stopped shows are kept out of airing this week`() {
        val stopped = row(id = 1, status = WatchStatus.STOPPED, nextAirDate = "2026-12-07")
        val watching = row(id = 2, nextAirDate = "2026-12-07")

        val feed = buildHomeFeed(listOf(stopped, watching), emptyList(), today)

        assertEquals(listOf(2), feed.airingThisWeek.map { it.tmdbId })
    }

    @Test
    fun `airing this week covers seven days and skips completed shows`() {
        val todayShow = row(id = 1, nextAirDate = "2026-12-05")
        val lastDay = row(id = 2, nextAirDate = "2026-12-12")
        val nextWeek = row(id = 3, nextAirDate = "2026-12-13")
        val completed = row(
            id = 4,
            status = WatchStatus.COMPLETED,
            nextAirDate = "2026-12-07",
        )
        val paused = row(id = 5, status = WatchStatus.PAUSED, nextAirDate = "2026-12-08")

        val feed = buildHomeFeed(
            listOf(todayShow, lastDay, nextWeek, completed, paused),
            emptyList(),
            today,
        )

        assertEquals(listOf(1, 5, 2), feed.airingThisWeek.map { it.tmdbId })
    }

    @Test
    fun `progress ignores specials and clamps to one`() {
        val row = row(id = 1, watched = 4, aired = 10)
        val odd = row(id = 2, watched = 12, aired = 10)

        val feed = buildHomeFeed(listOf(row, odd), emptyList(), today)

        assertEquals(0.4f, feed.library.first { it.tmdbId == 1 }.progress, 0.0001f)
        assertEquals(1f, feed.library.first { it.tmdbId == 2 }.progress, 0.0001f)
    }

    @Test
    fun `a watched movie is complete`() {
        val movie = row(
            id = 7,
            mediaType = MediaType.MOVIE,
            status = WatchStatus.COMPLETED,
            watched = 0,
            aired = 0,
            nextSeason = null,
            nextEpisode = null,
            nextAirDate = null,
            watchedMovie = 1,
        )

        val feed = buildHomeFeed(listOf(movie), emptyList(), today)

        assertEquals(1f, feed.library.single().progress, 0.0001f)
        assertTrue(feed.library.single().watchedMovie)
    }

    @Test
    fun `new badge only for a recent aired episode`() {
        val fresh = row(id = 1, watched = 1, nextAirDate = "2026-12-04")
        val old = row(id = 2, watched = 1, nextAirDate = "2026-11-20")
        val future = row(id = 3, watched = 1, nextAirDate = "2026-12-08")

        val feed = buildHomeFeed(listOf(fresh, old, future), emptyList(), today)
        val cards = feed.library.associateBy { it.tmdbId }

        assertTrue(cards.getValue(1).isNewEpisode(today))
        assertFalse(cards.getValue(2).isNewEpisode(today))
        assertFalse(cards.getValue(3).isNewEpisode(today))
    }

    @Test
    fun `recently watched keeps the newest event order`() {
        val recent = listOf(
            RecentWatchRow(MediaType.TV, 1, 900L, "Severance", 2022, "/sev.jpg"),
            RecentWatchRow(MediaType.MOVIE, 2, 800L, "Dune", 2021, "/dune.jpg"),
        )

        val feed = buildHomeFeed(emptyList(), recent, today)

        assertEquals(listOf("Severance", "Dune"), feed.recentlyWatched.map { it.title })
        assertEquals(900L, feed.recentlyWatched.first().watchedAt)
    }

    @Test
    fun `counts come from every tracked title, not just the rails`() {
        val show = row(id = 1, watched = 3, aired = 10)
        val movie = row(
            id = 2,
            mediaType = MediaType.MOVIE,
            watched = 0,
            aired = 0,
            nextSeason = null,
            nextEpisode = null,
            nextAirDate = null,
            watchedMovie = 1,
        )
        val completed = row(
            id = 3,
            status = WatchStatus.COMPLETED,
            watched = 10,
            aired = 10,
            nextSeason = null,
            nextEpisode = null,
            nextAirDate = null,
        )

        val feed = buildHomeFeed(listOf(show, movie, completed), emptyList(), today)

        assertEquals(2, feed.showCount)
        assertEquals(1, feed.movieCount)
        assertEquals(13, feed.watchedEpisodeCount)
        assertFalse(feed.isEmpty)
    }

    private fun row(
        id: Int,
        mediaType: MediaType = MediaType.TV,
        status: WatchStatus = WatchStatus.WATCHING,
        watched: Int = 0,
        aired: Int = 10,
        nextSeason: Int? = 1,
        nextEpisode: Int? = 2,
        nextAirDate: String? = "2026-12-03",
        lastWatchedAt: Long? = 100L,
        addedAt: Long = id.toLong(),
        watchedMovie: Int = 0,
    ) = HomeCardRow(
        mediaType = mediaType,
        tmdbId = id,
        status = status,
        addedAt = addedAt,
        lastWatchedAt = lastWatchedAt,
        nextSeason = nextSeason,
        nextEpisode = nextEpisode,
        nextAirDate = nextAirDate,
        title = "Title $id",
        year = 2020 + id,
        posterPath = "/poster$id.jpg",
        backdropPath = "/backdrop$id.jpg",
        watchedEpisodes = watched,
        airedEpisodes = aired,
        watchedMovie = watchedMovie,
        nextEpisodeTitle = "Episode $id",
    )
}
