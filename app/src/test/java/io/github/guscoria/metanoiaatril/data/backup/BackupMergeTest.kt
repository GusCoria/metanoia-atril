package io.github.guscoria.metanoiaatril.data.backup

import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import io.github.guscoria.metanoiaatril.data.db.CollectionBookEntity
import io.github.guscoria.metanoiaatril.data.db.CollectionEntity
import io.github.guscoria.metanoiaatril.data.db.DeletedKind
import io.github.guscoria.metanoiaatril.data.db.DeletionEntity
import io.github.guscoria.metanoiaatril.data.db.FinishedReadingEntity
import io.github.guscoria.metanoiaatril.data.db.HighlightEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.db.NoteTagEntity
import io.github.guscoria.metanoiaatril.data.db.ReadingSessionEntity
import io.github.guscoria.metanoiaatril.data.db.SavedVersion
import io.github.guscoria.metanoiaatril.data.db.SessionKind
import io.github.guscoria.metanoiaatril.data.db.Snapshot
import io.github.guscoria.metanoiaatril.data.db.TagEntity
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Las reglas de docs/12, «Cómo se combina», y C-1. */
class BackupMergeTest {
    private val day = 24 * 60 * 60 * 1000L
    private val now = 100 * day
    private val recently = now - 5 * day
    private val longAgo = now - 40 * day

    @Test
    fun `en Atril vacio entra todo y los libros quedan sin archivo`() {
        val copy = Snapshot(
            books = listOf(book("h1", id = 7, readAt = 5, progression = 0.4)),
            sessions = listOf(ReadingSessionEntity("h1", SessionKind.READ, 1, 60, 2)),
            finished = listOf(FinishedReadingEntity("h1", 3)),
            tags = listOf(TagEntity(9, "Unamuno", "unamuno")),
            notes = listOf(note("n1")),
            noteTags = listOf(NoteTagEntity("n1", 9)),
            highlights = listOf(highlight("r1")),
            bookmarks = listOf(bookmark("m1")),
            collections = listOf(CollectionEntity("c1", "Clásicos", "clásicos", 1, "/extraida.jpg", pinned = true)),
            collectionBooks = listOf(CollectionBookEntity("c1", "h1")),
            deletions = listOf(DeletionEntity(DeletedKind.NOTE, "x", now)),
        )
        val merge = merge(Snapshot(), copy)
        val rows = merge.rows()

        assertTrue(Snapshot().isEmpty)
        assertFalse(merge.deleted.any)
        assertEquals(emptyList<Conflict>(), merge.conflicts)
        assertEquals(listOf(copy.books.single().copy(id = 0, fileUri = "", storageLocation = StorageLocation.PRIVATE, coverPath = null)), rows.books)
        assertFalse(rows.books.single().hasFile)
        assertEquals(copy.sessions to copy.finished, rows.sessions to rows.finished)
        assertEquals(copy.notes to copy.highlights, rows.notes to rows.highlights)
        assertEquals(copy.bookmarks, rows.bookmarks)
        assertEquals(copy.collections to copy.collectionBooks, rows.collections to rows.collectionBooks)
        // La etiqueta recibe un id de aquí, y su nota lo sigue.
        assertEquals(listOf(TagEntity(1, "Unamuno", "unamuno")) to listOf(NoteTagEntity("n1", 1)), rows.tags to rows.noteTags)
        // Las marcas de la copia son de otro momento: no se traen.
        assertEquals(emptyList<DeletionEntity>(), rows.deletions)
    }

