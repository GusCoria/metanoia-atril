package io.github.guscoria.metanoiaatril.ui.notes

import io.github.guscoria.metanoiaatril.data.searchWords
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import io.github.guscoria.metanoiaatril.data.note.ExportedNote
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.db.NoteTag
import io.github.guscoria.metanoiaatril.data.db.TagWithCount
import io.github.guscoria.metanoiaatril.data.note.DeletedTag
import io.github.guscoria.metanoiaatril.data.note.NoteRepository
import io.github.guscoria.metanoiaatril.data.note.TagRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import io.github.guscoria.metanoiaatril.di.ApplicationScope
import androidx.core.net.toUri
import io.github.guscoria.metanoiaatril.epub.EpubOpenResult
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import javax.inject.Inject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

/**
 * Una nota, el libro al que está asociada y sus etiquetas, en orden alfabético. [book] es null si no tiene o ya no
 * está en la biblioteca (RF-NOT-017), o si volvió y la nota aún no se ha recuperado (RF-NOT-018).
 */
/** [notRecovered]: su libro volvió a la biblioteca, pero la nota sigue pendiente de «Recuperar notas» (RF-NOT-018). */
data class NoteCard(val note: NoteEntity, val book: BookEntity?, val tags: List<NoteTag> = emptyList(), val notRecovered: Boolean = false)

