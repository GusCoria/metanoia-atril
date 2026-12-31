package io.github.guscoria.metanoiaatril.ui.reader

import android.graphics.RectF
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.AtrilFolder
import io.github.guscoria.metanoiaatril.data.book.BookImporter
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.book.FolderState
import io.github.guscoria.metanoiaatril.data.book.ImportResult
import io.github.guscoria.metanoiaatril.data.bookmark.BookmarkRepository
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import io.github.guscoria.metanoiaatril.data.db.SessionKind
import io.github.guscoria.metanoiaatril.data.highlight.HIGHLIGHT_COLORS
import io.github.guscoria.metanoiaatril.data.highlight.HighlightRepository
import io.github.guscoria.metanoiaatril.data.highlight.encloses
import io.github.guscoria.metanoiaatril.data.highlight.joinedWith
import io.github.guscoria.metanoiaatril.data.db.HighlightEntity
import io.github.guscoria.metanoiaatril.data.dictionary.languageCode
import io.github.guscoria.metanoiaatril.data.note.NoteRepository
import io.github.guscoria.metanoiaatril.data.note.QUOTE_MAX_CHARS
import io.github.guscoria.metanoiaatril.data.note.autoTitle
import io.github.guscoria.metanoiaatril.data.note.quotation
import io.github.guscoria.metanoiaatril.data.reading.JointSession
import io.github.guscoria.metanoiaatril.data.reading.ReadingLog
import io.github.guscoria.metanoiaatril.data.reading.SessionMeter
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import io.github.guscoria.metanoiaatril.epub.EpubOpenResult
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import io.github.guscoria.metanoiaatril.tts.SleepLimit
import io.github.guscoria.metanoiaatril.tts.TtsController
import io.github.guscoria.metanoiaatril.tts.TtsProblem
import io.github.guscoria.metanoiaatril.tts.speechLocale
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.html.cssSelector
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.publication.services.search.SearchService
import org.readium.r2.shared.publication.services.search.search

sealed interface ReaderUiState {
    data object Loading : ReaderUiState

    data class Ready(
        val title: String,
        val authors: String?,
        val centerTaps: Flow<Unit>,
        val settingsGestures: Flow<Unit>,
        val progress: StateFlow<ReadingProgress>,
        val readingMeter: SessionMeter,
        /** Páginas del libro, para ir a cualquiera desde la barra de progreso; vacía hasta que Readium las calcula. */
        val positions: StateFlow<List<BookPosition>>,
        val searchOpen: StateFlow<Boolean>,
        val foundArea: StateFlow<RectF?>,
        val picking: StateFlow<SentencePick?>,
        val selecting: StateFlow<Boolean>,
        val draggingSelection: StateFlow<Boolean>,
        val highlights: StateFlow<List<HighlightEntity>>,
        /** Marcadores de la página que se ve. */
        val pageBookmarks: StateFlow<Set<String>>,
        /** Marcadores y resaltados del libro, en orden de página. */
        val places: StateFlow<List<SavedPlace>>,
        val tappedHighlight: StateFlow<TappedHighlight?>,
        val selectionArea: StateFlow<RectF?>,
        val selectionText: StateFlow<String?>,
        val toc: List<TocEntry>,
        val language: Locale,
        /** El que dice el EPUB, para el diccionario; null si no lo dice. */
        val declaredLanguage: String?,
        val contentHash: String,
    ) : ReaderUiState

    data class Error(val reason: ReaderError) : ReaderUiState

    /** Falta el archivo de [book]; [failed], por qué no valió el que se eligió (docs/11, etapa 2 de la carpeta). */
    data class NoFile(val book: BookEntity, val inAtrilFolder: Boolean, val failed: ImportResult.Failed? = null) : ReaderUiState

    /** El libro está en la carpeta de Atril, que no se puede abrir. */
    data class NoFolder(val folder: FolderState) : ReaderUiState
}

enum class ReaderError { BOOK_NOT_FOUND, DAMAGED }

/** Entrada del índice; [depth] es su nivel (0 = capítulo, 1 = sección…). */
data class TocEntry(val title: String, val depth: Int, val link: Link)

