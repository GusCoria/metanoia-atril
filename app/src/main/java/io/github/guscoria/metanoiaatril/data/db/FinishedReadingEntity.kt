package io.github.guscoria.metanoiaatril.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity

/**
 * Cada vez que se termina un libro, relecturas incluidas (docs/09). `books.finished_at` solo dice si está terminado
 * ahora, y "Empezar a leer de nuevo" lo borra. Apunta al libro por su huella, como las sesiones.
 */
@Entity(tableName = "finished_readings", primaryKeys = ["book_hash", "finished_at"])
data class FinishedReadingEntity(
    @ColumnInfo(name = "book_hash") val bookHash: String,
    @ColumnInfo(name = "finished_at") val finishedAt: Long,
)

/** Una lectura terminada con la ficha de su libro, que puede estar eliminado. [number]: 2 en la segunda lectura. */
data class FinishedBook(
    @Embedded val book: BookEntity,
    @ColumnInfo(name = "read_at") val readAt: Long,
    val number: Int,
)
