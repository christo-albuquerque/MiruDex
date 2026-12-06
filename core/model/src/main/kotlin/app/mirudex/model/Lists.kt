package app.mirudex.model

/**
 * One title inside a custom list. [title], [year] and [posterPath] come from the cached catalogue,
 * so a list renders offline; an import can leave them null until TMDB fills them in.
 */
data class ListEntry(
    val listId: Long,
    val mediaType: MediaType,
    val tmdbId: Int,
    val title: String?,
    val year: Int?,
    val posterPath: String?,
    val addedAt: Long,
    val sortIndex: Int,
) {
    val key: MediaKey get() = MediaKey(mediaType, tmdbId)

    val displayTitle: String
        get() = title?.takeIf { it.isNotBlank() } ?: "TMDB #$tmdbId"
}

/** A list as the grid and the Home rail need it: a cover, a name and a count. */
data class CustomList(
    val id: Long,
    val name: String,
    /** ARGB, stored as a positive Long so the backup file stays plain JSON. */
    val color: Long,
    val itemCount: Int,
    /** Up to [ListRules.PREVIEW_LIMIT] poster paths, in list order. */
    val posterPaths: List<String>,
    val createdAt: Long,
    val sortIndex: Int,
)

data class CustomListDetail(
    val list: CustomList,
    val items: List<ListEntry>,
)

/** Pure list rules, kept out of Room so they can be tested without a database. */
object ListRules {

    const val PREVIEW_LIMIT = 4

    /** The first few posters become the cover; missing artwork is skipped, never blanked. */
    fun previewPaths(items: List<ListEntry>, limit: Int = PREVIEW_LIMIT): List<String> =
        items.asSequence()
            .mapNotNull { it.posterPath?.takeIf(String::isNotBlank) }
            .take(limit)
            .toList()

    /**
     * Moves one entry by [delta] places (-1 up, +1 down) and returns the new order. An unknown key
     * or an edge move returns the same list unchanged.
     */
    fun move(items: List<ListEntry>, key: MediaKey, delta: Int): List<ListEntry> {
        if (delta == 0) return items
        val index = items.indexOfFirst { it.mediaType == key.mediaType && it.tmdbId == key.tmdbId }
        if (index < 0) return items
        val target = index + delta
        if (target !in items.indices) return items
        val result = items.toMutableList()
        result.add(target, result.removeAt(index))
        return result
    }
}
