package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/**
 * Las filas de todas las tablas que lleva una copia de seguridad (docs/12): todas menos `folder_files`, que solo vale en
 * este teléfono. **Una tabla nueva hay que añadirla aquí y en [BackupDao]**; una prueba lo comprueba.
 */
data class Snapshot(
    val books: List<BookEntity> = emptyList(),
    val sessions: List<ReadingSessionEntity> = emptyList(),
    val finished: List<FinishedReadingEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val noteTags: List<NoteTagEntity> = emptyList(),
    val highlights: List<HighlightEntity> = emptyList(),
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val collections: List<CollectionEntity> = emptyList(),
    val collectionBooks: List<CollectionBookEntity> = emptyList(),
    val deletions: List<DeletionEntity> = emptyList(),
) {
    /** No hay nada que se pueda ver en Atril. */
    val isEmpty: Boolean
        get() = books.none { it.deletedAt == null } && notes.isEmpty() && highlights.isEmpty() && bookmarks.isEmpty() && collections.isEmpty()
}

/** Lee y escribe tablas enteras, para restaurar una copia. */
@Dao
interface BackupDao {
    @Transaction
    suspend fun read() = Snapshot(
        books(), sessions(), finished(), tags(), notes(), noteTags(), highlights(), bookmarks(), collections(), collectionBooks(), deletions(),
    )

    /** Añade las filas, o cambia las que ya existan con la misma clave. */
    @Transaction
    suspend fun write(rows: Snapshot) {
        saveBooks(rows.books)
        saveSessions(rows.sessions)
        saveFinished(rows.finished)
        // Antes las notas, las etiquetas y las colecciones: las asociaciones dependen de ellas.
        saveTags(rows.tags)
        saveNotes(rows.notes)
        saveNoteTags(rows.noteTags)
        saveHighlights(rows.highlights)
        saveBookmarks(rows.bookmarks)
        saveCollections(rows.collections)
        saveCollectionBooks(rows.collectionBooks)
        saveDeletions(rows.deletions)
    }

    /** Deja las tablas exactamente con [rows]. */
    @Transaction
    suspend fun replaceWith(rows: Snapshot) {
        clearBooks()
        clearSessions()
        clearFinished()
        clearNotes()
        clearTags()
        clearHighlights()
        clearBookmarks()
        clearCollections()
        // Las últimas: borrar lo anterior ha dejado marcas.
        clearDeletions()
        write(rows)
    }

    @Query("SELECT * FROM books") suspend fun books(): List<BookEntity>

    @Query("SELECT * FROM reading_sessions") suspend fun sessions(): List<ReadingSessionEntity>

    @Query("SELECT * FROM finished_readings") suspend fun finished(): List<FinishedReadingEntity>

    @Query("SELECT * FROM tags") suspend fun tags(): List<TagEntity>

    @Query("SELECT * FROM notes") suspend fun notes(): List<NoteEntity>

    @Query("SELECT * FROM note_tags") suspend fun noteTags(): List<NoteTagEntity>

    @Query("SELECT * FROM highlights") suspend fun highlights(): List<HighlightEntity>

    @Query("SELECT * FROM bookmarks") suspend fun bookmarks(): List<BookmarkEntity>

    @Query("SELECT * FROM collections") suspend fun collections(): List<CollectionEntity>

    @Query("SELECT * FROM collection_books") suspend fun collectionBooks(): List<CollectionBookEntity>

    @Query("SELECT * FROM deletions") suspend fun deletions(): List<DeletionEntity>

    @Upsert suspend fun saveBooks(rows: List<BookEntity>)

    @Upsert suspend fun saveSessions(rows: List<ReadingSessionEntity>)

    @Upsert suspend fun saveFinished(rows: List<FinishedReadingEntity>)

    @Upsert suspend fun saveTags(rows: List<TagEntity>)

    @Upsert suspend fun saveNotes(rows: List<NoteEntity>)

    @Upsert suspend fun saveNoteTags(rows: List<NoteTagEntity>)

    @Upsert suspend fun saveHighlights(rows: List<HighlightEntity>)

    @Upsert suspend fun saveBookmarks(rows: List<BookmarkEntity>)

    @Upsert suspend fun saveCollections(rows: List<CollectionEntity>)

    @Upsert suspend fun saveCollectionBooks(rows: List<CollectionBookEntity>)

    @Upsert suspend fun saveDeletions(rows: List<DeletionEntity>)

    @Query("DELETE FROM books") suspend fun clearBooks()

    @Query("DELETE FROM reading_sessions") suspend fun clearSessions()

    @Query("DELETE FROM finished_readings") suspend fun clearFinished()

    /** Con sus asociaciones a etiquetas. */
    @Query("DELETE FROM notes") suspend fun clearNotes()

    @Query("DELETE FROM tags") suspend fun clearTags()

    @Query("DELETE FROM highlights") suspend fun clearHighlights()

    @Query("DELETE FROM bookmarks") suspend fun clearBookmarks()

    /** Con sus asociaciones a libros. */
    @Query("DELETE FROM collections") suspend fun clearCollections()

    @Query("DELETE FROM deletions") suspend fun clearDeletions()
}
