package app.mirudex.model

/** TMDB keeps television and film in separate id spaces, so every key carries both. */
enum class MediaType(val wire: String) {
    TV("tv"),
    MOVIE("movie"),
    ;

    companion object {
        fun fromWire(value: String?): MediaType? = entries.firstOrNull { it.wire == value }
    }
}