/** Página del libro a la que se puede saltar, con el título de su capítulo según el índice. */
data class BookPosition(val locator: Locator, val chapter: String?)

/** Marcador o resaltado del libro abierto; [color], el del resaltado. [title] está vacío si la página marcada no tiene texto. */
data class SavedPlace(val id: String, val locator: Locator, val title: String, val chapter: String?, val page: Int?, val color: Int? = null)

/** En orden de página y, dentro de ella, primero la cinta: marca su principio. */
internal fun List<SavedPlace>.inPageOrder(): List<SavedPlace> =
    sortedWith(compareBy({ it.page }, { it.locator.locations.progression }, { it.color != null }))

/** Página que corresponde a un punto de la barra de progreso ([fraction], de 0 a 1). */
internal fun positionIndex(fraction: Float, count: Int): Int = (fraction * count).toInt().coerceIn(0, count - 1)

/** Índice del EPUB en una sola lista, en orden. Las entradas sin título muestran su ruta. */
private fun List<Link>.toTocEntries(depth: Int = 0): List<TocEntry> = flatMap { link ->
    listOf(TocEntry(link.title?.takeIf(String::isNotBlank) ?: link.href.toString(), depth, link)) +
        link.children.toTocEntries(depth + 1)
}

private fun Publication.chapterStart(href: String): Locator? =
    tableOfContents.flatMap { it.withDescendants() }.firstOrNull { it.href.toString() == href }?.let(::locatorFromLink)

/**
 * Inicio del archivo del EPUB donde está [this]: el capítulo de una nota creada sin cita (RF-NOT-016).
 * shortcut: supone un capítulo por archivo, lo habitual; si un capítulo ocupa varios, abre el archivo de la nota.
 */
private fun Locator.resourceStart(): Locator = copy(locations = Locator.Locations(progression = 0.0), text = Locator.Text())

/** Un archivo sin entrada en el índice pertenece al capítulo anterior. */
private fun List<Locator>.withChapters(publication: Publication): List<BookPosition> {
    val titles = publication.tableOfContents.flatMap { it.withDescendants() }.groupBy { it.url().removeFragment() }
        .mapValues { (_, links) -> links.firstNotNullOfOrNull { it.title } }
    var chapter: String? = null
    return map { locator ->
        chapter = titles[locator.href.removeFragment()] ?: chapter
        BookPosition(locator, chapter)
    }
}

private fun Link.withDescendants(): List<Link> = listOf(this) + children.flatMap { it.withDescendants() }

/** Avisos de la hoja de selección. */
sealed interface ReaderNotice {
    data class NoteSaved(val noteId: String) : ReaderNotice

    data object QuoteTooLong : ReaderNotice

    data object NoOtherApp : ReaderNotice

    /** Solo antes de Android 13, que ya avisa por su cuenta al copiar. */
    data object Copied : ReaderNotice

    /** Con Deshacer (RF-MAR-008). */
    data class HighlightDeleted(val highlight: HighlightEntity) : ReaderNotice

    /** Con Editar (docs/14, MA-8). */
    data class BookmarkAdded(val bookmark: BookmarkEntity) : ReaderNotice

    /** Con Deshacer. Son varios si, con la letra más pequeña, dos páginas marcadas quedaron en una. */
    data class BookmarksRemoved(val bookmarks: List<BookmarkEntity>) : ReaderNotice

    /** La marca «dónde me quedé», con Deshacer (docs/14, MA-10). */
    data class MarkRemoved(val mark: Locator) : ReaderNotice
}

