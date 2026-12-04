package app.mirudex.tmdb

import app.mirudex.model.MediaType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TmdbMapperTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val detailJson = """
        {
          "id": 95396,
          "name": "Severance",
          "original_name": "Severance",
          "overview": "Mark leads a team.",
          "poster_path": "/poster.jpg",
          "backdrop_path": "/backdrop.jpg",
          "vote_average": 8.4,
          "vote_count": 1234,
          "episode_run_time": [59],
          "number_of_seasons": 2,
          "number_of_episodes": 19,
          "status": "Returning Series",
          "first_air_date": "2022-02-17",
          "genres": [{"id": 18, "name": "Drama"}],
          "seasons": [
            {"id": 1, "name": "Season 1", "season_number": 1, "episode_count": 9, "air_date": "2022-02-17"}
          ],
          "credits": {"cast": [{"id": 7, "name": "Adam Scott", "character": "Mark", "profile_path": "/a.jpg"}]},
          "images": {"logos": [{"file_path": "/logo.png", "language": "en"}]},
          "watch/providers": {
            "results": {
              "US": {
                "link": "https://www.themoviedb.org/tv/95396/watch?locale=US",
                "flatrate": [{"provider_id": 350, "provider_name": "Apple TV", "logo_path": "/tv.png"}],
                "buy": [{"provider_id": 2, "provider_name": "Apple TV", "logo_path": "/tv.png"}]
              },
              "GB": {
                "link": "https://www.themoviedb.org/tv/95396/watch?locale=GB",
                "flatrate": []
              }
            }
          }
        }
    """.trimIndent()

    private fun detail() = json.decodeFromString<DetailDto>(detailJson)

    @Test
    fun `season summaries are mapped for television`() {
        val detail = detail().toTitleDetail(MediaType.TV)
        assertEquals(1, detail.seasons.size)
        assertEquals(9, detail.seasons.first().episodeCount)
        assertTrue(detail.seasons.first().episodes.isEmpty())
    }

    @Test
    fun `films never carry seasons`() {
        val detail = detail().toTitleDetail(MediaType.MOVIE)
        assertTrue(detail.seasons.isEmpty())
    }

    @Test
    fun `availability is mapped for the requested region`() {
        val us = detail().toTitleDetail(MediaType.TV, "US").availability
        assertEquals("https://www.themoviedb.org/tv/95396/watch?locale=US", us?.link)
        assertEquals(listOf("Apple TV"), us?.flatrate?.map { it.name })
        assertEquals(listOf(350), us?.flatrate?.map { it.id })
        assertEquals(listOf("Apple TV"), us?.buy?.map { it.name })
    }

    @Test
    fun `a region without providers yields an empty availability`() {
        val gb = detail().toTitleDetail(MediaType.TV, "GB").availability
        assertEquals("https://www.themoviedb.org/tv/95396/watch?locale=GB", gb?.link)
        assertTrue(gb!!.isEmpty)
    }

    @Test
    fun `an unknown region has no availability`() {
        assertNull(detail().toTitleDetail(MediaType.TV, "ZZ").availability)
    }

    @Test
    fun `no region means no availability at all`() {
        assertNull(detail().toTitleDetail(MediaType.TV).availability)
    }
}
