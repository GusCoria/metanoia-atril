package io.github.guscoria.metanoiaatril.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.BookImporter
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.book.ImportResult
import io.github.guscoria.metanoiaatril.data.book.LibrarySort
import io.github.guscoria.metanoiaatril.data.book.StateFilter
import io.github.guscoria.metanoiaatril.data.book.arranged
import io.github.guscoria.metanoiaatril.data.book.spanishCollator
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.settings.LibrarySettings
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface ImportState {
    data object Idle : ImportState

    data class InProgress(val current: Int, val total: Int) : ImportState

    data class Finished(val results: List<ImportResult>) : ImportState
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: BookRepository,
    private val importer: BookImporter,
    private val librarySettings: LibrarySettings,
) : ViewModel() {

    /** null mientras se carga la biblioteca por primera vez. */
    val books: StateFlow<List<BookEntity>?> = repository.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Cuadrícula o lista; null hasta leer la última elección. */
    val grid: StateFlow<Boolean?> = librarySettings.grid
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Orden elegido; null hasta leerlo. */
    val sort: StateFlow<LibrarySort?> = librarySettings.sort
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    // Sin guardar: un filtro olvidado al reabrir la app haría creer que faltan libros.
    private val _filter = MutableStateFlow<StateFilter?>(null)
    val filter: StateFlow<StateFilter?> = _filter.asStateFlow()

    private val collator = spanishCollator()

    /** Libros filtrados y ordenados; null mientras se carga la biblioteca o el orden. */
    val shelf: StateFlow<List<BookEntity>?> = combine(books, sort, _filter) { all, order, state ->
        if (all == null || order == null) null else all.arranged(order, state, collator)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun setSort(sort: LibrarySort) {
        viewModelScope.launch { librarySettings.setSort(sort) }
    }

    /** Tocar el filtro activo lo quita. */
    fun toggleFilter(state: StateFilter) {
        _filter.value = if (_filter.value == state) null else state
    }

    fun setGrid(grid: Boolean) {
        viewModelScope.launch { librarySettings.setGrid(grid) }
    }

    fun markFinished(bookId: Long) {
        viewModelScope.launch { repository.markFinished(bookId) }
    }

    /** "Empezar a leer de nuevo": abre el libro cuando ya está reiniciado, para que no arranque en la posición antigua. */
    fun restart(bookId: Long, onRestarted: () -> Unit) {
        viewModelScope.launch {
            repository.restart(bookId)
            onRestarted()
        }
    }

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    // Las importaciones se encadenan: una nueva petición (p. ej. desde Compartir) espera a la anterior.
    private val importMutex = Mutex()

    fun import(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            importMutex.withLock {
                val results = uris.mapIndexed { index, uri ->
                    _importState.value = ImportState.InProgress(index + 1, uris.size)
                    importer.import(uri)
                }
                _importState.value = ImportState.Finished(results)
            }
        }
    }

    fun dismissImportResults() {
        _importState.value = ImportState.Idle
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
