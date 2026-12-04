package app.mirudex.demo

import app.mirudex.data.LibraryRepository
import app.mirudex.model.Episode
import app.mirudex.model.EpisodeKey
import app.mirudex.model.MediaType
import app.mirudex.model.Season
import app.mirudex.model.TitleDetail
import app.mirudex.model.WatchStatus
import java.time.LocalDate

/**
 * Debug-only filler. It writes synthetic titles straight into the cache so an empty install can
 * show every rail, the stats chart and the detail screen without a key or a network. Ids are far
 * outside TMDB's range and the artwork is deliberately absent.
 */
object DemoLibrary {

    private const val SHOW_A = 9_000_001
    private const val SHOW_B = 9_000_002
    private const val FILM = 9_000_003

    suspend fun populate(library: LibraryRepository) {
        val signal = show(
            id = SHOW_A,
            title = "Signal Lost",
            overview = "A radio astronomer hears a voice she recognises from a transmission sent twenty years ago.",
            year = 2023,
            seasonCount = 2,
            episodesPerSeason = 6,
        )
        library.catalog.cacheDetail(signal)
        library.tracking.add(signal, WatchStatus.WATCHING)
        library.tracking.markEpisodes(
            MediaType.TV,
            SHOW_A,
            (1..4).map { EpisodeKey(1, it) },
        )

        val coast = show(
            id = SHOW_B,
            title = "The Quiet Coast",
            overview = "Three siblings return to the fishing town they left behind and find the tide has kept a secret.",
            year = 2025,
            seasonCount = 1,
            episodesPerSeason = 4,
        )
        library.catalog.cacheDetail(coast)
        library.tracking.add(coast, WatchStatus.WATCHING)
        library.tracking.markEpisodes(MediaType.TV, SHOW_B, listOf(EpisodeKey(1, 1)))

        val film = TitleDetail(
            mediaType = MediaType.MOVIE,
            tmdbId = FILM,
            title = "Night Ferry",
            originalTitle = null,
            tagline = "The last crossing leaves at midnight.",
            overview = "A courier with one suitcase and no ticket has until dawn to cross the strait.",
            posterPath = null,
            backdropPath = null,
            logoPath = null,
            year = 2024,
            releaseDate = "2024-09-12",
            rating = 7.4,
            voteCount = 1_200,
            runtimeMinutes = 104,
            seasonCount = null,
            episodeCount = null,
            status = "Released",
            genres = emptyList(),
            cast = emptyList(),
        )
        library.catalog.cacheDetail(film)
        library.tracking.add(film, WatchStatus.PLAN_TO_WATCH)

        val planned = show(
            id = 9_000_004,
            title = "Paper Cities",
            overview = "An architect maps the towns that were never built.",
            year = 2022,
            seasonCount = 1,
            episodesPerSeason = 3,
        )
        library.catalog.cacheDetail(planned)
        library.tracking.add(planned, WatchStatus.PLAN_TO_WATCH)
    }

    private fun show(
        id: Int,
        title: String,
        overview: String,
        year: Int,
        seasonCount: Int,
        episodesPerSeason: Int,
    ): TitleDetail {
        val seasons = (1..seasonCount).map { seasonNumber ->
            Season(
                mediaType = MediaType.TV,
                tmdbId = id,
                seasonNumber = seasonNumber,
                name = "Season $seasonNumber",
                overview = "",
                posterPath = null,
                episodeCount = episodesPerSeason,
                airDate = "${year + seasonNumber - 1}-03-01",
                episodes = (1..episodesPerSeason).map { episodeNumber ->
                    Episode(
                        mediaType = MediaType.TV,
                        tmdbId = id,
                        seasonNumber = seasonNumber,
                        episodeNumber = episodeNumber,
                        title = "Episode $episodeNumber",
                        overview = "",
                        airDate = LocalDate.of(year + seasonNumber - 1, 3, 1)
                            .plusWeeks((episodeNumber - 1).toLong())
                            .toString(),
                        runtimeMinutes = 48,
                        stillPath = null,
                        episodeType = "standard",
                    )
                },
            )
        }
        return TitleDetail(
            mediaType = MediaType.TV,
            tmdbId = id,
            title = title,
            originalTitle = null,
            tagline = null,
            overview = overview,
            posterPath = null,
            backdropPath = null,
            logoPath = null,
            year = year,
            releaseDate = "${year}-03-01",
            rating = 8.1,
            voteCount = 3_400,
            runtimeMinutes = null,
            seasonCount = seasonCount,
            episodeCount = seasonCount * episodesPerSeason,
            status = "Returning Series",
            genres = emptyList(),
            cast = emptyList(),
            seasons = seasons,
        )
    }
}
