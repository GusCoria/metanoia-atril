package io.github.guscoria.metanoiaatril.data.backup

import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import io.github.guscoria.metanoiaatril.data.db.CollectionBookEntity
import io.github.guscoria.metanoiaatril.data.db.CollectionEntity
import io.github.guscoria.metanoiaatril.data.db.DeletedKind
import io.github.guscoria.metanoiaatril.data.db.HighlightEntity
import io.github.guscoria.metanoiaatril.data.db.KEPT_MS
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.db.NoteTagEntity
import io.github.guscoria.metanoiaatril.data.db.ReadingSessionEntity
import io.github.guscoria.metanoiaatril.data.db.Snapshot
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings

/** Una nota, un resaltado o un marcador que no es igual aquí y en la copia: elige el usuario (RF-BCK-009). */
sealed interface Conflict {
    val id: String

    /** La versión de la copia es la más reciente. */
    val copyIsNewer: Boolean

    data class Note(val here: NoteEntity, val hereTags: List<String>, val copy: NoteEntity, val copyTags: List<String>) : Conflict {
        override val id get() = here.id
        override val copyIsNewer get() = copy.modifiedAt > here.modifiedAt
    }

    data class Highlight(val here: HighlightEntity, val copy: HighlightEntity, val bookTitle: String?) : Conflict {
        override val id get() = here.id
        override val copyIsNewer get() = copy.modifiedAt > here.modifiedAt
    }

    data class Bookmark(val here: BookmarkEntity, val copy: BookmarkEntity, val bookTitle: String?) : Conflict {
        override val id get() = here.id
        override val copyIsNewer get() = copy.modifiedAt > here.modifiedAt
    }
}

/** Lo que está en la copia y aquí se borró hace menos de 30 días (docs/12, C-1). */
data class DeletedHere(
    val books: Int,
    val notes: Int,
    val highlights: Int,
    val bookmarks: Int,
    val tags: Int,
    val collections: Int,
    /** Libros quitados de una colección que sigue existiendo. */
    val collectionBooks: Int,
) {
    val any get() = books + notes + highlights + bookmarks + tags + collections + collectionBooks > 0
}

/** Las filas que hay que añadir o cambiar. [retagged]: notas cuyas etiquetas se sustituyen por las de [rows]. */
class Merged(val rows: Snapshot, val retagged: List<String>)

/**
 * Combina los datos de una copia con los de este teléfono (docs/12, «Cómo se combina»). Solo calcula: quien llama escribe.
 * [recover]: vuelve también lo que se borró aquí hace menos de 30 días.
 */
class BackupMerge(private val here: Snapshot, private val copy: Snapshot, private val recover: Boolean, now: Long) {
    private val since = now - KEPT_MS

    /** Una marca solo cuenta si lo borrado no existe: siempre se mira después de buscarlo. */
    private val marks = here.deletions.filter { it.deletedAt >= since }.map { it.kind to it.item }.toSet()

    private val booksHere = here.books.associateBy { it.contentHash }
    private val books = copy.books.mapNotNull { theirs ->
        val ours = booksHere[theirs.contentHash]
        val merged = ours?.mergedWith(theirs) ?: theirs.copy(id = 0, progression = theirs.progression.coerceIn(0.0, 1.0)).withoutFile()
        merged.takeIf { it != ours }
    }
    private val deletedBooks = copy.books.filter { it.deletedAt == null && (booksHere[it.contentHash]?.deletedAt ?: 0) >= since }

    private val booksAfter = (booksHere + books.associateBy { it.contentHash }).values.partition { it.deletedAt == null }

    /** Las huellas de los que habrá en la biblioteca. */
    val activeBooks: Set<String> = booksAfter.first.map { it.contentHash }.toSet()

    /** Libros que seguirán eliminados: las notas que lleguen no pueden quedar asociadas a ellos (RF-NOT-017). */
    private val booksStillDeleted = booksAfter.second.map { it.contentHash }.toSet()

