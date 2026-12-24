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
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.data.font.FontStore
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
    private lateinit var provider: FolderProvider
    private lateinit var settings: StorageSettings
    private val settingsScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Before
    fun setUp() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        dir = File(target.cacheDir, "importer-test").apply { deleteRecursively() }
        val shared = File(dir, "metanoia-atril").apply { File(this, "origen").mkdirs() }
        provider = FolderProvider(shared)
        val resolver = provider.resolver(target)
        val context = object : ContextWrapper(target) {
            override fun getContentResolver() = resolver
            override fun getFilesDir() = File(dir, "files").apply { mkdirs() }
            override fun getCacheDir() = File(dir, "cache").apply { mkdirs() }
            override fun getApplicationContext(): Context = this
        }
        database = Room.inMemoryDatabaseBuilder(target, AtrilDatabase::class.java).build()
        dao = database.bookDao()
        files = BookFiles(context)
        settings = StorageSettings(PreferenceDataStoreFactory.create(scope = settingsScope) { File(dir, "ajustes.preferences_pb") })
        runBlocking { assertTrue(AtrilFolder(settings, files).use(provider.tree)) }
        importer = BookImporter(dao, files, EpubOpener(context, FontStore(context, files)), settings)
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
        assertEquals(StorageLocation.EXTERNAL, book.storageLocation)
        assertEquals("libros/uno.epub", file(book).run { "${parentFile?.name}/$name" })
        assertTrue(file(book).exists())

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
        assertTrue(file(restored).exists())
    }

    @Test
    fun reponeElArchivoPerdidoSinCrearOtroLibro() = runTest {
        val uri = epub("uno.epub", "Niebla", "Miguel de Unamuno", "Augusto apareció en la puerta.")
        importer.import(uri)
        val book = dao.observeAll().first().single()
        val stored = file(book)
        assertTrue(stored.delete())

        assertEquals(ImportResult.FileReplaced("uno.epub", "Niebla", book.id), importer.import(uri))
        assertTrue(stored.exists())
        assertEquals(1, dao.observeAll().first().size)
    }

    /** Así queda un libro que vino de una copia de seguridad (docs/12). */
    @Test
    fun alReponerElArchivoRecuperaLaPortadaQueFaltaba() = runTest {
        val uri = epub("uno.epub", "Niebla", "Miguel de Unamuno", "Augusto apareció en la puerta.", cover = true)
        importer.import(uri)
        val book = dao.observeAll().first().single()
        val cover = File(requireNotNull(book.coverPath))
        assertTrue(cover.delete() && file(book).delete())
        dao.update(book.copy(fileUri = "", coverPath = null))

        importer.import(uri)
        assertEquals(cover.path, dao.get(book.id)?.coverPath)
        assertTrue(cover.exists())
    }

    @Test
    fun preguntaPorOtraEdicionYRechazaLoQueNoEsEpub() = runTest {
        importer.import(epub("uno.epub", "Niebla", "Miguel de Unamuno", "Primera edición."))
        val other = epub("dos.epub", "Niebla", "Miguel de Unamuno", "Segunda edición, con prólogo.")

        val similar = importer.import(other) as ImportResult.Similar
        assertEquals("Niebla", similar.existing.title)
        assertEquals(1, dao.observeAll().first().size)
        assertEquals(ImportResult.Imported("dos.epub", "Niebla"), importer.import(other, allowSimilar = true))

        val text = provider.uri("origen/notas.txt").also { provider.file(it).writeText("Solo texto.") }
        assertEquals(ImportResult.Failed("notas.txt", ImportFailure.NOT_EPUB), importer.import(text))
        assertEquals(2, dao.observeAll().first().size)
    }

    /** La interfaz la pide antes, pero puede perderse justo mientras se importa. */
    @Test
    fun sinLaCarpetaNoSeAnadeNada() = runTest {
        val uri = epub("uno.epub", "Niebla", "Miguel de Unamuno", "Augusto apareció en la puerta.")
        assertTrue(provider.file(provider.uri("libros")).delete())

        assertEquals(ImportResult.Failed("uno.epub", ImportFailure.DESTINATION_UNAVAILABLE), importer.import(uri))
        assertEquals(0, dao.observeAll().first().size)
    }

    @Test
    fun distingueLaFaltaDeEspacioDeOtrosErrores() {
        assertTrue(IOException("write failed", ErrnoException("write", OsConstants.ENOSPC)).isOutOfSpace())
        assertFalse(IOException("write failed", ErrnoException("write", OsConstants.EIO)).isOutOfSpace())
        assertFalse(IOException("No se pudo leer").isOutOfSpace())
    }

    private fun epub(name: String, title: String, author: String, text: String, cover: Boolean = false): Uri =
        provider.uri("origen/$name").also { provider.file(it).writeEpub(title, author, text, cover) }

    private fun file(book: BookEntity) = provider.file(Uri.parse(book.fileUri))
}
