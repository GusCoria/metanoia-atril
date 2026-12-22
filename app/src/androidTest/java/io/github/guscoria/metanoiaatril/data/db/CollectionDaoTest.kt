package io.github.guscoria.metanoiaatril.data.db

import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.data.book.CollectionCovers
import io.github.guscoria.metanoiaatril.data.book.CollectionRepository
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import java.io.File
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
 * Colecciones (RF-BIB-006) a través de su repositorio, con la base de datos en memoria. Las imágenes de portada van a
 * una carpeta propia de la prueba, no a la de la app.
 */
@RunWith(AndroidJUnit4::class)
class CollectionDaoTest {
    private lateinit var database: AtrilDatabase
    private lateinit var collections: CollectionRepository
    private lateinit var covers: CollectionCovers
    private lateinit var dir: File

    @Before
    fun setUp() = runTest {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        dir = File(target.cacheDir, "collections-test").apply { deleteRecursively() }
        val context = object : ContextWrapper(target) {
            override fun getFilesDir() = File(dir, "files").apply { mkdirs() }
        }
        database = Room.inMemoryDatabaseBuilder(target, AtrilDatabase::class.java).build()
        covers = CollectionCovers(context)
        collections = CollectionRepository(database.collectionDao(), database.bookDao(), covers)
        listOf("aaa", "bbb").forEachIndexed { index, hash ->
            database.bookDao().insert(
                BookEntity(
                    contentHash = hash, title = hash, authors = null, language = null, publisher = null, coverPath = null,
                    storageLocation = StorageLocation.PRIVATE, fileUri = "file:///$hash.epub", addedAt = index.toLong(),
                ),
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
        dir.deleteRecursively()
    }

    /** Nombre de cada colección con los títulos de sus libros. */
    private suspend fun contents() = collections.observeCollections().first().map { it.name to it.books.map(BookEntity::title).toSet() }

    @Test
    fun unLibroEnVariasColeccionesYEnOrdenAlfabetico() = runTest {
        val poetry = collections.obtain("Poesía")!!
        val summer = collections.obtain("  Álbum   de verano ")!!
        collections.addBook(poetry, "aaa")
        collections.addBook(poetry, "aaa")
        collections.addBook(summer, "aaa")
        collections.addBook(summer, "bbb")
        assertEquals(listOf("Álbum de verano" to setOf("aaa", "bbb"), "Poesía" to setOf("aaa")), contents())

        collections.removeBook(summer, "aaa")
        assertEquals(listOf("Álbum de verano" to setOf("bbb"), "Poesía" to setOf("aaa")), contents())
    }

    @Test
    fun losNombresNoSeRepiten() = runTest {
        val poetry = collections.obtain("Poesía")!!
        assertEquals(poetry, collections.obtain("POESÍA"))
        assertNull(collections.obtain("   "))

        val classics = collections.obtain("Clásicos")!!
        collections.rename(classics, "poesía")
        assertEquals(listOf("Clásicos", "Poesía"), contents().map { it.first })
        // Cambiar solo las mayúsculas del propio nombre sí se permite.
        collections.rename(classics, "CLÁSICOS")
        assertEquals(listOf("CLÁSICOS", "Poesía"), contents().map { it.first })
    }

    @Test
    fun eliminarNoBorraLosLibrosYSePuedeDeshacer() = runTest {
        val id = collections.obtain("Poesía")!!
        collections.addBook(id, "aaa")

        val deleted = collections.delete(id)!!
        assertEquals(emptyList<Any>(), contents())
        assertEquals(emptyList<CollectionBookEntity>(), database.collectionDao().observeBooks().first())
        assertEquals(2, database.bookDao().observeAll().first().size)

        // Si entretanto se creó otra con el mismo nombre, se unen en lugar de duplicarse.
        val other = collections.obtain("poesía")!!
        collections.addBook(other, "bbb")
        collections.undoDelete(deleted)
        assertEquals(listOf("poesía" to setOf("aaa", "bbb")), contents())

        collections.undoDelete(collections.delete(other)!!)
        assertEquals(listOf("poesía" to setOf("aaa", "bbb")), contents())
        assertEquals(other, collections.observeCollections().first().single().id)
    }

    @Test
    fun unaColeccionNuevaNoEstaFijadaYLaMarcaSobreviveADeshacerSuEliminacion() = runTest {
        val id = collections.obtain("Poesía")!!
        assertEquals(false, collections.observeCollections().first().single().pinned)

        collections.setPinned(id, true)
        assertEquals(true, collections.observeCollections().first().single().pinned)

        collections.undoDelete(collections.delete(id)!!)
        assertEquals(true, collections.observeCollections().first().single().pinned)

        collections.setPinned(id, false)
        assertEquals(false, collections.observeCollections().first().single().pinned)
    }

    @Test
    fun laAsociacionConUnLibroQueNoEstaSeConservaSinMostrarse() = runTest {
        val id = collections.obtain("Poesía")!!
        collections.addBook(id, "eliminado")
        assertEquals(listOf("Poesía" to emptySet<String>()), contents())
        assertEquals(listOf("eliminado"), database.collectionDao().bookHashes(id))
    }

    @Test
    fun variosLibrosEntranYSalenDeUnaVez() = runTest {
        val poetry = collections.obtain("Poesía")!!
        val classics = collections.obtain("Clásicos")!!
        collections.addBook(poetry, "aaa")

        // Salen de Poesía, entran en Clásicos y en una nueva; un nombre que ya existe no crea otra.
        collections.setBooks(listOf("aaa", "bbb"), mapOf(poetry to false, classics to true), listOf("Para el verano", "CLÁSICOS"))
        assertEquals(
            listOf("Clásicos" to setOf("aaa", "bbb"), "Para el verano" to setOf("aaa", "bbb"), "Poesía" to emptySet()),
            contents(),
        )
    }

    /** El JPEG no conserva el color exacto. */
    private fun blue(pixel: Int) = Color.blue(pixel) > 200 && Color.red(pixel) < 60

    @Test
    fun laPortadaEsLaParteElegidaYSuImagenSeBorraCuandoYaNoSeUsa() = runTest {
        val id = collections.obtain("Poesía")!!
        // Una foto apaisada de 3000 × 2000: la mitad izquierda roja y la derecha azul.
        val photo = File(dir, "foto.png").apply {
            parentFile!!.mkdirs()
            val bitmap = Bitmap.createBitmap(3000, 2000, Bitmap.Config.ARGB_8888).apply {
                Canvas(this).apply {
                    drawColor(Color.RED)
                    drawRect(1500f, 0f, 3000f, 2000f, Paint().apply { color = Color.BLUE })
                }
            }
            outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        // Se lee reducida a 2048 px por el lado largo, para encuadrarla.
        val image = covers.load(Uri.fromFile(photo))!!
        assertEquals(2048 to 1365, image.width to image.height)
        assertNull(covers.load(Uri.fromFile(File(dir, "no-existe.png"))))

        // La parte elegida, del lado azul, queda como portada de 400 × 600.
        assertTrue(collections.setCover(id, image, Rect(1100, 0, 2010, 1365)))
        val first = File(collections.observeCollections().first().single().coverPath!!)
        val saved = BitmapFactory.decodeFile(first.path)
        assertEquals(400 to 600, saved.width to saved.height)
        assertTrue(blue(saved.getPixel(200, 300)))

        // Otra sustituye a la anterior, que se borra.
        assertTrue(collections.setCover(id, image, Rect(0, 0, 910, 1365)))
        assertFalse(first.exists())
        val second = File(collections.observeCollections().first().single().coverPath!!)
        assertFalse(blue(BitmapFactory.decodeFile(second.path).getPixel(200, 300)))

        collections.clearCover(id)
        assertNull(collections.observeCollections().first().single().coverPath)
        assertFalse(second.exists())

        // Al eliminar la colección, la imagen sigue hasta que ya no se puede deshacer.
        collections.setCover(id, image, Rect(0, 0, 910, 1365))
        val third = File(collections.observeCollections().first().single().coverPath!!)
        val deleted = collections.delete(id)!!
        assertTrue(third.exists())
        collections.discard(deleted)
        assertFalse(third.exists())
    }
}
