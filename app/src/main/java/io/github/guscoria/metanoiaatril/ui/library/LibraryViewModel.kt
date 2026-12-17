package io.github.guscoria.metanoiaatril.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.BookImporter
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.book.ImportResult
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.settings.BookDestination
import io.github.guscoria.metanoiaatril.data.settings.LibrarySettings
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val storageSettings: StorageSettings,
    private val librarySettings: LibrarySettings,
) : ViewModel() {

    /** null mientras se carga la biblioteca por primera vez. */
    val books: StateFlow<List<BookEntity>?> = repository.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Cuadrícula o lista; null hasta leer la última elección. */
    val grid: StateFlow<Boolean?> = librarySettings.grid
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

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

    val destination: StateFlow<BookDestination?> = storageSettings.destination
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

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

    fun setDestination(destination: BookDestination) {
        viewModelScope.launch { storageSettings.setDestination(destination) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