private fun cards(notes: Flow<List<NoteEntity>>, books: BookRepository, tags: TagRepository): Flow<List<NoteCard>> =
    combine(notes, books.observeBooks(), tags.observeNoteTags()) { list, library, noteTags ->
        val byHash = library.associateBy { it.contentHash }
        list.map {
            val book = it.linkedBookHash?.let(byHash::get)
            NoteCard(it, book.takeUnless { _ -> it.linkSuspended }, noteTags[it.id].orEmpty(), notRecovered = it.linkSuspended && book != null)
        }
    }

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val notes: NoteRepository,
    books: BookRepository,
    private val tagRepository: TagRepository,
) : ViewModel() {

    private val _tagFilter = MutableStateFlow<Long?>(null)

    /** Etiqueta por la que se filtra; null, todas las notas. */
    val tagFilter: StateFlow<Long?> = _tagFilter.asStateFlow()

    fun filterByTag(tagId: Long?) {
        _tagFilter.value = tagId
    }

    private val _query = MutableStateFlow("")

    /** Búsqueda (N-6), combinable con el filtro por etiqueta. */
    val query: StateFlow<String> = _query.asStateFlow()

    fun onQueryChange(query: String) {
        _query.value = query
    }

    private val _byBook = MutableStateFlow(false)

    /** Vista por libro en lugar de la cronológica (RF-NOT-015, N-9). */
    val byBook: StateFlow<Boolean> = _byBook.asStateFlow()

    fun showByBook(byBook: Boolean) {
        _byBook.value = byBook
    }

    /** null mientras carga. */
    val cards: StateFlow<List<NoteCard>?> = combine(cards(notes.observeNotes(), books, tagRepository), _tagFilter, _query) { list, tag, query ->
        val words = searchWords(query)
        list.filter { card -> (tag == null || card.tags.any { it.tagId == tag }) && card.matches(words) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val tags: StateFlow<List<TagWithCount>> = tagRepository.observeTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _deletedTag = MutableStateFlow<DeletedTag?>(null)

    /** Etiqueta recién eliminada, mientras se puede deshacer (RF-NOT-013). */
    val deletedTag: StateFlow<DeletedTag?> = _deletedTag.asStateFlow()

    fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            if (_tagFilter.value == tagId) _tagFilter.value = null
            _deletedTag.value = tagRepository.delete(tagId)
        }
    }

    fun onDeletedTagNoticeClosed(undo: Boolean) {
        val deleted = _deletedTag.value ?: return
        _deletedTag.value = null
        if (undo) viewModelScope.launch { tagRepository.undoDelete(deleted) }
    }

    val lastDeleted: StateFlow<List<String>> = notes.lastDeleted

    private val selected = MutableStateFlow<Set<String>>(emptySet())

    /** Notas elegidas para una acción por lote (RF-NOT-020); solo las que se ven, aunque cambie la búsqueda o el filtro. */
    val selection: StateFlow<Set<String>> = combine(selected, cards) { ids, list ->
        if (ids.isEmpty() || list == null) emptySet() else ids intersect list.mapTo(HashSet()) { it.note.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    fun toggleSelection(id: String) = selected.update { if (id in it) it - id else it + id }

    fun clearSelection() {
        selected.value = emptySet()
    }

    /** Aplica [action] a la selección y la termina. */
    private fun onSelection(action: suspend (List<String>) -> Unit) {
        val ids = selection.value.toList().ifEmpty { return }
        clearSelection()
        viewModelScope.launch { action(ids) }
    }

    /** A la papelera, con Deshacer como al eliminar una sola. */
    fun deleteSelected() = onSelection { notes.delete(it) }

    /** Agregar o Reemplazar (RF-NOT-020). */
    fun tagSelected(tagIds: Set<Long>, replace: Boolean) = onSelection { tagRepository.tagNotes(it, tagIds.toList(), replace) }

    fun untagSelected(tagIds: Set<Long>) = onSelection { tagRepository.untagNotes(it, tagIds.toList()) }

    /** Crea una etiqueta desde el diálogo de etiquetar varias, para marcarla allí. */
    fun createTag(name: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch { tagRepository.obtain(name)?.let(onCreated) }
    }

    init {
        viewModelScope.launch { notes.purgeExpired() }
    }

    fun undoDelete(ids: List<String>) {
        viewModelScope.launch { notes.undoDelete(ids) }
    }

    fun forgetDeleted() = notes.forgetDeleted()

    /** "Nueva nota" (RF-NOT-004): sin libro, y se abre para escribir. */
    fun createNote(onCreated: (String) -> Unit) {
        viewModelScope.launch { onCreated(notes.createFree()) }
    }
}

/** Papelera de notas (RF-NOT-019). */
@HiltViewModel
class TrashViewModel @Inject constructor(private val notes: NoteRepository, books: BookRepository, tags: TagRepository) : ViewModel() {

    /** null mientras carga. */
    val cards: StateFlow<List<NoteCard>?> = cards(notes.observeTrash(), books, tags).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val selected = MutableStateFlow<Set<String>>(emptySet())

    /** Notas elegidas para restaurar o eliminar varias (RF-NOT-019); sin las que ya no están. */
    val selection: StateFlow<Set<String>> = combine(selected, cards) { ids, list ->
        if (ids.isEmpty() || list == null) emptySet() else ids intersect list.mapTo(HashSet()) { it.note.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    fun toggleSelection(id: String) = selected.update { if (id in it) it - id else it + id }

    fun clearSelection() {
        selected.value = emptySet()
    }

    /** Vuelven con sus asociaciones, sin revisarlas una a una (RF-NOT-019). */
    fun restoreSelected() = onSelection { notes.restore(it) }

    fun deleteSelectedForever() = onSelection { notes.deleteForever(it) }

    private fun onSelection(action: suspend (List<String>) -> Unit) {
        val ids = selection.value.toList().ifEmpty { return }
        clearSelection()
        viewModelScope.launch { action(ids) }
    }

    init {
        viewModelScope.launch { notes.purgeExpired() }
    }

    fun restore(id: String) {
        viewModelScope.launch { notes.restore(listOf(id)) }
    }

    fun deleteForever(id: String) {
        viewModelScope.launch { notes.deleteForever(listOf(id)) }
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
    private val tagRepository: TagRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(noteId: String): NoteViewModel
    }

    val card: StateFlow<NoteCard?> = cards(notes.observeNote(noteId).map(::listOfNotNull), books, tagRepository)
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Todas las etiquetas, para ponerlas o quitarlas (RF-NOT-013). */
    val allTags: StateFlow<List<TagWithCount>> = tagRepository.observeTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun setTag(tagId: Long, on: Boolean) {
        viewModelScope.launch { if (on) tagRepository.add(noteId, tagId) else tagRepository.remove(noteId, tagId) }
    }

    fun addNewTag(name: String) {
        viewModelScope.launch { tagRepository.addNew(noteId, name) }
    }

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

    /** Escribir, guardar y descartar, de uno en uno: un guardado automático a medias no puede llegar después. */
    private val writes = Mutex()

    private val _unconfirmed = MutableStateFlow(false)

    /** Se escribió algo después del último «Guardar» (RF-NOT-010), ahora o antes de que se cerrara la app. */
    val unconfirmed: StateFlow<Boolean> = _unconfirmed.asStateFlow()

    init {
        viewModelScope.launch { if (notes.getNote(noteId)?.saved != null) _unconfirmed.value = true }
        // Guardado automático (RF-NOT-010), sin escribir en cada tecla.
        viewModelScope.launch {
            edits.filter { it != Pending() }.debounce(SAVE_DELAY_MS).collect { save() }
        }
    }

    fun onContentChange(markdown: String) {
        edits.update { it.copy(content = markdown) }
        _unconfirmed.value = true
    }

    fun onTitleChange(title: String) {
        edits.update { it.copy(title = title) }
        _unconfirmed.value = true
    }

    /** «Guardar». Termina aunque se salga de la nota enseguida. */
    fun confirm(): Job {
        _unconfirmed.value = false
        return applicationScope.launch {
            writes.withLock {
                write()
                notes.confirm(noteId)
            }
        }
    }

    /** Salir perdería algo: lo escrito no es igual que lo último que se guardó. */
    suspend fun hasUnsaved(): Boolean {
        save()
        val note = notes.getNote(noteId) ?: return false
        return note.saved?.let { it.title != note.title || it.content != note.content } ?: false
    }

    /** Salir sin guardar: descarta lo escrito, también lo que ya puso el guardado automático (RF-NOT-010). */
    fun discard(onDone: () -> Unit) {
        val discarding = applicationScope.launch {
            writes.withLock {
                edits.value = Pending()
                notes.discard(noteId)
            }
        }
        viewModelScope.launch {
            discarding.join()
            onDone()
        }
    }

    /** La nota con lo último que se escribió, para exportarla (RF-NOT-021). */
    suspend fun exported(): ExportedNote? {
        save()
        val note = notes.observeNote(noteId).first() ?: return null
        return ExportedNote(note, card.value?.tags.orEmpty().map { it.name })
    }

    /** Al cambiar de app o cerrarse Atril: lo escrito no se pierde (RF-NOT-010). */
    fun flush() {
        applicationScope.launch { save() }
    }

    private suspend fun save() = writes.withLock { write() }

    private suspend fun write() {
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
            notes.restore(listOf(noteId))
            onDone()
        }
    }

    fun deleteForever(onDone: () -> Unit) {
        viewModelScope.launch {
            notes.deleteForever(listOf(noteId))
            onDone()
        }
    }

    /** RF-NOT-011: a la papelera, sin confirmación; [onDone] vuelve atrás, donde se ofrece deshacer. */
    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            notes.delete(listOf(noteId))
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
