package app.mirudex.ui.lists

/** Shared wording so the grid, the list page and the add sheet never disagree. */
fun titleCountLabel(count: Int): String = "$count ${if (count == 1) "title" else "titles"}"

fun listMembershipLabel(count: Int): String = when (count) {
    0 -> "Add to list"
    1 -> "In 1 list"
    else -> "In $count lists"
}
