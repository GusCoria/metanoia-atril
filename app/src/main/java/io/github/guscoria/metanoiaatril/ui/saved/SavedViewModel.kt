package io.github.guscoria.metanoiaatril.ui.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.bookmark.BookmarkRepository
import io.github.guscoria.metanoiaatril.data.highlight.HighlightRepository
import io.github.guscoria.metanoiaatril.data.note.NoteRepository
import io.github.guscoria.metanoiaatril.data.note.QUOTE_MAX_CHARS
import io.github.guscoria.metanoiaatril.ui.library.hasFile
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Aviso al crear una nota desde un resaltado: guardada con [noteId] o, si es null, demasiado larga (RF-NOT-008). */
data class SavedNoteNotice(val noteId: String?)

/** «Mis marcadores» (docs/14, etapa 3). Vive lo que la actividad: los filtros se conservan al cambiar de pestaña, no al cerrar la app. */
@HiltViewModel
class SavedViewModel @Inject constructor(
    private val bookmarks: BookmarkRepository,
    private val highlights: HighlightRepository,
    private val books: BookRepository,
    private val notes: NoteRepository,
    files: BookFiles,
) : ViewModel() {

    private val _filters = MutableStateFlow(SavedFilters())
    val filters: StateFlow<SavedFilters> = _filters.asStateFlow()

    fun setFilters(change: (SavedFilters) -> SavedFilters) = _filters.update(change)

    fun clearFilters() = setFilters { it.copy(color = null, since = null, books = emptySet()) }

    /** Sin los de libros eliminados o sin su archivo, que se conservan y vuelven con él (RF-MAR-007); null mientras carga. */
    val all: StateFlow<List<SavedCard>?> =
        combine(bookmarks.observeAll(), highlights.observeAll(), books.observeBooks(), files.missing) { pages, passages, library, missing ->
            val byHash = library.filter { it.hasFile(missing) }.associateBy { it.contentHash }
            fun progression(bookId: Long, json: String) = books.parseLocator(bookId, json)?.locations?.progression
            pages.mapNotNull { mark -> byHash[mark.bookHash]?.let { SavedCard.Page(mark, it, progression(it.id, mark.locatorJson)) } } +
                passages.mapNotNull { mark -> byHash[mark.bookHash]?.let { SavedCard.Passage(mark, it, progression(it.id, mark.locatorJson)) } }
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Los que se ven, los más recientes primero; null mientras carga. */
    val list: StateFlow<SavedList?> = combine(all, _filters) { cards, filters -> cards?.filtered(filters) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val selected = MutableStateFlow<Set<String>>(emptySet())

    /** Elegidos para eliminarlos juntos (RF-MAR-009); solo los que se ven. */
    val selection: StateFlow<Set<String>> = combine(selected, list) { ids, shown ->
        if (ids.isEmpty() || shown == null) emptySet() else ids intersect shown.cards.mapTo(HashSet()) { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    fun toggleSelection(id: String) = selected.update { if (id in it) it - id else it + id }

    fun clearSelection() {
        selected.value = emptySet()
    }

    private val _deleted = MutableStateFlow<List<SavedCard>>(emptyList())

    /** Lo recién eliminado, mientras se puede deshacer (RF-MAR-008). */
    val deleted: StateFlow<List<SavedCard>> = _deleted.asStateFlow()

    fun deleteSelected() {
        val ids = selection.value
        clearSelection()
        delete(list.value?.cards.orEmpty().filter { it.id in ids })
    }

    fun delete(cards: List<SavedCard>) {
        if (cards.isEmpty()) return
        viewModelScope.launch {
            withContext(NonCancellable) {
                bookmarks.delete(cards.filterIsInstance<SavedCard.Page>().map { it.bookmark })
                highlights.delete(cards.filterIsInstance<SavedCard.Passage>().map { it.highlight })
            }
            _deleted.value = cards
        }
    }

    /** El aviso de lo eliminado se cerró, con «Deshacer» ([undo]) o sin él. */
    fun onDeletedNoticeClosed(undo: Boolean) {
        val cards = _deleted.getAndUpdate { emptyList() }
        if (undo) viewModelScope.launch {
            withContext(NonCancellable) {
                bookmarks.restore(cards.filterIsInstance<SavedCard.Page>().map { it.bookmark })
                highlights.restore(cards.filterIsInstance<SavedCard.Passage>().map { it.highlight })
            }
        }
    }

    fun edit(id: String, title: String, description: String) {
        viewModelScope.launch { withContext(NonCancellable) { bookmarks.edit(id, title, description) } }
    }

    /** También cambia en el libro: es el mismo resaltado (RF-MAR-004). */
    fun setColor(id: String, color: Int) {
        viewModelScope.launch { withContext(NonCancellable) { highlights.setColor(id, color) } }
    }

    /** Nota del resaltado, si ya se convirtió. */
    fun noteFor(id: String): Flow<String?> = notes.observeForHighlight(id)

    private val _notice = MutableStateFlow<SavedNoteNotice?>(null)
    val notice: StateFlow<SavedNoteNotice?> = _notice.asStateFlow()

    fun dismissNotice() {
        _notice.value = null
    }

    private val _pendingNote = MutableStateFlow<SavedCard.Passage?>(null)

    /** Resaltado que espera el título de su nota, como en el lector; null si no se está creando ninguna. */
    val pendingNote: StateFlow<SavedCard.Passage?> = _pendingNote.asStateFlow()

    /** Convierte el resaltado en nota (RF-MAR-010), que es independiente: el resaltado se queda. */
    fun createNote(card: SavedCard.Passage) {
        if (card.highlight.text.length > QUOTE_MAX_CHARS) _notice.value = SavedNoteNotice(null) else _pendingNote.value = card
    }

    fun cancelNote() {
        _pendingNote.value = null
    }

    /** [title] vacío: el automático (RF-NOT-007). */
    fun saveNote(title: String) {
        val card = _pendingNote.getAndUpdate { null } ?: return
        viewModelScope.launch {
            val highlight = card.highlight
            val locator = books.parseLocator(card.book.id, highlight.locatorJson) ?: return@launch
            val id = withContext(NonCancellable) { notes.createFromQuote(card.book, highlight.text, highlight.chapter, locator, highlight, title) }
            _notice.value = SavedNoteNotice(id)
        }
    }
}

private const val STOP_TIMEOUT_MS = 5_000L
