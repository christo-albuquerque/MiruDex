package app.mirudex.model

/**
 * One rail on Home that the user can move, hide, or fold away. The hero and the empty-library
 * prompt are fixed; everything below them is a section.
 */
enum class HomeSection(val id: String, val label: String) {
    CONTINUE_WATCHING("continue", "Continue Watching"),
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
         * Parses a stored order. Unknown and repeated ids are dropped, and sections added in a
         * later build are appended in their default place instead of vanishing.
         */
        fun orderFrom(raw: String?): List<HomeSection> {
            val parsed = raw.orEmpty()
                .split(',')
                .mapNotNull(::fromId)
                .distinct()
            return parsed + entries.filterNot { it in parsed }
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
