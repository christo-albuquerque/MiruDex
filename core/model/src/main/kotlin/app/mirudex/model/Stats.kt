package app.mirudex.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** One bar in the seven-day chart. [count] is every episode or film marked that day. */
data class DayActivity(
    val date: LocalDate,
    val count: Int,
)

/** Everything the stats screen needs, in one snapshot. */
data class LibrarySnapshot(
    val shows: Int,
    val movies: Int,
    val watchedEpisodes: Int,
    val watchedMovies: Int,
    val week: List<DayActivity>,
) {
    val watchedThisWeek: Int get() = week.sumOf { it.count }
    val tracked: Int get() = shows + movies
    val isEmpty: Boolean get() = tracked == 0 && watchedEpisodes == 0 && watchedMovies == 0

    /** The tallest bar, used to scale the chart. Zero when the week is empty. */
    val weekMax: Int get() = week.maxOfOrNull { it.count }?.coerceAtLeast(0) ?: 0
}

/**
 * Buckets [eventTimes] into the seven days ending on [today], in [zone]. Events outside the window
 * are ignored, so the chart is a rolling week rather than a calendar week.
 */
fun buildWeek(
    eventTimes: Collection<Long>,
    today: LocalDate,
    zone: ZoneId,
): List<DayActivity> {
    val start = today.minusDays(6)
    val counts = HashMap<LocalDate, Int>()
    eventTimes.forEach { millis ->
        val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        if (!date.isBefore(start) && !date.isAfter(today)) {
            counts[date] = (counts[date] ?: 0) + 1
        }
    }
    return (0L..6L).map { offset ->
        val date = start.plus(offset, ChronoUnit.DAYS)
        DayActivity(date = date, count = counts[date] ?: 0)
    }
}
