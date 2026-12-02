package app.mirudex.tmdb

import app.mirudex.model.CastMember
import app.mirudex.model.Genre
import app.mirudex.model.ImageConfig
import app.mirudex.model.MediaType
import app.mirudex.model.SearchPage
import app.mirudex.model.TitleDetail
import app.mirudex.model.TitleSummary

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

internal fun DetailDto.toTitleDetail(type: MediaType): TitleDetail {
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
    )
}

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
