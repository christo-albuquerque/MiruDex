package app.mirudex.tmdb

import app.mirudex.model.LoadError
import app.mirudex.model.MediaType
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TmdbClientTest {

    @Test
    fun `configuration maps the image base and sends a v3 key in the query`() = runBlocking {
        FakeTmdb().use { server ->
            server.body = CONFIGURATION
            val result = client(server).configuration(TmdbCredentials.ApiKey(KEY))
            val config = (result as TmdbResult.Success).value

            assertEquals("https://image.tmdb.org/t/p/", config.baseUrl)
            assertEquals(
                "https://image.tmdb.org/t/p/w342/poster.jpg",
                config.poster("/poster.jpg"),
            )
            val request = server.requests.single()
            assertTrue(request.uri.contains("api_key=$KEY"))
            assertNull(request.authorization)
        }
    }

    @Test
    fun `v4 token travels as a bearer header and not in the url`() = runBlocking {
        FakeTmdb().use { server ->
            server.body = CONFIGURATION
            val token = "eyJhbGciOiJIUzI1NiJ9.payload.signature"
            val result = client(server).configuration(TmdbCredentials.Bearer(token))

            assertTrue(result is TmdbResult.Success)
            val request = server.requests.single()
            assertEquals("Bearer $token", request.authorization)
            assertTrue(!request.uri.contains("api_key"))
        }
    }

    @Test
    fun `multi search keeps tv and movies and drops people`() = runBlocking {
        FakeTmdb().use { server ->
            server.body = SEARCH
            val result = client(server).searchMulti(TmdbCredentials.ApiKey(KEY), "severance")
            val page = (result as TmdbResult.Success).value

            assertEquals(2, page.results.size)
            assertEquals(2, page.totalPages)
            assertEquals("Severance", page.results[0].title)
            assertEquals(2022, page.results[0].year)
            assertEquals(MediaType.TV, page.results[0].mediaType)
            assertEquals(MediaType.MOVIE, page.results[1].mediaType)
            assertTrue(server.requests.single().uri.contains("query=severance"))
        }
    }

    @Test
    fun `detail maps seasons genres cast and the english logo`() = runBlocking {
        FakeTmdb().use { server ->
            server.body = DETAIL
            val result = client(server).detail(TmdbCredentials.ApiKey(KEY), MediaType.TV, 95396)
            val detail = (result as TmdbResult.Success).value

            assertEquals("Severance", detail.title)
            assertEquals(2, detail.seasonCount)
            assertEquals(19, detail.episodeCount)
            assertEquals("Drama", detail.genres.single().name)
            assertEquals("Adam Scott", detail.cast.single().name)
            assertEquals("/logo.png", detail.logoPath)
            assertTrue(server.requests.single().uri.contains("/tv/95396"))
        }
    }

    @Test
    fun `401 becomes invalid key`() = runBlocking {
        FakeTmdb().use { server ->
            server.code = 401
            server.body = """{"status_message":"Invalid API key"}"""
            val result = client(server).searchMulti(TmdbCredentials.ApiKey(KEY), "dune")
            assertEquals(LoadError.InvalidKey, (result as TmdbResult.Failure).error)
        }
    }

    @Test
    fun `429 becomes rate limited when retries are exhausted`() = runBlocking {
        FakeTmdb().use { server ->
            server.code = 429
            val result = client(server, maxRetries = 0)
                .searchMulti(TmdbCredentials.ApiKey(KEY), "dune")
            assertEquals(LoadError.RateLimited, (result as TmdbResult.Failure).error)
        }
    }

    @Test
    fun `connection failure becomes offline`() = runBlocking {
        val server = FakeTmdb()
        val client = client(server)
        server.close()

        val result = client.configuration(TmdbCredentials.ApiKey(KEY))
        assertEquals(LoadError.Offline, (result as TmdbResult.Failure).error)
    }

    @Test
    fun `missing key fails before any request`() = runBlocking {
        FakeTmdb().use { server ->
            val result = client(server).searchMulti(null, "dune")
            assertEquals(LoadError.NoKey, (result as TmdbResult.Failure).error)
            assertTrue(server.requests.isEmpty())
        }
    }

    private fun client(server: FakeTmdb, maxRetries: Int = 2): TmdbClient = TmdbClient(
        http = OkHttpClient.Builder()
            .connectTimeout(1, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .build(),
        baseUrl = server.baseUrl,
        requestSpacingMs = 0,
        maxRetries = maxRetries,
    )

    private class FakeTmdb : AutoCloseable {
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        private val recorded = mutableListOf<Recorded>()

        @Volatile
        var code: Int = 200

        @Volatile
        var body: String = "{}"

        init {
            server.createContext("/") { exchange ->
                recorded += Recorded(
                    uri = exchange.requestURI.toString(),
                    authorization = exchange.requestHeaders.getFirst("Authorization"),
                )
                val bytes = body.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(code, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            server.start()
        }

        val baseUrl: String
            get() = "http://127.0.0.1:${server.address.port}/3/"

        val requests: List<Recorded>
            get() = recorded.toList()

        override fun close() {
            server.stop(0)
        }
    }

    private data class Recorded(val uri: String, val authorization: String?)

    private companion object {
        const val KEY = "0123456789abcdef0123456789abcdef"

        const val CONFIGURATION = """
            {
              "images": {
                "secure_base_url": "https://image.tmdb.org/t/p/",
                "poster_sizes": ["w92", "w342", "original"],
                "backdrop_sizes": ["w780", "original"],
                "logo_sizes": ["w300"],
                "profile_sizes": ["w185"],
                "still_sizes": ["w300"]
              }
            }
        """

        const val SEARCH = """
            {
              "page": 1,
              "total_pages": 2,
              "results": [
                {
                  "id": 95396,
                  "media_type": "tv",
                  "name": "Severance",
                  "first_air_date": "2022-02-18",
                  "poster_path": "/severance.jpg",
                  "vote_average": 8.4,
                  "overview": "Work life balance."
                },
                {
                  "id": 438631,
                  "media_type": "movie",
                  "title": "Dune",
                  "release_date": "2021-10-22",
                  "poster_path": "/dune.jpg",
                  "vote_average": 7.8,
                  "overview": "Fear is the mind killer."
                },
                {
                  "id": 1234,
                  "media_type": "person",
                  "name": "Someone"
                }
              ]
            }
        """

        const val DETAIL = """
            {
              "id": 95396,
              "name": "Severance",
              "original_name": "Severance",
              "tagline": "Who are you?",
              "overview": "Work life balance.",
              "poster_path": "/severance.jpg",
              "backdrop_path": "/severance-bg.jpg",
              "vote_average": 8.4,
              "vote_count": 1200,
              "number_of_seasons": 2,
              "number_of_episodes": 19,
              "status": "Returning Series",
              "genres": [{"id": 18, "name": "Drama"}],
              "first_air_date": "2022-02-18",
              "credits": {
                "cast": [
                  {"id": 9, "name": "Adam Scott", "character": "Mark", "profile_path": "/adam.jpg"}
                ]
              },
              "images": {
                "logos": [
                  {"file_path": "/logo-de.png", "iso_639_1": "de"},
                  {"file_path": "/logo.png", "iso_639_1": "en"}
                ]
              }
            }
        """
    }
}
