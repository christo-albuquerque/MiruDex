package app.mirudex.data

import app.mirudex.data.db.MiruDatabase
import app.mirudex.model.LibrarySnapshot
import app.mirudex.model.buildWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * The stats screen's data. Room emits both counters and event times, and the rolling week is
 * bucketed in Kotlin so the timezone and "today" rules are ordinary unit-tested code.
 */
class StatsRepository internal constructor(
    db: MiruDatabase,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val today: () -> LocalDate = LocalDate::now,
) {

    private val dao = db.trackingDao()

    fun observeSnapshot(): Flow<LibrarySnapshot> =
        combine(dao.observeEventTimes(), dao.observeStatsCounts()) { events, counts ->
            LibrarySnapshot(
                shows = counts.shows,
                movies = counts.movies,
                watchedEpisodes = counts.watchedEpisodes,
                watchedMovies = counts.watchedMovies,
                week = buildWeek(events, today(), zone()),
            )
        }
}
