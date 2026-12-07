package app.mirudex.data.backup

import app.mirudex.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A list is only useful if it reads in the order it was written, so an import numbers its items
 * from the file rather than leaving them all at zero for the database to shuffle.
 */
class ImportedListOrderTest {

    @Test
    fun `imported items are numbered in file order`() {
        val list = ImportedList(
            name = "MCU Canon (release order)",
            items = listOf(
                ImportedListItem(MediaType.MOVIE, 1726),
                ImportedListItem(MediaType.MOVIE, 1724),
                ImportedListItem(MediaType.TV, 61889),
            ),
        )

        val backup = list.toBackupList(sortIndex = 3)

        assertEquals(3, backup.sortIndex)
        assertEquals(listOf(0, 1, 2), backup.items.map { it.sortIndex })
        assertEquals(listOf(1726, 1724, 61889), backup.items.map { it.tmdbId })
        assertEquals(listOf("movie", "movie", "tv"), backup.items.map { it.mediaType })
    }
}
