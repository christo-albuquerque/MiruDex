package app.mirudex.tmdb

import app.mirudex.model.CastMember
import app.mirudex.model.Episode
import app.mirudex.model.Genre
import app.mirudex.model.ImageConfig
import app.mirudex.model.MediaType
import app.mirudex.model.SearchPage
import app.mirudex.model.Season
import app.mirudex.model.TitleDetail
import app.mirudex.model.TitleSummary
import app.mirudex.model.WatchAvailability
import app.mirudex.model.WatchProvider

internal fun ImagesDto.toImageConfig(): ImageConfig = ImageConfig(
    baseUrl = secureBaseUrl,
    posterSizes = posterSizes,
    backdropSizes = backdropSizes,
    logoSizes = logoSizes,
    profileSizes = profileSizes,
    stillSizes = stillSizes,
)

internal fun SearchResponseDto.toSearchPage(): SearchPage = SearchPage(
    results = results.mapNotNull { it.toSummary() },
    page = page,
    totalPages = totalPages.coerceAtLeast(1),
)

private fun SearchItemDto.toSummary(): TitleSummary? {
    val type = MediaType.fromWire(mediaType) ?: return null
    val display = title ?: name ?: return null
    return TitleSummary(
        mediaType = type,
        tmdbId = id,
        title = display,
        year = yearOf(releaseDate ?: firstAirDate),
        posterPath = posterPath,
        backdropPath = backdropPath,
        overview = overview.orEmpty(),
        rating = voteAverage,
    )
}

internal fun DetailDto.toTitleDetail(type: MediaType, region: String? = null): TitleDetail {
    val date = releaseDate ?: firstAirDate
    return TitleDetail(
        mediaType = type,
        tmdbId = id,
        title = title ?: name ?: "",
        originalTitle = originalTitle ?: originalName,
        tagline = tagline?.takeIf { it.isNotBlank() },
        overview = overview.orEmpty(),
        posterPath = posterPath,
        backdropPath = backdropPath,
        logoPath = images?.bestLogo(),
        year = yearOf(date),
        releaseDate = date,
        rating = voteAverage,
        voteCount = voteCount,
        runtimeMinutes = runtime ?: episodeRunTime.firstOrNull(),
        seasonCount = numberOfSeasons,
        episodeCount = numberOfEpisodes,
        status = status,
        genres = genres.map { Genre(it.id, it.name) },
        cast = credits?.cast.orEmpty().take(14).map {
            CastMember(
                id = it.id,
                name = it.name,
                character = it.character?.takeIf { character -> character.isNotBlank() },
                profilePath = it.profilePath,
            )
        },
        seasons = if (type == MediaType.TV) {
            seasons.map { it.toSeason(type, id) }
        } else {
            emptyList()
        },
        availability = region?.let { watched ->
            watchProviders?.results?.get(watched)?.toModel()
        },
    )
}

private fun RegionProvidersDto.toModel(): WatchAvailability = WatchAvailability(
    link = link?.takeIf { it.isNotBlank() },
    flatrate = flatrate.map { it.toModel() },
    rent = rent.map { it.toModel() },
    buy = buy.map { it.toModel() },
)

private fun ProviderDto.toModel(): WatchProvider = WatchProvider(
    id = id,
    name = name,
    logoPath = logoPath,
)

private fun SeasonSummaryDto.toSeason(mediaType: MediaType, tmdbId: Int): Season = Season(
    mediaType = mediaType,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    name = name ?: "Season $seasonNumber",
    overview = overview.orEmpty(),
    posterPath = posterPath,
    episodeCount = episodeCount,
    airDate = airDate,
)

internal fun SeasonDetailDto.toSeason(mediaType: MediaType, tmdbId: Int): Season = Season(
    mediaType = mediaType,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    name = name ?: "Season $seasonNumber",
    overview = overview.orEmpty(),
    posterPath = posterPath,
    episodeCount = episodes.size,
    airDate = airDate,
    episodes = episodes.map { it.toEpisode(mediaType, tmdbId, seasonNumber) },
)

private fun EpisodeDto.toEpisode(
    mediaType: MediaType,
    tmdbId: Int,
    seasonNumber: Int,
): Episode = Episode(
    mediaType = mediaType,
    tmdbId = tmdbId,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    title = name ?: "Episode $episodeNumber",
    overview = overview.orEmpty(),
    airDate = airDate,
    runtimeMinutes = runtime,
    stillPath = stillPath,
    episodeType = episodeType,
)

private fun TitleImagesDto.bestLogo(): String? {
    val chosen = logos.firstOrNull { it.language == "en" }
        ?: logos.firstOrNull { it.language == null }
        ?: logos.firstOrNull()
    return chosen?.filePath
}

internal fun yearOf(date: String?): Int? {
    if (date.isNullOrBlank() || date.length < 4) return null
    return date.take(4).toIntOrNull()
}
