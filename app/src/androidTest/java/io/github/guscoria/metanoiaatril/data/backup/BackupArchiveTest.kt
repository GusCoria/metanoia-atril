package io.github.guscoria.metanoiaatril.data.backup

import android.content.Context
import android.content.ContextWrapper
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.data.book.AtrilFolder
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.FolderProvider
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.db.CollectionEntity
import io.github.guscoria.metanoiaatril.data.db.FolderFileEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.settings.AtrilFolders
import io.github.guscoria.metanoiaatril.data.settings.HandledIntents
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import java.io.File
import java.io.RandomAccessFile
import java.time.LocalDateTime
import java.util.zip.ZipFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Usa su propia carpeta, base de datos y ajustes: no toca los datos del usuario. */
@RunWith(AndroidJUnit4::class)
class BackupArchiveTest {
    private lateinit var dir: File
    private lateinit var context: Context
    private lateinit var database: AtrilDatabase
    private lateinit var settings: DataStore<Preferences>
    private lateinit var archive: BackupArchive
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val copy get() = File(dir, "copia.zip")

    @Before
    fun setUp() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        dir = File(target.cacheDir, "backup-test").apply { deleteRecursively(); mkdirs() }
        context = object : ContextWrapper(target) {
            override fun getFilesDir() = File(dir, "files").apply { mkdirs() }
            override fun getCacheDir() = File(dir, "cache").apply { mkdirs() }
            override fun getApplicationContext(): Context = this
        }
        database = AtrilDatabase.build(target, File(dir, "prueba.db").path)
        settings = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "ajustes.preferences_pb") }
        archive = BackupArchive(context, database, settings, BookFiles(context))
    }

    @After
    fun tearDown() {
        scope.cancel()
        database.close()
        dir.deleteRecursively()
    }

    @Test
    fun guardaLosDatosLasLetrasYLasPortadas() = runBlocking {
        val cover = file("collection-covers/portada.jpg", "imagen")
        file("collection-covers/sin-usar.jpg", "de una colección borrada")
        file("fonts/Garamond.ttf", "letra")
        database.collectionDao().insert(CollectionEntity("c1", "Clásicos", "clasicos", 1, coverPath = cover.path))
        database.noteDao().insert(note("n1", "Sobre Niebla"))
        database.noteDao().insert(note("n2", "En la papelera").copy(deletedAt = 5))
        database.tagDao().run { addToNotes(obtain("Unamuno", "unamuno"), listOf("n1")) }
        database.folderFileDao().save(FolderFileEntity("content://x", 1, 1, "h", null, null))

        archive.write(copy)

        assertTrue(BackupArchive.isIntact(copy))
        ZipFile(copy).use { zip ->
            assertEquals(
                setOf("manifest.json", "atril.db", "settings.json", "notas.md", "collection-covers/portada.jpg", "fonts/Garamond.ttf"),
                zip.entries().asSequence().map { it.name }.toSet(),
            )
            assertEquals("letra", zip.text("fonts/Garamond.ttf"))
            val notes = zip.text("notas.md")
            assertTrue(notes, "Sobre Niebla" in notes && "Etiquetas: Unamuno" in notes)
            assertFalse(notes, "En la papelera" in notes)
            val counts = JSONObject(zip.text("manifest.json")).getJSONObject("counts")
            assertEquals(listOf(0, 1, 0, 0, 1, 1), listOf("books", "notes", "highlights", "bookmarks", "collections", "fonts").map(counts::getInt))
        }
        withCopiedDatabase { restored ->
            assertEquals("Sobre Niebla", restored.noteDao().get("n1")?.title)
            assertEquals(5L, restored.noteDao().get("n2")?.deletedAt)
            assertEquals(cover.path, restored.collectionDao().get("c1")?.coverPath)
            assertEquals(emptyList<FolderFileEntity>(), restored.folderFileDao().getAll())
        }
        // La base de datos original sigue igual y no queda nada temporal.
        assertEquals(1, database.folderFileDao().getAll().size)
        assertFalse(File(context.cacheDir, "backup-work").exists())
    }

    @Test
    fun loBorradoNoQuedaEnLaCopia() = runBlocking {
        database.noteDao().insert(note("n1", "x").copy(content = "SECRETO".repeat(500), deletedAt = 1))
        database.noteDao().deleteForever("n1")

        archive.write(copy)

        val bytes = ZipFile(copy).use { zip -> zip.getInputStream(zip.getEntry("atril.db")).use { it.readBytes() } }
        assertFalse("SECRETO" in bytes.toString(Charsets.ISO_8859_1))
    }

    @Test
    fun losAjustesVanPorTipoYSinLosDeEsteTelefono() = runBlocking {
        settings.edit {
            it[doublePreferencesKey("reader_font_size")] = 1.0
            it[stringSetPreferencesKey("reader_pinned_fonts")] = setOf("Garamond.ttf")
            it[StorageSettings.OLD_BOOKS_TREE_URI] = "content://libros"
            it[StorageSettings.OLD_BACKUP_TREE_URI] = "content://copias"
            it[HandledIntents.LAST_SIGNATURE] = "firma"
        }
        StorageSettings(settings).run {
            setFolders(AtrilFolders("content://libros".toUri(), "content://respaldos".toUri()))
            setCreatedFolder("content://creada".toUri())
            postponeFolder()
        }

        val json = BackupArchive.settingsJson(settings.data.first())

        assertEquals(setOf("double", "stringSet"), json.keys().asSequence().toSet())
        assertEquals(1.0, json.getJSONObject("double").getDouble("reader_font_size"), 0.0)
        assertEquals("Garamond.ttf", json.getJSONObject("stringSet").getJSONArray("reader_pinned_fonts").getString(0))
    }

    @Test
    fun laCopiaEsCorrectaAunqueSeEscribaMientrasTanto() = runBlocking {
        val writer = scope.launch {
            var i = 0
            // Numeradas: en una copia a medias faltaría alguna.
            while (isActive) database.noteDao().insert(note("n${i++}", "Nota $i").copy(content = "texto ".repeat(200)))
        }
        repeat(5) {
            archive.write(copy)
            assertTrue(BackupArchive.isIntact(copy))
            withCopiedDatabase { restored ->
                val ids = restored.noteDao().observeActive().first().map { it.id.drop(1).toInt() }.sorted()
                assertEquals(ids.indices.toList(), ids)
            }
        }
        writer.cancelAndJoin()
    }

    @Test
    fun unaCopiaCortadaOCambiadaNoVale() = runBlocking {
        database.noteDao().insert(note("n1", "Sobre Niebla"))
        archive.write(copy)
        val whole = copy.readBytes()

        copy.writeBytes(whole.copyOf(whole.size / 2))
        assertFalse(BackupArchive.isIntact(copy))

        copy.writeBytes(whole)
        val offset = whole.size / 3L
        RandomAccessFile(copy, "rw").use {
            it.seek(offset)
            val byte = it.read()
            it.seek(offset)
            it.write(byte xor 0xFF)
        }
        assertFalse(BackupArchive.isIntact(copy))

        copy.writeText("no es un zip")
        assertFalse(BackupArchive.isIntact(copy))
    }

    @Test
    fun sinCarpetaOCanceladaNoDejaNada() = runBlocking {
        val storage = StorageSettings(settings)
        val store = BackupStore(context, archive, BookFiles(context), storage, database.bookDao(), BackupLog(context), scope)
        store.create()
        store.creating.first { !it }
        assertEquals(BackupNotice.Failure.FOLDER_UNAVAILABLE, store.notice.value)

        val missing = "content://com.android.externalstorage.documents/tree/primary%3ANoExiste".toUri()
        storage.setFolders(AtrilFolders(missing, missing))
        assertEquals(null, store.folder.first().copies)
        store.dismissNotice()
        store.create()
        store.creating.first { !it }
        assertEquals(BackupNotice.Failure.FOLDER_UNAVAILABLE, store.notice.value)

        store.dismissNotice()
        store.create()
        store.cancel()
        store.creating.first { !it }
        // Sin carpeta termina enseguida: puede acabar antes de que llegue la cancelación.
        assertTrue(store.notice.value !is BackupNotice.Created)
        assertFalse(File(context.cacheDir, "backup.zip").exists() || File(context.cacheDir, "backup-work").exists())
    }

    @Test
    fun seGuardaEnRespaldosYLaRestauradaNoSeRepite() = runBlocking {
        val shared = File(dir, "metanoia-atril").apply { mkdirs() }
        val provider = FolderProvider(shared)
        val resolver = provider.resolver(context)
        val withFolder = object : ContextWrapper(context) {
            override fun getContentResolver() = resolver
        }
        val files = BookFiles(withFolder)
        val storage = StorageSettings(settings)
        val store = BackupStore(withFolder, archive, files, storage, database.bookDao(), BackupLog(context), scope)
        archive.write(copy)
        val date = LocalDateTime.of(2026, 12, 1, 9, 10)

        // Sin carpeta no hay dónde guardarla, y no es un fallo.
        assertTrue(store.keep(copy, date))
        assertTrue(AtrilFolder(storage, files).use(provider.tree))

        store.create()
        store.creating.first { !it }
        assertEquals(BackupNotice.Created(), store.notice.value)
        assertTrue(store.keep(copy, date))
        assertTrue(store.keep(copy, date))
        val names = File(shared, "respaldos").list().orEmpty().sorted()
        assertEquals(listOf(2, "Atril 2026-12-01 09.10.zip"), listOf(names.size, names.first()))
        assertEquals(names, store.folder.first().copies?.map { it.name }?.sorted())

        assertTrue(shared.deleteRecursively())
        assertFalse(store.keep(copy, date))
        assertEquals(null, store.folder.first().copies)
    }

    private fun note(id: String, title: String) =
        NoteEntity(id, null, null, null, null, null, null, null, title = title, createdAt = 1, modifiedAt = 1)

    private fun file(path: String, text: String) = File(context.filesDir, path).apply { parentFile?.mkdirs(); writeText(text) }

    private fun ZipFile.text(name: String) = getInputStream(getEntry(name)).use { it.readBytes().decodeToString() }

    /** Abierta con Room, que comprueba que el esquema es el suyo. */
    private suspend fun withCopiedDatabase(block: suspend (AtrilDatabase) -> Unit) {
        val file = File(dir, "restaurada.db").apply { delete() }
        ZipFile(copy).use { zip -> zip.getInputStream(zip.getEntry("atril.db")).use { input -> file.outputStream().use { input.copyTo(it) } } }
        val restored = Room.databaseBuilder(context, AtrilDatabase::class.java, file.path).build()
        try {
            block(restored)
        } finally {
            restored.close()
        }
    }
}
