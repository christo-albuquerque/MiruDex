package app.mirudex.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {

    @Test
    fun missingOrderFallsBackToEverySection() {
        assertEquals(HomeSection.entries, HomeSection.orderFrom(null))
        assertEquals(HomeSection.entries, HomeSection.orderFrom(""))
    }

    @Test
    fun storedOrderKeepsUnknownAndRepeatedIdsOut() {
        val order = HomeSection.orderFrom("popular,bogus,popular,continue")
        assertEquals(
            listOf(HomeSection.POPULAR, HomeSection.CONTINUE_WATCHING),
            order.take(2),
        )
        assertEquals(HomeSection.entries.size, order.size)
        assertEquals(HomeSection.entries.toSet(), order.toSet())
    }

    @Test
    fun newSectionsAreAppendedWhenTheyAreNotInTheStoredOrder() {
        val old = listOf(HomeSection.CONTINUE_WATCHING, HomeSection.WATCHLIST)
        val order = HomeSection.orderFrom(encodeHomeSections(old))
        assertEquals(
            listOf(
                HomeSection.CONTINUE_WATCHING,
                HomeSection.PICK_IT_BACK_UP,
                HomeSection.WATCHLIST,
            ),
            order.take(3),
        )
        assertEquals(HomeSection.entries.size, order.size)
        assertTrue(order.containsAll(HomeSection.entries))
    }

    @Test
    fun setFromDropsBlanksAndUnknownIds() {
        assertEquals(
            setOf(HomeSection.LISTS, HomeSection.TRENDING),
            HomeSection.setFrom("lists,,trending,nope"),
        )
        assertEquals(emptySet<HomeSection>(), HomeSection.setFrom(null))
    }

    @Test
    fun visibleHonoursOrderAndHiddenSet() {
        val layout = HomeLayout(
            order = listOf(
                HomeSection.TRENDING,
                HomeSection.LISTS,
                HomeSection.WATCHLIST,
                HomeSection.POPULAR,
            ),
            hidden = setOf(HomeSection.LISTS),
        )
        assertEquals(
            listOf(HomeSection.TRENDING, HomeSection.WATCHLIST, HomeSection.POPULAR),
            layout.visible(),
        )
        assertTrue(layout.isHidden(HomeSection.LISTS))
        assertFalse(layout.isHidden(HomeSection.TRENDING))
    }

    @Test
    fun collapsedIsIndependentOfVisibility() {
        val layout = HomeLayout(collapsed = setOf(HomeSection.AIRING_THIS_WEEK))
        assertTrue(layout.isCollapsed(HomeSection.AIRING_THIS_WEEK))
        assertFalse(layout.isHidden(HomeSection.AIRING_THIS_WEEK))
    }
}
