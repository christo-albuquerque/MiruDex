package app.mirudex.data.db

import app.mirudex.model.CastMember
import app.mirudex.model.Genre
import app.mirudex.model.MediaType
import app.mirudex.model.WatchAvailability
import app.mirudex.model.WatchProvider
import app.mirudex.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The list columns are hand-rolled delimited text, so the round trip is the contract. Anything that
 * fails here would come back as a corrupted season or a missing provider row.
 */
class ConvertersTest {

    private val converters = Converters()

    @Test
    fun `media type round trips by wire value`() {
        MediaType.entries.forEach { type ->
            assertEquals(type, converters.stringToMediaType(converters.mediaTypeToString(type)))
        }
        assertEquals(MediaType.MOVIE, converters.stringToMediaType("something-else"))
    }

    @Test
    fun `watch status round trips by name`() {
        WatchStatus.entries.forEach { status ->
            assertEquals(status, converters.stringToWatchStatus(converters.watchStatusToString(status)))
        }
    }

    @Test
    fun `genres round trip`() {
        val genres = listOf(Genre(18, "Drama"), Genre(9648, "Mystery"))
        assertEquals(genres, converters.stringToGenres(converters.genresToString(genres)))
    }

    @Test
    fun `empty genres stay empty`() {
        assertEquals(emptyList<Genre>(), converters.stringToGenres(converters.genresToString(emptyList())))
    }

    @Test
    fun `cast round trips including missing fields`() {
        val cast = listOf(
            CastMember(7, "Adam Scott", "Mark Scout", "/adam.jpg"),
            CastMember(8, "Britt Lower", null, null),
        )
        assertEquals(cast, converters.stringToCast(converters.castToString(cast)))
    }

    @Test
    fun `availability round trips every provider group`() {
        val availability = WatchAvailability(
            link = "https://www.themoviedb.org/tv/95396/watch?locale=GB",
            flatrate = listOf(WatchProvider(350, "Apple TV", "/apple.png")),
            rent = listOf(WatchProvider(2, "Apple TV", "/apple.png")),
            buy = listOf(WatchProvider(3, "Google Play Movies", null)),
        )
        assertEquals(availability, converters.stringToAvailability(converters.availabilityToString(availability)))
    }

    @Test
    fun `a link with no providers survives`() {
        val availability = WatchAvailability("https://example.test/watch", emptyList(), emptyList(), emptyList())
        val decoded = converters.stringToAvailability(converters.availabilityToString(availability))
        assertEquals(availability.link, decoded?.link)
        assertTrue(decoded!!.isEmpty)
    }

    @Test
    fun `null availability is stored as null`() {
        assertNull(converters.availabilityToString(null))
        assertNull(converters.stringToAvailability(null))
    }

    @Test
    fun `an empty availability decodes as null rather than an empty shell`() {
        // Nothing to show either way, and null means "not known", which hides the row too.
        assertNull(converters.stringToAvailability(converters.availabilityToString(WatchAvailability.Empty)))
    }
}
