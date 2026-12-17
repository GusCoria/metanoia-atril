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
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import io.github.guscoria.metanoiaatril.epub.EpubOpenResult
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import io.github.guscoria.metanoiaatril.tts.TtsController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positions

sealed interface ReaderUiState {
    data object Loading : ReaderUiState

    data class Ready(
        val title: String,
        val centerTaps: Flow<Unit>,
        val settingsGestures: Flow<Unit>,
        val progress: StateFlow<ReadingProgress>,
    ) : ReaderUiState

    data class Error(val reason: ReaderError) : ReaderUiState
}

enum class ReaderError { BOOK_NOT_FOUND, FILE_UNAVAILABLE, DAMAGED }

/** Estado de la lectura en voz alta de este libro. */
enum class ListenState { INACTIVE, PLAYING, PAUSED }

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class, org.readium.r2.shared.ExperimentalReadiumApi::class)
@HiltViewModel(assistedFactory = ReaderViewModel.Factory::class)
class ReaderViewModel @AssistedInject constructor(
    @Assisted private val bookId: Long,
    private val repository: BookRepository,
    private val epubOpener: EpubOpener,
    private val session: ReaderSession,
    private val settingsRepository: ReaderSettingsRepository,
    private val ttsController: TtsController,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(bookId: Long): ReaderViewModel
    }

    private val _state = MutableStateFlow<ReaderUiState>(ReaderUiState.Loading)
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    private var publication: Publication? = null

    /** null hasta leer los ajustes guardados por primera vez. */
    val settings: StateFlow<ReaderSettings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val listenState: StateFlow<ListenState> = ttsController.session
        .flatMapLatest { session ->
            if (session?.bookId != bookId) {
                flowOf(ListenState.INACTIVE)
            } else {
                session.navigator.playback.map { if (it.playWhenReady) ListenState.PLAYING else ListenState.PAUSED }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ListenState.INACTIVE)

    /** Escuchar / pausar / reanudar (interfaz provisional del prototipo de la Fase 2). */
    fun onListen() {
        session.current?.takeIf { it.bookId == bookId }?.listenRequests?.tryEmit(Unit)
    }

    fun stopListening() {
        if (ttsController.session.value?.bookId == bookId) ttsController.stop()
    }

    /** Cambios del panel de ajustes: se aplican al momento y se guardan (RF-LECT-009). */
    fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    init {
        viewModelScope.launch { open() }
    }

    private suspend fun open() {
        val book = repository.getBook(bookId) ?: return fail(ReaderError.BOOK_NOT_FOUND)
        when (val result = epubOpener.open(book.fileUri.toUri())) {
            is EpubOpenResult.Success -> {
                publication = result.publication
                val openBook = OpenBook(
                    bookId = bookId,
                    publication = result.publication,
                    initialLocator = book.locatorJson?.let(::parseLocator),
                    initialPreferences = settingsRepository.settings.first().toEpubPreferences(),
                )
                session.current = openBook
                _state.value = ReaderUiState.Ready(book.title, openBook.centerTaps, openBook.settingsGestures, openBook.progress)
                // Readium calcula las posiciones recorriendo el libro: se hace después de mostrarlo, sin bloquear.
                val total = result.publication.positions().size
                openBook.progress.update { it.copy(bookPages = total) }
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
        // La voz usa la publicación: hay que detenerla antes de cerrarla.
        stopListening()
        if (session.current?.bookId == bookId) session.current = null
        publication?.close()
    }

    private companion object {
        const val TAG = "ReaderViewModel"
    }
}
