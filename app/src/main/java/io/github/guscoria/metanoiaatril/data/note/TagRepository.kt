package io.github.guscoria.metanoiaatril.data.note

import io.github.guscoria.metanoiaatril.data.db.NoteTag
import io.github.guscoria.metanoiaatril.data.db.NoteTagEntity
import io.github.guscoria.metanoiaatril.data.db.TagDao
import io.github.guscoria.metanoiaatril.data.db.TagEntity
import io.github.guscoria.metanoiaatril.data.db.TagWithCount
import java.text.Collator
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Etiqueta borrada, con lo necesario para deshacerlo (RF-NOT-013). */
class DeletedTag internal constructor(val name: String, internal val tag: TagEntity, internal val noteIds: List<String>)

@Singleton
class TagRepository @Inject constructor(private val dao: TagDao) {

    /** En orden alfabético (RF-NOT-013), con las reglas del idioma: «Álgebra» va con la A. */
    fun observeTags(): Flow<List<TagWithCount>> = dao.observeAll().map { tags -> tags.sortedWith(compareBy(collator) { it.name }) }

    /** Etiquetas de cada nota, en orden alfabético. */
    fun observeNoteTags(): Flow<Map<String, List<NoteTag>>> =
        dao.observeNoteTags().map { links -> links.sortedWith(compareBy(collator) { it.name }).groupBy { it.noteId } }

    /** Pone en la nota la etiqueta [name], creándola si no existe; si queda vacía al normalizar no hace nada. */
    suspend fun addNew(noteId: String, name: String) {
        obtain(name)?.let { add(noteId, it) }
    }

    /** Busca o crea la etiqueta [name] sin ponerla en ninguna nota; null si queda vacía al normalizar. */
    suspend fun obtain(name: String): Long? {
        val normalized = normalizeTag(name).take(TAG_MAX_CHARS).trimEnd().ifEmpty { return null }
        return dao.obtain(normalized, tagKey(normalized))
    }

    /** Agregar o Reemplazar en varias notas (RF-NOT-020). */
    suspend fun tagNotes(noteIds: List<String>, tagIds: List<Long>, replace: Boolean) = dao.tagNotes(noteIds, tagIds, replace)

    suspend fun untagNotes(noteIds: List<String>, tagIds: List<Long>) = dao.removeFromNotes(noteIds, tagIds)

    suspend fun add(noteId: String, tagId: Long) = dao.addToNote(NoteTagEntity(noteId, tagId))

    suspend fun remove(noteId: String, tagId: Long) = dao.removeFromNote(noteId, tagId)

    suspend fun delete(tagId: Long): DeletedTag? {
        val tag = dao.get(tagId) ?: return null
        val noteIds = dao.noteIds(tagId)
        dao.delete(tagId)
        return DeletedTag(tag.name, tag, noteIds)
    }

    suspend fun undoDelete(deleted: DeletedTag) = dao.restore(deleted.tag, deleted.noteIds)

    private val collator: Collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
}
