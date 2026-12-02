package app.mirudex.model

/**
 * Where TMDB serves artwork from and which widths it offers. Loaded from `/configuration` so the
 * host is never hardcoded, and cached locally.
 */
data class ImageConfig(
    val baseUrl: String,
    val posterSizes: List<String> = emptyList(),
    val backdropSizes: List<String> = emptyList(),
    val logoSizes: List<String> = emptyList(),
    val profileSizes: List<String> = emptyList(),
    val stillSizes: List<String> = emptyList(),
) {
    fun poster(path: String?): String? = url(path, "w342", posterSizes)

    fun backdrop(path: String?): String? = url(path, "w780", backdropSizes)

    fun logo(path: String?): String? = url(path, "w300", logoSizes)

    fun profile(path: String?): String? = url(path, "w185", profileSizes)

    fun still(path: String?): String? = url(path, "w300", stillSizes)

    /** Builds a full URL, falling back to the largest offered width when the preferred one is gone. */
    fun url(path: String?, preferred: String, sizes: List<String>): String? {
        if (path.isNullOrBlank()) return null
        if (path.startsWith("http://") || path.startsWith("https://")) return path
        val size = when {
            sizes.isEmpty() -> preferred
            sizes.contains(preferred) -> preferred
            sizes.contains("original") -> "original"
            else -> sizes.last()
        }
        return baseUrl.trimEnd('/') + "/" + size + path
    }
}
