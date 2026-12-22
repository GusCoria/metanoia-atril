package io.github.guscoria.metanoiaatril.ui.library

import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.CollectionCovers
import io.github.guscoria.metanoiaatril.data.book.CollectionRepository
import io.github.guscoria.metanoiaatril.data.book.CollectionWithBooks
import io.github.guscoria.metanoiaatril.data.book.DeletedCollection
import io.github.guscoria.metanoiaatril.data.settings.LibrarySettings
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Imagen elegida para la portada de [collectionId], mientras el usuario la encuadra (docs/11, R-1). */
class CoverDraft(val collectionId: String, val image: Bitmap)

@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val repository: CollectionRepository,
    private val covers: CollectionCovers,
    private val librarySettings: LibrarySettings,
) : ViewModel() {

    /** null mientras se cargan. */
    val collections: StateFlow<List<CollectionWithBooks>?> = repository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    /** Cuadrícula o lista, la misma elección que en la biblioteca (A-4); null hasta leerla. */
    val grid: StateFlow<Boolean?> = librarySettings.grid
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    fun setGrid(grid: Boolean) {
        viewModelScope.launch { librarySettings.setGrid(grid) }
    }

    private val _deleted = MutableStateFlow<DeletedCollection?>(null)

    /** Colección recién eliminada, mientras se puede deshacer (docs/11, C-5). */
    val deleted: StateFlow<DeletedCollection?> = _deleted.asStateFlow()

    fun create(name: String) {
        viewModelScope.launch { repository.obtain(name) }
    }

    fun setPinned(id: String, pinned: Boolean) {
        viewModelScope.launch { repository.setPinned(id, pinned) }
    }

    fun rename(id: String, name: String) {
        viewModelScope.launch { repository.rename(id, name) }
    }

    fun delete(id: String) {
        viewModelScope.launch { _deleted.value = repository.delete(id) }
    }

    fun onDeletedNoticeClosed(undo: Boolean) {
        val collection = _deleted.value ?: return
        _deleted.value = null
        if (undo) viewModelScope.launch { repository.undoDelete(collection) } else repository.discard(collection)
    }

    private val _coverFailed = MutableStateFlow(false)

    /** La imagen elegida no se pudo usar. */
    val coverFailed: StateFlow<Boolean> = _coverFailed.asStateFlow()

    private val _draft = MutableStateFlow<CoverDraft?>(null)

    /** Vive aquí y no en la pantalla, para que girar el teléfono no obligue a leer la imagen otra vez. */
    val draft: StateFlow<CoverDraft?> = _draft.asStateFlow()

    fun pickCover(id: String, uri: Uri) {
        viewModelScope.launch {
            val image = covers.load(uri)
            if (image == null) _coverFailed.value = true else _draft.value = CoverDraft(id, image)
        }
    }

    fun cancelCover() {
        _draft.value = null
    }

    /** Guarda lo que queda dentro del marco. */
    internal fun useCover(frame: CoverFrame) {
        val draft = _draft.value ?: return
        _draft.value = null
        val image = draft.image
        val left = frame.left.toInt().coerceIn(0, image.width - 1)
        val top = frame.top.toInt().coerceIn(0, image.height - 1)
        val crop = Rect(
            left,
            top,
            (left + frame.cropWidth.roundToInt()).coerceIn(left + 1, image.width),
            (top + frame.cropHeight.roundToInt()).coerceIn(top + 1, image.height),
        )
        viewModelScope.launch { if (!repository.setCover(draft.collectionId, image, crop)) _coverFailed.value = true }
    }

    fun clearCover(id: String) {
        viewModelScope.launch { repository.clearCover(id) }
    }

    fun onCoverFailedShown() {
        _coverFailed.value = false
    }

    // Si se sale con el aviso de «Deshacer» a la vista, ya no se puede deshacer: la imagen no debe quedar huérfana.
    override fun onCleared() {
        _deleted.value?.let(repository::discard)
    }
}
