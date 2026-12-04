package app.mirudex.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import app.mirudex.model.MediaType
import kotlinx.coroutines.flow.Flow

/** Lists exist in the schema now so no migration is needed when the UI lands. */
@Dao
interface ListDao {

    @Insert
    suspend fun insertList(entity: ListEntity): Long

    @Query("SELECT * FROM list ORDER BY sortIndex, id")
    fun observeLists(): Flow<List<ListEntity>>

    @Upsert
    suspend fun upsertItem(entity: ListItemEntity)

    @Query(
        "DELETE FROM list_item WHERE listId = :listId " +
            "AND mediaType = :mediaType AND tmdbId = :tmdbId",
    )
    suspend fun deleteItem(listId: Long, mediaType: MediaType, tmdbId: Int)

    @Query("SELECT * FROM list_item WHERE listId = :listId ORDER BY sortIndex")
    fun observeItems(listId: Long): Flow<List<ListItemEntity>>
}
