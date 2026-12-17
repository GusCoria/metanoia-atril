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
import io.github.guscoria.metanoiaatril.di.ApplicationScope
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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

    /** "Nueva nota" (RF-NOT-004): sin libro, y se abre para escribir. */
    fun createNote(onCreated: (String) -> Unit) {
        viewModelScope.launch { onCreated(notes.createFree()) }
    }
}

/** Cambios aún no guardados; null es "sin cambios". */
private data class Pending(val content: String? = null, val title: String? = null)

@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = NoteViewModel.Factory::class)
class NoteViewModel @AssistedInject constructor(
    @Assisted private val noteId: String,
    private val notes: NoteRepository,
    books: BookRepository,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(noteId: String): NoteViewModel
    }

    val card: StateFlow<NoteCard?> = combine(notes.observeNote(noteId), books.observeBooks()) { note, library ->
        note?.let { NoteCard(it, library.firstOrNull { book -> book.contentHash == it.bookHash }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val edits = MutableStateFlow(Pending())

    init {
        // Guardado automático (RF-NOT-010), sin escribir en cada tecla.
        viewModelScope.launch {
            edits.filter { it != Pending() }.debounce(SAVE_DELAY_MS).collect { save() }
        }
    }

    fun onContentChange(markdown: String) = edits.update { it.copy(content = markdown) }

    fun onTitleChange(title: String) = edits.update { it.copy(title = title) }

    /** Al salir de la pantalla o de la app: lo escrito no se pierde (RF-NOT-010). */
    fun flush() {
        applicationScope.launch { save() }
    }

    private suspend fun save() {
        val pending = edits.getAndUpdate { Pending() }
        pending.title?.let { notes.updateTitle(noteId, it) }
        pending.content?.let { notes.updateContent(noteId, it) }
    }

    override fun onCleared() {
        applicationScope.launch {
            save()
            notes.finishEditing(noteId)
        }
    }

    /** RF-NOT-011: a la papelera, sin confirmación; [onDone] vuelve atrás, donde se ofrece deshacer. */
    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            notes.delete(noteId)
            onDone()
        }
    }
}

private const val STOP_TIMEOUT_MS = 5_000L
private const val SAVE_DELAY_MS = 600L
