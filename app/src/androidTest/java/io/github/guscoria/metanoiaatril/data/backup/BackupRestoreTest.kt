package io.github.guscoria.metanoiaatril.data.backup

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.net.Uri
import android.system.ErrnoException
import android.system.OsConstants
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.AtrilFolder
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.BookFolder
import io.github.guscoria.metanoiaatril.data.book.BookImporter
import io.github.guscoria.metanoiaatril.data.book.BookMover
import io.github.guscoria.metanoiaatril.data.book.ContentHasher
import io.github.guscoria.metanoiaatril.data.book.FolderProvider
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.book.writeEpub
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.CollectionBookEntity
import io.github.guscoria.metanoiaatril.data.db.CollectionEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.db.Snapshot
import io.github.guscoria.metanoiaatril.data.db.toVersion
import io.github.guscoria.metanoiaatril.data.dictionary.Dictionary
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryStore.Companion.DICTIONARIES
import io.github.guscoria.metanoiaatril.data.dictionary.dictionariesOf
import io.github.guscoria.metanoiaatril.data.dictionary.toJson
import io.github.guscoria.metanoiaatril.data.font.FontStore
import io.github.guscoria.metanoiaatril.data.highlight.HIGHLIGHT_COLORS
import io.github.guscoria.metanoiaatril.data.highlight.HighlightRepository
import io.github.guscoria.metanoiaatril.data.highlight.colorCode
import io.github.guscoria.metanoiaatril.data.highlight.colorOf
import io.github.guscoria.metanoiaatril.data.reading.Goal
import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import io.github.guscoria.metanoiaatril.data.settings.GoalSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import io.github.guscoria.metanoiaatril.data.settings.ReaderTheme
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Dos «teléfonos», cada uno con su carpeta, su base de datos y sus ajustes: no toca los datos del usuario. */
@RunWith(AndroidJUnit4::class)
class BackupRestoreTest {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(target.cacheDir, "restore-test")
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val zip get() = File(root, "copia.zip")
    private lateinit var old: Phone
    private lateinit var new: Phone

