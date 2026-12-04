package app.mirudex.model

/** A search or trending row: enough to draw a poster card without a second request. */
data class TitleSummary(
    val mediaType: MediaType,
    val tmdbId: Int,
    val title: String,
    val year: Int?,
    val posterPath: String?,
    val backdropPath: String?,
    val overview: String,
    val rating: Double,
)

/** One page of search results. */
data class SearchPage(
    val results: List<TitleSummary>,
    val page: Int,
    val totalPages: Int,
)

/** Detail-page metadata. Seasons and episodes are added with tracking in the next batch. */
data class TitleDetail(
    val mediaType: MediaType,
    val tmdbId: Int,
    val title: String,
    val originalTitle: String?,
    val tagline: String?,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val logoPath: String?,
    val year: Int?,
    val releaseDate: String?,
    val rating: Double,
    val voteCount: Int,
    val runtimeMinutes: Int?,
    val seasonCount: Int?,
    val episodeCount: Int?,
    val status: String?,
    val genres: List<Genre>,
    val cast: List<CastMember>,
    val availability: WatchAvailability? = null,
    val seasons: List<Season> = emptyList(),
)

/** A compact search/trending row derived from full detail, handy for caching. */
fun TitleDetail.toSummary(): TitleSummary = TitleSummary(
    mediaType = mediaType,
    tmdbId = tmdbId,
    title = title,
    year = year,
    posterPath = posterPath,
    backdropPath = backdropPath,
    overview = overview,
    rating = rating,
)

data class Genre(val id: Int, val name: String)

data class CastMember(
    val id: Int,
    val name: String,
    val character: String?,
    val profilePath: String?,
)
