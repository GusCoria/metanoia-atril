package io.github.guscoria.metanoiaatril.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity

/** Leer en la pantalla o escuchar la voz: se cuentan por separado. */
enum class SessionKind { READ, LISTEN }

/**
 * Un rato de lectura, para las estadísticas (docs/09). Apunta al libro por su huella y no por su id: así sobrevive a
 * eliminarlo de la biblioteca y se reconecta si se vuelve a importar.
 */
@Entity(tableName = "reading_sessions", primaryKeys = ["book_hash", "kind", "started_at"])
data class ReadingSessionEntity(
    @ColumnInfo(name = "book_hash") val bookHash: String,
    val kind: SessionKind,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    /** Solo el tiempo que cuenta, sin pausas. */
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    /** Páginas avanzadas, con la numeración del pie del lector (posiciones de Readium). */
    val pages: Int,
)