    private val tagIdsHere = here.tags.associate { it.key to it.id }
    private val deletedTags = copy.tags.filter { it.key !in tagIdsHere && (DeletedKind.TAG to it.key) in marks }
    private val deletedTagKeys = deletedTags.map { it.key }.toSet()

    /** Con ids nuevos: los de la copia pueden ser aquí los de otras. */
    private val tags = copy.tags.filter { it.key !in tagIdsHere && (recover || it.key !in deletedTagKeys) }.let { missing ->
        val first = (here.tags.maxOfOrNull { it.id } ?: 0) + 1
        missing.mapIndexed { i, tag -> tag.copy(id = first + i) }
    }
    private val tagIds = tagIdsHere + tags.associate { it.key to it.id }

    private val notesHere = here.notes.associateBy { it.id }
    private val tagsHere = here.tagKeysByNote()
    private val tagsInCopy = copy.tagKeysByNote()

    /** En la papelera o borradas del todo. */
    private val deletedNotes = copy.notes.filter { theirs ->
        val ours = notesHere[theirs.id]
        theirs.deletedAt == null && if (ours == null) (DeletedKind.NOTE to theirs.id) in marks else ours.deletedAt != null
    }
    private val deletedNoteIds = deletedNotes.map { it.id }.toSet()

    private val highlightsHere = here.highlights.associateBy { it.id }
    private val deletedHighlights = copy.highlights.filter { it.id !in highlightsHere && (DeletedKind.HIGHLIGHT to it.id) in marks }.toSet()

    private val bookmarksHere = here.bookmarks.associateBy { it.id }
    private val deletedBookmarks = copy.bookmarks.filter { it.id !in bookmarksHere && (DeletedKind.BOOKMARK to it.id) in marks }.toSet()

    private val collectionsById = here.collections.associateBy { it.id }
    private val collectionsByKey = here.collections.associateBy { it.key }
    private val collectionBooksHere = here.collectionBooks.toSet()
    private val deletedCollections = copy.collections.filter { it.match == null && (DeletedKind.COLLECTION to it.id) in marks }.toSet()

    /** Los libros de las colecciones de la copia, en la colección que les toca aquí. */
    private val collectionBooks = copy.collections.filter { recover || it !in deletedCollections }.associateBy { it.id }.let { kept ->
        copy.collectionBooks.mapNotNull { link -> kept[link.collectionId]?.let { link.copy(collectionId = it.match?.id ?: it.id) } }.toSet() - collectionBooksHere
    }
    private val deletedCollectionBooks = collectionBooks.filter {
        it.collectionId in collectionsById && (DeletedKind.COLLECTION_BOOK to "${it.collectionId} ${it.bookHash}") in marks
    }.toSet()

    val deleted = DeletedHere(
        deletedBooks.size, deletedNotes.size, deletedHighlights.size, deletedBookmarks.size, deletedTags.size, deletedCollections.size,
        deletedCollectionBooks.size,
    )

    /** Se compara todo el contenido, no la fecha (C-8). Lo que sigue borrado aquí no se pregunta. */
    val conflicts: List<Conflict> = copy.notes.mapNotNull { theirs ->
        val ours = notesHere[theirs.id]?.takeIf { it.deletedAt == null || (recover && it.id in deletedNoteIds) } ?: return@mapNotNull null
        // Una etiqueta borrada no hace distinta a la nota; si se recupera, vuelve a sus notas sin preguntar.
        val same = ours.content() == theirs.content() && tagsHere.of(ours) == tagsInCopy.of(theirs) - deletedTagKeys
        if (same) null else Conflict.Note(ours, here.tagNames(tagsHere.of(ours)), theirs, copy.tagNames(tagsInCopy.of(theirs) - deletedTagKeys))
    } + copy.highlights.mapNotNull { theirs ->
        highlightsHere[theirs.id]?.takeIf { it.copy(modifiedAt = 0) != theirs.copy(modifiedAt = 0) }?.let { Conflict.Highlight(it, theirs, booksHere[it.bookHash]?.title) }
    } + copy.bookmarks.mapNotNull { theirs ->
        bookmarksHere[theirs.id]?.takeIf { it.copy(modifiedAt = 0) != theirs.copy(modifiedAt = 0) }?.let { Conflict.Bookmark(it, theirs, booksHere[it.bookHash]?.title) }
    }

