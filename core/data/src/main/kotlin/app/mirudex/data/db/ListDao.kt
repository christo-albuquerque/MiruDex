package app.mirudex.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import app.mirudex.model.MediaType
import kotlinx.coroutines.flow.Flow

/** Reads and writes custom lists. Every mutation is small; ordering is a renumber, not a shuffle. */
@Dao
interface ListDao {

    @Insert
    suspend fun insertList(entity: ListEntity): Long

    @Update
    suspend fun updateList(entity: ListEntity)

    @Query("SELECT * FROM list ORDER BY sortIndex, id")
    fun observeLists(): Flow<List<ListEntity>>

    @Query("SELECT * FROM list ORDER BY sortIndex, id")
    suspend fun listsOrdered(): List<ListEntity>

    @Query("UPDATE list SET sortIndex = :sortIndex WHERE id = :listId")
    suspend fun setListSort(listId: Long, sortIndex: Int)

    @Query("SELECT * FROM list WHERE id = :listId")
    fun observeList(listId: Long): Flow<ListEntity?>

    @Query("SELECT * FROM list WHERE id = :listId")
    suspend fun list(listId: Long): ListEntity?

    /** Names are unique per phone so a backup merge never has to guess which list is which. */
    @Query("SELECT * FROM list WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun listByName(name: String): ListEntity?

    @Query("SELECT * FROM list WHERE LOWER(name) = LOWER(:name) AND id != :exceptId LIMIT 1")
    suspend fun listByNameExcept(name: String, exceptId: Long): ListEntity?

    @Query("SELECT COALESCE(MAX(sortIndex), -1) + 1 FROM list")
    suspend fun nextListSort(): Int

    @Query("DELETE FROM list WHERE id = :listId")
    suspend fun deleteList(listId: Long)

    @Query("DELETE FROM list_item WHERE listId = :listId")
    suspend fun deleteItemsForList(listId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItem(entity: ListItemEntity): Long

    @Upsert
    suspend fun upsertItem(entity: ListItemEntity)

    @Query(
        "SELECT * FROM list_item WHERE listId = :listId " +
            "AND mediaType = :mediaType AND tmdbId = :tmdbId",
    )
    suspend fun item(listId: Long, mediaType: MediaType, tmdbId: Int): ListItemEntity?

    @Query("SELECT COALESCE(MAX(sortIndex), -1) + 1 FROM list_item WHERE listId = :listId")
    suspend fun nextItemSort(listId: Long): Int

    @Query("SELECT * FROM list_item WHERE listId = :listId ORDER BY sortIndex, addedAt")
    suspend fun items(listId: Long): List<ListItemEntity>

    @Query(
        "UPDATE list_item SET sortIndex = :sortIndex WHERE listId = :listId " +
            "AND mediaType = :mediaType AND tmdbId = :tmdbId",
    )
    suspend fun setItemSort(listId: Long, mediaType: MediaType, tmdbId: Int, sortIndex: Int)

    @Query(
        "DELETE FROM list_item WHERE listId = :listId " +
            "AND mediaType = :mediaType AND tmdbId = :tmdbId",
    )
    suspend fun deleteItem(listId: Long, mediaType: MediaType, tmdbId: Int)

    @Query("SELECT * FROM list_item WHERE listId = :listId ORDER BY sortIndex")
    fun observeItems(listId: Long): Flow<List<ListItemEntity>>

    @Query("SELECT listId FROM list_item WHERE mediaType = :mediaType AND tmdbId = :tmdbId")
    fun observeListsContaining(mediaType: MediaType, tmdbId: Int): Flow<List<Long>>

    @Query(
        "SELECT i.listId, i.mediaType, i.tmdbId, i.addedAt, i.sortIndex, " +
            "t.title AS title, t.year AS year, t.posterPath AS posterPath " +
            "FROM list_item i LEFT JOIN title t " +
            "ON t.mediaType = i.mediaType AND t.tmdbId = i.tmdbId " +
            "ORDER BY i.listId, i.sortIndex, i.addedAt",
    )
    fun observeAllItems(): Flow<List<ListItemRow>>

    @Query(
        "SELECT i.listId, i.mediaType, i.tmdbId, i.addedAt, i.sortIndex, " +
            "t.title AS title, t.year AS year, t.posterPath AS posterPath " +
            "FROM list_item i LEFT JOIN title t " +
            "ON t.mediaType = i.mediaType AND t.tmdbId = i.tmdbId " +
            "WHERE i.listId = :listId ORDER BY i.sortIndex, i.addedAt",
    )
    fun observeItemsWithTitles(listId: Long): Flow<List<ListItemRow>>
}

/** A list item joined with whatever catalogue metadata is on the phone. */
data class ListItemRow(
    val listId: Long,
    val mediaType: MediaType,
    val tmdbId: Int,
    val addedAt: Long,
    val sortIndex: Int,
    val title: String?,
    val year: Int?,
    val posterPath: String?,
)
