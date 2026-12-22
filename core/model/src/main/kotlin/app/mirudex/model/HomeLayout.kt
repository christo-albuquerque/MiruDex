package app.mirudex.model

/**
 * One rail on Home that the user can move, hide, or fold away. The hero and the empty-library
 * prompt are fixed; everything below them is a section.
 */
enum class HomeSection(
    val id: String,
    val label: String,
    /** Default neighbour a section added later should slot in behind when it is missing. */
    val after: HomeSection? = null,
) {
    CONTINUE_WATCHING("continue", "Continue Watching"),
    PICK_IT_BACK_UP("resume", "Pick it back up", after = CONTINUE_WATCHING),
    UP_NEXT("upnext", "Up Next"),
    WATCHLIST("watchlist", "My Watchlist"),
    LISTS("lists", "My Lists"),
    AIRING_THIS_WEEK("airing", "Airing This Week"),
    RECENTLY_WATCHED("recent", "Recently Watched"),
    TRENDING("trending", "Trending Now"),
    POPULAR("popular", "Popular This Week"),
    SUMMARY("summary", "Library Summary"),
    ;

    companion object {
        fun fromId(id: String?): HomeSection? = entries.firstOrNull { it.id == id }

        /**
         * Parses a stored order. Unknown and repeated ids are dropped. A section added in a later
         * build is appended, except one with an [after] anchor: that slots in right behind its
         * neighbour so a new rail lands where it was designed to sit for existing users too.
         */
        fun orderFrom(raw: String?): List<HomeSection> {
            val parsed = raw.orEmpty()
                .split(',')
                .mapNotNull(::fromId)
                .distinct()
            val result = parsed.toMutableList()
            entries.forEach { section ->
                if (section in result) return@forEach
                val anchor = section.after?.takeIf { it in parsed }
                if (anchor != null) {
                    result.add(result.indexOf(anchor) + 1, section)
                } else {
                    result.add(section)
                }
            }
            return result
        }

        fun setFrom(raw: String?): Set<HomeSection> =
            raw.orEmpty().split(',').mapNotNull(::fromId).toSet()
    }
}

fun encodeHomeSections(sections: Collection<HomeSection>): String =
    sections.joinToString(",") { it.id }

/** The saved shape of Home: order, what is hidden, and which titles are folded away. */
data class HomeLayout(
    val order: List<HomeSection> = HomeSection.entries,
    val hidden: Set<HomeSection> = emptySet(),
    val collapsed: Set<HomeSection> = emptySet(),
) {
    fun visible(): List<HomeSection> = order.filterNot { it in hidden }

    fun isHidden(section: HomeSection): Boolean = section in hidden

    fun isCollapsed(section: HomeSection): Boolean = section in collapsed
}
