package app.mirudex.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImageConfigTest {

    private val config = ImageConfig(
        baseUrl = "https://image.tmdb.org/t/p/",
        posterSizes = listOf("w92", "w342", "w500", "original"),
        backdropSizes = listOf("w780", "original"),
        logoSizes = listOf("w300"),
        profileSizes = listOf("w185"),
        stillSizes = listOf("w300"),
    )

    @Test
    fun `poster uses the preferred width`() {
        assertEquals(
            "https://image.tmdb.org/t/p/w342/abc.jpg",
            config.poster("/abc.jpg"),
        )
    }

    @Test
    fun `missing path returns null`() {
        assertNull(config.poster(null))
        assertNull(config.poster(""))
    }

    @Test
    fun `unknown width falls back to original`() {
        assertEquals(
            "https://image.tmdb.org/t/p/original/abc.jpg",
            config.url("/abc.jpg", "w999", config.posterSizes),
        )
    }

    @Test
    fun `absolute urls are left alone`() {
        assertEquals(
            "https://example.test/poster.jpg",
            config.poster("https://example.test/poster.jpg"),
        )
    }

    @Test
    fun `trailing slash in base url is normalised`() {
        val noSlash = config.copy(baseUrl = "https://image.tmdb.org/t/p")
        assertEquals(
            "https://image.tmdb.org/t/p/w300/logo.png",
            noSlash.logo("/logo.png"),
        )
    }
}
