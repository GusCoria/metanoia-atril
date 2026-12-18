package io.github.guscoria.metanoiaatril.data.highlight

import androidx.annotation.ColorInt
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.HighlightDao
import io.github.guscoria.metanoiaatril.data.db.HighlightEntity
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.readium.r2.shared.publication.Locator

/** Colores de resaltado (docs/10, N-11): amarillo, verde, azul, rosa y naranja, iguales en todos los temas. */
val HIGHLIGHT_COLORS: List<Int> = listOf(0xFFF4DA72, 0xFFA9D8A0, 0xFF9CC7EC, 0xFFF0AFC6, 0xFFF3B983).map { it.toInt() }

@Singleton
class HighlightRepository @Inject constructor(
    private val dao: HighlightDao,
    private val dataStore: DataStore<Preferences>,
) {
    fun observeForBook(bookHash: String): Flow<List<HighlightEntity>> = dao.observeForBook(bookHash)

    /** Color de "Resaltar": el último elegido; al principio, amarillo (N-12). */
    val lastColor: Flow<Int> = dataStore.data.map { it[LAST_COLOR] ?: HIGHLIGHT_COLORS.first() }

    /** Resalta el fragmento de [locator] y recuerda el color para la próxima vez. */
    suspend fun create(book: BookEntity, locator: Locator, @ColorInt color: Int, chapter: String?): String {
        val now = System.currentTimeMillis()
        val highlight = HighlightEntity(
            id = UUID.randomUUID().toString(),
            bookHash = book.contentHash,
            locatorJson = locator.toJSON().toString(),
            text = locator.text.highlight.orEmpty().trim(),
            color = color,
            chapter = chapter,
            page = locator.locations.position,
            createdAt = now,
            modifiedAt = now,
        )
        dao.insert(highlight)
        dataStore.edit { it[LAST_COLOR] = color }
        return highlight.id
    }

    private companion object {
        val LAST_COLOR = intPreferencesKey("highlight_last_color")
    }
}
