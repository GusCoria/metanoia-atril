package io.github.guscoria.metanoiaatril.ui.reader

import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.epub.EpubOpenResult
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

sealed interface ReaderUiState {
    data object Loading : ReaderUiState

    data object Ready : ReaderUiState

    data class Error(val reason: ReaderError) : ReaderUiState
}

enum class ReaderError { BOOK_NOT_FOUND, FILE_UNAVAILABLE, DAMAGED }

@HiltViewModel(assistedFactory = ReaderViewModel.Factory::class)
class ReaderViewModel @AssistedInject constructor(
    @Assisted private val bookId: Long,
    private val repository: BookRepository,
    private val epubOpener: EpubOpener,
    private val session: ReaderSession,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(bookId: Long): ReaderViewModel
    }

    private val _state = MutableStateFlow<ReaderUiState>(ReaderUiState.Loading)
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    private var publication: Publication? = null

    init {
        viewModelScope.launch { open() }
    }

    private suspend fun open() {
        val book = repository.getBook(bookId) ?: return fail(ReaderError.BOOK_NOT_FOUND)
        when (val result = epubOpener.open(book.fileUri.toUri())) {
            is EpubOpenResult.Success -> {
                publication = result.publication
                session.current = OpenBook(bookId, result.publication, book.locatorJson?.let(::parseLocator))
                _state.value = ReaderUiState.Ready
            }
            is EpubOpenResult.Unreadable -> {
                Log.w(TAG, "Libro $bookId ilegible: ${result.detail}")
                fail(ReaderError.FILE_UNAVAILABLE)
            }
            is EpubOpenResult.Damaged -> fail(ReaderError.DAMAGED)
            EpubOpenResult.NotEpub -> fail(ReaderError.DAMAGED)
        }
    }

    private fun fail(reason: ReaderError) {
        _state.value = ReaderUiState.Error(reason)
    }

    /** Una posición guardada ilegible no debe impedir leer: se abre desde el principio y se registra. */
    private fun parseLocator(json: String): Locator? = try {
        Locator.fromJSON(JSONObject(json))
    } catch (e: JSONException) {
        Log.w(TAG, "Posición guardada no válida para el libro $bookId", e)
        null
    }

    override fun onCleared() {
        if (session.current?.bookId == bookId) session.current = null
        publication?.close()
    }

    private companion object {
        const val TAG = "ReaderViewModel"
    }
}