/** Estado de la lectura en voz alta de este libro. */
enum class ListenState { INACTIVE, PLAYING, PAUSED }

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class, org.readium.r2.shared.ExperimentalReadiumApi::class)
@HiltViewModel(assistedFactory = ReaderViewModel.Factory::class)
class ReaderViewModel @AssistedInject constructor(
    @Assisted private val bookId: Long,
    /** Si se abre desde una nota, empieza en su cita en lugar de en la última posición. */
    @Assisted("note") private val noteId: String?,
    /** Si se abre desde «Mis marcadores», el marcador o el resaltado donde empieza (docs/14, MA-11). */
    @Assisted("place") private val placeId: String?,
    private val repository: BookRepository,
    private val epubOpener: EpubOpener,
    private val session: ReaderSession,
    private val settingsRepository: ReaderSettingsRepository,
    private val ttsController: TtsController,
    private val readingLog: ReadingLog,
    private val noteRepository: NoteRepository,
    private val highlightRepository: HighlightRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val importer: BookImporter,
    private val atrilFolder: AtrilFolder,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(bookId: Long, @Assisted("note") noteId: String?, @Assisted("place") placeId: String?): ReaderViewModel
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

    /**
     * Mide lo escuchado mientras suena la voz, o hasta seguir leyendo si la pausó el temporizador (docs/08, M-30); null en
     * otro caso, y entonces se enseña el de lectura (M-21). Con los tiempos sumados (M-31) no hace falta esperar: los dos
     * enseñan el mismo.
     */
    val listeningMeter: StateFlow<SessionMeter?> = ttsController.session
        .flatMapLatest { session ->
            if (session?.bookId != bookId) {
                flowOf(null)
            } else {
                combine(session.navigator.playback, ttsController.sleepTimer.ended) { playback, ended ->
                    session.listeningMeter.takeIf { playback.playWhenReady || (ended && session.listeningMeter?.joint == null) }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val positions = MutableStateFlow<List<BookPosition>>(emptyList())

    /** El libro de este lector; no se busca en [ReaderSession], que puede tener ya el de otro lector que se está abriendo. */
    private var openBook: OpenBook? = null

    private var book: BookEntity? = null

    private val _notice = MutableStateFlow<ReaderNotice?>(null)

    /** Aviso pendiente de la hoja de selección. */
    val notice: StateFlow<ReaderNotice?> = _notice.asStateFlow()

    fun dismissNotice() {
        _notice.value = null
    }

    fun showNotice(notice: ReaderNotice) {
        _notice.value = notice
    }

    /**
     * La selección, recortada antes a lo que se ve si [visibleOnly]: el tirador arrastrado hasta la orilla la mete en
     * la página siguiente, que no se ve, y se guardaría texto que el usuario no eligió. No se recorta mientras se
     * arrastra (el color del aro), para no pelear con el dedo.
     */
    private suspend fun selectedLocator(visibleOnly: Boolean = true): Locator? {
        if (visibleOnly) openBook?.clampSelection?.invoke()
        return openBook?.selectable?.currentSelection()?.locator?.takeIf { !it.text.highlight.isNullOrBlank() }
    }

    /** Texto seleccionado, solo o con autor y título (RF-SEL-002); null si ya no hay selección. */
    suspend fun selectedText(asQuote: Boolean): String? {
        val text = selectedLocator()?.text?.highlight?.trim() ?: return null
        return if (asQuote) quotation(text, book?.authors, book?.title) else text
    }

    fun clearSelection() {
        openBook?.selectable?.clearSelection()
    }

    private val _pendingNote = MutableStateFlow<PendingNote?>(null)

    /** Nota que espera su título (S-4); null si no se está creando ninguna. */
    val pendingNote: StateFlow<PendingNote?> = _pendingNote.asStateFlow()

    /**
     * Prepara la selección como nota y pide el título (S-4). Se guarda sin abrir el editor (docs/10, N-1), para no
     * interrumpir la lectura.
     */
    fun createNote() {
        viewModelScope.launch {
            val locator = selectedLocator() ?: return@launch
            val quote = locator.text.highlight.orEmpty().trim()
            // Se conserva la selección para que se pueda acortar (RF-NOT-008).
            if (quote.length > QUOTE_MAX_CHARS) return@launch showNotice(ReaderNotice.QuoteTooLong)
            clearSelection()
            _pendingNote.value = PendingNote(quote, locator.title ?: openBook?.progress?.value?.chapterTitle, locator)
        }
    }

    /** Guarda la nota pendiente con [title]; vacío: el título automático (RF-NOT-007). */
    fun saveNote(title: String) {
        val pending = _pendingNote.getAndUpdate { null } ?: return
        viewModelScope.launch {
            val current = book ?: return@launch
            // Salir del lector justo después no debe perder la nota.
            val id = withContext(NonCancellable) {
                noteRepository.createFromQuote(current, pending.quote, pending.chapter, pending.locator, pending.highlight, title)
            }
            showNotice(ReaderNotice.NoteSaved(id))
        }
    }

    /**
     * "Poner marca" desde la selección: la marca "dónde me quedé" pasa a lo elegido, sin pasar del final de su frase
     * (D-TTS-4). Si no se pudo leer, la selección sigue para volver a intentarlo.
     */
    fun markSelection() {
        viewModelScope.launch {
            val open = openBook ?: return@launch
            open.clampSelection?.invoke()
            val mark = open.selectionMark?.invoke() ?: return@launch
            clearSelection()
            repository.saveTtsPosition(bookId, mark)
        }
    }

    /** Cerrar el cuadro del título sin elegir: no se crea la nota. */
    fun cancelNote() {
        _pendingNote.value = null
    }

    /** Color de "Resaltar" (N-12). */
    val lastHighlightColor: StateFlow<Int> = highlightRepository.lastColor
        .stateIn(viewModelScope, SharingStarted.Eagerly, HIGHLIGHT_COLORS.first())

    /**
     * Resalta la selección (RF-MAR-003) en [color], o en el último elegido, y la quita (N-12). Si cae dentro de un
     * resaltado, cambia el color de ese en lugar de crear otro (N-17); si es el caso de varios, el de más arriba.
     */
    fun highlight(color: Int = lastHighlightColor.value) {
        viewModelScope.launch {
            val current = book ?: return@launch
            val locator = selectedLocator() ?: return@launch
            val continues = openBook?.selectionContinues?.invoke() == true
            clearSelection()
            val saved = savedHighlights()
            val enclosing = saved.enclosing(locator)
            // Del mismo color y justo antes o después: se une con él (N-19).
            val joined = saved.firstNotNullOfOrNull { (highlight, range) ->
                if (highlight.color != color || range.href != locator.href) return@firstNotNullOfOrNull null
                range.text.joinedWith(locator.text)?.let { highlight to range.copy(text = it) }
                    ?: locator.text.joinedWith(range.text)?.let { highlight to locator.copy(text = it) }
            }
            val chapter = locator.title ?: openBook?.progress?.value?.chapterTitle
            withContext(NonCancellable) {
                when {
                    enclosing != null -> highlightRepository.setColor(enclosing.first.id, color)
                    joined != null -> highlightRepository.extend(joined.first.id, joined.second)
                    else -> highlightRepository.create(current, locator, color, chapter)
                }
            }
            openBook?.continueSelection?.value = continues
        }
    }

    private suspend fun savedHighlights(): List<Pair<HighlightEntity, Locator>> =
        openBook?.highlights?.value.orEmpty().mapNotNull { highlight ->
            repository.parseLocator(bookId, highlight.locatorJson)?.let { highlight to it }
        }

    /** El de más arriba (el más reciente) que contiene [locator] (N-17). */
    private fun List<Pair<HighlightEntity, Locator>>.enclosing(locator: Locator) =
        lastOrNull { (_, range) -> range.href == locator.href && range.text.encloses(locator.text) }

    /** Color del resaltado que ya contiene la selección; null si no está resaltada (S-3). */
    suspend fun selectionHighlightColor(): Int? {
        val locator = selectedLocator(visibleOnly = false) ?: return null
        return savedHighlights().enclosing(locator)?.first?.color
    }

    fun closeHighlight() {
        openBook?.tappedHighlight?.value = null
    }

    fun setHighlightColor(id: String, color: Int) {
        viewModelScope.launch { withContext(NonCancellable) { highlightRepository.setColor(id, color) } }
    }

    fun deleteHighlight(id: String) {
        closeHighlight()
        viewModelScope.launch {
            withContext(NonCancellable) { highlightRepository.delete(id) }?.let { showNotice(ReaderNotice.HighlightDeleted(it)) }
        }
    }

    fun undoDeleteHighlight(highlight: HighlightEntity) {
        viewModelScope.launch { withContext(NonCancellable) { highlightRepository.restore(listOf(highlight)) } }
    }

    /** Nota del resaltado, si ya se convirtió (N-13). */
    fun noteForHighlight(id: String): Flow<String?> = noteRepository.observeForHighlight(id)

    /** Convierte el resaltado en nota (RF-MAR-010): la nota es independiente y el resaltado sigue en el libro. */
    fun convertHighlight(highlight: HighlightEntity) {
        closeHighlight()
        viewModelScope.launch {
            val locator = repository.parseLocator(bookId, highlight.locatorJson) ?: return@launch
            if (highlight.text.length > QUOTE_MAX_CHARS) return@launch showNotice(ReaderNotice.QuoteTooLong)
            _pendingNote.value = PendingNote(highlight.text, highlight.chapter, locator, highlight)
        }
    }

    private var bookmarkJob: Job? = null

    /**
     * La cinta de la barra (docs/14, MA-7): marca la página que se ve o, si ya lo está, le quita la marca. Se mira en el momento,
     * y no en lo último que se supo: la página puede acabar de cambiar. En continuo pide tocar el renglón (docs/03, §9.6).
     */
    fun toggleBookmark() {
        if (bookmarkJob?.isActive == true) return
        bookmarkJob = viewModelScope.launch {
            val current = book ?: return@launch
            val open = openBook ?: return@launch
            val all = bookmarkRepository.observeForBook(current.contentHash).first()
            val here = open.onVisiblePage?.invoke(all) ?: return@launch
            if (here.isNotEmpty()) {
                val removed = all.filter { it.id in here }
                withContext(NonCancellable) { bookmarkRepository.delete(removed) }
                showNotice(ReaderNotice.BookmarksRemoved(removed))
            } else if (open.preferences.scroll == true) {
                pickSentence(SentencePick.BOOKMARK)
            } else {
                addBookmark(current, open, open.pageStart?.invoke() ?: return@launch)
            }
        }
    }

    private suspend fun addBookmark(book: BookEntity, open: OpenBook, start: PageStart) {
        val chapter = start.locator.title ?: open.progress.value.chapterTitle
        val added = withContext(NonCancellable) { bookmarkRepository.create(book, start.locator, start.text, chapter) }
        showNotice(ReaderNotice.BookmarkAdded(added))
    }

    fun restoreBookmarks(bookmarks: List<BookmarkEntity>) {
        viewModelScope.launch { withContext(NonCancellable) { bookmarkRepository.restore(bookmarks) } }
    }

    private val _editedBookmark = MutableStateFlow<BookmarkEntity?>(null)

    /** El marcador cuyo título y descripción se están escribiendo; null si ninguno. */
    val editedBookmark: StateFlow<BookmarkEntity?> = _editedBookmark.asStateFlow()

    /** null cierra sin guardar. */
    fun editBookmark(bookmark: BookmarkEntity?) {
        _editedBookmark.value = bookmark
    }

    fun saveBookmark(title: String, description: String) {
        val edited = _editedBookmark.getAndUpdate { null } ?: return
        viewModelScope.launch { withContext(NonCancellable) { bookmarkRepository.edit(edited.id, title, description) } }
    }

    fun goToPlace(place: SavedPlace) {
        openBook?.jumpRequests?.tryEmit(place.locator.withTarget())
    }

    /** Una imagen no tiene texto, y sin él Readium no mira su selector: iría solo por la fracción del capítulo. */
    private fun Locator.withTarget() =
        if (text.highlight == null && locations.cssSelector != null) copy(text = Locator.Text(highlight = "")) else this

    /** "Nueva nota" sin selección: queda asociada al capítulo actual (RF-NOT-003). */
    fun createChapterNote(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val current = book ?: return@launch
            val open = openBook ?: return@launch
            val locator = open.lastLocator ?: return@launch
            val chapter = open.progress.value.chapterTitle ?: locator.title
            onCreated(withContext(NonCancellable) { noteRepository.createForChapter(current, chapter, locator) })
        }
    }

    /** Escuchar / pausar / reanudar. */
    fun onListen() {
        openBook?.listenRequests?.tryEmit(Unit)
    }

    fun previousSentence() = ttsController.previousSentence()

    fun nextSentence() = ttsController.nextSentence()

    val sleepLimit: StateFlow<SleepLimit?> = ttsController.sleepTimer.limit

    val sleepTimerEnded: StateFlow<Boolean> = ttsController.sleepTimer.ended

    /** null quita el temporizador. */
    fun setSleepLimit(limit: SleepLimit?) = ttsController.sleepTimer.set(limit)

    /** Minutos escritos a mano: se recuerdan para la próxima vez. */
    fun setCustomSleep(minutes: Int) {
        setSleepLimit(SleepLimit.Minutes(minutes))
        updateSettings { it.copy(sleepMinutes = minutes) }
    }

    /** null cancela la elección. */
    fun pickSentence(pick: SentencePick?) {
        val open = openBook ?: return
        if (open.picking.value == pick) return
        open.picking.value = pick
        open.pickToggled.tryEmit(Unit)
    }

    fun onHeader(bottom: Int) {
        openBook?.headerBottom?.value = bottom
    }

    fun onCovered(covered: Boolean) {
        openBook?.covered?.value = covered
    }

    fun onMarginTap(x: Float) {
        openBook?.marginTaps?.tryEmit(x)
    }

    fun goToChapter(link: Link) {
        val book = openBook ?: return
        book.publication.locatorFromLink(link)?.let(book.jumpRequests::tryEmit)
    }

    fun goToPosition(position: BookPosition) {
        openBook?.jumpRequests?.tryEmit(position.locator)
    }

    private val mark = repository.observeTtsPosition(bookId).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val hasMark: StateFlow<Boolean> = mark.map { it != null }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun goToMark() {
        mark.value?.let { openBook?.jumpRequests?.tryEmit(it) }
    }

    fun removeMark() {
        val removed = mark.value ?: return
        repository.clearTtsPosition(bookId)
        showNotice(ReaderNotice.MarkRemoved(removed))
    }

    /** Si mientras tanto se puso otra, se queda la nueva. */
    fun restoreMark(removed: Locator) {
        if (mark.value == null) repository.saveTtsPosition(bookId, removed)
    }

    private val _search = MutableStateFlow<BookSearch?>(null)

    /** Búsqueda en curso o terminada; null si no se busca nada. */
    val search: StateFlow<BookSearch?> = _search.asStateFlow()

    private var searchJob: Job? = null

    fun openSearch() {
        // Pudo cambiarse el interruptor sin llegar a buscar: la lista se abre como la búsqueda que enseña.
        _search.value?.let { _wholeWord.value = it.wholeWord }
        openBook?.searchOpen?.value = true
    }

    fun closeSearch() {
        openBook?.searchOpen?.value = false
        openBook?.searchClosed?.tryEmit(Unit)
        // Sin resultado abierto se sigue leyendo aquí: la próxima vez se vuelve a donde se esté entonces.
        val search = _search.value ?: return
        if (search.current != null || search.origin == null) return
        _search.value = search.copy(origin = null)
        saveHere()
    }

    /** Mirar resultados no mueve la página de lectura; al dejar de mirarlos, es la que se ve. */
    private fun saveHere() {
        val open = openBook ?: return
        if (open.savesPosition) open.lastLocator?.let { repository.savePosition(bookId, it) }
    }

    private val _wholeWord = MutableStateFlow(false)

    /** Buscar solo palabras completas; dura mientras el libro está abierto. */
    val wholeWord: StateFlow<Boolean> = _wholeWord.asStateFlow()

    fun setWholeWord(on: Boolean) {
        _wholeWord.value = on
    }

    fun search(query: String) {
        val open = openBook ?: return
        searchJob?.cancel()
        open.clearFound()
        val wholeWord = _wholeWord.value
        _search.value = BookSearch(query, wholeWord, origin = _search.value?.origin)
        searchJob = viewModelScope.launch {
            val pages = open.publication.positions().groupBy({ it.href }, { it.locations.position })
            val results = open.publication.search(query, SearchService.Options(wholeWord = wholeWord))
            var found = emptyList<SearchHit>()
            var failed = results == null
            while (found.size <= MAX_SEARCH_HITS) {
                val chapter = results?.next()?.onFailure {
                    Log.w(TAG, "Búsqueda interrumpida en el libro $bookId: ${it.message}")
                    failed = true
                }?.getOrNull() ?: break
                found = found + chapter.locators.map { SearchHit(it, hitPage(it.locations.progression ?: 0.0, pages[it.href].orEmpty().filterNotNull())) }
                _search.update { it?.copy(hits = found.take(MAX_SEARCH_HITS)) }
            }
            _search.update { it?.copy(running = false, limited = found.size > MAX_SEARCH_HITS, failed = failed) }
        }
    }

    /** Abre un resultado en la página, con la voz en pausa (MA-6). [read]: ver [SearchJump]. */
    fun openHit(index: Int, read: Boolean) {
        val open = openBook ?: return
        val hits = _search.value?.hits ?: return
        val target = hits.getOrNull(index)?.locator ?: return
        if (listenState.value == ListenState.PLAYING) ttsController.pause()
        _search.update { it?.copy(current = index, origin = it.origin ?: open.lastLocator) }
        open.searchOpen.value = false
        open.clearFound()
        val repeats = hits.take(index).count { it.locator.href == target.href && it.locator.text == target.text }
        open.searchJump.value = SearchJump(target, repeats, read)
    }

    fun returnFromSearch() {
        val open = openBook ?: return
        val origin = _search.value?.origin ?: return
        open.clearFound()
        _search.update { it?.copy(current = null, origin = null) }
        open.searchJump.value = SearchJump(origin)
    }

    fun endSearch() {
        searchJob?.cancel()
        _search.value = null
        openBook?.clearFound()
        openBook?.searchClosed?.tryEmit(Unit)
        saveHere()
    }

    fun onFoundSeen() {
        openBook?.foundArea?.value = null
    }

    private val _justFinished = MutableStateFlow(false)

    /** El libro se acaba de marcar como terminado al pasar la última página: se avisa y se puede deshacer. */
    val justFinished: StateFlow<Boolean> = _justFinished.asStateFlow()

    fun onFinishedNoticeClosed(undo: Boolean) {
        _justFinished.value = false
        if (undo) viewModelScope.launch { repository.unmarkFinished(bookId) }
    }

    val ttsProblem: StateFlow<TtsProblem?> = ttsController.problem

    fun dismissTtsProblem() = ttsController.dismissProblem()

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
        this.book = book
        val note = noteId?.let { noteRepository.getNote(it) }
        // Desde una nota: a su capítulo si el usuario eligió uno; si no, a su cita, o al inicio de su capítulo si no tiene.
        val place = placeId?.let { bookmarkRepository.get(it)?.locatorJson ?: highlightRepository.get(it)?.locatorJson }
            ?.let { repository.parseLocator(bookId, it) }?.withTarget()
        val start = note?.takeIf { it.linkedChapterHref == null }?.locatorJson ?: book.locatorJson
        val settings = settingsRepository.settings.first()
        when (val result = epubOpener.open(book.fileUri.toUri())) {
            is EpubOpenResult.Success -> {
                publication = result.publication
                val openBook = OpenBook(
                    bookId = bookId,
                    publication = result.publication,
                    initialLocator = place ?: note?.linkedChapterHref?.let { href -> result.publication.chapterStart(href) }
                        ?: start?.let { repository.parseLocator(bookId, it) }
                            ?.let { if (note != null && note.quote == null) it.resourceStart() else it },
                    initialPreferences = settings.toEpubPreferences(),
                    readingMeter = readingLog.meter(book.contentHash, SessionKind.READ).apply {
                        if (settings.sumListening) joint = JointSession()
                        arm(settings.readingClockManual)
                    },
                    savesPosition = note == null && place == null,
                )
                this.openBook = openBook
                session.current = openBook
                viewModelScope.launch { highlightRepository.observeForBook(book.contentHash).collect { openBook.highlights.value = it } }
                viewModelScope.launch { bookmarkRepository.observeForBook(book.contentHash).collect { openBook.bookmarks.value = it } }
                viewModelScope.launch { openBook.pickedLines.collect { addBookmark(book, openBook, it) } }
                _state.value = ReaderUiState.Ready(
                    title = book.title,
                    authors = book.authors,
                    centerTaps = openBook.centerTaps,
                    settingsGestures = openBook.settingsGestures,
                    progress = openBook.progress,
                    readingMeter = openBook.readingMeter,
                    positions = positions,
                    searchOpen = openBook.searchOpen,
                    foundArea = openBook.foundArea,
                    picking = openBook.picking,
                    selecting = openBook.selecting,
                    draggingSelection = openBook.draggingSelection,
                    highlights = openBook.highlights,
                    pageBookmarks = openBook.pageBookmarks,
                    places = combine(openBook.bookmarks, openBook.highlights, ::savedPlaces).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList()),
                    tappedHighlight = openBook.tappedHighlight,
                    selectionArea = openBook.selectionArea,
                    selectionText = openBook.selectionText,
                    toc = result.publication.tableOfContents.toTocEntries(),
                    language = result.publication.speechLocale,
                    declaredLanguage = result.publication.metadata.language?.locale?.language?.ifEmpty { null }?.let(::languageCode),
                    contentHash = book.contentHash,
                )
                if (openBook.savesPosition) viewModelScope.launch {
                    // Si ya estaba terminado, no se vuelve a avisar.
                    openBook.finishRequests.collect { if (repository.markFinished(bookId)) _justFinished.value = true }
                }
                // Readium calcula las posiciones recorriendo el libro: se hace después de mostrarlo, sin bloquear.
                val locators = result.publication.positions()
                openBook.progress.update { it.copy(bookPages = locators.size) }
                positions.value = locators.withChapters(result.publication)
            }
            is EpubOpenResult.Unreadable -> {
                Log.w(TAG, "Libro $bookId ilegible: ${result.detail}")
                val inAtrilFolder = atrilFolder.holds(book)
                val folder = if (inAtrilFolder) atrilFolder.state() else FolderState.READY
                _state.value = if (folder == FolderState.READY) ReaderUiState.NoFile(book, inAtrilFolder) else ReaderUiState.NoFolder(folder)
            }
            is EpubOpenResult.Damaged -> fail(ReaderError.DAMAGED)
            EpubOpenResult.NotEpub -> fail(ReaderError.DAMAGED)
        }
    }

    private fun savedPlaces(bookmarks: List<BookmarkEntity>, highlights: List<HighlightEntity>): List<SavedPlace> {
        val marked = bookmarks.mapNotNull {
            val locator = repository.parseLocator(bookId, it.locatorJson) ?: return@mapNotNull null
            SavedPlace(it.id, locator, it.title.ifEmpty { it.pageText }, it.chapter, it.page)
        }
        val highlighted = highlights.mapNotNull {
            val locator = repository.parseLocator(bookId, it.locatorJson) ?: return@mapNotNull null
            // Con la sangría que tenga el archivo entre párrafos, en la lista se vería un hueco.
            SavedPlace(it.id, locator, it.text.replace(WHITESPACE, " "), it.chapter, it.page, it.color)
        }
        return (marked + highlighted).inPageOrder()
    }

    /** La carpeta de Atril ya se puede abrir. */
    fun reopen() {
        _state.value = ReaderUiState.Loading
        viewModelScope.launch { open() }
    }

    /** «Buscar el archivo»: si [uri] es el EPUB de este libro, se guarda en `libros` y se abre. */
    fun useFile(uri: Uri) {
        val current = _state.value as? ReaderUiState.NoFile ?: return
        _state.value = ReaderUiState.Loading
        viewModelScope.launch {
            val result = importer.import(uri, only = current.book)
            if (result is ImportResult.Failed) _state.value = current.copy(failed = result) else open()
        }
    }

    fun onFileFailureClosed() = _state.update { if (it is ReaderUiState.NoFile) it.copy(failed = null) else it }

    private fun fail(reason: ReaderError) {
        _state.value = ReaderUiState.Error(reason)
    }

    override fun onCleared() {
        // La voz usa la publicación: hay que detenerla antes de cerrarla.
        stopListening()
        dismissTtsProblem()
        if (session.current === openBook) session.current = null
        publication?.close()
    }

    private companion object {
        const val TAG = "ReaderViewModel"
        val WHITESPACE = Regex("\\s+")
    }
}

/** Cita que se convertirá en nota cuando el usuario elija el título (S-4). */
data class PendingNote(val quote: String, val chapter: String?, val locator: Locator, val highlight: HighlightEntity? = null) {
    /** El título automático, como sugerencia (RF-NOT-007). */
    val suggestedTitle: String = autoTitle(quote)
}
