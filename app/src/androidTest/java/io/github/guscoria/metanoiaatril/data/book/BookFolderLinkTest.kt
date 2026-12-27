package io.github.guscoria.metanoiaatril.data.book

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteFullException
import android.net.Uri
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.backup.BackupArchive
import io.github.guscoria.metanoiaatril.data.backup.BackupLog
import io.github.guscoria.metanoiaatril.data.backup.BackupStore
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.font.FontStore
import io.github.guscoria.metanoiaatril.data.note.NoteRepository
import io.github.guscoria.metanoiaatril.data.settings.LibrarySettings
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import io.github.guscoria.metanoiaatril.ui.library.ImportState
import io.github.guscoria.metanoiaatril.ui.library.ImportedNotice
import io.github.guscoria.metanoiaatril.ui.library.LibraryViewModel
import io.github.guscoria.metanoiaatril.ui.library.MoveReport
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private val root = File(dir, "metanoia-atril")
    private val shared = File(root, "libros")
    private val provider = FolderProvider(root)
    private val settingsScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var database: AtrilDatabase
    private lateinit var dao: BookDao
    private lateinit var files: BookFiles
    private lateinit var folder: BookFolder
    private lateinit var importer: BookImporter
    private lateinit var viewModel: LibraryViewModel
    private lateinit var settings: StorageSettings
    private lateinit var store: DataStore<Preferences>

    @Before
    fun setUp() = runBlocking {
        dir.deleteRecursively()
        shared.mkdirs()
        val resolver = provider.resolver(target)
        val context = object : ContextWrapper(target) {
            override fun getFilesDir() = File(dir, "files").apply { mkdirs() }
            override fun getCacheDir() = File(dir, "cache").apply { mkdirs() }
            override fun getApplicationContext(): Context = this
            override fun getContentResolver() = resolver
        }
        database = Room.inMemoryDatabaseBuilder(target, AtrilDatabase::class.java).build()
        dao = database.bookDao()
        files = BookFiles(context)
        store = PreferenceDataStoreFactory.create(scope = settingsScope) { File(dir, "ajustes.preferences_pb") }
        settings = StorageSettings(store)
        assertTrue(AtrilFolder(settings, files).use(provider.tree))
        assertTrue(File(root, "otra").mkdir())
        val opener = EpubOpener(context, FontStore(context, files))
        folder = BookFolder(context, settings, dao, database.folderFileDao(), files, opener)
        importer = BookImporter(dao, files, opener, settings)
        viewModel = LibraryViewModel(
            BookRepository(dao, files, settingsScope),
            importer,
            LibrarySettings(store),
            CollectionRepository(database.collectionDao(), dao, CollectionCovers(context)),
            NoteRepository(database.noteDao()),
            BookMover(dao, files),
            folder,
            settings,
            BackupStore(context, BackupArchive(context, database, store, files), files, settings, dao, BackupLog(context), settingsScope),
        )
    }

    @After
    fun tearDown() {
        // Antes de cerrar la base: si aún la está leyendo, la prueba se cierra a medias.
        runBlocking { viewModel.viewModelScope.coroutineContext.job.cancelAndJoin() }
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

        viewModel.moveBook(book, provider.uri("otra"))

        assertEquals(R.string.move_no_space, withTimeout(10_000) { viewModel.notice.first { it != null } })
        assertNotMoved(book)
    }

    @Test
    fun moverSinSitioParaLaFichaNoDejaLaCopia() = runBlocking {
        val book = linked("Niebla")
        val full = object : BookDao by dao {
            override suspend fun updateFile(id: Long, fileUri: String, location: StorageLocation): Unit = throw SQLiteFullException()
        }

        assertEquals(MoveResult.NO_SPACE, BookMover(full, files).move(book, provider.uri("otra")))
        assertNotMoved(book)
    }

    @Test
    fun moverDesdeDentroDeAtrilALibros() = runBlocking {
        val old = File(dir, "privado.epub").apply { writeEpub("Niebla", "Autora", "Texto.") }
        insert(old.inputStream().use(ContentHasher::hash), "Niebla")
        dao.updateFile(dao.getAll().single().id, old.toUri().toString(), StorageLocation.PRIVATE)
        val book = dao.getAll().single()
        assertFalse(viewModel.areInBooksFolder(listOf(book)))

        viewModel.moveToBooksFolder(book)

        assertEquals(R.string.move_done, withTimeout(10_000) { viewModel.notice.first { it != null } })
        val moved = dao.getAll().single()
        assertEquals(StorageLocation.EXTERNAL to File(shared, "Niebla.epub"), moved.storageLocation to provider.file(moved.fileUri.toUri()))
        assertFalse(old.exists())
        assertTrue(viewModel.areInBooksFolder(listOf(moved)))
        assertEquals(0.4, moved.progression, 0.0)
    }

    @Test
    fun moverVariosDejaIgualLosQueYaEstanAhi() = runBlocking {
        val books = listOf("Marianela", "Niebla", "Zalacaín").map { linked(it) }
        viewModel.moveBook(books[1], provider.uri("otra"))
        withTimeout(10_000) { viewModel.notice.first { it == R.string.move_done } }
        viewModel.onNoticeShown()

        moveSelected(books, provider.uri("otra"))

        assertEquals(ImportedNotice(R.plurals.move_books_done, 2), withTimeout(10_000) { viewModel.imported.first { it != null } })
        assertEquals(listOf("Marianela.epub", "Niebla.epub", "Zalacaín.epub"), File(root, "otra").list().orEmpty().sorted())
        assertEquals(emptyList<String>(), shared.list().orEmpty().toList())
        assertEquals(emptySet<Long>(), viewModel.selection.value)
        assertTrue(dao.getAll().all { it.progression == 0.4 && files.isReadable(it.fileUri.toUri()) })
    }

    @Test
    fun moverVariosSeParaEnElQueNoCabe() = runBlocking {
        val books = listOf("Marianela", "Niebla", "Zalacaín").map { linked(it) }
        provider.fullAt = "Niebla.epub"

        moveSelected(books, provider.uri("otra"))

        assertEquals(
            MoveReport(R.plurals.move_report_books, moved = 1, total = 3, MoveResult.NO_SPACE, unreadable = 0, oldLeft = 0, backupsLeft = false),
            withTimeout(10_000) { viewModel.moveReport.first { it != null } },
        )
        assertEquals(null, viewModel.moving.value)
        assertEquals(listOf("Marianela.epub"), File(root, "otra").list().orEmpty().toList())
        assertEquals(listOf("Niebla.epub", "Zalacaín.epub"), shared.list().orEmpty().sorted())
        assertEquals(books.drop(1), dao.getAll().filter { it.title != "Marianela" })
    }

    @Test
    fun moverVariosSigueSiUnoNoSePuedeLeer() = runBlocking {
        val books = listOf("Marianela", "Niebla", "Zalacaín").map { linked(it) }
        assertTrue(File(shared, "Niebla.epub").delete())

        moveSelected(books, provider.uri("otra"))

        assertEquals(
            MoveReport(R.plurals.move_report_books, moved = 2, total = 3, stopped = null, unreadable = 1, oldLeft = 0, backupsLeft = false),
            withTimeout(10_000) { viewModel.moveReport.first { it != null } },
        )
        assertEquals(listOf("Marianela.epub", "Zalacaín.epub"), File(root, "otra").list().orEmpty().sorted())
    }

    @Test
    fun cancelarTerminaElLibroEnCursoYDejaLosDemas() = runBlocking {
        val books = listOf("Marianela", "Niebla", "Zalacaín").map { linked(it) }
        provider.onOpen = { name -> if (name == "Marianela.epub") viewModel.cancelMove() }

        moveSelected(books, provider.uri("otra"))

        assertEquals(ImportedNotice(R.plurals.move_cancelled, 1), withTimeout(10_000) { viewModel.imported.first { it != null } })
        assertEquals(listOf("Marianela.epub"), File(root, "otra").list().orEmpty().toList())
        assertEquals(listOf("Niebla.epub", "Zalacaín.epub"), shared.list().orEmpty().sorted())
    }

    @Test
    fun eliminarVariosSoloBorraLosArchivosQueSeDigan() = runBlocking {
        val books = listOf("Marianela", "Niebla", "Zalacaín", "La Regenta").map { linked(it) }
        val own = File(dir, "privado.epub").apply { writeEpub("Pepita", "Autora", "Texto.") }
        insert(own.inputStream().use(ContentHasher::hash), "Pepita")
        dao.updateFile(dao.getAll().single { it.title == "Pepita" }.id, own.toUri().toString(), StorageLocation.PRIVATE)

        // Sin la casilla: el de dentro de Atril se borra y el de la carpeta se queda.
        withSelected(listOf(books[0], dao.getAll().single { it.title == "Pepita" })) { viewModel.deleteSelection(alsoExternal = false) }
        assertEquals(ImportedNotice(R.plurals.library_deleted, 2), withTimeout(10_000) { viewModel.imported.first { it != null } })
        viewModel.onNoticeShown()
        assertFalse(own.exists())
        assertTrue(File(shared, "Marianela.epub").exists())

        // Con la casilla: el que ya faltaba no cuenta como un fallo.
        assertTrue(File(shared, "Zalacaín.epub").delete())
        folder.refresh { _, _ -> }
        withSelected(books.subList(1, 3)) { viewModel.deleteSelection(alsoExternal = true) }
        assertEquals(ImportedNotice(R.plurals.library_deleted, 2), withTimeout(10_000) { viewModel.imported.first { it != null } })
        assertEquals(listOf("La Regenta.epub", "Marianela.epub"), shared.list().orEmpty().sorted())
        assertEquals(listOf("La Regenta"), withTimeout(10_000) { viewModel.books.first { it?.size == 1 } }?.map { it.title })
    }

    @Test
    fun loDeAntesSePreguntaUnaVezYSeMueve() = runBlocking {
        linked("Marianela")
        val own = File(dir, "privado.epub").apply { writeEpub("Niebla", "Autora", "Texto.") }
        insert(own.inputStream().use(ContentHasher::hash), "Niebla")
        dao.updateFile(dao.getAll().single { it.title == "Niebla" }.id, own.toUri().toString(), StorageLocation.PRIVATE)
        val outside = File(root, "otra/Zalacaín.epub").apply { writeEpub("Zalacaín", "Autora", "Texto.") }
        insert(outside.inputStream().use(ContentHasher::hash), "Zalacaín")
        dao.updateFile(dao.getAll().single { it.title == "Zalacaín" }.id, provider.uri("otra/Zalacaín.epub").toString(), StorageLocation.EXTERNAL)
        // Un libro de una copia restaurada, sin archivo: no hay nada que mover.
        insert("sin archivo", "Fortunata y Jacinta")
        val backup = "Atril 2026-12-01 09.10.zip"
        File(root, "otra/$backup").writeText("una copia")
        File(root, "otra/apuntes.txt").writeText("no es de Atril")
        store.edit { it[StorageSettings.OLD_BACKUP_TREE_URI] = provider.uri("otra").toString() }

        viewModel.findLeftovers()
        val found = requireNotNull(withTimeout(10_000) { viewModel.leftovers.first { it != null } })
        assertEquals(
            listOf(listOf("Niebla"), listOf("Zalacaín"), listOf(backup)),
            listOf(found.inApp.map { it.title }, found.elsewhere.map { it.title }, found.backups.map { it.name }),
        )

        viewModel.answerLeftovers(found)
        assertEquals(ImportedNotice(R.plurals.move_files_done, 3), withTimeout(10_000) { viewModel.imported.first { it != null } })
        assertEquals(listOf("Marianela.epub", "Niebla.epub", "Zalacaín.epub"), shared.list().orEmpty().sorted())
        assertEquals(listOf(backup), File(root, "respaldos").list().orEmpty().toList())
        assertEquals("una copia", File(root, "respaldos/$backup").readText())
        assertEquals(listOf("apuntes.txt"), File(root, "otra").list().orEmpty().toList())
        assertFalse(own.exists())
        assertTrue(settings.leftoversAsked.first())
    }

    @Test
    fun sinNadaDeAntesNoSePregunta() = runBlocking {
        linked("Niebla")
        viewModel.findLeftovers()
        withTimeout(10_000) { settings.leftoversAsked.first { it } }
        assertEquals(null, viewModel.leftovers.value)
    }

    @Test
    fun marcaElQueFaltaYVuelveSoloAunqueTengaOtroNombre() = runBlocking {
        val regenta = linked("La Regenta")
        restored("Niebla")
        folder.refresh { _, _ -> }
        assertEquals(emptySet<String>(), folder.missing.value)
        val before = dao.getAll()
        val aside = File(dir, "apartado.epub")
        assertTrue(File(shared, "La Regenta.epub").renameTo(aside))
        provider.opened.clear()

        assertEquals(0, folder.refresh { _, _ -> fail() })

        // Solo se marca: ni la ficha ni el progreso cambian, y el que sigue en `libros` no se abre para comprobarlo.
        assertEquals(setOf(regenta.fileUri), folder.missing.value)
        assertEquals(before, dao.getAll())
        assertFalse("Niebla.epub" in provider.opened)

        assertTrue(aside.renameTo(File(shared, "otro nombre.epub")))
        assertEquals(1, folder.refresh { _, _ -> })
        val back = dao.getAll().single { it.id == regenta.id }
        assertFalse(back.fileUri in folder.missing.value)
        assertEquals(File(shared, "otro nombre.epub") to 0.4, provider.file(back.fileUri.toUri()) to back.progression)
    }

    @Test
    fun sinPoderLeerLaCarpetaNoMarcaNinguno() = runBlocking {
        val book = linked("Niebla")
        assertTrue(File(shared, "Niebla.epub").renameTo(File(dir, "apartado.epub")))
        folder.refresh { _, _ -> }
        assertEquals(setOf(book.fileUri), folder.missing.value)

        val away = File(dir, "lejos")
        assertTrue(shared.renameTo(away))
        assertEquals(null, folder.refresh { _, _ -> fail() })
        assertEquals(emptySet<String>(), folder.missing.value)

        // Al volver la carpeta, con el archivo, sigue sin marca.
        assertTrue(File(dir, "apartado.epub").renameTo(File(away, "Niebla.epub")))
        assertTrue(away.renameTo(shared))
        assertEquals(0, folder.refresh { _, _ -> fail() })
        assertEquals(emptySet<String>(), folder.missing.value)
    }

    /** También si no se puede abrir la carpeta entera, como la de una tarjeta SD que se ha sacado (docs/11, P-1). */
    @Test
    fun marcaLosGuardadosFueraDeLibros() = runBlocking {
        val outside = File(root, "otra")
        File(outside, "Fuera.epub").writeEpub("Fuera", "Autora", "Texto.")
        insert("huella de fuera", "Fuera")
        val external = dao.getAll().single().id
        dao.updateFile(external, provider.uri("otra/Fuera.epub").toString(), StorageLocation.EXTERNAL)
        val inApp = File(dir, "privado.epub").apply { writeEpub("Dentro", "Autora", "Texto.") }
        insert("huella de dentro", "Dentro")
        dao.updateFile(dao.getAll().single { it.id != external }.id, inApp.toUri().toString(), StorageLocation.PRIVATE)
        folder.refresh { _, _ -> fail() }
        assertEquals(emptySet<String>(), folder.missing.value)

        val away = File(dir, "lejos")
        assertTrue(outside.renameTo(away) && inApp.delete())
        folder.refresh { _, _ -> fail() }
        assertEquals(setOf(provider.uri("otra/Fuera.epub").toString(), inApp.toUri().toString()), folder.missing.value)

        assertTrue(away.renameTo(outside))
        folder.refresh { _, _ -> fail() }
        assertEquals(setOf(inApp.toUri().toString()), folder.missing.value)
    }

    @Test
    fun buscarElArchivoSoloAceptaElSuyo() = runBlocking {
        val book = linked("Niebla")
        val own = File(root, "otra/copia.epub")
        assertTrue(File(shared, "Niebla.epub").renameTo(own))
        File(root, "otra/marianela.epub").writeEpub("Marianela", "Autora", "Texto.")
        folder.refresh { _, _ -> }

        assertEquals(
            ImportResult.Failed("marianela.epub", ImportFailure.NOT_THIS_BOOK),
            importer.import(provider.uri("otra/marianela.epub"), only = book),
        )
        assertEquals(listOf(book), dao.getAll())
        assertEquals(setOf(book.fileUri), folder.missing.value)
        assertEquals(emptyList<String>(), listOf(shared, File(dir, "cache")).flatMap { it.list().orEmpty().toList() })

        assertEquals(ImportResult.FileReplaced("copia.epub", "Niebla", book.id), importer.import(provider.uri("otra/copia.epub"), only = book))
        val found = dao.getAll().single()
        assertEquals(File(shared, "copia.epub") to 0.4, provider.file(found.fileUri.toUri()) to found.progression)
    }

    /** Vuelve a la misma dirección que se había marcado: la marca se quita sin esperar a otra revisión. */
    @Test
    fun alReponerElArchivoSeQuitaLaMarca() = runBlocking {
        val book = linked("Niebla")
        assertTrue(File(shared, "Niebla.epub").renameTo(File(root, "otra/Niebla.epub")))
        folder.refresh { _, _ -> }
        assertEquals(setOf(book.fileUri), folder.missing.value)

        importer.import(provider.uri("otra/Niebla.epub"), only = book)

        assertEquals(book.fileUri, dao.getAll().single().fileUri)
        assertEquals(emptySet<String>(), folder.missing.value)
    }

    @Test
    fun losParecidosSePreguntanJuntos() = runBlocking {
        val titles = listOf("Marianela", "Niebla", "La Regenta")
        titles.forEach { insert("huella de $it", it) }
        val editions = (titles + "Nuevo").map { title ->
            File(root, "otra/$title.epub").writeEpub(title, "Autora", "Otra edición de $title.")
            provider.uri("otra/$title.epub")
        }

        viewModel.import(editions)
        val asking = withTimeout(10_000) { viewModel.importState.first { it is ImportState.AskingSimilar } } as ImportState.AskingSimilar
        assertEquals(titles, asking.similar.map { it.existing.title })
        // El que no se parece a ninguno no espera a la respuesta.
        assertEquals(1, dao.getAll().count { it.title == "Nuevo" })

        viewModel.answerSimilar(setOf(editions[0], editions[2]))
        val finished = withTimeout(10_000) { viewModel.importState.first { it is ImportState.Finished } } as ImportState.Finished
        assertEquals(listOf(true, false, true, true), finished.results.map { it is ImportResult.Imported })
        assertEquals(ImportResult.Skipped("Niebla.epub", "Niebla"), finished.results[1])
        assertEquals(mapOf("Marianela" to 2, "Niebla" to 1, "La Regenta" to 2, "Nuevo" to 1), dao.getAll().groupingBy { it.title }.eachCount())
    }

    /** Como en la pantalla: se eligen y después se hace [action]. */
    private suspend fun withSelected(books: List<BookEntity>, action: () -> Unit) {
        val watching = settingsScope.launch { viewModel.selection.collect {} }
        books.forEach { viewModel.toggleSelection(it.id) }
        withTimeout(10_000) { viewModel.selection.first { it.size == books.size } }
        action()
        watching.cancel()
    }

    private suspend fun moveSelected(books: List<BookEntity>, folder: Uri) = withSelected(books) { viewModel.moveSelection(folder) }

    private suspend fun linked(title: String): BookEntity {
        restored(title)
        folder.refresh { _, _ -> }
        return dao.getAll().single { it.title == title }
    }

    /** El libro sigue en la carpeta y no queda ninguna copia, ni a medias, en la app ni en el destino. */
    private suspend fun assertNotMoved(book: BookEntity) {
        assertEquals(book, dao.getAll().single())
        assertTrue(File(shared, "${book.title}.epub").exists())
        assertEquals(emptyList<String>(), listOf("cache", "metanoia-atril/otra").flatMap { File(dir, it).list().orEmpty().toList() })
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
}
