package io.github.guscoria.metanoiaatril.data.db

import android.database.sqlite.SQLiteFullException
import android.util.Log
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.Duration

/** Lo que deja marca al borrarse. Los libros no: su ficha se conserva, con la fecha en `books.deleted_at`. */
enum class DeletedKind { NOTE, HIGHLIGHT, BOOKMARK, TAG, COLLECTION, COLLECTION_BOOK, FINISHED }

/**
 * Marca de algo borrado del todo (docs/12, C-1): al restaurar una copia que aún lo tenga, no vuelve por sí solo.
 * Si lo borrado existe otra vez (se deshizo, o se creó de nuevo con la misma clave), la marca no cuenta.
 * [item]: el id; en las etiquetas, su clave; en un libro quitado de una colección, el id de esta y la huella del libro,
 * separados por un espacio; en una lectura terminada, la huella y la fecha, igual.
 */
@Entity(tableName = "deletions", primaryKeys = ["kind", "item"])
data class DeletionEntity(
    val kind: DeletedKind,
    val item: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long,
)

/** Cuánto vale una marca, y cuánto se guarda la copia previa a una migración ([CopyBeforeMigrating]). */
internal val KEPT_MS = Duration.ofDays(30).toMillis()

/**
 * Las marcas las pone la propia base de datos, con un disparador por tabla: así ningún borrado puede olvidarlas. Room no
 * los conoce, y una migración que rehaga una tabla se los lleva: por eso se comprueban cada vez que se abre.
 */
internal object DeletionMarks : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        db.markDeleted("notes", DeletedKind.NOTE, "OLD.id")
        db.markDeleted("highlights", DeletedKind.HIGHLIGHT, "OLD.id")
        db.markDeleted("bookmarks", DeletedKind.BOOKMARK, "OLD.id")
        db.markDeleted("tags", DeletedKind.TAG, "OLD.`key`")
        db.markDeleted("collections", DeletedKind.COLLECTION, "OLD.id")
        // Si se borra la colección entera basta con su marca: para entonces ya no existe.
        db.markDeleted(
            "collection_books", DeletedKind.COLLECTION_BOOK, "OLD.collection_id || ' ' || OLD.book_hash",
            condition = "WHEN EXISTS (SELECT 1 FROM collections WHERE id = OLD.collection_id)",
        )
        db.markDeleted("finished_readings", DeletedKind.FINISHED, "OLD.book_hash || ' ' || OLD.finished_at")
        try {
            db.execSQL("DELETE FROM deletions WHERE deleted_at < ?", arrayOf<Any>(System.currentTimeMillis() - KEPT_MS))
        } catch (e: SQLiteFullException) {
            // Esta limpieza puede esperar; no debe impedir que Atril se abra.
            Log.w("DeletionMarks", "Sin espacio para quitar las marcas caducadas", e)
        }
    }

    private fun SupportSQLiteDatabase.markDeleted(table: String, kind: DeletedKind, item: String, condition: String = "") = execSQL(
        "CREATE TRIGGER IF NOT EXISTS mark_deleted_$table AFTER DELETE ON $table $condition BEGIN " +
            "INSERT OR REPLACE INTO deletions (kind, item, deleted_at) " +
            "VALUES ('$kind', $item, CAST(strftime('%s', 'now') AS INTEGER) * 1000); END",
    )
}
