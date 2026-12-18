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
import androidx.core.net.toUri
import io.github.guscoria.metanoiaatril.epub.EpubOpenResult
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import javax.inject.Inject
import org.readium.r2.shared.publication.Link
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

/** Una nota y el libro al que está asociada; [book] es null si no tiene o ya no está en la biblioteca (RF-NOT-017). */
data class NoteCard(val note: NoteEntity, val book: BookEntity?)

@HiltViewModel
class NotesViewModel @Inject constructor(private val notes: NoteRepository, books: BookRepository) : ViewModel() {

    /** null mientras carga. */
    val cards: StateFlow<List<NoteCard>?> = combine(notes.observeNotes(), books.observeBooks()) { list, library ->
        val byHash = library.associateBy { it.contentHash }
        list.map { NoteCard(it, it.linkedBookHash?.let(byHash::get)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val lastDeleted: StateFlow<String?> = notes.lastDeleted

    init {
        viewModelScope.launch { notes.purgeExpired() }
    }

    fun undoDelete(id: String) {
        viewModelScope.launch { notes.undoDelete(id) }
    }

    fun forgetDeleted() = notes.forgetDeleted()

    /** "Nueva nota" (RF-NOT-004): sin libro, y se abre para escribir. */
    fun createNote(onCreated: (String) -> Unit) {
        viewModelScope.launch { onCreated(notes.createFree()) }
    }
}

/** Papelera de notas (RF-NOT-019). */
@HiltViewModel
class TrashViewModel @Inject constructor(private val notes: NoteRepository, books: BookRepository) : ViewModel() {

    /** null mientras carga. */
    val cards: StateFlow<List<NoteCard>?> = combine(notes.observeTrash(), books.observeBooks()) { list, library ->
        val byHash = library.associateBy { it.contentHash }
        list.map { NoteCard(it, it.linkedBookHash?.let(byHash::get)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        viewModelScope.launch { notes.purgeExpired() }
    }

    fun emptyTrash() {
        viewModelScope.launch { notes.emptyTrash() }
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
    private val epubOpener: EpubOpener,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(noteId: String): NoteViewModel
    }

    val card: StateFlow<NoteCard?> = combine(notes.observeNote(noteId), books.observeBooks()) { note, library ->
        note?.let { NoteCard(it, library.firstOrNull { book -> book.contentHash == it.linkedBookHash }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Libros a los que se puede asociar la nota. */
    val library: StateFlow<List<BookEntity>> = books.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** Índice del libro, para elegir capítulo; vacío si el archivo no se puede abrir. */
    suspend fun chapters(book: BookEntity): List<Chapter> {
        val result = epubOpener.open(book.fileUri.toUri()) as? EpubOpenResult.Success ?: return emptyList()
        return try {
            result.publication.tableOfContents.toChapters()
        } finally {
            result.publication.close()
        }
    }

    fun link(book: BookEntity, chapter: Chapter?) {
        viewModelScope.launch { notes.link(noteId, book, chapter?.title, chapter?.href) }
    }

    fun unlink() {
        viewModelScope.launch { notes.unlink(noteId) }
    }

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

    fun restore(onDone: () -> Unit) {
        viewModelScope.launch {
            notes.restore(noteId)
            onDone()
        }
    }

    fun deleteForever(onDone: () -> Unit) {
        viewModelScope.launch {
            notes.deleteForever(noteId)
            onDone()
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

/** Entrada del índice de un libro. */
data class Chapter(val title: String, val depth: Int, val href: String)

private fun List<Link>.toChapters(depth: Int = 0): List<Chapter> = flatMap { link ->
    listOfNotNull(link.title?.takeIf(String::isNotBlank)?.let { Chapter(it, depth, link.href.toString()) }) +
        link.children.toChapters(depth + 1)
}

private const val STOP_TIMEOUT_MS = 5_000L
private const val SAVE_DELAY_MS = 600L
