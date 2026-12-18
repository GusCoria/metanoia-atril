package io.github.guscoria.metanoiaatril.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Etiqueta de notas (RF-NOT-013). [key] es el nombre normalizado: impide duplicados (RF-NOT-014). */
@Entity(tableName = "tags", indices = [Index(value = ["key"], unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val key: String,
)

/** Una etiqueta puesta en una nota. Se borra sola al borrar la nota o la etiqueta. */
@Entity(
    tableName = "note_tags",
    primaryKeys = ["note_id", "tag_id"],
    foreignKeys = [
        ForeignKey(entity = NoteEntity::class, parentColumns = ["id"], childColumns = ["note_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TagEntity::class, parentColumns = ["id"], childColumns = ["tag_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("tag_id")],
)
data class NoteTagEntity(
    @ColumnInfo(name = "note_id") val noteId: String,
    @ColumnInfo(name = "tag_id") val tagId: Long,
)

/** Etiqueta con cuántas notas fuera de la papelera la llevan. */
data class TagWithCount(val id: Long, val name: String, val notes: Int)

/** Etiqueta de una nota, para las fichas. */
data class NoteTag(
    @ColumnInfo(name = "note_id") val noteId: String,
    @ColumnInfo(name = "tag_id") val tagId: Long,
    val name: String,
)
