package io.github.guscoria.metanoiaatril.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.note.NoteRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Una nota y su libro; [book] es null si el libro ya no está en la biblioteca (RF-NOT-017). */
data class NoteCard(val note: NoteEntity, val book: BookEntity?)

@HiltViewModel
class NotesViewModel @Inject constructor(private val notes: NoteRepository, books: BookRepository) : ViewModel() {

    /** null mientras carga. */
    val cards: StateFlow<List<NoteCard>?> = combine(notes.observeNotes(), books.observeBooks()) { list, library ->
        val byHash = library.associateBy { it.contentHash }
        list.map { NoteCard(it, it.bookHash?.let(byHash::get)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val lastDeleted: StateFlow<String?> = notes.lastDeleted

    fun undoDelete(id: String) {
        viewModelScope.launch { notes.undoDelete(id) }
    }

    fun forgetDeleted() = notes.forgetDeleted()
}

@HiltViewModel(assistedFactory = NoteViewModel.Factory::class)
class NoteViewModel @AssistedInject constructor(
    @Assisted private val noteId: String,
    private val notes: NoteRepository,
    books: BookRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(noteId: String): NoteViewModel
    }

    val card: StateFlow<NoteCard?> = combine(notes.observeNote(noteId), books.observeBooks()) { note, library ->
        note?.let { NoteCard(it, library.firstOrNull { book -> book.contentHash == it.bookHash }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** RF-NOT-011: a la papelera, sin confirmación; [onDone] vuelve atrás, donde se ofrece deshacer. */
    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            notes.delete(noteId)
            onDone()
        }
    }
}

private const val STOP_TIMEOUT_MS = 5_000L
