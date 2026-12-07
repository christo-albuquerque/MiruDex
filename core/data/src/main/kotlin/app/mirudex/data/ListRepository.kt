package app.mirudex.data

import androidx.room.withTransaction
import app.mirudex.data.db.ListEntity
import app.mirudex.data.db.ListItemEntity
import app.mirudex.data.db.ListItemRow
import app.mirudex.data.db.MiruDatabase
import app.mirudex.model.CustomList
import app.mirudex.model.CustomListDetail
import app.mirudex.model.ListEntry
import app.mirudex.model.ListRules
import app.mirudex.model.MediaKey
import app.mirudex.model.MediaType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Custom lists are user data, not cache: they never expire and they are exported with the library.
 * Titles are joined from the catalogue so a list renders offline; a title that is only in a list is
 * kept out of eviction by the catalogue queries.
 */
class ListRepository internal constructor(
    private val db: MiruDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) {

    private val dao = db.listDao()

    fun observeLists(): Flow<List<CustomList>> =
        combine(dao.observeLists(), dao.observeAllItems()) { lists, items ->
            val byList = items.groupBy { it.listId }
            lists.map { it.toModel(byList[it.id].orEmpty()) }
        }

    fun observeList(listId: Long): Flow<CustomListDetail?> =
        combine(dao.observeList(listId), dao.observeItemsWithTitles(listId)) { list, items ->
            list?.let { CustomListDetail(it.toModel(items), items.map(ListItemRow::toModel)) }
        }

    fun observeMembership(mediaType: MediaType, tmdbId: Int): Flow<Set<Long>> =
        dao.observeListsContaining(mediaType, tmdbId).map { it.toSet() }

    /** Returns the new id, or null when the name is blank or already taken. */
    suspend fun create(name: String, color: Long): Long? = db.withTransaction {
        val clean = cleanName(name) ?: return@withTransaction null
        if (dao.listByName(clean) != null) return@withTransaction null
        dao.insertList(
            ListEntity(
                name = clean,
                color = color,
                sortIndex = dao.nextListSort(),
                createdAt = now(),
            ),
        )
    }

    /** Returns false when the new name is blank, taken by another list, or the list is gone. */
    suspend fun rename(listId: Long, name: String): Boolean = db.withTransaction {
        val clean = cleanName(name) ?: return@withTransaction false
        val list = dao.list(listId) ?: return@withTransaction false
        if (dao.listByNameExcept(clean, listId) != null) return@withTransaction false
        dao.updateList(list.copy(name = clean))
        true
    }

    suspend fun recolor(listId: Long, color: Long) {
        val list = dao.list(listId) ?: return
        dao.updateList(list.copy(color = color))
    }

    suspend fun delete(listId: Long) {
        db.withTransaction {
            dao.deleteItemsForList(listId)
            dao.deleteList(listId)
        }
    }

    /** Adds a title once; adding the same title twice keeps its original position. */
    suspend fun add(listId: Long, mediaType: MediaType, tmdbId: Int): Boolean = db.withTransaction {
        if (dao.list(listId) == null) return@withTransaction false
        if (dao.item(listId, mediaType, tmdbId) != null) return@withTransaction false
        dao.insertItem(
            ListItemEntity(
                listId = listId,
                mediaType = mediaType,
                tmdbId = tmdbId,
                addedAt = now(),
                sortIndex = dao.nextItemSort(listId),
            ),
        ) != -1L
    }

    suspend fun remove(listId: Long, mediaType: MediaType, tmdbId: Int) {
        dao.deleteItem(listId, mediaType, tmdbId)
    }

    /** Returns true when the title ended up in the list. */
    suspend fun toggle(listId: Long, mediaType: MediaType, tmdbId: Int): Boolean =
        db.withTransaction {
            if (dao.item(listId, mediaType, tmdbId) != null) {
                dao.deleteItem(listId, mediaType, tmdbId)
                false
            } else if (dao.list(listId) == null) {
                false
            } else {
                dao.insertItem(
                    ListItemEntity(
                        listId = listId,
                        mediaType = mediaType,
                        tmdbId = tmdbId,
                        addedAt = now(),
                        sortIndex = dao.nextItemSort(listId),
                    ),
                ) != -1L
            }
        }

    suspend fun createAndAdd(
        name: String,
        color: Long,
        mediaType: MediaType,
        tmdbId: Int,
    ): Long? = db.withTransaction {
        val clean = cleanName(name) ?: return@withTransaction null
        if (dao.listByName(clean) != null) return@withTransaction null
        val id = dao.insertList(
            ListEntity(
                name = clean,
                color = color,
                sortIndex = dao.nextListSort(),
                createdAt = now(),
            ),
        )
        dao.insertItem(
            ListItemEntity(
                listId = id,
                mediaType = mediaType,
                tmdbId = tmdbId,
                addedAt = now(),
                sortIndex = 0,
            ),
        )
        id
    }

    /** Saves a whole dragged order in one transaction; unknown ids are ignored. */
    suspend fun reorderLists(orderedIds: List<Long>): Boolean = db.withTransaction {
        val existing = dao.listsOrdered().map { it.id }
        val final = ListRules.applyOrder(existing, orderedIds)
        if (final == existing) return@withTransaction false
        final.forEachIndexed { index, id -> dao.setListSort(id, index) }
        true
    }

    /** Saves a dragged order of one list's titles; unknown keys are ignored. */
    suspend fun reorderItems(listId: Long, ordered: List<MediaKey>): Boolean = db.withTransaction {
        val existing = dao.items(listId).map { MediaKey(it.mediaType, it.tmdbId) }
        val final = ListRules.applyOrder(existing, ordered)
        if (final == existing) return@withTransaction false
        final.forEachIndexed { index, key -> dao.setItemSort(listId, key.mediaType, key.tmdbId, index) }
        true
    }

    private fun cleanName(name: String): String? =
        name.trim().replace(Regex("\\s+"), " ").take(80).takeIf { it.isNotEmpty() }

    private fun ListEntity.toModel(items: List<ListItemRow>): CustomList {
        val entries = items.map(ListItemRow::toModel)
        return CustomList(
            id = id,
            name = name,
            color = color,
            itemCount = entries.size,
            posterPaths = ListRules.previewPaths(entries),
            createdAt = createdAt,
            sortIndex = sortIndex,
        )
    }
}

private fun ListItemRow.toModel(): ListEntry = ListEntry(
    listId = listId,
    mediaType = mediaType,
    tmdbId = tmdbId,
    title = title,
    year = year,
    posterPath = posterPath,
    addedAt = addedAt,
    sortIndex = sortIndex,
)
