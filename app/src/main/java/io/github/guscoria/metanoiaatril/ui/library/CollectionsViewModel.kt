package io.github.guscoria.metanoiaatril.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.CollectionRepository
import io.github.guscoria.metanoiaatril.data.book.CollectionWithBooks
import io.github.guscoria.metanoiaatril.data.book.DeletedCollection
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class CollectionsViewModel @Inject constructor(private val repository: CollectionRepository) : ViewModel() {

    /** null mientras se cargan. */
    val collections: StateFlow<List<CollectionWithBooks>?> = repository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    private val _deleted = MutableStateFlow<DeletedCollection?>(null)

    /** Colección recién eliminada, mientras se puede deshacer (docs/11, C-5). */
    val deleted: StateFlow<DeletedCollection?> = _deleted.asStateFlow()

    fun create(name: String) {
        viewModelScope.launch { repository.obtain(name) }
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

    fun setCover(id: String, image: Uri) {
        viewModelScope.launch { if (!repository.setCover(id, image)) _coverFailed.value = true }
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
