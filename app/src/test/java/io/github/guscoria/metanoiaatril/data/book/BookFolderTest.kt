package io.github.guscoria.metanoiaatril.data.book

import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.FolderFileEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class BookFolderTest {
    private fun file(title: String, hash: String = title, dismissed: Boolean = false) =
        FolderFileEntity("content://$title/$hash", 1, 1, hash, title, "Autora", dismissed)

    private val inLibrary = BookEntity(
        contentHash = "en biblioteca", title = "Rayuela", authors = "Autora", language = null, publisher = null, coverPath = null,
        storageLocation = StorageLocation.PRIVATE, fileUri = "file:///r", addedAt = 1,
    )
    private val deleted = inLibrary.copy(contentHash = "eliminado", title = "Eliminado", deletedAt = 5)

    private val files = listOf(
        file("Nuevo"),
        file("Copia de nuevo", hash = "Nuevo"),
        file("Rayuela", hash = "en biblioteca"),
        file("RAYUELA", hash = "otra edición"),
        file("Eliminado", hash = "eliminado"),
        file("Descartado", dismissed = true),
        file("Pospuesto"),
    )

    @Test
    fun theAutomaticSearchOnlyOffersWhatHasNotBeenDecided() {
        val found = folderBooks(files, listOf(inLibrary, deleted), postponed = setOf("Pospuesto"))
        assertEquals(listOf("Nuevo" to true, "RAYUELA" to false), found.map { it.file.title to it.suggested })
    }

    @Test
    fun theManualSearchAlsoShowsDismissedAndDeletedUnchecked() {
        val found = folderBooks(files, listOf(inLibrary, deleted), postponed = null)
        assertEquals(
            listOf("Descartado" to false, "Eliminado" to false, "Nuevo" to true, "Pospuesto" to true, "RAYUELA" to false),
            found.map { it.file.title to it.suggested },
        )
        assertEquals(listOf("Eliminado"), found.filter { it.deleted }.map { it.file.title })
    }
}
