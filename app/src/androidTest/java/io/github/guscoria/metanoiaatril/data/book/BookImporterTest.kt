package io.github.guscoria.metanoiaatril.data.book

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.system.ErrnoException
import android.system.OsConstants
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.data.font.FontStore
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import java.io.File
import java.io.IOException
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Los seis resultados del importador. La prueba corre dentro de la app: usa su propia carpeta, una base de datos en
 * memoria y sus propios ajustes, para no tocar los libros ni la carpeta elegida por el usuario.
 */
@RunWith(AndroidJUnit4::class)
class BookImporterTest {
    private lateinit var dir: File
    private lateinit var database: AtrilDatabase
    private lateinit var dao: BookDao
    private lateinit var files: BookFiles
    private lateinit var importer: BookImporter
    private val settingsScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Before
    fun setUp() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        dir = File(target.cacheDir, "importer-test").apply { deleteRecursively() }
        val context = object : ContextWrapper(target) {
            override fun getFilesDir() = File(dir, "files").apply { mkdirs() }
            override fun getCacheDir() = File(dir, "cache").apply { mkdirs() }
            override fun getApplicationContext(): Context = this
        }
        database = Room.inMemoryDatabaseBuilder(target, AtrilDatabase::class.java).build()
        dao = database.bookDao()
        files = BookFiles(context)
        val settings = StorageSettings(PreferenceDataStoreFactory.create(scope = settingsScope) { File(dir, "ajustes.preferences_pb") })
        importer = BookImporter(context, dao, files, EpubOpener(context, FontStore(context, files)), settings)
    }

    @After
    fun tearDown() {
        settingsScope.cancel()
        database.close()
        dir.deleteRecursively()
    }

    @Test
    fun importaUnLibroNuevoYReconoceElRepetido() = runTest {
        val uri = epub("uno.epub", "Niebla", "Miguel de Unamuno", "Augusto apareció en la puerta.")

        assertEquals(ImportResult.Imported("uno.epub", "Niebla"), importer.import(uri))
        val book = dao.observeAll().first().single()
        assertEquals("Miguel de Unamuno", book.authors)
        assertEquals(StorageLocation.PRIVATE, book.storageLocation)
        assertTrue(File(requireNotNull(Uri.parse(book.fileUri).path)).exists())

        assertEquals(ImportResult.Duplicate("uno.epub", "Niebla"), importer.import(uri))
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun unLibroEliminadoVuelveConSuProgresoYSuFavorito() = runTest {
        val uri = epub("uno.epub", "Niebla", "Miguel de Unamuno", "Augusto apareció en la puerta.")
        importer.import(uri)
        val book = dao.observeAll().first().single()
        dao.updatePosition(book.id, "{}", 0.4, readAt = 1_000)
        dao.setFavorite(book.id, true)
        files.delete(book, alsoExternal = false)
        dao.markDeleted(book.id, deletedAt = 2_000)

        assertEquals(ImportResult.Restored("uno.epub", "Niebla", book.id), importer.import(uri))
        val restored = requireNotNull(dao.get(book.id))
        assertNull(restored.deletedAt)
        assertEquals(0.4, restored.progression, 0.0)
        assertTrue(restored.favorite)
        assertTrue(File(requireNotNull(Uri.parse(restored.fileUri).path)).exists())
    }

    @Test
    fun reponeElArchivoPerdidoSinCrearOtroLibro() = runTest {
        val uri = epub("uno.epub", "Niebla", "Miguel de Unamuno", "Augusto apareció en la puerta.")
        importer.import(uri)
        val book = dao.observeAll().first().single()
        val stored = File(requireNotNull(Uri.parse(book.fileUri).path))
        assertTrue(stored.delete())

        assertEquals(ImportResult.FileReplaced("uno.epub", "Niebla"), importer.import(uri))
        assertTrue(stored.exists())
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun preguntaPorOtraEdicionYRechazaLoQueNoEsEpub() = runTest {
        importer.import(epub("uno.epub", "Niebla", "Miguel de Unamuno", "Primera edición."))
        val other = epub("dos.epub", "Niebla", "Miguel de Unamuno", "Segunda edición, con prólogo.")

        val similar = importer.import(other) as ImportResult.Similar
        assertEquals("Niebla", similar.existing.title)
        assertEquals(1, dao.observeAll().first().size)
        assertEquals(ImportResult.Imported("dos.epub", "Niebla"), importer.import(other, allowSimilar = true))

        val text = File(dir, "notas.txt").apply { writeText("Solo texto.") }
        assertEquals(ImportResult.Failed("notas.txt", ImportFailure.NOT_EPUB), importer.import(Uri.fromFile(text)))
        assertEquals(2, dao.observeAll().first().size)
    }

    @Test
    fun distingueLaFaltaDeEspacioDeOtrosErrores() {
        assertTrue(IOException("write failed", ErrnoException("write", OsConstants.ENOSPC)).isOutOfSpace())
        assertFalse(IOException("write failed", ErrnoException("write", OsConstants.EIO)).isOutOfSpace())
        assertFalse(IOException("No se pudo leer").isOutOfSpace())
    }

    /** Un EPUB 3 mínimo y válido; [text] cambia su huella. */
    private fun epub(name: String, title: String, author: String, text: String): Uri {
        val file = File(dir, name)
        ZipOutputStream(file.outputStream()).use { zip ->
            fun entry(path: String, content: String, stored: Boolean = false) {
                val bytes = content.toByteArray()
                val entry = ZipEntry(path)
                if (stored) {
                    // El primer archivo, sin comprimir, como pide el formato.
                    entry.method = ZipEntry.STORED
                    entry.size = bytes.size.toLong()
                    entry.compressedSize = entry.size
                    entry.crc = CRC32().apply { update(bytes) }.value
                }
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }
            fun page(body: String) = """<?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops" lang="es">
                <head><title>$title</title></head><body>$body</body></html>"""
            entry("mimetype", "application/epub+zip", stored = true)
            entry(
                "META-INF/container.xml",
                """<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                <rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""",
            )
            entry(
                "OEBPS/content.opf",
                """<?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id" xml:lang="es">
                <metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">urn:uuid:$name</dc:identifier>
                <dc:title>$title</dc:title><dc:creator>$author</dc:creator><dc:language>es</dc:language>
                <meta property="dcterms:modified">2026-12-21T00:00:00Z</meta></metadata>
                <manifest><item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                <item id="c1" href="c1.xhtml" media-type="application/xhtml+xml"/></manifest>
                <spine><itemref idref="c1"/></spine></package>""",
            )
            entry("OEBPS/nav.xhtml", page("""<nav epub:type="toc"><ol><li><a href="c1.xhtml">Uno</a></li></ol></nav>"""))
            entry("OEBPS/c1.xhtml", page("<h1>$title</h1><p>$text</p>"))
        }
        return Uri.fromFile(file)
    }
}