    @Test
    fun `restaurar lo mismo que ya hay no cambia nada`() {
        val same = Snapshot(
            books = listOf(book("h1", readAt = 5)),
            sessions = listOf(ReadingSessionEntity("h1", SessionKind.READ, 1, 60, 2)),
            finished = listOf(FinishedReadingEntity("h1", 3)),
            tags = listOf(TagEntity(9, "Unamuno", "unamuno")),
            notes = listOf(note("n1")),
            noteTags = listOf(NoteTagEntity("n1", 9)),
            highlights = listOf(highlight("r1")),
            bookmarks = listOf(bookmark("m1")),
            collections = listOf(CollectionEntity("c1", "Clásicos", "clásicos", 1)),
            collectionBooks = listOf(CollectionBookEntity("c1", "h1")),
        )
        assertEquals(Snapshot(), merge(same, same, recover = true).rows())
    }

    @Test
    fun `gana la lectura mas reciente y se unen las sesiones`() {
        val here = Snapshot(
            books = listOf(book("h1", id = 1, readAt = 10, progression = 0.5), book("h2", id = 2, readAt = 10, progression = 0.5), book("h3", id = 3)),
            sessions = listOf(ReadingSessionEntity("h1", SessionKind.READ, 1, 60, 2)),
            finished = listOf(FinishedReadingEntity("h1", 3)),
        )
        val copy = Snapshot(
            books = listOf(book("h1", readAt = 20, progression = 0.8), book("h2", readAt = 5, progression = 0.1, favorite = true), book("h3", finishedAt = 4)),
            sessions = listOf(ReadingSessionEntity("h1", SessionKind.READ, 1, 90, 3), ReadingSessionEntity("h1", SessionKind.LISTEN, 1, 5, 0)),
            finished = listOf(FinishedReadingEntity("h1", 3), FinishedReadingEntity("h3", 4)),
        )
        val rows = merge(here, copy).rows()
        val books = rows.books.associateBy { it.contentHash }

        assertEquals(0.8 to 20L, books.getValue("h1").run { progression to lastReadAt })
        // El archivo y el id son los de aquí.
        assertEquals("file:///h1" to 1L, books.getValue("h1").run { fileUri to id })
        assertEquals(Triple(0.5, 10L, true), books.getValue("h2").run { Triple(progression, lastReadAt, favorite) })
        // Aquí aún no se había abierto: vale lo de la copia.
        assertEquals(4L, books.getValue("h3").finishedAt)
        assertEquals(copy.sessions, rows.sessions)
        assertEquals(listOf(FinishedReadingEntity("h3", 4)), rows.finished)
    }

    @Test
    fun `lo borrado hace poco solo vuelve si se pide`() {
        val here = Snapshot(
            books = listOf(book("h1", id = 1, deletedAt = recently), book("h2", id = 2, deletedAt = longAgo)),
            notes = listOf(note("papelera", deletedAt = recently), note("sin-etiqueta")),
            collections = listOf(CollectionEntity("c2", "Viajes", "viajes", 1)),
            deletions = listOf(
                mark(DeletedKind.NOTE, "borrada"),
                mark(DeletedKind.NOTE, "caducada", longAgo),
                mark(DeletedKind.HIGHLIGHT, "r1"),
                mark(DeletedKind.BOOKMARK, "m1"),
                mark(DeletedKind.TAG, "unamuno"),
                mark(DeletedKind.COLLECTION, "c1"),
                mark(DeletedKind.COLLECTION_BOOK, "c2 h1"),
                mark(DeletedKind.FINISHED, "h2 3"),
            ),
        )
        val copy = Snapshot(
            books = listOf(book("h1"), book("h2")),
            finished = listOf(FinishedReadingEntity("h2", 3)),
            notes = listOf(note("papelera"), note("borrada"), note("caducada"), note("sin-etiqueta")),
            tags = listOf(TagEntity(3, "Unamuno", "unamuno")),
            noteTags = listOf(NoteTagEntity("sin-etiqueta", 3), NoteTagEntity("borrada", 3)),
            highlights = listOf(highlight("r1")),
            bookmarks = listOf(bookmark("m1")),
            collections = listOf(CollectionEntity("c1", "Clásicos", "clásicos", 1), CollectionEntity("c2", "Viajes", "viajes", 1)),
            collectionBooks = listOf(CollectionBookEntity("c1", "h1"), CollectionBookEntity("c2", "h1")),
        )

        val off = merge(here, copy)
        assertEquals(DeletedHere(books = 1, notes = 2, highlights = 1, bookmarks = 1, tags = 1, collections = 1, collectionBooks = 1), off.deleted)
        // A una nota que perdió su etiqueta por borrarla no se le llama distinta.
        assertEquals(emptyList<Conflict>(), off.conflicts)
        val kept = off.rows()
        assertEquals(listOf("h2"), kept.books.map { it.contentHash })
        assertEquals(listOf("caducada"), kept.notes.map { it.id })
        assertEquals(Snapshot(books = kept.books, notes = kept.notes), kept)

        val on = merge(here, copy, recover = true)
        assertEquals(off.deleted to emptyList<Conflict>(), on.deleted to on.conflicts)
        val all = on.rows()
        assertEquals(listOf("h1", "h2"), all.books.map { it.contentHash })
        assertTrue(all.books.none { it.deletedAt != null || it.hasFile })
        assertEquals(copy.finished, all.finished)
        assertEquals(setOf("papelera", "borrada", "caducada"), all.notes.map { it.id }.toSet())
        assertTrue(all.notes.all { it.deletedAt == null })
        assertEquals(setOf(NoteTagEntity("sin-etiqueta", 1), NoteTagEntity("borrada", 1)), all.noteTags.toSet())
        assertEquals(copy.highlights to copy.bookmarks, all.highlights to all.bookmarks)
        assertEquals(listOf("c1"), all.collections.map { it.id })
        assertEquals(copy.collectionBooks, all.collectionBooks)
    }

