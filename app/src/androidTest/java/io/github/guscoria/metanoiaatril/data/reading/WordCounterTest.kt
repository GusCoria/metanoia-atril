package io.github.guscoria.metanoiaatril.data.reading

import android.content.Context
import android.content.ContextWrapper
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.book.writeEpub
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.font.FontStore
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WordCounterTest {
    private val app = ApplicationProvider.getApplicationContext<Context>()
    private val dir = File(app.cacheDir, "words-test")
    private val opener = EpubOpener(app, FontStore(app, BookFiles(app)))

    /** Con su propia carpeta: la cuenta de la app no se toca. */
    private val context = object : ContextWrapper(app) {
        override fun getNoBackupFilesDir() = dir
    }

    @Before
    fun create() {
        dir.mkdirs()
    }

    @After
    fun delete() {
        dir.deleteRecursively()
    }

    @Test
    fun cuentaUnaVezYLoRecuerdaAunqueSeEliminenElArchivoYLaApp() = runTest {
        val file = File(dir, "libro.epub").apply { writeEpub("Niebla", "Unamuno", "palabra ".repeat(300)) }
        val book = book("h1", file.toUri().toString())

        val words = requireNotNull(WordCounter(context, opener).perPage(book))
        assertTrue("$words", words in 100.0..320.0)

        file.delete()
        assertEquals(words, WordCounter(context, opener).perPage(book.copy(fileUri = "")))
    }

    @Test
    fun sinArchivoNoInventaNada() = runTest {
        val counter = WordCounter(context, opener)
        assertNull(counter.perPage(book("h1", "")))
        assertNull(counter.perPage(book("h2", File(dir, "no-existe.epub").toUri().toString())))
        assertEquals("Otra vez se volverá a intentar", emptyList<String>(), dir.list().orEmpty().toList())
    }

    private fun book(hash: String, uri: String) = BookEntity(1, hash, "Niebla", null, null, null, null, StorageLocation.PRIVATE, uri, 1)
}
