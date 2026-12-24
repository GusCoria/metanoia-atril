package io.github.guscoria.metanoiaatril.data.book

import android.content.ContextWrapper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** La carpeta de Atril: se prepara una vez, se repone lo que falte y se sabe cuándo se perdió (docs/11). */
@RunWith(AndroidJUnit4::class)
class AtrilFolderTest {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(target.cacheDir, "atril-folder-test")
    private val shared = File(dir, "metanoia-atril")
    private val provider = FolderProvider(shared)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var settings: StorageSettings
    private lateinit var files: BookFiles
    private lateinit var folder: AtrilFolder

    @Before
    fun setUp() {
        dir.deleteRecursively()
        shared.mkdirs()
        val resolver = provider.resolver(target)
        val context = object : ContextWrapper(target) {
            override fun getContentResolver() = resolver
        }
        files = BookFiles(context)
        settings = StorageSettings(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "ajustes.preferences_pb") })
        folder = AtrilFolder(settings, files)
    }

    @After
    fun tearDown() {
        scope.cancel()
        dir.deleteRecursively()
    }

    private fun inside() = shared.list().orEmpty().sorted()

    @Test
    fun creaLoQueFaltaUnaSolaVez() = runBlocking {
        assertEquals(FolderState.MISSING, folder.state())
        settings.setCreatedFolder(provider.uri("creada"))
        assertEquals(FolderState.WITHOUT_PERMISSION, folder.state())

        assertTrue(folder.use(provider.tree))
        assertEquals(listOf("libros", "respaldos"), inside())
        val folders = requireNotNull(settings.folders.first())
        assertEquals(File(shared, "libros") to File(shared, "respaldos"), provider.file(folders.books) to provider.file(folders.backups))
        assertEquals(null, settings.createdFolder.first())

        // Comprobar a la vez desde varios sitios no crea otras.
        assertEquals(List(5) { FolderState.READY }, List(5) { async(Dispatchers.IO) { folder.state() } }.awaitAll())
        assertTrue(File(shared, "libros").delete())
        assertEquals(List(5) { FolderState.READY }, List(5) { async(Dispatchers.IO) { folder.state() } }.awaitAll())
        assertEquals(listOf("libros", "respaldos"), inside())
    }

    @Test
    fun usaLasQueYaHayYAvisaSiSePierde() = runBlocking {
        File(shared, "Libros").mkdir()
        File(shared, "respaldos").mkdir()
        File(shared, "Libros/Niebla.epub").writeText("de otra instalación")

        assertTrue(folder.use(provider.tree))
        assertEquals(listOf("Libros", "respaldos"), inside())
        assertEquals(listOf("Niebla.epub"), files.children(requireNotNull(settings.folders.first()).books)?.map { it.name })

        assertTrue(shared.renameTo(File(dir, "otro nombre")))
        assertEquals(FolderState.LOST, folder.state())
        assertFalse(folder.use(provider.tree))
        // No se olvida dónde estaba: puede ser una tarjeta SD que se ha sacado.
        assertTrue(File(dir, "otro nombre").renameTo(shared))
        assertEquals(FolderState.READY, folder.state())
    }

    @Test
    fun distingueLibrosDeLoDemasDeLaCarpeta() = runBlocking {
        assertTrue(folder.use(provider.tree))
        val books = requireNotNull(settings.folders.first()).books
        listOf("suelto.epub", "libros/uno.epub", "respaldos/dos.epub").forEach { File(shared, it).writeText("x") }
        File(shared, "libros/Clásicos").mkdir()
        File(shared, "libros/Clásicos/tres.epub").writeText("x")

        fun isIn(path: String) = files.isIn(book(provider.uri(path).toString()), books)
        assertEquals(
            listOf(false, true, false, true, false),
            listOf("suelto.epub", "libros/uno.epub", "respaldos/dos.epub", "libros/Clásicos/tres.epub", "libros-viejos/cuatro.epub").map(::isIn),
        )

        // Lo que se guarda va a `libros`, no a la carpeta elegida.
        val stored = requireNotNull(files.store(File(shared, "suelto.epub"), "Nuevo.epub", books))
        assertEquals(File(shared, "libros/Nuevo.epub"), provider.file(stored.uri))
    }

    private fun book(uri: String) = BookEntity(
        contentHash = uri, title = "Libro", authors = null, language = null, publisher = null,
        coverPath = null, storageLocation = StorageLocation.EXTERNAL, fileUri = uri, addedAt = 1,
    )
}
