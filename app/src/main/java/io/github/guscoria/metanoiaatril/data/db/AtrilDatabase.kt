package io.github.guscoria.metanoiaatril.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BookEntity::class, ReadingSessionEntity::class, FinishedReadingEntity::class, NoteEntity::class, TagEntity::class, NoteTagEntity::class, HighlightEntity::class, BookmarkEntity::class, CollectionEntity::class, CollectionBookEntity::class, FolderFileEntity::class, DeletionEntity::class],
    version = 22,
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
        // 9 → 10: cambia el azul de los resaltados por el "azul vivo" (docs/10, N-20). El esquema no cambia.
        AutoMigration(from = 9, to = 10, spec = BrighterBlue::class),
        // 10 → 11: añade la marca de favorito (docs/11, F-5); los libros existentes quedan sin marcar.
        AutoMigration(from = 10, to = 11),
        // 11 → 12: añade las colecciones (collections, collection_books); las demás tablas no cambian (docs/11, C-6).
        AutoMigration(from = 11, to = 12),
        // 12 → 13: añade la fecha de eliminación de los libros y la asociación suspendida de las notas (docs/11, etapa 5).
        AutoMigration(from = 12, to = 13),
        // 13 → 14: añade los archivos vistos en la carpeta de libros (folder_files; docs/11, etapa 7).
        AutoMigration(from = 13, to = 14),
        // 14 → 15: añade la imagen de portada de las colecciones (cover_path; docs/11, P-5). Las existentes quedan sin ella.
        AutoMigration(from = 14, to = 15),
        // 15 → 16: añade la marca de colección fijada en la biblioteca (pinned); las existentes quedan sin fijar.
        AutoMigration(from = 15, to = 16),
        // 16 → 17: añade las marcas de lo borrado (deletions; docs/12, etapa 2). Las demás tablas no cambian.
        AutoMigration(from = 16, to = 17),
        // 17 → 18: devuelve a su libro las notas creadas en él (RF-NOT-006, 2026-12-24). El esquema no cambia.
        AutoMigration(from = 17, to = 18, spec = NotesBackToTheirBook::class),
        // 18 → 19: las notas que no se recuperaron con su libro siguen pendientes (docs/11, E-5). El esquema no cambia.
        AutoMigration(from = 18, to = 19, spec = UncheckedNotesPending::class),
        // 19 → 20: añade a las notas su última versión guardada (saved_*; RF-NOT-010). Las existentes cuentan como guardadas.
        AutoMigration(from = 19, to = 20),
        // 20 → 21: añade los marcadores (bookmarks; docs/14, etapa 2). Las demás tablas no cambian.
        AutoMigration(from = 20, to = 21),
        // 21 → 22: marca las lecturas terminadas que se quitan de la cuenta (docs/15, ES-10). El esquema no cambia.
        AutoMigration(from = 21, to = 22),
    ],
)
abstract class AtrilDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    abstract fun readingSessionDao(): ReadingSessionDao

    abstract fun noteDao(): NoteDao

    abstract fun tagDao(): TagDao

    abstract fun highlightDao(): HighlightDao

    abstract fun bookmarkDao(): BookmarkDao

    abstract fun collectionDao(): CollectionDao

    abstract fun folderFileDao(): FolderFileDao

    abstract fun backupDao(): BackupDao

    companion object {
        /** La base de datos de la app. [name]: su nombre, o la ruta completa en las pruebas. */
        fun build(context: Context, name: String): AtrilDatabase = Room.databaseBuilder(context, AtrilDatabase::class.java, name)
            .openHelperFactory(CopyBeforeMigrating())
            .addCallback(DeletionMarks)
            .build()
    }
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

/**
 * Una nota creada desde un libro es solo de ese libro y capítulo: las que se cambiaron o se quedaron sin él, vuelven. Si
 * su libro está eliminado, a la espera de permiso (RF-NOT-017, RF-NOT-018); la que ya esperaba, sigue esperando. También
 * pasan por aquí las copias de seguridad anteriores, al abrirlas.
 */
internal class NotesBackToTheirBook : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "UPDATE notes SET link_suspended = CASE WHEN linked_book_hash IS book_hash THEN link_suspended " +
                "ELSE NOT EXISTS (SELECT 1 FROM books WHERE content_hash = notes.book_hash AND deleted_at IS NULL) END, " +
                "linked_book_hash = book_hash, linked_book_title = book_title, linked_book_authors = book_authors, " +
                "linked_chapter = chapter, linked_chapter_href = NULL WHERE book_hash IS NOT NULL",
        )
    }
}

/** En la 0.3.30, las que se desmarcaban en «Recuperar notas» se quedaban sin libro, y ya no había forma de devolvérselo. */
internal class UncheckedNotesPending : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "UPDATE notes SET linked_book_hash = book_hash, linked_book_title = book_title, linked_book_authors = book_authors, " +
                "linked_chapter = chapter, link_suspended = 1 WHERE book_hash IS NOT NULL AND linked_book_hash IS NULL",
        )
    }
}

/** Azul de resaltado hasta la versión 9 de la base de datos (0xFF9CC7EC). */
const val OLD_BLUE: Int = 0xFF9CC7EC.toInt()

/** Los resaltados azules, y las notas que vienen de ellos, pasan al azul nuevo. */
internal class BrighterBlue : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        val blue = 0xFF5E9EE6.toInt()
        db.execSQL("UPDATE highlights SET color = ? WHERE color = ?", arrayOf(blue, OLD_BLUE))
        db.execSQL("UPDATE notes SET highlight_color = ? WHERE highlight_color = ?", arrayOf(blue, OLD_BLUE))
    }
}
