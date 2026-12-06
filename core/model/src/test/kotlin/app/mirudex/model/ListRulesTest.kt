package app.mirudex.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ListRulesTest {

    private fun entry(id: Int, poster: String? = "/$id.jpg", sort: Int = id) = ListEntry(
        listId = 1,
        mediaType = MediaType.MOVIE,
        tmdbId = id,
        title = "Title $id",
        year = 2026,
        posterPath = poster,
        addedAt = id.toLong(),
        sortIndex = sort,
    )

    @Test
    fun `cover uses the first four posters and skips missing artwork`() {
        val items = listOf(
            entry(1),
            entry(2, poster = null),
            entry(3, poster = ""),
            entry(4),
            entry(5),
            entry(6),
        )
        assertEquals(listOf("/1.jpg", "/4.jpg", "/5.jpg", "/6.jpg"), ListRules.previewPaths(items))
    }

    @Test
    fun `move up and down swaps neighbours`() {
        val items = listOf(entry(1), entry(2), entry(3))
        val key = MediaKey(MediaType.MOVIE, 2)

        assertEquals(
            listOf(2, 1, 3),
            ListRules.move(items, key, -1).map { it.tmdbId },
        )
        assertEquals(
            listOf(1, 3, 2),
            ListRules.move(items, key, 1).map { it.tmdbId },
        )
    }

    @Test
    fun `moving past an edge leaves the order untouched`() {
        val items = listOf(entry(1), entry(2))
        assertSame(items, ListRules.move(items, MediaKey(MediaType.MOVIE, 1), -1))
        assertSame(items, ListRules.move(items, MediaKey(MediaType.MOVIE, 2), 1))
    }

    @Test
    fun `unknown title and zero delta are no-ops`() {
        val items = listOf(entry(1))
        assertSame(items, ListRules.move(items, MediaKey(MediaType.MOVIE, 99), 1))
        assertSame(items, ListRules.move(items, MediaKey(MediaType.MOVIE, 1), 0))
    }

    @Test
    fun `missing title gets a readable fallback`() {
        assertEquals("TMDB #42", entry(42, poster = null).copy(title = null).displayTitle)
        assertEquals("Title 42", entry(42).displayTitle)
    }
}