    @Test
    fun `una marca no cuenta si lo borrado existe otra vez`() {
        val here = Snapshot(notes = listOf(note("n1")), deletions = listOf(mark(DeletedKind.NOTE, "n1")))
        val merge = merge(here, Snapshot(notes = listOf(note("n1", content = "otra"))))
        assertFalse(merge.deleted.any)
        assertEquals(1, merge.conflicts.size)
    }

    @Test
    fun `lo distinto se pregunta y solo cambia si se elige la copia`() {
        val here = Snapshot(
            tags = listOf(TagEntity(1, "Lugar", "lugar"), TagEntity(2, "Clarín", "clarín")),
            notes = listOf(note("texto", content = "nueva", modifiedAt = 20), note("etiquetas"), note("igual", modifiedAt = 9).copy(saved = SavedVersion("Nota igual", "", 1))),
            noteTags = listOf(NoteTagEntity("etiquetas", 1)),
            highlights = listOf(highlight("r1", color = 1, modifiedAt = 1), highlight("r2")),
            bookmarks = listOf(bookmark("m1"), bookmark("m2")),
        )
        val copy = Snapshot(
            tags = listOf(TagEntity(1, "Clarín", "clarín")),
            notes = listOf(note("texto", content = "vieja", modifiedAt = 10), note("etiquetas"), note("igual", modifiedAt = 1)),
            noteTags = listOf(NoteTagEntity("etiquetas", 1)),
            highlights = listOf(highlight("r1", color = 2, modifiedAt = 5), highlight("r2", modifiedAt = 8)),
            bookmarks = listOf(bookmark("m1", title = "Los molinos", modifiedAt = 5), bookmark("m2", modifiedAt = 8)),
        )
        val merge = merge(here, copy)

        assertEquals(listOf("texto" to false, "etiquetas" to false, "r1" to true, "m1" to true), merge.conflicts.map { it.id to it.copyIsNewer })
        val tags = merge.conflicts[1] as Conflict.Note
        assertEquals(listOf("Lugar") to listOf("Clarín"), tags.hereTags to tags.copyTags)
        assertEquals(Snapshot(), merge.rows())

        val chosen = merge.merged(setOf("texto", "etiquetas", "r1", "m1"))
        assertEquals(listOf("vieja", ""), chosen.rows.notes.map { it.content })
        assertEquals(listOf(2) to listOf("Los molinos"), chosen.rows.highlights.map { it.color } to chosen.rows.bookmarks.map { it.title })
        assertEquals(listOf("texto", "etiquetas") to listOf(NoteTagEntity("etiquetas", 2)), chosen.retagged to chosen.rows.noteTags)
    }