    /** [fromCopy]: ids de los conflictos en los que gana la copia; en los demás se queda lo de aquí. */
    fun merged(fromCopy: Set<String>): Merged {
        val chosen = conflicts.map { it.id }.filter { it in fromCopy }.toSet()
        val addedNotes = copy.notes.filter { theirs ->
            theirs.id !in notesHere && if (theirs.deletedAt == null) recover || theirs.id !in deletedNoteIds else isWorthKeeping(theirs)
        }
        val recoveredNotes = if (recover) here.notes.filter { it.id in deletedNoteIds && it.id !in chosen }.map { it.copy(deletedAt = null) } else emptyList()
        val added = addedNotes.map { it.id }.toSet()
        val noteTags = copy.notes.flatMap { theirs ->
            val keys = when (theirs.id) {
                in added, in chosen -> tagsInCopy.of(theirs)
                in notesHere -> tagsInCopy.of(theirs) intersect deletedTagKeys
                else -> emptySet()
            }
            keys.mapNotNull { key -> tagIds[key]?.let { NoteTagEntity(theirs.id, it) } }
        }
        val rows = Snapshot(
            books = books,
            sessions = mergedSessions(),
            finished = (copy.finished - here.finished.toSet()).filter { recover || (DeletedKind.FINISHED to "${it.bookHash} ${it.finishedAt}") !in marks },
            tags = tags,
            notes = addedNotes.map { it.withLinkOf(null) } + recoveredNotes +
                copy.notes.filter { it.id in chosen }.map { it.copy(deletedAt = null).withLinkOf(notesHere[it.id]) },
            noteTags = noteTags,
            highlights = copy.highlights.filter { if (it.id in highlightsHere) it.id in chosen else recover || it !in deletedHighlights },
            bookmarks = copy.bookmarks.filter { if (it.id in bookmarksHere) it.id in chosen else recover || it !in deletedBookmarks },
            collections = mergedCollections(),
            collectionBooks = collectionBooks.filter { recover || it !in deletedCollectionBooks },
        )
        return Merged(rows, chosen.filter { it in notesHere })
    }

    /** Una nota que ya estaba en la papelera de la copia: ni caducada, ni borrada del todo aquí. */
    private fun isWorthKeeping(note: NoteEntity) = (note.deletedAt ?: 0) >= since && (DeletedKind.NOTE to note.id) !in marks

    private fun mergedSessions(): List<ReadingSessionEntity> {
        fun ReadingSessionEntity.key() = Triple(bookHash, kind, startedAt)
        val ours = here.sessions.associateBy { it.key() }
        // La misma sesión puede estar a medias en uno de los dos sitios: se guarda reescribiéndola según avanza.
        return copy.sessions.filter { it.durationMs > (ours[it.key()]?.durationMs ?: -1) }
    }

    private fun mergedCollections(): List<CollectionEntity> = copy.collections.mapNotNull { theirs ->
        val ours = theirs.match
        when {
            ours == null -> theirs.takeIf { recover || it !in deletedCollections }
            ours.coverPath == null && theirs.coverPath != null -> ours.copy(coverPath = theirs.coverPath)
            else -> null
        }
    }

    /** La misma colección en este teléfono: por su id o, si se creó aparte, por su nombre. */
    private val CollectionEntity.match: CollectionEntity? get() = collectionsById[id] ?: collectionsByKey[key]

    private fun BookEntity.mergedWith(theirs: BookEntity): BookEntity {
        val unread = lastReadAt == null && finishedAt == null
        val read = if (unread || (theirs.lastReadAt ?: 0) > (lastReadAt ?: 0)) {
            copy(
                locatorJson = theirs.locatorJson,
                progression = theirs.progression.coerceIn(0.0, 1.0),
                lastReadAt = theirs.lastReadAt,
                ttsLocatorJson = theirs.ttsLocatorJson,
                finishedAt = theirs.finishedAt,
            )
        } else {
            this
        }.copy(favorite = favorite || theirs.favorite)
        val returns = deletedAt != null && theirs.deletedAt == null && (recover || deletedAt < since)
        return if (returns) read.copy(deletedAt = null).withoutFile() else read
    }

