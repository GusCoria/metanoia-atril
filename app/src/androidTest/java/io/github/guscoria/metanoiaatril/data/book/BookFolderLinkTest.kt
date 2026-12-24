package io.github.guscoria.metanoiaatril.data.book

import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.database.sqlite.SQLiteFullException
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import android.system.ErrnoException
import android.system.OsConstants
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.font.FontStore
import io.github.guscoria.metanoiaatril.data.note.NoteRepository
import io.github.guscoria.metanoiaatril.data.settings.BookDestination
import io.github.guscoria.metanoiaatril.data.settings.LibrarySettings
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import io.github.guscoria.metanoiaatril.ui.library.ImportedNotice
import io.github.guscoria.metanoiaatril.ui.library.LibraryViewModel
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Los libros de una copia restaurada recuperan su archivo desde la carpeta vinculada. La carpeta es de mentira: no toca la del usuario. */
@RunWith(AndroidJUnit4::class)
class BookFolderLinkTest {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(target.cacheDir, "folder-link-test")
    private val shared = File(dir, "carpeta")
    private val provider = FolderProvider(shared)
    private val settingsScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var database: AtrilDatabase
    private lateinit var dao: BookDao
    private lateinit var files: BookFiles
    private lateinit var folder: BookFolder
    private lateinit var viewModel: LibraryViewModel

    @Before
    fun setUp() = runBlocking {
        dir.deleteRecursively()
        shared.mkdirs()
        provider.attachInfo(
            target,
            ProviderInfo().apply {
                authority = FolderProvider.AUTHORITY
                exported = true
                grantUriPermissions = true
                readPermission = android.Manifest.permission.MANAGE_DOCUMENTS
                writePermission = android.Manifest.permission.MANAGE_DOCUMENTS
            },
        )
        val resolver = ContentResolver.wrap(provider)
        val context = object : ContextWrapper(target) {
            override fun getFilesDir() = File(dir, "files").apply { mkdirs() }
            override fun getCacheDir() = File(dir, "cache").apply { mkdirs() }
            override fun getApplicationContext(): Context = this
            override fun getContentResolver() = resolver
        }
        database = Room.inMemoryDatabaseBuilder(target, AtrilDatabase::class.java).build()
        dao = database.bookDao()
        files = BookFiles(context)
        val store = PreferenceDataStoreFactory.create(scope = settingsScope) { File(dir, "ajustes.preferences_pb") }
        val settings = StorageSettings(store)
        settings.setDestination(BookDestination.ExternalFolder(DocumentsContract.buildTreeDocumentUri(FolderProvider.AUTHORITY, FolderProvider.ROOT)))
        val opener = EpubOpener(context, FontStore(context, files))
        folder = BookFolder(context, settings, dao, database.folderFileDao(), files, opener)
        viewModel = LibraryViewModel(
            BookRepository(dao, files, settingsScope),
            BookImporter(dao, files, opener, settings),
            LibrarySettings(store),
            CollectionRepository(database.collectionDao(), dao, CollectionCovers(context)),
            NoteRepository(database.noteDao()),
            BookMover(dao, files),
            folder,
            settings,
        )
    }

    @After
    fun tearDown() {
        settingsScope.cancel()
        database.close()
        dir.deleteRecursively()
    }

    @Test
    fun cadaLibroSeVinculaEnCuantoSeLee() = runBlocking {
        val titles = listOf("Niebla", "La Regenta", "Marianela", "Fortunata y Jacinta")
        titles.forEach { restored(it) }
        val steps = mutableListOf<Pair<Int, Int>>()

        assertEquals(4, folder.refresh { current, total ->
            assertEquals(4, total)
            steps += current to runBlocking { dao.getAll().count { it.hasFile } }
        })

        // Al empezar con cada archivo, los anteriores ya están en la biblioteca.
        assertEquals(listOf(1 to 0, 2 to 1, 3 to 2, 4 to 3), steps)
        // Una lectura por libro: la portada sale de la misma copia.
        assertEquals(titles.associate { "$it.epub" to 1 }, provider.opened)
        val books = dao.getAll()
        assertTrue(books.all { it.hasFile && it.storageLocation == StorageLocation.EXTERNAL && File(requireNotNull(it.coverPath)).exists() && it.progression == 0.4 })
    }

    @Test
    fun losDemasSeOfrecenYNadaSeLeeDosVeces() = runBlocking {
        restored("Niebla")
        File(shared, "nuevo.epub").writeEpub("Nuevo", "Autora", "Uno.")
        assertEquals(1, folder.refresh { _, _ -> })
        assertEquals(listOf("Nuevo"), folder.findings(manual = false, linked = 1).books.map { it.file.title })

        // Una segunda búsqueda no tiene nada que contar.
        assertEquals(0, folder.refresh { _, _ -> fail() })

        // El archivo ya se leyó y después llega su libro en una copia: se vincula sin leerlo entero otra vez.
        val nuevo = folder.findings(manual = false, linked = 0).books.single().file
        insert(nuevo.hash, "Nuevo")
        val steps = mutableListOf<Pair<Int, Int>>()
        assertEquals(1, folder.refresh { current, total -> steps += current to total })
        assertEquals(listOf(1 to 1), steps)
        assertTrue(dao.getAll().all { it.hasFile })
        assertEquals(emptyList<FolderBook>(), folder.findings(manual = true, linked = 1).books)
        assertEquals(0, folder.refresh { _, _ -> fail() })
    }

