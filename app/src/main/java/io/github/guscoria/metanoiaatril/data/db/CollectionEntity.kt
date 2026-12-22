package io.github.guscoria.metanoiaatril.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Colección de libros (RF-BIB-006). [id] es un UUID, para fusionar copias sin duplicar (docs/03, §3);
 * [key] es el nombre normalizado: impide dos colecciones con el mismo nombre (docs/11, C-4).
 * [coverPath]: imagen de portada elegida por el usuario; null, la de sus libros (docs/11, P-5).
 * [pinned]: fijada en la biblioteca, donde sale como filtro junto a Favoritos (docs/11, «Colecciones en la barra»).
 */
@Entity(tableName = "collections", indices = [Index(value = ["key"], unique = true)])
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val key: String,
    @ColumnInfo(name = "modified_at") val modifiedAt: Long,
    @ColumnInfo(name = "cover_path") val coverPath: String? = null,
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false,
)

/**
 * Un libro dentro de una colección. Se borra sola al borrar la colección. El libro va por su huella y sin clave
 * foránea: la asociación debe conservarse aunque el libro se elimine (RF-BIB-006).
 */
@Entity(
    tableName = "collection_books",
    primaryKeys = ["collection_id", "book_hash"],
    foreignKeys = [
        ForeignKey(entity = CollectionEntity::class, parentColumns = ["id"], childColumns = ["collection_id"], onDelete = ForeignKey.CASCADE),
    ],
)
data class CollectionBookEntity(
    @ColumnInfo(name = "collection_id") val collectionId: String,
    @ColumnInfo(name = "book_hash") val bookHash: String,
)