    /** Lo que el usuario ve de una nota, sin lo que depende de cada teléfono. */
    private fun NoteEntity.content() = copy(modifiedAt = 0, deletedAt = null, linkSuspended = false, saved = null)

    /** Recuperar la asociación con un libro eliminado lo decide el usuario (RF-NOT-018): se respeta la de [ours]. */
    private fun NoteEntity.withLinkOf(ours: NoteEntity?): NoteEntity {
        val suspended = if (ours != null && ours.linkedBookHash == linkedBookHash) ours.linkSuspended else linkSuspended
        return copy(linkSuspended = suspended || linkedBookHash in booksStillDeleted)
    }

    private fun Snapshot.tagKeysByNote(): Map<String, Set<String>> {
        val keys = tags.associate { it.id to it.key }
        return noteTags.groupBy({ it.noteId }, { keys[it.tagId] }).mapValues { it.value.filterNotNull().toSet() }
    }

    private fun Map<String, Set<String>>.of(note: NoteEntity) = this[note.id].orEmpty()

    private fun Snapshot.tagNames(keys: Set<String>) = tags.filter { it.key in keys }.map { it.name }.sorted()
}

/** Los datos llegan sin el EPUB: el libro sale como no disponible hasta importarlo o sacarlo de la copia. */
private fun BookEntity.withoutFile() = copy(fileUri = "", storageLocation = StorageLocation.PRIVATE, coverPath = null)

/**
 * Los libros al deshacer una restauración: los de [before], con el archivo que tengan [now]. Uno que se importó después se
 * queda en la biblioteca, porque su EPUB podría ser el único que tenga el usuario, pero sin nada de su lectura.
 */
internal fun booksAfterUndo(before: List<BookEntity>, now: List<BookEntity>): List<BookEntity> {
    val withFile = now.filter { it.deletedAt == null && it.hasFile }.associateBy { it.contentHash }
    val back = before.map { book ->
        val current = withFile[book.contentHash]
        when {
            current != null -> book.copy(fileUri = current.fileUri, storageLocation = current.storageLocation, coverPath = current.coverPath, deletedAt = null)
            book.deletedAt == null -> book.withoutFile()
            else -> book
        }
    }
    val imported = (withFile - before.map { it.contentHash }.toSet()).values.map {
        it.run { BookEntity(id, contentHash, title, authors, language, publisher, coverPath, storageLocation, fileUri, addedAt) }
    }
    return back + imported
}

/**
 * Los ajustes del lector tras restaurar: los de [copy] o los de [here], según [useCopy], y siempre con las letras de los dos
 * (C-5). [ids]: el identificador de cada letra en la copia y el que tiene aquí.
 */
internal fun restoredReaderSettings(here: ReaderSettings, copy: ReaderSettings, ids: Map<String, String>, useCopy: Boolean): ReaderSettings {
    val recovered = ids.entries.associate { (old, new) -> new to (copy.importedFonts[old] ?: new.substringBeforeLast('.')) }
    if (!useCopy) {
        val pinned = ids.filter { (old, new) -> old in copy.pinnedFonts && new !in here.importedFonts }.values
        return here.copy(importedFonts = recovered + here.importedFonts, pinnedFonts = here.pinnedFonts + pinned)
    }
    val onlyHere = here.importedFonts.keys - recovered.keys
    return copy.copy(
        font = if (copy.font in copy.importedFonts) ids[copy.font] ?: ReaderFont.ORIGINAL.name else copy.font,
        importedFonts = here.importedFonts + recovered,
        pinnedFonts = (copy.pinnedFonts - copy.importedFonts.keys) + copy.pinnedFonts.mapNotNull(ids::get) + (here.pinnedFonts intersect onlyHere),
    )
}