    @Test
    fun `una nota de la papelera solo se pregunta al recuperarla`() {
        val here = Snapshot(notes = listOf(note("n1", content = "aquí", deletedAt = recently)))
        val copy = Snapshot(notes = listOf(note("n1", content = "copia")))
        assertEquals(emptyList<Conflict>(), merge(here, copy).conflicts)

        val on = merge(here, copy, recover = true)
        assertEquals(listOf("n1"), on.conflicts.map { it.id })
        assertEquals("aquí" to null, on.rows().notes.single().run { content to deletedAt })
        assertEquals("copia" to null, on.merged(setOf("n1")).rows.notes.single().run { content to deletedAt })
    }

    @Test
    fun `la papelera de la copia entra si no ha caducado`() {
        val copy = Snapshot(notes = listOf(note("reciente", deletedAt = recently), note("caducada", deletedAt = longAgo), note("borrada", deletedAt = recently)))
        val merge = merge(Snapshot(deletions = listOf(mark(DeletedKind.NOTE, "borrada"))), copy)
        assertFalse(merge.deleted.any)
        assertEquals(listOf("reciente" to recently), merge.rows().notes.map { it.id to it.deletedAt })
    }

    @Test
    fun `una nota no se asocia a un libro que sigue eliminado`() {
        val here = Snapshot(books = listOf(book("h1", deletedAt = recently)))
        val copy = Snapshot(books = listOf(book("h1")), notes = listOf(note("n1", linked = "h1")))
        assertTrue(merge(here, copy).rows().notes.single().linkSuspended)
        assertFalse(merge(here, copy, recover = true).rows().notes.single().linkSuspended)
    }

    @Test
    fun `las colecciones se unen por id o por nombre y conservan su portada`() {
        val here = Snapshot(
            collections = listOf(CollectionEntity("a", "Clásicos", "clásicos", 1, "/mía.jpg"), CollectionEntity("b", "Viajes", "viajes", 1)),
            collectionBooks = listOf(CollectionBookEntity("a", "h1")),
        )
        val copy = Snapshot(
            collections = listOf(CollectionEntity("a", "Otro nombre", "otro nombre", 1, "/x.jpg"), CollectionEntity("z", "VIAJES", "viajes", 1, "/y.jpg")),
            collectionBooks = listOf(CollectionBookEntity("a", "h1"), CollectionBookEntity("a", "h2"), CollectionBookEntity("z", "h3")),
        )
        val rows = merge(here, copy).rows()
        assertEquals(listOf(CollectionEntity("b", "Viajes", "viajes", 1, "/y.jpg")), rows.collections)
        assertEquals(listOf(CollectionBookEntity("a", "h2"), CollectionBookEntity("b", "h3")), rows.collectionBooks)
    }

    @Test
    fun `deshacer conserva el archivo de ahora y los libros importados despues`() {
        val before = listOf(book("igual", id = 1, progression = 0.2), book("perdido", id = 2), book("volvió", id = 3, deletedAt = 5), book("eliminado", id = 4, deletedAt = 5))
        val now = listOf(
            book("igual", id = 1, progression = 0.9).copy(fileUri = "content://movido"),
            book("perdido", id = 2, deletedAt = 9),
            book("volvió", id = 3),
            book("eliminado", id = 4, deletedAt = 5),
            book("importado", id = 8, readAt = 7, progression = 0.6, favorite = true, finishedAt = 7).copy(locatorJson = "{}", ttsLocatorJson = "{}"),
            book("de la copia", id = 9).copy(fileUri = ""),
        )
        val books = booksAfterUndo(before, now).associateBy { it.contentHash }
        assertEquals(setOf("igual", "perdido", "volvió", "eliminado", "importado"), books.keys)
        assertEquals("content://movido" to 0.2, books.getValue("igual").run { fileUri to progression })
        assertEquals(false to null, books.getValue("perdido").run { hasFile to deletedAt })
        assertEquals(true to null, books.getValue("volvió").run { hasFile to deletedAt })
        assertEquals(5L, books.getValue("eliminado").deletedAt)
        // Con su archivo y su portada, pero sin el favorito, el progreso ni las posiciones que trajo la copia.
        assertEquals(book("importado", id = 8), books.getValue("importado"))
    }

