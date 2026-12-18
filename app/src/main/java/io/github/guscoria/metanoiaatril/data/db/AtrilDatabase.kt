package io.github.guscoria.metanoiaatril.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BookEntity::class, ReadingSessionEntity::class, FinishedReadingEntity::class, NoteEntity::class, TagEntity::class, NoteTagEntity::class, HighlightEntity::class],
    version = 9,
    exportSchema = true,
    // 1 → 2: añade la última posición de la lectura en voz alta (tts_locator_json).
    // 2 → 3: añade la fecha en que se terminó el libro (finished_at).
    // 3 → 4: añade las sesiones de lectura (reading_sessions).
    // 4 → 5: añade el historial de libros terminados (finished_readings), con los que ya lo estaban.
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5, spec = CopyFinishedBooks::class),
        // 5 → 6: añade las notas (notes).
        AutoMigration(from = 5, to = 6),
        // 6 → 7: separa la asociación actual de las notas de su ubicación original (RF-NOT-006).
        AutoMigration(from = 6, to = 7, spec = CopyNoteLinks::class),
        // 7 → 8: añade las etiquetas de notas (tags, note_tags).
        AutoMigration(from = 7, to = 8),
        // 8 → 9: añade los resaltados (highlights) y, en las notas, el resaltado del que vienen (RF-NOT-005).
        AutoMigration(from = 8, to = 9),
    ],
)
abstract class AtrilDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    abstract fun readingSessionDao(): ReadingSessionDao

    abstract fun noteDao(): NoteDao

    abstract fun tagDao(): TagDao

    abstract fun highlightDao(): HighlightDao
}

internal class CopyFinishedBooks : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "INSERT INTO finished_readings (book_hash, finished_at) SELECT content_hash, finished_at FROM books WHERE finished_at IS NOT NULL",
        )
    }
}

/** Las notas que ya existían siguen asociadas al libro y capítulo donde se crearon. */
internal class CopyNoteLinks : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "UPDATE notes SET linked_book_hash = book_hash, linked_book_title = book_title, " +
                "linked_book_authors = book_authors, linked_chapter = chapter",
        )
    }
}