    private inner class Phone(name: String) {
        val dir = File(root, name).apply { mkdirs() }
        /** Su carpeta de Atril. */
        val shared = File(dir, "metanoia-atril").apply { mkdirs() }
        val provider = FolderProvider(shared)
        private val resolver = provider.resolver(target)
        val context = object : ContextWrapper(target) {
            override fun getFilesDir() = File(dir, "files").apply { mkdirs() }
            override fun getCacheDir() = File(dir, "cache").apply { mkdirs() }
            override fun getApplicationContext(): Context = this
            override fun getContentResolver() = resolver
        }
        val database = AtrilDatabase.build(target, File(dir, "atril.db").path)
        val dao = database.backupDao()
        val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "ajustes.preferences_pb") }
        val reader = ReaderSettingsRepository(store)
        val goals = GoalSettings(store)
        val files = BookFiles(context)
        val archive = BackupArchive(context, database, store, files)
        val storage = StorageSettings(store)
        val books = database.bookDao()
        val log = BackupLog(context)
        val backups = BackupStore(context, archive, files, storage, books, log, scope)
        val automatic = AutomaticBackups(archive, database, backups, storage, log, scope)
        private val opener = EpubOpener(context, FontStore(context, files))
        private val folder = BookFolder(context, storage, books, database.folderFileDao(), files, opener)
        private val importer = BookImporter(books, files, opener, storage)
        val restore = BackupRestore(
            context, archive, database, store, reader, files, FontStore(context, files), backups, storage, folder, BookMover(books, files), importer, log, scope,
        )

        suspend fun useFolder() = assertTrue(AtrilFolder(storage, files).use(provider.tree))

        fun shared(folder: String) = File(shared, folder).list().orEmpty().sorted()

        /** Un libro de verdad en `libros`, leído al 40 %. */
        suspend fun addBook(title: String) {
            val file = File(shared, "libros/$title.epub").apply { writeEpub(title, "Autora", "Texto de $title.", cover = true) }
            val hash = file.inputStream().use(ContentHasher::hash)
            val uri = provider.uri("libros/$title.epub").toString()
            books.insert(BookEntity(0, hash, title, "Autora", null, null, null, StorageLocation.EXTERNAL, uri, 1, lastReadAt = 5, progression = 0.4))
        }

        /** Crea una copia con los libros y la deja en [zip]. */
        suspend fun backUpBooks(): BackupNotice? {
            backups.setIncludeBooks(true)
            backups.create()
            backups.creating.first { !it }
            File(shared, "respaldos").listFiles().orEmpty().singleOrNull()?.copyTo(zip, overwrite = true)
            return backups.notice.value.also { backups.dismissNotice() }
        }

        /** Las automáticas de `respaldos`: el mes y cuántos libros lleva cada una. */
        fun automaticInFolder() = backups.automaticIn(Uri.parse(provider.uri("respaldos").toString())).map { it.createdAt.monthValue to it.books }

        suspend fun titlesWithFile() = books.getAll().filter { it.hasFile && files.isReadable(Uri.parse(it.fileUri)) }.map { it.title }.sorted()

        fun file(path: String) = File(context.filesDir, path).apply { parentFile?.mkdirs() }

        fun names(folder: String) = File(context.filesDir, folder).list().orEmpty().sorted()

        suspend fun open(file: File = zip, password: String? = null) = restore.open(Uri.fromFile(file), password)

        suspend fun apply(backup: OpenedBackup, recover: Boolean = false, settings: Boolean = false, fromCopy: Set<String> = emptySet()): RestoreNotice? {
            restore.restore(backup, recover, settings, fromCopy)
            return finished()
        }

        suspend fun undo(): RestoreNotice? {
            restore.undo()
            return finished()
        }

        private suspend fun finished(): RestoreNotice? {
            restore.working.first { !it }
            return restore.notice.value.also { restore.dismissNotice() }
        }
    }

    @Before
    fun setUp() {
        root.deleteRecursively()
        old = Phone("viejo")
        new = Phone("nuevo")
    }

    @After
    fun tearDown() {
        scope.cancel()
        old.database.close()
        new.database.close()
        root.deleteRecursively()
    }

    @Test
    fun enOtroTelefonoVuelveTodoMenosLosEpub() = runBlocking {
        old.fill()
        old.archive.write(zip)

        val backup = requireNotNull(new.open())
        assertTrue(backup.here.isEmpty)
        assertEquals(1, backup.fontCount)
        assertEquals(RestoreNotice.Restored(unavailable = 1), new.apply(backup, settings = true))

        val rows = new.dao.read()
        val book = rows.books.single()
        assertEquals(listOf("Niebla", 0.42, "", null), book.run { listOf(title, progression, fileUri, coverPath) })
        assertEquals(old.dao.read().run { notes to tags.map { it.name } }, rows.run { notes to tags.map { it.name } })
        assertEquals(listOf(CollectionBookEntity("c1", "h1")), rows.collectionBooks)
        // La portada de la colección está en este teléfono, con otro nombre.
        val cover = File(requireNotNull(rows.collections.single().coverPath))
        assertEquals(new.file("collection-covers/x").parentFile, cover.parentFile)
        assertArrayEquals(old.file("collection-covers/c.jpg").readBytes(), cover.readBytes())
        assertEquals(listOf("Garamond.ttf"), new.names("fonts"))
        val settings = new.reader.settings.first()
        assertEquals(listOf(ReaderTheme.SEPIA, "Garamond.ttf", mapOf("Garamond.ttf" to "Garamond")), settings.run { listOf(theme, font, importedFonts) })
        // Los permisos de carpetas del otro teléfono no se trasladan, y no queda nada temporal.
        assertNull(new.store.data.first()[StorageSettings.OLD_BOOKS_TREE_URI])
        assertEquals(emptyList<String>(), listOf("restore", "backup-work").filter { File(new.context.cacheDir, it).exists() })
    }

    @Test
    fun lasMetasVuelvenSoloConLosAjustes() = runBlocking {
        val today = LocalDate.now()
        val month = Goal(ofTime = false, StatsPeriod.of(today, byYear = false))
        val year = Goal(ofTime = true, StatsPeriod.of(today, byYear = true))
        val next = Goal(ofTime = false, StatsPeriod(month.period.end, byYear = false))
        old.fill()
        // Una copia de la 0.3.64: la meta del mes, sin decir cuál.
        old.store.edit { it[intPreferencesKey("goal_books_month")] = 12 }
        old.archive.write(zip)
        new.goals.set(listOf(month), 3)
        new.goals.set(listOf(year), 50)
        val all = suspend { new.goals.goals.first().let { goals -> listOf(month, next, year).map { goals[it] } } }

        new.apply(requireNotNull(new.open()))
        assertEquals(listOf(3, null, 50), all())

        new.apply(requireNotNull(new.open()), settings = true)
        assertEquals("Vale solo para este mes; la que solo está aquí se queda", listOf(12, null, 50), all())
    }

    @Test
    fun deshacerDejaTodoComoEstaba() = runBlocking {
        old.fill()
        old.archive.write(zip)
        new.dao.write(
            Snapshot(
                books = listOf(book("h1", "Niebla", 0.1, lastReadAt = 1), book("h2", "La Regenta", 0.5, lastReadAt = 1)),
                notes = listOf(note("mia", "Mía"), note("n1", "Otra versión")),
                collections = listOf(CollectionEntity("mia", "Viajes", "viajes", 1, new.cover("collection-covers/mia.jpg").path)),
            ),
        )
        // La misma letra con otro nombre de archivo, y otra distinta con el de la copia.
        new.font("fonts/Newsreader.ttf")
        new.reader.update { it.copy(theme = ReaderTheme.DARK, importedFonts = mapOf("Newsreader.ttf" to "Mi letra")) }
        new.store.edit { it[StorageSettings.OLD_BACKUP_TREE_URI] = "content://mis-copias" }
        val before = new.dao.read()
        val settings = new.store.data.first()

        assertEquals(RestoreNotice.Restored(unavailable = 0), new.apply(requireNotNull(new.open()), settings = true, fromCopy = setOf("n1")))
        val merged = new.dao.read()
        assertEquals(setOf("mia", "c1"), merged.collections.map { it.id }.toSet())
        assertEquals("Sobre Niebla", merged.notes.single { it.id == "n1" }.title)
        assertEquals("file:///h1", merged.books.first { it.contentHash == "h1" }.fileUri)
        // No se duplica: ya estaba, con otro nombre.
        assertEquals(listOf("Newsreader.ttf"), new.names("fonts"))
        assertEquals("Newsreader.ttf", new.reader.settings.first().font)
        assertEquals("content://mis-copias", new.store.data.first()[StorageSettings.OLD_BACKUP_TREE_URI])
        assertEquals(2, new.names("collection-covers").size)
        assertNotNull(new.restore.undoable.first())

        // Después: se importa otro libro, se borra una nota y se cambia la portada de una colección.
        new.dao.saveBooks(listOf(book("h3", "Marianela", 0.0)))
        new.database.noteDao().run { setDeleted("mia", 1); deleteForever("mia") }
        new.file("collection-covers/mia.jpg").delete()

        assertEquals(RestoreNotice.Undone, new.undo())
        val after = new.dao.read()
        assertEquals(before.books, after.books.filter { it.contentHash != "h3" })
        assertEquals("Marianela", after.books.single { it.contentHash == "h3" }.title)
        assertEquals(before.copy(books = emptyList()), after.copy(books = emptyList()))
        assertEquals(settings, new.store.data.first())
        assertEquals(listOf("mia.jpg") to listOf("Newsreader.ttf"), new.names("collection-covers") to new.names("fonts"))
        assertNull(new.restore.undoable.first())
    }

    @Test
    fun alDeshacerElLibroImportadoDespuesSeQuedaSinLoQueTrajoLaCopia() = runBlocking {
        old.fill()
        old.dao.read().books.single().let { old.dao.saveBooks(listOf(it.copy(favorite = true, finishedAt = 6, locatorJson = "{}", ttsLocatorJson = "{}"))) }
        old.archive.write(zip)
        new.apply(requireNotNull(new.open()))
        // Se importa su EPUB: el libro de la copia recupera archivo y portada.
        val restored = new.dao.read().books.single()
        assertEquals(listOf(0.42, true, 6L), restored.run { listOf(progression, favorite, finishedAt) })
        new.database.bookDao().run {
            updateFile(restored.id, "file:///h1", StorageLocation.PRIVATE)
            setCover(restored.id, "/covers/h1.jpg")
        }

        assertEquals(RestoreNotice.Undone, new.undo())
        assertEquals(listOf(book("h1", "Niebla", 0.0).copy(id = restored.id)), new.dao.read().books)
    }

    @Test
    fun losDiccionariosDeLaCopiaSeAnadenALosDeAqui() = runBlocking {
        fun dictionary(name: String, active: Boolean, from: String = "es") = Dictionary(UUID.randomUUID().toString(), name, from, "es", "", 1, 1, "", active)
        suspend fun Phone.has(vararg dictionaries: Dictionary) = store.edit { it[DICTIONARIES] = dictionaries.toList().toJson() }
        suspend fun Phone.list() = dictionariesOf(store.data.first()[DICTIONARIES]).map { it.name to it.active }
        old.fill()
        old.has(dictionary("Mismo", active = false), dictionary("De la copia", active = true), dictionary("Traducción", active = true, from = "en"))
        old.archive.write(zip)
        val mine = dictionary("Mismo", active = true)
        new.has(mine)

        assertEquals(RestoreNotice.Restored(unavailable = 1), new.apply(requireNotNull(new.open()), settings = true))
        assertEquals(listOf("Mismo" to true, "De la copia" to false), new.list())

        // Uno instalado después de restaurar, con su archivo, se queda al deshacer; el que trajo la copia, no.
        val later = dictionary("Posterior", active = false)
        new.file("dictionaries/${later.id}").writeText("x")
        // El de traducción que ya estaba tampoco se pierde: lo elimina el usuario.
        val translation = dictionary("Mi traducción", active = true, from = "en")
        new.file("dictionaries/${translation.id}").writeText("x")
        new.has(mine, dictionary("De la copia", active = false), later, translation)
        assertEquals(RestoreNotice.Undone, new.undo())
        assertEquals(listOf("Mismo" to true, "Posterior" to false, "Mi traducción" to true), new.list())
    }

    @Test
    fun losColoresPropiosSeCombinanAunqueNoSeRestaurenLosAjustes() = runBlocking {
        fun Phone.colors() = HighlightRepository(database.highlightDao(), store)
        suspend fun Phone.list() = colors().ownColors.first().map(::colorCode)
        old.fill()
        listOf("AA0000", "00AA00", "0000AA").forEach { old.colors().addOwnColor(colorOf(it)) }
        old.archive.write(zip)
        listOf("00AA00", "111111", "222222", "333333").forEach { new.colors().addOwnColor(colorOf(it)) }

        new.apply(requireNotNull(new.open()), settings = false)
        assertEquals(listOf("0000AA", "00AA00", "111111", "222222", "333333"), new.list())
        new.undo()
        assertEquals(listOf("00AA00", "111111", "222222", "333333"), new.list())

        new.apply(requireNotNull(new.open()), settings = true)
        assertEquals(listOf("0000AA", "00AA00", "111111", "222222", "333333"), new.list())
        // Uno nuevo con la lista llena sustituye al más antiguo; repetir uno, o uno de la paleta, no cambia nada.
        listOf("444444", "444444", colorCode(HIGHLIGHT_COLORS[1])).forEach { new.colors().addOwnColor(colorOf(it)) }
        new.colors().removeOwnColor(colorOf("111111"))
        assertEquals(listOf("00AA00", "222222", "333333", "444444"), new.list())
    }

    @Test
    fun siAlgoFallaNoCambiaNada() = runBlocking {
        old.fill()
        old.archive.write(zip)
        new.dao.write(Snapshot(notes = listOf(note("mia", "Mía"))))
        new.reader.update { it.copy(theme = ReaderTheme.DARK) }
        val before = new.dao.read()
        val settings = new.store.data.first()
        val backup = requireNotNull(new.open())
        // Falla al final, con los libros, las notas y las letras ya escritos.
        new.database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER falla BEFORE INSERT ON collection_books BEGIN SELECT RAISE(ABORT, 'a propósito'); END",
        )

        assertEquals(RestoreNotice.Failure.NOT_RESTORED, new.apply(backup, settings = true))
        assertEquals(before, new.dao.read())
        assertEquals(settings, new.store.data.first())
        assertEquals(emptyList<String>() to emptyList<String>(), new.names("fonts") to new.names("collection-covers"))
        assertNull(new.restore.undoable.first())
    }

    @Test
    fun laMismaCopiaDosVecesNoDuplicaNada() = runBlocking {
        old.fill()
        old.archive.write(zip)
        new.apply(requireNotNull(new.open()))
        val once = new.dao.read()
        val covers = new.names("collection-covers")
        val fonts = new.names("fonts")

        new.apply(requireNotNull(new.open()))
        assertEquals(once, new.dao.read())
        assertEquals(covers to fonts, new.names("collection-covers") to new.names("fonts"))
    }

    @Test
    fun rechazaLoQueNoEsUnaCopiaValida() = runBlocking {
        old.fill()
        old.archive.write(zip)
        val good = zip.readBytes()

        suspend fun assertRejected(case: String, reason: RestoreNotice) {
            new.restore.dismissNotice()
            assertNull(case, new.open())
            assertEquals(case, reason, new.restore.notice.value)
        }

        zip.writeText("no es un zip")
        assertRejected("otro archivo", RestoreNotice.Failure.NOT_VALID)
        zip.writeBytes(good.copyOf(good.size / 2))
        assertRejected("cortada", RestoreNotice.Failure.NOT_VALID)
        assertEquals(RestoreNotice.Failure.NOT_READ, run { new.open(File(root, "no-existe.zip")); new.restore.notice.value })

        // Copias con el manifiesto en regla, hechas a propósito para hacer daño.
        zip.writeBytes(good)
        tamper(manifest = { put("schema", 99) })
        assertRejected("más nueva", RestoreNotice.Failure.NEWER)
        zip.writeBytes(good)
        tamper(extra = mapOf("../../databases/atril.db" to "x".toByteArray()))
        assertRejected("sale de su carpeta", RestoreNotice.Failure.NOT_VALID)
        for ((case, database) in listOf("base ilegible" to "no es una base de datos".repeat(500).toByteArray(), "base vacía" to ByteArray(0))) {
            zip.writeBytes(good)
            tamper(extra = mapOf("atril.db" to database))
            assertRejected(case, RestoreNotice.Failure.NOT_VALID)
        }
        zip.writeBytes(good)
        // Guardado así, Atril fallaría cada vez que se abriera.
        tamper(extra = mapOf("settings.json" to """{"string": {"reader_font_size": "grande"}}""".toByteArray()))
        assertRejected("ajuste de otro tipo", RestoreNotice.Failure.NOT_VALID)
        zip.writeBytes(good)
        tamper(extra = mapOf("settings.json" to """{"string": {"highlight_own_colors": "rojo"}}""".toByteArray()))
        assertRejected("color que no lo es", RestoreNotice.Failure.NOT_VALID)
        assertEquals(Snapshot(), new.dao.read())

        // Una letra o una portada que no lo son se quedan fuera, sin estropear el resto.
        zip.writeBytes(good)
        tamper(extra = mapOf("fonts/Garamond.ttf" to "no es una letra".toByteArray(), "collection-covers/c.jpg" to "no es una imagen".toByteArray()))
        val backup = requireNotNull(new.open())
        assertEquals(0 to null, backup.fontCount to backup.data.collections.single().coverPath)
        assertEquals(RestoreNotice.Restored(1), new.apply(backup, settings = true))
        assertEquals("ORIGINAL", new.reader.settings.first().font)
    }

    @Test
    fun unaCopiaEnormeSeCorta() = runBlocking {
        old.archive.write(zip)
        tamper(extra = mapOf("settings.json" to ByteArray(5 * 1024 * 1024) { ' '.code.toByte() }))
        assertFalse(BackupArchive.isIntact(zip))
    }

    @Test
    fun aceptaUnaCopiaDeLaBaseAnterior() = runBlocking {
        old.fill()
        old.archive.write(zip)
        // La 16 no tenía las marcas de lo borrado; lo demás es igual.
        downgrade(16) { db ->
            db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'trigger'", null).use { cursor ->
                val triggers = buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
                triggers.forEach { db.execSQL("DROP TRIGGER $it") }
            }
            db.execSQL("DROP TABLE deletions")
        }
        assertEquals(listOf("Niebla"), requireNotNull(new.open()).data.books.map { it.title })
    }

    /** Hasta la 17, una nota creada desde un libro se podía cambiar a otro o quedarse sin él (RF-NOT-006). */
    @Test
    fun lasNotasCambiadasDeUnaCopiaAnteriorVuelvenASuLibro() = runBlocking {
        val original = NoteEntity(
            "n1", "h1", "Niebla", null, "XXXI", "Cita", """{"href":"31.xhtml"}""", 240, "Cita", createdAt = 1, modifiedAt = 1,
            linkedBookHash = "h1", linkedBookTitle = "Niebla", linkedChapter = "XXXI",
        )
        val moved = original.copy(linkedBookHash = "h2", linkedBookTitle = "La Regenta", linkedChapter = "II", linkedChapterHref = "2.xhtml")
        val alone = original.copy(id = "n2", linkedBookHash = null, linkedBookTitle = null, linkedChapter = null)
        old.dao.write(Snapshot(books = listOf(book("h1", "Niebla", 0.0), book("h2", "La Regenta", 0.0)), notes = listOf(moved, alone)))
        old.archive.write(zip)
        downgrade(17)
        val back = listOf(original, original.copy(id = "n2"))

        val backup = requireNotNull(new.open())
        assertEquals(back, backup.data.notes)
        // Aquí ese libro está eliminado: llegan a la espera de permiso (RF-NOT-018).
        new.dao.write(Snapshot(books = listOf(book("h1", "Niebla", 0.0).copy(deletedAt = System.currentTimeMillis()))))
        new.apply(requireNotNull(new.open()))
        assertEquals(back.map { it.copy(linkSuspended = true) }, new.dao.read().notes)
    }

    /** Si se añade una tabla, hay que añadirla a [Snapshot] y a BackupDao: si no, restaurar la perdería. */
    @Test
    fun laCopiaCuentaConTodasLasTablas() {
        val tables = new.database.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { cursor ->
            buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
        } - setOf("android_metadata", "room_master_table", "sqlite_sequence", "folder_files")
        assertEquals(
            setOf(
                "books", "reading_sessions", "finished_readings", "tags", "notes", "note_tags", "highlights", "bookmarks", "collections", "collection_books", "deletions",
            ),
            tables,
        )
        assertEquals(tables.size, Snapshot::class.java.declaredFields.count { it.type == List::class.java })
    }

    @Test
    fun losLibrosVuelvenConSuArchivoYSinDuplicarNiGuardarOtraVezLaCopia() = runBlocking {
        old.useFolder()
        listOf("Marianela", "Niebla", "Zalacaín").forEach { old.addBook(it) }
        old.books.insert(book("sin-archivo", "La Regenta", 0.2).copy(fileUri = "", coverPath = null))
        assertEquals(BooksToBackUp(3, File(old.shared, "libros").listFiles().orEmpty().sumOf { it.length() }), old.backups.books.first())

        assertEquals(BackupNotice.Created(books = 3, withoutFile = 1), old.backUpBooks())
        assertEquals(3, old.backups.folder.first().copies?.single()?.books)

        new.useFolder()
        // Uno ya está en la carpeta, con otro nombre: se vincula en vez de guardarse otra vez.
        File(old.shared, "libros/Niebla.epub").copyTo(File(new.shared, "libros/mi niebla.epub"))
        val backup = requireNotNull(new.open())
        assertEquals(3 to emptySet<String>(), backup.books.size to backup.present)
        assertEquals(RestoreNotice.Restored(unavailable = 1, books = 3), new.apply(backup))
        assertEquals(listOf("Marianela.epub", "Zalacaín.epub", "mi niebla.epub"), new.shared("libros"))
        assertEquals(emptyList<String>(), new.shared("respaldos"))
        val restored = new.books.getAll().filter { it.hasFile }
        assertTrue(restored.all { it.progression == 0.4 && File(requireNotNull(it.coverPath)).exists() && it.storageLocation == StorageLocation.EXTERNAL })
        // Room deja un archivo de bloqueo, vacío.
        assertEquals(emptyList<File>(), new.context.cacheDir.walk().filter { it.isFile && it.length() > 0 }.toList())

        // Otra vez: no toca los que ya están.
        val again = requireNotNull(new.open())
        assertEquals(3, again.present.size)
        assertEquals(RestoreNotice.Restored(unavailable = 1), new.apply(again))
        assertEquals(3, new.shared("libros").size)
        // Al deshacer, los archivos se quedan (L-6): se deshace la segunda, que no los trajo.
        assertEquals(RestoreNotice.Undone, new.undo())
        assertEquals(listOf("Marianela", "Niebla", "Zalacaín"), new.titlesWithFile())
    }

    @Test
    fun siLosLibrosSeQuedanAMediasLosDatosEstanYOtraVezContinua() = runBlocking {
        old.useFolder()
        listOf("Marianela", "Niebla", "Zalacaín").forEach { old.addBook(it) }
        old.backUpBooks()
        new.useFolder()

        new.provider.fullAt = "Niebla.epub"
        assertEquals(RestoreNotice.Restored(unavailable = 2, books = 1, stopped = BooksStopped.NO_SPACE), new.apply(requireNotNull(new.open())))
        assertEquals(3, new.books.getAll().size)
        assertEquals(listOf("Marianela.epub"), new.shared("libros"))

        new.provider.fullAt = null
        // Se cancela al guardar el siguiente: ese termina, porque ya estaba leído.
        new.provider.onOpen = { if (it == "Niebla.epub") new.restore.cancelBooks() }
        assertEquals(RestoreNotice.Restored(unavailable = 1, books = 1, stopped = BooksStopped.CANCELLED), new.apply(requireNotNull(new.open())))
        new.provider.onOpen = {}
        assertEquals(RestoreNotice.Restored(unavailable = 0, books = 1), new.apply(requireNotNull(new.open())))
        assertEquals(listOf("Marianela", "Niebla", "Zalacaín"), new.titlesWithFile())
    }

    @Test
    fun crearConLibrosNoDejaNadaAMediasYSaltaElQueCambio() = runBlocking {
        old.useFolder()
        listOf("Marianela", "Niebla").forEach { old.addBook(it) }
        // Se cancela con la copia ya empezada en la carpeta.
        old.provider.onOpen = { if (it == "Niebla.epub" && old.shared("respaldos").isNotEmpty()) old.backups.cancel() }
        assertNull(old.backUpBooks())
        assertEquals(emptyList<String>(), old.shared("respaldos"))
        old.provider.onOpen = {}

        // La app se cerró a la mitad: al mirar la carpeta otra vez, se borra lo que quedó y nada más.
        File(old.shared, "respaldos/Atril 2026-12-01 09.10.zip.parcial").writeText("a medias")
        File(old.shared, "respaldos/mío.parcial").writeText("del usuario")
        BackupStore(old.context, old.archive, old.files, old.storage, old.books, old.log, scope).folder.first()
        assertEquals(listOf("mío.parcial"), old.shared("respaldos"))
        File(old.shared, "respaldos/mío.parcial").delete()

        // Editado con otro programa: ya no es el que se importó. Va sin archivo y los demás, bien.
        File(old.shared, "libros/Marianela.epub").appendText("cambiado")
        assertEquals(BackupNotice.Created(books = 1, withoutFile = 1), old.backUpBooks())
        assertEquals(1, old.shared("respaldos").size)
        new.useFolder()
        assertEquals(RestoreNotice.Restored(unavailable = 1, books = 1), new.apply(requireNotNull(new.open())))
        assertEquals(listOf("Niebla"), new.titlesWithFile())
    }

    @Test
    fun unaAutomaticaAlMesConLosLibrosSoloEnLaUltima() = runBlocking {
        old.useFolder()
        old.backups.setIncludeBooks(true)
        val start = LocalDateTime.of(2026, 8, 5, 9, 10)
        // Vacío no hay nada que guardar.
        old.automatic.run(start)
        assertEquals(emptyList<BackupFile>(), old.backups.automaticInside())

        old.addBook("Marianela")
        File(old.shared, "respaldos/Atril 2020-01-01 09.10.zip").writeText("manual")
        (0L..4L).forEach { month ->
            old.automatic.run(start.plusMonths(month))
            old.automatic.run(start.plusMonths(month).plusDays(3))
        }
        assertEquals(listOf(12, 11, 10, 9), old.backups.automaticInside().map { it.createdAt.monthValue })
        assertEquals(listOf(12 to 1, 11 to 0, 10 to 0, 9 to 0), old.automaticInFolder())
        val folder = old.backups.folder.first()
        assertEquals(listOf(1, 0, 0, 0), folder.automatic.map { it.books })
        assertEquals("Atril 2020-01-01 09.10.zip", folder.copies?.single()?.name)
        assertEquals(LogEvent.OLDEST_DELETED, old.log.entries.first().first().event)

        // La anterior, ya sin sus libros, sigue sirviendo. Una de dentro no se guarda otra vez en la carpeta.
        new.useFolder()
        val november = old.backups.automaticIn(Uri.parse(old.provider.uri("respaldos").toString())).first { it.createdAt.monthValue == 11 }
        old.provider.file(november.uri).copyTo(zip)
        assertEquals("Marianela", requireNotNull(new.open()).data.books.single().title)
        val before = old.shared("respaldos")
        assertEquals(RestoreNotice.Restored(unavailable = 0), old.apply(requireNotNull(old.restore.open(old.backups.automaticInside().first().uri))))
        assertEquals(before, old.shared("respaldos"))

        // Borrada por el usuario, no vuelve este mes.
        old.provider.file(old.backups.automaticIn(Uri.parse(old.provider.uri("respaldos").toString())).first().uri).delete()
        old.automatic.run(start.plusMonths(4).plusDays(9))
        assertEquals(listOf(11, 10, 9), old.automaticInFolder().map { it.first })
    }

    @Test
    fun lasAutomaticasConservanSuContrasena() = runBlocking {
        old.useFolder()
        old.addBook("Marianela")
        old.backups.setIncludeBooks(true)
        old.backups.setPassword("primera")
        old.automatic.run(LocalDateTime.of(2026, 10, 1, 9, 10))
        old.automatic.run(LocalDateTime.of(2026, 11, 1, 9, 10))
        val october = old.backups.automaticIn(Uri.parse(old.provider.uri("respaldos").toString())).last()
        assertEquals(0 to true, october.books to october.encrypted)
        old.provider.file(october.uri).copyTo(zip)
        assertNull(new.open())
        assertEquals("Marianela", requireNotNull(new.open(password = "primera")).data.books.single().title)

        // Con otra contraseña no se puede rehacer la de noviembre: se queda como está, con sus libros.
        old.backups.setPassword("segunda")
        old.automatic.run(LocalDateTime.of(2026, 12, 1, 9, 10))
        assertEquals(listOf(12 to 1, 11 to 1, 10 to 0), old.automaticInFolder())
    }

    @Test
    fun losLibrosNuncaDejanElMesSinCopia() = runBlocking {
        File(old.shared, "libros").mkdirs()
        old.addBook("Marianela")
        old.backups.setIncludeBooks(true)
        val december = LocalDateTime.of(2026, 12, 1, 9, 10)
        // Sin carpeta, solo la de dentro, y el informe dice que va sin los libros.
        old.automatic.run(december)
        assertEquals(LogEvent.AUTOMATIC to LogReason.ONLY_IN_FOLDER, old.log.entries.first().single().run { event to reason })

        // Con carpeta y sin espacio para los libros: solo los datos.
        old.useFolder()
        var full = 2
        old.provider.onOpen = {
            if (it.endsWith(".parcial") && full-- > 0) throw FileNotFoundException("write failed").apply { initCause(ErrnoException("write", OsConstants.ENOSPC)) }
        }
        old.automatic.run(december.plusDays(1))
        assertEquals(listOf(12 to 0), old.automaticInFolder())
        assertEquals(Triple(LogEvent.AUTOMATIC_IN_FOLDER, false, LogReason.NO_SPACE), old.log.entries.first().first().run { Triple(event, failed, reason) })

        // Si la carpeta no está, queda pendiente; no se repite el mismo día.
        old.provider.onOpen = {}
        val away = File(old.dir, "fuera")
        assertTrue(old.shared.renameTo(away))
        repeat(2) { old.automatic.run(december.plusMonths(1)) }
        assertEquals(1, old.log.entries.first().count { it.failed && it.reason == LogReason.FOLDER_UNAVAILABLE })
        assertTrue(away.renameTo(old.shared))
        old.automatic.run(december.plusMonths(1).plusDays(1))
        assertEquals(listOf(1 to 1, 12 to 0), old.automaticInFolder())
        assertEquals(2, old.backups.automaticInside().size)
    }

    @Test
    fun elInformeSobreviveAUnaLineaDanada() = runBlocking {
        old.log.add(LogEntry(LogEvent.CREATED, copy = LocalDateTime.of(2026, 12, 1, 9, 10), books = 3))
        old.file("backup-log.jsonl").appendText("\n{\"event\":\"FUTURO\"}\nno es json")
        old.log.add(LogEntry(LogEvent.OPENED, failed = true, LogReason.NOT_VALID))
        val entries = BackupLog(old.context).entries.first()
        assertEquals(listOf(LogEvent.OPENED, LogEvent.CREATED), entries.map { it.event })
        assertEquals(LocalDateTime.of(2026, 12, 1, 9, 10) to 3, entries.last().run { copy to books })
    }

    @Test
    fun unLibroManipuladoOCortadoNoEntra() = runBlocking {
        old.useFolder()
        listOf("Marianela", "Niebla").forEach { old.addBook(it) }
        old.backUpBooks()
        val good = zip.readBytes()
        val hashes = old.books.getAll().sortedBy { it.title }.map { it.contentHash }
        new.useFolder()

        // El contenido no es el de su huella, y el otro lleva un nombre que intenta salir de la carpeta.
        tamper(
            manifest = { getJSONArray("books").run { getJSONObject(0).put("size", 50); getJSONObject(1).put("name", "../../fuera.epub") } },
            extra = mapOf("books/${hashes[0]}.epub" to "otra cosa".toByteArray()),
        )
        assertEquals(RestoreNotice.Restored(unavailable = 1, books = 1), new.apply(requireNotNull(new.open())))
        assertEquals(listOf("fuera.epub"), new.shared("libros"))

        // Más grande de lo que dice el manifiesto: se corta.
        zip.writeBytes(good)
        tamper(manifest = { getJSONArray("books").getJSONObject(0).put("size", 10) })
        assertEquals(RestoreNotice.Restored(unavailable = 1, stopped = BooksStopped.NOT_READ), new.apply(requireNotNull(new.open())))

        // Cortada: los datos valen y dice que faltan libros.
        zip.writeBytes(good.copyOf(good.size - 1500))
        assertNotNull(new.open())
    }

    @Test
    fun unaCopiaConContrasenaSoloSeAbreConLaSuya() = runBlocking {
        old.useFolder()
        old.addBook("Marianela")
        old.backups.setPassword("mi contraseña")
        assertEquals(BackupNotice.Created(books = 1), old.backUpBooks())
        val copy = requireNotNull(old.backups.folder.first().copies).single()
        assertEquals(1 to true, copy.books to copy.encrypted)
        // Por fuera, ni el título ni los nombres de lo que lleva.
        val raw = zip.readBytes().toString(Charsets.ISO_8859_1)
        listOf("Marianela", "atril.db", "books/").forEach { assertTrue(it, it !in raw) }

        // Este Atril la recuerda, también si la app se cierra.
        assertNotNull(old.open())
        new.useFolder()
        val uri = Uri.fromFile(zip)
        listOf(null to false, "otra" to true).forEach { (password, wrong) ->
            assertNull(new.open(password = password))
            assertEquals(RestoreNotice.Locked(uri, wrong), new.restore.notice.value)
            new.restore.dismissNotice()
        }
        val backup = requireNotNull(new.open(password = "mi contraseña"))
        assertEquals(RestoreNotice.Restored(unavailable = 0, books = 1), new.apply(backup, settings = true))
        assertEquals(listOf("Marianela"), new.titlesWithFile())
        // Escribirla para restaurar no la pone en este teléfono.
        assertEquals(false, new.backups.hasPassword.first())

        // Al cambiarla, la copia conserva la suya.
        old.backups.setPassword("nueva")
        assertNull(old.open())
        assertEquals(RestoreNotice.Locked(uri, wrong = false), old.restore.notice.value)
        old.restore.dismissNotice()
        assertNotNull(old.open(password = "mi contraseña"))
        old.backups.setPassword(null)
        assertNull(old.open(password = "nueva"))
        old.restore.dismissNotice()

        // Cortada: con la contraseña buena, dice que está dañada.
        zip.writeBytes(zip.readBytes().copyOf(2000))
        assertNull(old.open(password = "mi contraseña"))
        assertEquals(RestoreNotice.Failure.NOT_VALID, old.restore.notice.value)
    }

    @Test
    fun unaCopiaConContrasenaDeOtroSitioSeGuardaCifrada() = runBlocking {
        old.useFolder()
        old.fill()
        old.backups.setPassword("clave")
        // La clave no puede ir dentro de una copia.
        val key = requireNotNull(old.storage.backupKey.first()).encoded()
        assertTrue(key.substringAfterLast(':') !in BackupArchive.settingsJson(old.store.data.first()).toString())
        old.backups.create()
        old.backups.creating.first { !it }
        File(old.shared, "respaldos").listFiles().orEmpty().single().copyTo(zip)

        new.useFolder()
        val restored = new.apply(requireNotNull(new.open(password = "clave"))) as RestoreNotice.Restored
        assertTrue(restored.kept)
        assertEquals(old.dao.read().notes.map { it.id }.toSet(), new.dao.read().notes.map { it.id }.toSet())
        val kept = File(new.shared, "respaldos").listFiles().orEmpty().single()
        assertTrue(kept.readBytes().contentEquals(zip.readBytes()))
        // La copia protectora es interna: se puede deshacer sin contraseña.
        assertEquals(RestoreNotice.Undone, new.undo())
    }

    private suspend fun Phone.fill() {
        dao.write(
            Snapshot(
                books = listOf(book("h1", "Niebla", 0.42, lastReadAt = 5)),
                notes = listOf(note("n1", "Sobre Niebla")),
                collections = listOf(CollectionEntity("c1", "Clásicos", "clásicos", 1, cover("collection-covers/c.jpg").path)),
                collectionBooks = listOf(CollectionBookEntity("c1", "h1")),
            ),
        )
        database.tagDao().run { addToNotes(obtain("Unamuno", "unamuno"), listOf("n1")) }
        font("fonts/Garamond.ttf")
        reader.update { it.copy(theme = ReaderTheme.SEPIA, font = "Garamond.ttf", importedFonts = mapOf("Garamond.ttf" to "Garamond")) }
        store.edit { it[StorageSettings.OLD_BOOKS_TREE_URI] = "content://libros" }
    }

    private fun Phone.font(path: String) = file(path).also { file ->
        target.resources.openRawResource(R.font.newsreader).use { input -> file.outputStream().use { input.copyTo(it) } }
    }

    private fun Phone.cover(path: String) = file(path).also { file ->
        file.outputStream().use { Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 85, it) }
    }

    private fun book(hash: String, title: String, progression: Double, lastReadAt: Long? = null) =
        BookEntity(0, hash, title, null, null, null, "/covers/$hash.jpg", StorageLocation.PRIVATE, "file:///$hash", 1, lastReadAt, progression = progression)

    private fun note(id: String, title: String) = NoteEntity(id, null, null, null, null, null, null, null, title, createdAt = 1, modifiedAt = 1)

    /** Deja la copia como la habría hecho Atril con esa versión de la base de datos. */
    private fun downgrade(version: Int, change: (SQLiteDatabase) -> Unit = {}) {
        val previous = File(root, "anterior.db")
        ZipFile(zip).use { source -> source.getInputStream(source.getEntry("atril.db")).use { input -> previous.outputStream().use { input.copyTo(it) } } }
        SQLiteDatabase.openDatabase(previous.path, null, 0).use { db ->
            change(db)
            db.toVersion(version)
        }
        tamper(manifest = { put("schema", version) }, extra = mapOf("atril.db" to previous.readBytes()))
    }

    /** Rehace la copia con archivos cambiados o añadidos y las huellas en regla, como quien quiere colar algo. */
    private fun tamper(manifest: JSONObject.() -> Unit = {}, extra: Map<String, ByteArray> = emptyMap()) {
        val entries = ZipFile(zip).use { source -> source.entries().asSequence().associate { it.name to source.getInputStream(it).use { input -> input.readBytes() } } } + extra
        val json = JSONObject(entries.getValue("manifest.json").decodeToString())
        val hashes = JSONObject()
        entries.filterKeys { it != "manifest.json" && !it.startsWith("books/") }.forEach { (name, bytes) -> hashes.put(name, MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }) }
        json.put("files", hashes).manifest()
        ZipOutputStream(zip.outputStream()).use { out ->
            (mapOf("manifest.json" to json.toString().toByteArray()) + (entries - "manifest.json")).forEach { (name, bytes) ->
                out.putNextEntry(ZipEntry(name))
                out.write(bytes)
            }
        }
    }
}
