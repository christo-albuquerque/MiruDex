package app.mirudex.data.backup

import app.mirudex.model.MediaType
import app.mirudex.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The backup file is the only copy of a library that leaves the phone, so both directions are
 * pinned here: a round trip must keep every count, and a Watchloom export must map onto the four
 * statuses without inventing titles from bad ids.
 */
class BackupCodecTest {

    private fun sample(): BackupEnvelope = BackupEnvelope(
        appVersion = "1.0.0",
        exportedAt = "2026-12-05T10:00:00Z",
        titles = listOf(
            BackupTitle(mediaType = "tv", tmdbId = 1399, title = "Game of Thrones"),
            BackupTitle(mediaType = "movie", tmdbId = 603, title = "The Matrix"),
        ),
        seasons = listOf(
            BackupSeason(mediaType = "tv", tmdbId = 1399, seasonNumber = 1, name = "Season 1"),
        ),
        episodes = listOf(
            BackupEpisode(
                mediaType = "tv",
                tmdbId = 1399,
                seasonNumber = 1,
                episodeNumber = 1,
                title = "Winter Is Coming",
            ),
        ),
        tracked = listOf(
            BackupTracked(
                mediaType = "tv",
                tmdbId = 1399,
                status = "WATCHING",
                addedAt = 1_000L,
                nextSeason = 1,
                nextEpisode = 2,
            ),
        ),
        watchedEpisodes = listOf(
            BackupWatchedEpisode("tv", 1399, 1, 1, 1_100L),
        ),
        watchedMovies = listOf(
            BackupWatchedMovie("movie", 603, 1_200L),
        ),
        watchEvents = listOf(
            BackupWatchEvent("tv", 1399, 1, 1, 1_100L),
            BackupWatchEvent("movie", 603, null, null, 1_200L),
        ),
        lists = listOf(
            BackupList(
                name = "Favourites",
                items = listOf(BackupListItem("movie", 603)),
            ),
        ),
    )

    @Test
    fun `export round trips every table`() {
        val parsed = BackupCodec.parse(BackupCodec.encode(sample()))
        assertTrue(parsed is BackupParse.Ok)
        val envelope = (parsed as BackupParse.Ok).envelope

        assertEquals("1.0.0", envelope.appVersion)
        assertEquals(2, envelope.titles.size)
        assertEquals(1, envelope.seasons.size)
        assertEquals(1, envelope.episodes.size)
        assertEquals(WatchStatus.WATCHING.name, envelope.tracked.single().status)
        assertEquals(2, envelope.watchEvents.size)
        assertEquals("Favourites", envelope.lists.single().name)
        assertEquals(603, envelope.lists.single().items.single().tmdbId)
        assertEquals("Game of Thrones", envelope.titles.first().title)
    }

    @Test
    fun `preview counts tracked titles and history`() {
        val parsed = BackupCodec.parse(BackupCodec.encode(sample())) as BackupParse.Ok
        val preview = BackupCodec.preview(parsed.envelope)

        assertEquals(BackupSource.MIRUDEX, preview.source)
        assertEquals(1, preview.shows)
        assertEquals(0, preview.movies)
        assertEquals(1, preview.watchedEpisodes)
        assertEquals(1, preview.watchedMovies)
        assertEquals(1, preview.lists)
    }

    @Test
    fun `an empty library is reported as empty`() {
        val parsed = BackupCodec.parse(BackupCodec.encode(BackupEnvelope()))
        assertEquals(BackupParse.Empty, parsed)
    }

    @Test
    fun `a newer format version is refused rather than half read`() {
        val newer = BackupCodec.encode(sample().copy(formatVersion = BACKUP_FORMAT_VERSION + 1))
        assertEquals(BackupParse.Newer, BackupCodec.parse(newer))
    }

    @Test
    fun `other json is not a backup`() {
        assertEquals(BackupParse.Invalid, BackupCodec.parse("{\"hello\":1}"))
        assertEquals(BackupParse.Invalid, BackupCodec.parse("not json at all"))
        val otherFormat = BackupCodec.encode(sample().copy(format = "someone-else"))
        assertEquals(BackupParse.Invalid, BackupCodec.parse(otherFormat))
    }

    // --- Watchloom ----------------------------------------------------------------

    private val watchloom = """
        {
          "format": "watchloom-account",
          "version": 2,
          "exportedAt": "2026-11-01T12:00:00.000Z",
          "tracking": [
            {"id":"tv_1399","tmdbId":1399,"mediaType":"tv","title":"Game of Thrones",
             "posterPath":"/abc123.jpg","status":"watching",
             "nextEpisode":{"season":2,"episode":1}},
            {"id":"movie_603","tmdbId":603,"mediaType":"movie","title":"The Matrix",
             "status":"completed"},
            {"id":"tv_99999","mediaType":"tv","title":"From the id only",
             "status":"paused_rewatch"},
            {"id":"tv_bad","tmdbId":0,"mediaType":"tv","title":"Bad id"},
            {"id":"tv_1399","tmdbId":1399,"mediaType":"tv","title":"Duplicate"}
          ],
          "watchedEpisodes": {
            "1399": [
              {"season":1,"episode":1,"watchedAt":"2026-10-01T10:00:00.000Z"},
              {"season":1,"episode":1,"lastWatchedAt":"2026-10-02T10:00:00.000Z"},
              {"season":0,"episode":3},
              {"season":2,"episode":0}
            ]
          },
          "watchedMovies": [
            {"id":"movie_603","tmdbId":603,"lastWatchedAt":"2026-10-05T10:00:00.000Z"},
            {"id":"movie_27205","lastWatchedAt":"2026-10-06T10:00:00.000Z"}
          ],
          "customLists": [
            {"name":"Favourites","items":[
              {"tmdbId":603,"mediaType":"movie"},
              {"tmdbId":0,"mediaType":"tv"}
            ]},
            {"name":"   ","items":[]}
          ]
        }
    """.trimIndent()

