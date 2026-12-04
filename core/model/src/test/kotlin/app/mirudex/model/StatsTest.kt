package app.mirudex.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {

    private val utc = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 5)

    private fun at(date: String, hour: Int = 12): Long =
        LocalDate.parse(date).atTime(hour, 0).atZone(utc).toInstant().toEpochMilli()

    @Test
    fun `empty history is seven zero days`() {
        val week = buildWeek(emptyList(), today, utc)

        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 11, 29), week.first().date)
        assertEquals(today, week.last().date)
        assertEquals(List(7) { 0 }, week.map { it.count })
    }

    @Test
    fun `events land on their local day`() {
        val week = buildWeek(
            listOf(at("2026-12-05"), at("2026-12-05", hour = 23), at("2026-12-01")),
            today,
            utc,
        )

        assertEquals(2, week.last().count)
        assertEquals(1, week.first { it.date == LocalDate.of(2026, 12, 1) }.count)
    }

    @Test
    fun `events before the window and in the future are ignored`() {
        val week = buildWeek(
            listOf(at("2026-11-28"), at("2026-12-06"), at("2026-12-02")),
            today,
            utc,
        )

        assertEquals(1, week.sumOf { it.count })
        assertEquals(1, week.first { it.date == LocalDate.of(2026, 12, 2) }.count)
    }

    @Test
    fun `the window boundary is inclusive on both ends`() {
        val week = buildWeek(listOf(at("2026-11-29"), at("2026-12-05")), today, utc)

        assertEquals(1, week.first().count)
        assertEquals(1, week.last().count)
    }

    @Test
    fun `a timezone can move an event to the previous day`() {
        // 00:30 UTC is still the previous evening in Los Angeles.
        val instant = LocalDate.of(2026, 12, 5).atTime(0, 30).atZone(utc).toInstant()
        val week = buildWeek(
            listOf(instant.toEpochMilli()),
            today,
            ZoneId.of("America/Los_Angeles"),
        )

        assertEquals(0, week.last().count)
        assertEquals(1, week.first { it.date == LocalDate.of(2026, 12, 4) }.count)
    }

    @Test
    fun `snapshot totals and peak`() {
        val week = buildWeek(listOf(at("2026-12-04"), at("2026-12-04"), at("2026-12-05")), today, utc)
        val snapshot = LibrarySnapshot(
            shows = 3,
            movies = 2,
            watchedEpisodes = 40,
            watchedMovies = 1,
            week = week,
        )

        assertEquals(5, snapshot.tracked)
        assertEquals(3, snapshot.watchedThisWeek)
        assertEquals(2, snapshot.weekMax)
        assertEquals(false, snapshot.isEmpty)
        assertEquals(true, LibrarySnapshot(0, 0, 0, 0, week).isEmpty)
    }
}
