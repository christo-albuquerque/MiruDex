package app.mirudex.data.backup

import app.mirudex.model.MediaType
import app.mirudex.model.WatchStatus
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The CSV is a portable copy, so the round trip must survive quotes, commas, semicolons and
 * Windows line endings, and a hand-written sheet with a few columns must still import.
 */
class CsvCodecTest {

    private val october = Instant.parse("2026-10-01T10:00:00Z").toEpochMilli()

    private fun sample(): List<CsvRow> = listOf(
        CsvRow(
            mediaType = MediaType.TV,
            tmdbId = 1399,
            title = "Game of Thrones, \"The Complete\" Series",
            year = 2011,
            posterPath = "/abc123.jpg",
            status = WatchStatus.WATCHING,
            addedAt = october,
            lastWatchedAt = october,
            nextEpisode = ImportedEpisodeRef(2, 1),
            watchedEpisodes = listOf(
                ImportedEpisode(1, 1, october),
                ImportedEpisode(1, 2, october),
            ),
            lists = listOf("Favourites", "Sci-Fi; Fantasy"),
        ),
        CsvRow(
            mediaType = MediaType.MOVIE,
            tmdbId = 603,
            title = "The Matrix",
            year = 1999,
            status = WatchStatus.COMPLETED,
            addedAt = october,
            movieWatchedAt = october,
        ),
    )

    @Test
    fun `export round trips titles, episodes and lists`() {
        val parsed = CsvCodec.parse(CsvCodec.encode(sample(), "2026-12-06T12:00:00Z"))
        assertTrue(parsed is CsvParse.Ok)
        val ok = parsed as CsvParse.Ok

        assertEquals("2026-12-06T12:00:00Z", ok.exportedAt)
        assertEquals(2, ok.rows.size)

        val show = ok.rows.first { it.tmdbId == 1399 }
        assertEquals(MediaType.TV, show.mediaType)
        assertEquals("Game of Thrones, \"The Complete\" Series", show.title)
        assertEquals(2011, show.year)
        assertEquals(WatchStatus.WATCHING, show.status)
        assertEquals(october, show.addedAt)
        assertEquals(ImportedEpisodeRef(2, 1), show.nextEpisode)
        assertEquals(2, show.watchedEpisodes.size)
        assertEquals(october, show.watchedEpisodes.first().watchedAt)
        assertEquals(listOf("Favourites", "Sci-Fi; Fantasy"), show.lists)
        assertEquals("/abc123.jpg", show.posterPath)

        val film = ok.rows.first { it.tmdbId == 603 }
        assertEquals(WatchStatus.COMPLETED, film.status)
        assertEquals(october, film.movieWatchedAt)
        assertNull(film.nextEpisode)
        assertTrue(film.watchedEpisodes.isEmpty())
    }

    @Test
    fun `a hand written sheet with the required columns imports`() {
        val text = """
            media_type,tmdb_id,title,status
            tv,1399,Game of Thrones,watching
            movie,603,The Matrix,watched
            movie,0,Bad id,completed
            tv,not-a-number,Bad id,completed
            tv,1399,Duplicate,plan_to_watch
        """.trimIndent()

        val ok = CsvCodec.parse(text) as CsvParse.Ok
        assertEquals(2, ok.rows.size)
        assertEquals(WatchStatus.WATCHING, ok.rows[0].status)
        assertEquals(WatchStatus.COMPLETED, ok.rows[1].status)
        assertNull(ok.exportedAt)
    }

    @Test
    fun `windows line endings and a leading bom are tolerated`() {
        val text = "\uFEFFmedia_type,tmdb_id,title\r\ntv,100,One\r\nmovie,200,Two\r\n"
        val ok = CsvCodec.parse(text) as CsvParse.Ok
        assertEquals(2, ok.rows.size)
        assertEquals("One", ok.rows[0].title)
    }

    @Test
    fun `quoted cells keep commas, quotes and newlines`() {
        val text = "media_type,tmdb_id,title\r\nmovie,1,\"Hello, \"\"World\"\"\nAgain\"\r\n"
        val ok = CsvCodec.parse(text) as CsvParse.Ok
        assertEquals("Hello, \"World\"\nAgain", ok.rows.single().title)
    }

    @Test
    fun `list separators and backslashes are escaped`() {
        val row = CsvRow(
            mediaType = MediaType.MOVIE,
            tmdbId = 5,
            title = "One",
            lists = listOf("Sci-Fi; Fantasy", "Back\\slash"),
        )
        val ok = CsvCodec.parse(CsvCodec.encode(listOf(row))) as CsvParse.Ok
        assertEquals(listOf("Sci-Fi; Fantasy", "Back\\slash"), ok.rows.single().lists)
    }

    @Test
    fun `episode times may be left out`() {
        val text = "media_type,tmdb_id,watched_episodes\ntv,1,S1E1;S1E3@2026-10-01T10:00:00Z\n"
        val ok = CsvCodec.parse(text) as CsvParse.Ok
        val episodes = ok.rows.single().watchedEpisodes
        assertEquals(2, episodes.size)
        assertEquals(0L, episodes[0].watchedAt)
        assertEquals(october, episodes[1].watchedAt)
    }

    @Test
    fun `a header alone is empty and junk is invalid`() {
        assertEquals(CsvParse.Empty, CsvCodec.parse(CsvCodec.HEADER.joinToString(",")))
        assertEquals(CsvParse.Invalid, CsvCodec.parse("hello,world\n1,2"))
        assertEquals(CsvParse.Invalid, CsvCodec.parse(""))
    }
}