    @Test
    fun sinEspacioAvisaYDespuesContinuaDondeIba() = runBlocking {
        listOf("Marianela", "Niebla", "Zalacaín").forEach { restored(it) }
        provider.fullAt = "Niebla.epub"

        viewModel.searchFolder(manual = false)
        assertEquals(R.string.folder_no_space, withTimeout(10_000) { viewModel.notice.first { it != null } })
        withTimeout(10_000) { viewModel.folderProgress.first { it == null } }
        assertEquals(listOf("Marianela"), dao.getAll().filter { it.hasFile }.map { it.title })
        assertEquals(emptyList<String>(), File(dir, "cache").list().orEmpty().toList())

        provider.fullAt = null
        viewModel.searchFolder(manual = false)
        assertEquals(ImportedNotice(R.plurals.books_linked, 2), withTimeout(10_000) { viewModel.imported.first { it != null } })
        assertEquals(mapOf("Marianela.epub" to 1, "Niebla.epub" to 1, "Zalacaín.epub" to 1), provider.opened)
    }

    @Test
    fun moverSinEspacioAvisaYNoCambiaNada() = runBlocking {
        val book = linked("Niebla")
        provider.fullAt = "Niebla.epub"

        viewModel.moveBook(book, BookDestination.Private)

        assertEquals(R.string.move_no_space, withTimeout(10_000) { viewModel.notice.first { it != null } })
        assertNotMoved(book)
    }

    @Test
    fun moverSinSitioParaLaFichaNoDejaLaCopia() = runBlocking {
        val book = linked("Niebla")
        val full = object : BookDao by dao {
            override suspend fun updateFile(id: Long, fileUri: String, location: StorageLocation): Unit = throw SQLiteFullException()
        }

        assertEquals(MoveResult.NO_SPACE, BookMover(full, files).move(book, BookDestination.Private))
        assertNotMoved(book)
    }

    private suspend fun linked(title: String): BookEntity {
        restored(title)
        folder.refresh { _, _ -> }
        return dao.getAll().single()
    }

    /** El libro sigue en la carpeta y no queda ninguna copia, ni a medias, en la app. */
    private suspend fun assertNotMoved(book: BookEntity) {
        assertEquals(book, dao.getAll().single())
        assertTrue(File(shared, "${book.title}.epub").exists())
        assertEquals(emptyList<String>(), listOf("cache", "files/books").flatMap { File(dir, it).list().orEmpty().toList() })
    }

    /** El EPUB en la carpeta y su libro en la biblioteca, como queda tras restaurar una copia: con progreso y sin archivo. */
    private suspend fun restored(title: String) {
        val file = File(shared, "$title.epub").apply { writeEpub(title, "Autora", "Texto de $title.", cover = true) }
        insert(file.inputStream().use(ContentHasher::hash), title)
    }

    private suspend fun insert(hash: String, title: String) {
        dao.insert(
            BookEntity(
                contentHash = hash, title = title, authors = "Autora", language = null, publisher = null,
                coverPath = null, storageLocation = StorageLocation.PRIVATE, fileUri = "", addedAt = 1, progression = 0.4,
            ),
        )
    }

    /** La carpeta [dir] vista como la ve Android. [opened]: cuántas veces se ha abierto cada archivo. */
    private class FolderProvider(private val dir: File) : DocumentsProvider() {
        val opened = sortedMapOf<String, Int>()

        /** Al copiar este archivo no queda espacio. */
        var fullAt: String? = null

        override fun onCreate() = true

        override fun queryRoots(projection: Array<out String>?): Cursor = MatrixCursor(emptyArray())

        override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor = cursor(projection, listOf(documentId))

        override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor =
            cursor(projection, dir.list().orEmpty().sorted())

        override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
            if (documentId == fullAt) throw FileNotFoundException("write failed").apply { initCause(ErrnoException("write", OsConstants.ENOSPC)) }
            opened.merge(documentId, 1, Int::plus)
            return ParcelFileDescriptor.open(File(dir, documentId), ParcelFileDescriptor.MODE_READ_ONLY)
        }

        override fun isChildDocument(parentDocumentId: String, documentId: String) = parentDocumentId == ROOT

        private fun cursor(projection: Array<out String>?, names: List<String>) = MatrixCursor(projection ?: arrayOf(Document.COLUMN_DOCUMENT_ID)).apply {
            names.forEach { name ->
                val file = File(dir, name)
                newRow().add(Document.COLUMN_DOCUMENT_ID, name).add(Document.COLUMN_DISPLAY_NAME, name).add(Document.COLUMN_MIME_TYPE, BookFiles.EPUB_MIME)
                    .add(Document.COLUMN_SIZE, file.length()).add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            }
        }

        companion object {
            const val AUTHORITY = "io.github.guscoria.metanoiaatril.test.carpeta"
            const val ROOT = "raiz"
        }
    }
}
