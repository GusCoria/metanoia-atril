package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Insert
    suspend fun insert(bookmarks: List<BookmarkEntity>)

    @Query("UPDATE bookmarks SET title = :title, description = :description, modified_at = :modifiedAt WHERE id = :id")
    suspend fun edit(id: String, title: String, description: String, modifiedAt: Long)

    @Query("DELETE FROM bookmarks WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("SELECT * FROM bookmarks WHERE id = :id")
    suspend fun get(id: String): BookmarkEntity?

    @Query("SELECT * FROM bookmarks")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE book_hash = :bookHash")
    fun observeForBook(bookHash: String): Flow<List<BookmarkEntity>>
}
