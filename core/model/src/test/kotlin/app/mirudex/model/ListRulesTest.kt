package app.mirudex.model

import org.junit.Assert.assertEquals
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
    fun `dragged order wins and missing keys keep their place at the end`() {
        val existing = listOf(1L, 2L, 3L, 4L)
        assertEquals(listOf(3L, 1L, 2L, 4L), ListRules.applyOrder(existing, listOf(3L, 1L, 2L)))
    }

    @Test
    fun `dragged order drops unknown keys and repeats`() {
        val existing = listOf(1L, 2L, 3L)
        assertEquals(
            listOf(2L, 1L, 3L),
            ListRules.applyOrder(existing, listOf(2L, 9L, 2L, 1L)),
        )
    }

    @Test
    fun `an unchanged order stays unchanged`() {
        val existing = listOf(1L, 2L, 3L)
        assertEquals(existing, ListRules.applyOrder(existing, existing))
    }

    @Test
    fun `missing title gets a readable fallback`() {
        assertEquals("TMDB #42", entry(42, poster = null).copy(title = null).displayTitle)
        assertEquals("Title 42", entry(42).displayTitle)
    }
}
