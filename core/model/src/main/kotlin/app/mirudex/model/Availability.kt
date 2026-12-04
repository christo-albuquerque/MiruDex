package app.mirudex.model

/** A streaming, rental or purchase provider as TMDB lists it for one region. */
data class WatchProvider(
    val id: Int,
    val name: String,
    val logoPath: String?,
)

/** Where one title can be streamed, rented or bought in the region that was asked for. */
data class WatchAvailability(
    val link: String?,
    val flatrate: List<WatchProvider>,
    val rent: List<WatchProvider>,
    val buy: List<WatchProvider>,
) {
    val isEmpty: Boolean get() = flatrate.isEmpty() && rent.isEmpty() && buy.isEmpty()

    companion object {
        val Empty = WatchAvailability(null, emptyList(), emptyList(), emptyList())
    }
}
