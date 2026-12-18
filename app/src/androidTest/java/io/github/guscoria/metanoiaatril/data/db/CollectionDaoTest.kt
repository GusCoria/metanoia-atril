package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.data.book.CollectionRepository
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Colecciones (RF-BIB-006) a través de su repositorio, con la base de datos en memoria. */
@RunWith(AndroidJUnit4::class)
class CollectionDaoTest {
    private lateinit var database: AtrilDatabase
    private lateinit var collections: CollectionRepository

    @Before
    fun setUp() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).build()
        collections = CollectionRepository(database.collectionDao(), database.bookDao())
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
    fun tearDown() = database.close()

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
    fun laAsociacionConUnLibroQueNoEstaSeConservaSinMostrarse() = runTest {
        val id = collections.obtain("Poesía")!!
        collections.addBook(id, "eliminado")
        assertEquals(listOf("Poesía" to emptySet<String>()), contents())
        assertEquals(listOf("eliminado"), database.collectionDao().bookHashes(id))
    }
}
