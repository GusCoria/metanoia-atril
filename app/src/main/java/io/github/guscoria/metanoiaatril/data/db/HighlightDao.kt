package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HighlightDao {
    @Insert
    suspend fun insert(highlight: HighlightEntity)

    /** En orden de creación: Readium dibuja encima los últimos, y así un resaltado nuevo se ve sobre uno anterior. */
    @Query("SELECT * FROM highlights WHERE book_hash = :bookHash ORDER BY created_at")
    fun observeForBook(bookHash: String): Flow<List<HighlightEntity>>
}