    @Test
    fun `watchloom export maps onto the library`() {
        val parsed = BackupCodec.parseWatchloom(watchloom)
        assertTrue(parsed is WatchloomParse.Ok)
        val data = (parsed as WatchloomParse.Ok).data

        assertEquals("2026-11-01T12:00:00.000Z", data.exportedAt)
        assertEquals(4, data.titles.size)
        assertEquals(1, data.lists.size)

        val show = data.titles.first { it.tmdbId == 1399 }
        assertEquals(MediaType.TV, show.mediaType)
        assertEquals(WatchStatus.WATCHING, show.status)
        assertEquals("/abc123.jpg", show.posterPath)
        assertEquals(ImportedEpisodeRef(2, 1), show.nextEpisode)
        // The duplicate episode collapses to the first timestamp; the special is kept, the
        // episode-zero entry is dropped.
        assertEquals(2, show.watchedEpisodes.size)
        assertEquals(
            java.time.Instant.parse("2026-10-01T10:00:00Z").toEpochMilli(),
            show.watchedEpisodes.first().watchedAt,
        )

        val film = data.titles.first { it.tmdbId == 603 }
        assertEquals(WatchStatus.COMPLETED, film.status)
        assertEquals(
            java.time.Instant.parse("2026-10-05T10:00:00Z").toEpochMilli(),
            film.movieWatchedAt,
        )

        val fromId = data.titles.first { it.tmdbId == 99999 }
        assertEquals(WatchStatus.PAUSED, fromId.status)
        assertNull(fromId.movieWatchedAt)

        // A watched film with no tracking row is still imported.
        val untrackedFilm = data.titles.first { it.tmdbId == 27205 }
        assertEquals(MediaType.MOVIE, untrackedFilm.mediaType)
        assertEquals(WatchStatus.COMPLETED, untrackedFilm.status)

        val list = data.lists.single()
        assertEquals("Favourites", list.name)
        assertEquals(1, list.items.size)
    }

    @Test
    fun `watchloom preview counts shows and films apart`() {
        val data = (BackupCodec.parseWatchloom(watchloom) as WatchloomParse.Ok).data
        val preview = data.preview

        assertEquals(BackupSource.WATCHLOOM, preview.source)
        assertEquals(2, preview.shows)
        assertEquals(2, preview.movies)
        assertEquals(2, preview.watchedEpisodes)
        assertEquals(2, preview.watchedMovies)
        assertEquals(1, preview.lists)
    }

    @Test
    fun `watchloom refuses other files and newer versions`() {
        assertEquals(WatchloomParse.Invalid, BackupCodec.parseWatchloom("{\"format\":\"mirudex-backup\"}"))
        assertEquals(WatchloomParse.Invalid, BackupCodec.parseWatchloom("nope"))

        val newer = watchloom.replace("\"version\": 2", "\"version\": 3")
        assertEquals(WatchloomParse.Newer, BackupCodec.parseWatchloom(newer))

        val empty = """{"format":"watchloom-account","version":2,"tracking":[]}"""
        assertEquals(WatchloomParse.Empty, BackupCodec.parseWatchloom(empty))
    }

    @Test
    fun `watchloom tolerates unknown fields and bad poster paths`() {
        val text = """
            {
              "format": "watchloom-account",
              "version": 1,
              "tracking": [
                {"id":"tv_1","mediaType":"tv","title":"One","status":"weird",
                 "posterPath":"https://evil.example/x.png","extra":true}
              ]
            }
        """.trimIndent()
        val data = (BackupCodec.parseWatchloom(text) as WatchloomParse.Ok).data
        val title = data.titles.single()
        assertEquals(WatchStatus.PLAN_TO_WATCH, title.status)
        assertNull(title.posterPath)
    }

    @Test
    fun `a planned film is tracked but not marked watched`() {
        val text = """
            {
              "format": "watchloom-account",
              "version": 2,
              "tracking": [
                {"id":"movie_550","tmdbId":550,"mediaType":"movie","title":"Fight Club",
                 "status":"plan_to_watch"}
              ]
            }
        """.trimIndent()
        val data = (BackupCodec.parseWatchloom(text) as WatchloomParse.Ok).data
        val film = data.titles.single()
        assertEquals(WatchStatus.PLAN_TO_WATCH, film.status)
        assertNull(film.movieWatchedAt)
    }
}
