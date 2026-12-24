package io.github.guscoria.metanoiaatril.data.book

import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.font.FontStore
import io.github.guscoria.metanoiaatril.data.settings.BookDestination
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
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
    private lateinit var folder: BookFolder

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
        val files = BookFiles(context)
        val settings = StorageSettings(PreferenceDataStoreFactory.create(scope = settingsScope) { File(dir, "ajustes.preferences_pb") })
        settings.setDestination(BookDestination.ExternalFolder(DocumentsContract.buildTreeDocumentUri(FolderProvider.AUTHORITY, FolderProvider.ROOT)))
        folder = BookFolder(context, settings, dao, database.folderFileDao(), files, EpubOpener(context, FontStore(context, files)))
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
        val steps = mutableListOf<Pair<BookStep, Int>>()

        assertEquals(4, folder.refresh { current, total, step ->
            assertEquals(4, total)
            assertEquals(steps.count { it.first is BookStep.Reading } + if (step is BookStep.Reading) 1 else 0, current)
            steps += step to runBlocking { dao.getAll().count { it.hasFile } }
        })

        // Al empezar con cada archivo, los anteriores ya están en la biblioteca.
        val inOrder = titles.sorted()
        assertEquals(inOrder.flatMapIndexed { i, title -> listOf(BookStep.Reading("$title.epub") to i, BookStep.Linking(title) to i) }, steps)
        // Una lectura por libro: la portada sale de la misma copia.
        assertEquals(titles.associate { "$it.epub" to 1 }, provider.opened)
        val books = dao.getAll()
        assertTrue(books.all { it.hasFile && it.storageLocation == StorageLocation.EXTERNAL && File(requireNotNull(it.coverPath)).exists() && it.progression == 0.4 })
    }

    @Test
    fun losDemasSeOfrecenYNadaSeLeeDosVeces() = runBlocking {
        restored("Niebla")
        File(shared, "nuevo.epub").writeEpub("Nuevo", "Autora", "Uno.")
        assertEquals(1, folder.refresh { _, _, _ -> })
        assertEquals(listOf("Nuevo"), folder.findings(manual = false, linked = 1).books.map { it.file.title })

        // Una segunda búsqueda no tiene nada que contar.
        assertEquals(0, folder.refresh { _, _, step -> fail("$step") })

        // El archivo ya se leyó y después llega su libro en una copia: se vincula sin leerlo entero otra vez.
        val nuevo = folder.findings(manual = false, linked = 0).books.single().file
        insert(nuevo.hash, "Nuevo")
        val steps = mutableListOf<BookStep>()
        assertEquals(1, folder.refresh { current, total, step -> assertEquals(1 to 1, current to total); steps += step })
        assertEquals(listOf<BookStep>(BookStep.Linking("Nuevo")), steps)
        assertTrue(dao.getAll().all { it.hasFile })
        assertEquals(emptyList<FolderBook>(), folder.findings(manual = true, linked = 1).books)
        assertEquals(0, folder.refresh { _, _, step -> fail("$step") })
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

        override fun onCreate() = true

        override fun queryRoots(projection: Array<out String>?): Cursor = MatrixCursor(emptyArray())

        override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor = cursor(projection, listOf(documentId))

        override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor =
            cursor(projection, dir.list().orEmpty().sorted())

        override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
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