    @Test
    fun `las letras se unen aunque no se traigan los ajustes`() {
        val here = ReaderSettings(font = "Mia.ttf", fontSize = 1.5, importedFonts = mapOf("Mia.ttf" to "Mía", "Garamond.ttf" to "Otra"), pinnedFonts = setOf("Mia.ttf"))
        val copy = ReaderSettings(
            font = "Garamond.ttf",
            fontSize = 2.0,
            importedFonts = mapOf("Garamond.ttf" to "Garamond", "Rota.ttf" to "Rota"),
            pinnedFonts = setOf(ReaderFont.SERIF.name, "Garamond.ttf", "Rota.ttf"),
        )
        // «Garamond.ttf» es aquí otra letra, y «Rota.ttf» no se pudo recuperar.
        val ids = mapOf("Garamond.ttf" to "Garamond-2.ttf")
        val names = mapOf("Mia.ttf" to "Mía", "Garamond.ttf" to "Otra", "Garamond-2.ttf" to "Garamond")

        val off = restoredReaderSettings(here, copy, ids, useCopy = false)
        assertEquals(here.copy(importedFonts = names, pinnedFonts = setOf("Mia.ttf", "Garamond-2.ttf")), off)

        val on = restoredReaderSettings(here, copy, ids, useCopy = true)
        assertEquals(copy.copy(font = "Garamond-2.ttf", importedFonts = names, pinnedFonts = setOf(ReaderFont.SERIF.name, "Garamond-2.ttf", "Mia.ttf")), on)
        assertEquals(ReaderFont.ORIGINAL.name, restoredReaderSettings(here, copy.copy(font = "Rota.ttf"), ids, useCopy = true).font)
    }

    private fun merge(here: Snapshot, copy: Snapshot, recover: Boolean = false) = BackupMerge(here, copy, recover, now)

    private fun BackupMerge.rows() = merged(emptySet()).also { assertEquals(emptyList<String>(), it.retagged) }.rows

    private fun mark(kind: DeletedKind, item: String, at: Long = recently) = DeletionEntity(kind, item, at)

    private fun book(hash: String, id: Long = 0, readAt: Long? = null, progression: Double = 0.0, favorite: Boolean = false, finishedAt: Long? = null, deletedAt: Long? = null) =
        BookEntity(
            id, hash, "Título $hash", null, null, null, "/covers/$hash.jpg", StorageLocation.PRIVATE, "file:///$hash", 1,
            lastReadAt = readAt, progression = progression, favorite = favorite, finishedAt = finishedAt, deletedAt = deletedAt,
        )

    private fun note(id: String, content: String = "", modifiedAt: Long = 1, deletedAt: Long? = null, linked: String? = null) =
        NoteEntity(id, null, null, null, null, null, null, null, "Nota $id", content, 1, modifiedAt, deletedAt, linkedBookHash = linked)

    private fun bookmark(id: String, title: String = "", modifiedAt: Long = 1) = BookmarkEntity(id, "h1", "{}", "En esto", null, null, 1, modifiedAt, title)

    private fun highlight(id: String, color: Int = 1, modifiedAt: Long = 1) = HighlightEntity(id, "h1", "{}", "texto", color, null, null, 1, modifiedAt)
}
