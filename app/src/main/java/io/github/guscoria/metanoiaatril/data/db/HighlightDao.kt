package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HighlightDao {
    @Insert
    suspend fun insert(vararg highlights: HighlightEntity)

    @Query("SELECT * FROM highlights WHERE id = :id")
    suspend fun get(id: String): HighlightEntity?

    @Query("UPDATE highlights SET color = :color, modified_at = :modifiedAt WHERE id = :id")
    suspend fun setColor(id: String, color: Int, modifiedAt: Long)

    @Query(
        "UPDATE highlights SET locator_json = :locatorJson, text = :text, page = :page, modified_at = :modifiedAt " +
            "WHERE id = :id",
    )
    suspend fun setRange(id: String, locatorJson: String, text: String, page: Int?, modifiedAt: Long)

    @Query("DELETE FROM highlights WHERE id IN (:ids)")
    suspend fun delete(vararg ids: String)

    @Query("SELECT * FROM highlights")
    fun observeAll(): Flow<List<HighlightEntity>>

    /** En orden de creación: Readium dibuja encima los últimos, y así un resaltado nuevo se ve sobre uno anterior. */
    @Query("SELECT * FROM highlights WHERE book_hash = :bookHash ORDER BY created_at")
    fun observeForBook(bookHash: String): Flow<List<HighlightEntity>>
}
