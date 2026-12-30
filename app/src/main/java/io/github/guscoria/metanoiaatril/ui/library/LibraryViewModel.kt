package io.github.guscoria.metanoiaatril.ui.library

import android.net.Uri
import androidx.annotation.PluralsRes
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.backup.BackupFile
import io.github.guscoria.metanoiaatril.data.backup.BackupStore
import io.github.guscoria.metanoiaatril.data.book.BookFolder
import io.github.guscoria.metanoiaatril.data.book.BookImporter
import io.github.guscoria.metanoiaatril.data.book.BookMover
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.book.CollectionRepository
import io.github.guscoria.metanoiaatril.data.book.CollectionWithBooks
import io.github.guscoria.metanoiaatril.data.book.FolderBook
import io.github.guscoria.metanoiaatril.data.book.FolderFindings
import io.github.guscoria.metanoiaatril.data.book.ImportResult
import io.github.guscoria.metanoiaatril.data.book.LibraryFacets
import io.github.guscoria.metanoiaatril.data.book.LibraryFilters
import io.github.guscoria.metanoiaatril.data.book.LibrarySort
import io.github.guscoria.metanoiaatril.data.book.MoveResult
import io.github.guscoria.metanoiaatril.data.book.StateFilter
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.book.arranged
import io.github.guscoria.metanoiaatril.data.book.facets
import io.github.guscoria.metanoiaatril.data.book.isOutOfSpace
import io.github.guscoria.metanoiaatril.data.book.spanishCollator
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.note.NoteRepository
import io.github.guscoria.metanoiaatril.data.settings.LibrarySettings
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Favoritos de varios libros, mientras se puede deshacer (docs/11, V-3). [changed]: los que cambiaron de verdad. */
data class FavoritesChange(val count: Int, val favorite: Boolean, val changed: List<Long>)

/** Archivos que se están moviendo; [name], el de ahora. */
data class Moving(val current: Int, val total: Int, val name: String, val cancelling: Boolean = false)

/**
 * Al mover varios archivos algo no fue bien. [title] es un plural con [moved] y [total]. [stopped]: por qué no se siguió, si se paró. [backupsLeft]: alguna copia de
 * seguridad no se movió.
 */
data class MoveReport(
    @param:PluralsRes val title: Int,
    val moved: Int,
    val total: Int,
    val stopped: MoveResult?,
    val unreadable: Int,
    val oldLeft: Int,
    val backupsLeft: Boolean,
)

/** Lo que hay fuera de la carpeta de Atril (docs/11, K-5). */
data class Leftovers(val inApp: List<BookEntity>, val elsewhere: List<BookEntity>, val backups: List<BackupFile>)

/** Aviso con el número de libros importados; [text] es un plural. */
data class ImportedNotice(@param:PluralsRes val text: Int, val count: Int)

sealed interface ImportState {
    data object Idle : ImportState

    data class InProgress(val current: Int, val total: Int, val cancelling: Boolean = false) : ImportState

    /** Espera a que el usuario decida qué otras ediciones añade (docs/11, D-3). */
    data class AskingSimilar(val similar: List<ImportResult.Similar>) : ImportState

    data class Finished(val results: List<ImportResult>) : ImportState
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: BookRepository,
    private val importer: BookImporter,
    private val librarySettings: LibrarySettings,
    private val collectionRepository: CollectionRepository,
    private val noteRepository: NoteRepository,
    private val mover: BookMover,
    private val folder: BookFolder,
    private val storageSettings: StorageSettings,
    private val backups: BackupStore,
) : ViewModel() {

    /** null mientras se carga la biblioteca por primera vez. */
    val books: StateFlow<List<BookEntity>?> = repository.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Cuadrícula o lista; null hasta leer la última elección. */
    val grid: StateFlow<Boolean?> = librarySettings.grid
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Orden elegido; null hasta leerlo. */
    val sort: StateFlow<LibrarySort?> = librarySettings.sort
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    // Sin guardar: un filtro olvidado al reabrir la app haría creer que faltan libros (B-8).
    private val _filters = MutableStateFlow(LibraryFilters())
    val filters: StateFlow<LibraryFilters> = _filters.asStateFlow()

    private val collator = spanishCollator()

    /** Colecciones con sus libros (RF-BIB-006); null mientras se cargan. */
    val collections: StateFlow<List<CollectionWithBooks>?> = collectionRepository.observeCollections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Libros filtrados y ordenados; null mientras se carga la biblioteca o el orden. */
    val shelf: StateFlow<List<BookEntity>?> = combine(books, sort, _filters, collections) { all, order, chosen, groups ->
        if (all == null || order == null || groups == null) return@combine null
        val pool = groups.find { it.id == chosen.collection }?.books ?: all
        pool.arranged(order, chosen, collator)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Toda la biblioteca en el orden elegido, sin filtros: para llenar una colección vacía. */
    val library: StateFlow<List<BookEntity>?> = combine(books, sort) { all, order ->
        if (all == null || order == null) null else all.arranged(order, LibraryFilters(), collator)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Autores, idiomas y editoriales de la biblioteca para la hoja de filtros. */
    val facets: StateFlow<LibraryFacets?> = books.map { it?.facets(collator) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Cuántas veces se ha terminado cada libro, por su huella (docs/15, ES-9). */
    val timesFinished: StateFlow<Map<String, Int>> = repository.observeTimesFinished()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    private val selected = MutableStateFlow<Set<Long>>(emptySet())

    /** Libros elegidos para una acción por lote (docs/11, etapa 8); solo los que se ven (V-5). */
    val selection: StateFlow<Set<Long>> = combine(selected, shelf) { ids, visible ->
        if (ids.isEmpty() || visible == null) emptySet() else ids intersect visible.mapTo(HashSet()) { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    fun toggleSelection(id: Long) = selected.update { if (id in it) it - id else it + id }

    fun clearSelection() {
        selected.value = emptySet()
    }

    private val _favoritesChanged = MutableStateFlow<FavoritesChange?>(null)
    val favoritesChanged: StateFlow<FavoritesChange?> = _favoritesChanged.asStateFlow()

    /** Si todos los elegidos ya son favoritos, los quita; si no, los marca todos (V-3). */
    fun toggleFavoriteSelection() {
        val chosen = takeSelection() ?: return
        val favorite = !chosen.all { it.favorite }
        val changed = chosen.filter { it.favorite != favorite }.map { it.id }
        viewModelScope.launch {
            repository.setFavorites(changed, favorite)
            _favoritesChanged.value = FavoritesChange(chosen.size, favorite, changed)
        }
    }

    fun onFavoritesNoticeClosed(undo: Boolean) {
        val change = _favoritesChanged.value ?: return
        _favoritesChanged.value = null
        if (undo) viewModelScope.launch { repository.setFavorites(change.changed, !change.favorite) }
    }

    /** [inside]: colecciones donde entran (true) o de donde salen (false) los elegidos; [newNames], colecciones nuevas (V-4). */
    fun setSelectionCollections(inside: Map<String, Boolean>, newNames: List<String>) {
        if (inside.isEmpty() && newNames.isEmpty()) return
        val chosen = takeSelection() ?: return
        viewModelScope.launch {
            collectionRepository.setBooks(chosen.map { it.contentHash }, inside, newNames)
            _notice.value = R.string.library_collections_updated
        }
    }

    /** Pone [bookIds] en la colección [collectionId], desde «Seleccionar libros» de una colección vacía. */
    fun addToCollection(collectionId: String, bookIds: Set<Long>) {
        val hashes = books.value.orEmpty().filter { it.id in bookIds }.map { it.contentHash }
        if (hashes.isEmpty()) return
        viewModelScope.launch {
            collectionRepository.setBooks(hashes, mapOf(collectionId to true), emptyList())
            _imported.value = ImportedNotice(R.plurals.collections_books_added, hashes.size)
        }
    }

    /** Los libros elegidos que se ven; termina la selección. */
    private fun takeSelection(): List<BookEntity>? {
        val ids = selection.value
        clearSelection()
        return shelf.value?.filter { it.id in ids }?.ifEmpty { null }
    }

    fun setSort(sort: LibrarySort) {
        viewModelScope.launch { librarySettings.setSort(sort) }
    }

    /** Tocar el filtro activo lo quita. */
    fun toggleFilter(state: StateFilter) {
        _filters.update { it.copy(state = if (it.state == state) null else state) }
    }

    fun toggleFavorites() = _filters.update { it.copy(favorites = !it.favorites) }

    /** Añade la colección a los demás filtros, o la quita. */
    fun toggleCollection(id: String) = _filters.update { it.copy(collection = if (it.collection == id) null else id) }

    /** "Todos": quita los filtros, pero no lo que se está buscando. */
    fun showAll() = _filters.update { LibraryFilters(query = it.query) }

    fun closeCollection() = _filters.update { it.copy(collection = null) }

    fun setInCollection(book: BookEntity, collectionId: String, inside: Boolean) {
        viewModelScope.launch {
            if (inside) {
                collectionRepository.addBook(collectionId, book.contentHash)
            } else {
                collectionRepository.removeBook(collectionId, book.contentHash)
            }
        }
    }

    /** Crea la colección, o usa la que ya tenga ese nombre, y mete el libro en ella. */
    fun addToNewCollection(book: BookEntity, name: String) {
        viewModelScope.launch { collectionRepository.obtain(name)?.let { collectionRepository.addBook(it, book.contentHash) } }
    }

    fun setQuery(query: String) {
        _filters.update { it.copy(query = query) }
    }

    fun toggleAuthor(author: String) = _filters.update { it.copy(authors = it.authors.toggled(author)) }

    fun toggleLanguage(language: String) = _filters.update { it.copy(languages = it.languages.toggled(language)) }

    fun togglePublisher(publisher: String) = _filters.update { it.copy(publishers = it.publishers.toggled(publisher)) }

    /** "Quitar filtros" (B-7): todo, también el estado y el texto buscado, para que vuelvan a verse los libros. */
    fun clearFilters() {
        _filters.value = LibraryFilters()
    }

    fun setGrid(grid: Boolean) {
        viewModelScope.launch { librarySettings.setGrid(grid) }
    }

    fun markFinished(bookId: Long) {
        viewModelScope.launch { repository.markFinished(bookId) }
    }

    /** Sin confirmación: se deshace igual de fácil (docs/11, F-1). */
    fun setFavorite(bookId: Long, favorite: Boolean) {
        viewModelScope.launch { repository.setFavorite(bookId, favorite) }
    }

    /** "Empezar a leer de nuevo": abre el libro cuando ya está reiniciado, para que no arranque en la posición antigua. */
    fun restart(bookId: Long, onRestarted: () -> Unit) {
        viewModelScope.launch {
            repository.restart(bookId)
            onRestarted()
        }
    }

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    // Las importaciones se encadenan: una nueva petición (p. ej. desde Compartir) espera a la anterior.
    private val importMutex = Mutex()

    /** `libros`; null si aún no hay carpeta de Atril. */
    val booksFolder: StateFlow<Uri?> = storageSettings.folders.map { it?.books }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Archivos que faltan: sus libros siguen en la biblioteca, marcados. */
    val missing: StateFlow<Set<String>> = folder.missing

    private val _folderProgress = MutableStateFlow<ImportState.InProgress?>(null)

    /** Mientras se leen archivos nuevos de la carpeta. */
    val folderProgress: StateFlow<ImportState.InProgress?> = _folderProgress.asStateFlow()

    private val _folderFindings = MutableStateFlow<FolderFindings?>(null)

    /** Libros de la carpeta que esperan la decisión del usuario (docs/11, V-3). */
    val folderFindings: StateFlow<FolderFindings?> = _folderFindings.asStateFlow()

    private var searchJob: Job? = null
    private var manualSearch = false

    /** Busca libros nuevos en la carpeta (V-2). Si no es [manual], solo avisa si hay algo que decidir o si vinculó algún libro. */
    fun searchFolder(manual: Boolean) {
        if (manual) manualSearch = true
        if (searchJob?.isActive == true) return
        if (!manual && (importMutex.isLocked || _folderFindings.value != null)) return
        // Si sigue sin haber espacio, se vuelve a decir.
        _notice.compareAndSet(R.string.folder_no_space, null)
        searchJob = viewModelScope.launch {
            try {
                val linked = folder.refresh { current, total -> _folderProgress.value = ImportState.InProgress(current, total) }
                // Puede haberse pedido a mano mientras tanto.
                val asked = manualSearch
                if (linked == null) {
                    if (asked) _notice.value = R.string.folder_unavailable
                    return@launch
                }
                val findings = folder.findings(asked, linked)
                if (asked || findings.books.isNotEmpty()) {
                    _folderFindings.value = findings
                } else if (linked > 0) {
                    _imported.value = ImportedNotice(R.plurals.books_linked, linked)
                }
            } catch (e: Exception) {
                // Lo ya vinculado se queda; la próxima búsqueda continúa donde iba.
                if (!e.isOutOfSpace()) throw e
                _notice.value = R.string.folder_no_space
            } finally {
                manualSearch = false
                _folderProgress.value = null
            }
        }
    }

    /** Añade los elegidos sin copiarlos; los demás no se vuelven a ofrecer solos (V-4). */
    fun addFromFolder(chosen: List<FolderBook>, rejected: List<FolderBook>) {
        _folderFindings.value = null
        viewModelScope.launch { folder.dismiss(rejected) }
        // Los parecidos ya se avisaron en la lista: no se pregunta dos veces.
        import(chosen.map { it.file.uri.toUri() }, allowSimilar = true)
    }

    fun postponeFolder() {
        _folderFindings.value?.let { folder.postpone(it.books) }
        _folderFindings.value = null
    }

    private var cancelRequested = false

    fun import(uris: List<Uri>, allowSimilar: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            importMutex.withLock {
                cancelRequested = false
                val results = mutableListOf<ImportResult>()
                for ((index, uri) in uris.withIndex()) {
                    // Se cancela entre libros: cortar uno a medias podría dejar su copia sin registrar.
                    if (cancelRequested) break
                    _importState.value = ImportState.InProgress(index + 1, uris.size)
                    results += importer.import(uri, allowSimilar)
                }
                val finished = resolveSimilar(results)
                // Si todo entró bien basta un aviso breve: los títulos ya se vieron al elegirlos (docs/11, «Aviso al importar»).
                if (finished.all { it.added }) {
                    val text = when {
                        finished.size < uris.size -> R.plurals.import_cancelled
                        finished.all { it is ImportResult.FileReplaced } -> R.plurals.books_linked
                        else -> R.plurals.import_done
                    }
                    _imported.value = ImportedNotice(text, finished.size)
                    close(finished)
                } else {
                    _importState.value = ImportState.Finished(finished)
                }
            }
        }
    }

    /** Termina el libro en curso y no empieza los demás. */
    fun cancelImport() {
        cancelRequested = true
        _importState.update { if (it is ImportState.InProgress) it.copy(cancelling = true) else it }
    }

    private var similarAnswer: CompletableDeferred<Set<Uri>>? = null

    /** Las otras ediciones se preguntan todas juntas al final de la importación; las que no se elijan no se añaden. */
    private suspend fun resolveSimilar(results: List<ImportResult>): List<ImportResult> {
        val similar = results.filterIsInstance<ImportResult.Similar>()
        if (similar.isEmpty()) return results
        val answer = CompletableDeferred<Set<Uri>>()
        similarAnswer = answer
        _importState.value = ImportState.AskingSimilar(similar)
        val chosen = answer.await()
        cancelRequested = false
        var current = 0
        return results.map {
            when {
                it !is ImportResult.Similar -> it
                it.uri !in chosen || cancelRequested -> ImportResult.Skipped(it.fileName, it.existing.title)
                else -> {
                    _importState.value = ImportState.InProgress(++current, chosen.size)
                    importer.import(it.uri, allowSimilar = true)
                }
            }
        }
    }

    fun answerSimilar(chosen: Set<Uri>) {
        similarAnswer?.complete(chosen)
    }

    /** Saca el libro de la biblioteca (RF-IMP-006). Espera a una importación en curso, que podría ser del mismo libro. */
    fun deleteBook(book: BookEntity, alsoExternal: Boolean) {
        viewModelScope.launch {
            importMutex.withLock {
                if (!repository.delete(book, alsoExternal)) _notice.value = R.string.library_delete_file_failed
            }
        }
    }

    /** Como [deleteBook], con los libros elegidos (docs/11, K-6). */
    fun deleteSelection(alsoExternal: Boolean) {
        val chosen = takeSelection() ?: return
        viewModelScope.launch {
            importMutex.withLock {
                // Si el archivo ya faltaba, no quedó nada por borrar.
                val left = chosen.count { !repository.delete(it, alsoExternal) && it.hasFile(missing.value) }
                _imported.value = if (left > 0) ImportedNotice(R.plurals.library_delete_files_failed, left) else ImportedNotice(R.plurals.library_deleted, chosen.size)
            }
        }
    }

    private val _moving = MutableStateFlow<Moving?>(null)

    /** Se están moviendo archivos: mientras tanto no se puede abrir ningún libro. */
    val moving: StateFlow<Moving?> = _moving.asStateFlow()

    private val _moveReport = MutableStateFlow<MoveReport?>(null)

    /** Qué no se pudo mover, hasta que el usuario lo lea. */
    val moveReport: StateFlow<MoveReport?> = _moveReport.asStateFlow()

    fun dismissMoveReport() {
        _moveReport.value = null
    }

    /** Termina el archivo en curso y no empieza los demás. */
    fun cancelMove() = _moving.update { it?.copy(cancelling = true) }

    /** Los archivos de [books] ya están en `libros`. */
    suspend fun areInBooksFolder(books: List<BookEntity>): Boolean =
        storageSettings.folders.first()?.let { folders -> books.all { mover.isIn(it, folders.books) } } ?: false

    /** Mueve los libros elegidos a [folder], o a `libros` si es null. */
    fun moveSelection(folder: Uri?) {
        val chosen = takeSelection() ?: return
        viewModelScope.launch {
            val target = folder ?: storageSettings.folders.first()?.books ?: return@launch
            moveAll(chosen.map { toMove(it, target) })
        }
    }

    private val _leftovers = MutableStateFlow<Leftovers?>(null)

    /** Libros y copias de antes de tener la carpeta: se pregunta una sola vez si se mueven (docs/11, K-5). */
    val leftovers: StateFlow<Leftovers?> = _leftovers.asStateFlow()

    private var leftoversPostponed = false

    fun findLeftovers() {
        // Al girar la pantalla se vuelve a pedir.
        if (leftoversPostponed) return
        viewModelScope.launch {
            if (storageSettings.leftoversAsked.first()) return@launch
            val folder = storageSettings.folders.first()?.books ?: return@launch
            // Lo que haya encontrado en la carpeta se pregunta antes.
            searchJob?.join()
            val (elsewhere, inApp) = mover.outside(folder)?.partition { it.storageLocation == StorageLocation.EXTERNAL } ?: return@launch
            val found = Leftovers(inApp, elsewhere, backups.oldCopies())
            if (found == Leftovers(emptyList(), emptyList(), emptyList())) storageSettings.setLeftoversAsked() else _leftovers.value = found
        }
    }

    /** Se cierra sin responder: vuelve a salir al abrir Atril otra vez. */
    fun postponeLeftovers() {
        leftoversPostponed = true
        _leftovers.value = null
    }

    /** Mueve [chosen]; vacío, si se deja todo donde está. No se vuelve a preguntar. */
    fun answerLeftovers(chosen: Leftovers) {
        _leftovers.value = null
        viewModelScope.launch {
            storageSettings.setLeftoversAsked()
            val folder = storageSettings.folders.first()?.books ?: return@launch
            // Primero las copias: ocupan poco y, a diferencia de los libros, después no hay otra forma de moverlas.
            val copies = chosen.backups.map { copy -> ToMove(copy.name, isBackup = true) { backups.moveHere(copy) } }
            moveAll(copies + (chosen.inApp + chosen.elsewhere).map { toMove(it, folder) })
        }
    }

    private class ToMove(val name: String, val isBackup: Boolean = false, val move: suspend () -> MoveResult)

    private fun toMove(book: BookEntity, folder: Uri) = ToMove(book.title) { mover.move(book, folder) }

    /** Uno a uno. Se para si no cabe o no se puede escribir en el destino: a los demás les pasaría lo mismo. */
    private suspend fun moveAll(files: List<ToMove>) {
        if (files.isEmpty()) return
        importMutex.withLock {
            val results = mutableListOf<MoveResult>()
            try {
                _moving.value = Moving(1, files.size, files.first().name)
                searchJob?.join()
                for ((index, file) in files.withIndex()) {
                    if (_moving.value?.cancelling == true) break
                    _moving.update { Moving(index + 1, files.size, file.name, cancelling = it?.cancelling == true) }
                    results += file.move()
                    if (results.last() in STOPS) break
                }
            } finally {
                _moving.value = null
            }
            tellMoved(files, results)
        }
    }

    private fun tellMoved(files: List<ToMove>, results: List<MoveResult>) {
        val oldLeft = results.count { it == MoveResult.OLD_FILE_LEFT }
        val moved = oldLeft + results.count { it == MoveResult.MOVED }
        val unreadable = results.count { it == MoveResult.SOURCE_UNAVAILABLE }
        val stopped = results.lastOrNull()?.takeIf { it in STOPS }
        val withBackups = files.any { it.isBackup }
        when {
            stopped != null || unreadable > 0 || oldLeft > 0 -> _moveReport.value = MoveReport(
                if (withBackups) R.plurals.move_report_files else R.plurals.move_report_books,
                moved,
                total = files.size - results.count { it == MoveResult.ALREADY_THERE },
                stopped,
                unreadable,
                oldLeft,
                backupsLeft = files.withIndex().any { (index, file) -> file.isBackup && results.getOrNull(index) !in DONE },
            )
            results.size < files.size -> _imported.value = ImportedNotice(R.plurals.move_cancelled, moved)
            moved == 0 -> _notice.value = R.string.move_all_there
            else -> _imported.value = ImportedNotice(if (withBackups) R.plurals.move_files_done else R.plurals.move_books_done, moved)
        }
    }

    fun moveToBooksFolder(book: BookEntity) {
        viewModelScope.launch { storageSettings.folders.first()?.let { moveBook(book, it.books) } }
    }

    /** Cambia de sitio el archivo de un libro, sin tocar la carpeta de Atril (docs/11, U-2). */
    fun moveBook(book: BookEntity, folder: Uri) {
        viewModelScope.launch {
            importMutex.withLock {
                _moving.value = Moving(1, 1, book.title)
                try {
                    _notice.value = when (mover.move(book, folder)) {
                        MoveResult.MOVED -> R.string.move_done
                        MoveResult.OLD_FILE_LEFT -> R.string.move_old_left
                        MoveResult.ALREADY_THERE -> R.string.move_already_there
                        MoveResult.SOURCE_UNAVAILABLE -> R.string.move_source_unavailable
                        MoveResult.DESTINATION_FAILED -> R.string.move_destination_failed
                        MoveResult.NO_SPACE -> R.string.move_no_space
                    }
                } finally {
                    _moving.value = null
                }
            }
        }
    }

    private val _notice = MutableStateFlow<Int?>(null)

    /** Aviso breve sobre el archivo de un libro (recurso de texto). */
    val notice: StateFlow<Int?> = _notice.asStateFlow()

    private val _imported = MutableStateFlow<ImportedNotice?>(null)

    /** Libros de una importación sin problemas, o añadidos a una colección: un aviso breve con su número. */
    val imported: StateFlow<ImportedNotice?> = _imported.asStateFlow()

    fun onNoticeShown() {
        if (_notice.value != null) _notice.value = null else _imported.value = null
    }

    /** Notas sin recuperar de libros que se eliminaron, por la huella del libro (RF-NOT-018). */
    val suspendedNotes: StateFlow<Map<String, List<NoteEntity>>> = noteRepository.observeSuspended()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    private val _recovering = MutableStateFlow<List<Long>>(emptyList())

    /** Libros por los que hay que preguntar si se recuperan sus notas; se pregunta de uno en uno. */
    val recovering: StateFlow<List<Long>> = _recovering.asStateFlow()

    fun askToRecoverNotes(bookId: Long) {
        _recovering.value = listOf(bookId)
    }

    /** "Ahora no": las notas siguen pendientes y el menú del libro las ofrece (docs/11, E-5). */
    fun postponeRecovery(bookId: Long) = _recovering.update { it - bookId }

    /** Las demás siguen pendientes, como con "Ahora no" (E-5). */
    fun recoverNotes(bookId: Long, ids: List<String>) {
        postponeRecovery(bookId)
        viewModelScope.launch { noteRepository.recover(ids) }
    }

    fun dismissImportResults() = close((_importState.value as? ImportState.Finished)?.results.orEmpty())

    /** Termina la importación; después se pregunta por las notas de los libros que volvieron (E-5). */
    private fun close(results: List<ImportResult>) {
        _recovering.value = results.mapNotNull {
            when (it) {
                is ImportResult.Restored -> it.bookId
                // Pudo eliminarse, volver con una copia de seguridad y recibir ahora su archivo.
                is ImportResult.FileReplaced -> it.bookId
                else -> null
            }
        }
        _importState.value = ImportState.Idle
    }

    private val ImportResult.added
        get() = this is ImportResult.Imported || this is ImportResult.Restored || this is ImportResult.FileReplaced

    private fun Set<String>.toggled(value: String) = if (value in this) this - value else this + value

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        val STOPS = setOf(MoveResult.NO_SPACE, MoveResult.DESTINATION_FAILED)
        val DONE = setOf(MoveResult.MOVED, MoveResult.OLD_FILE_LEFT)
    }
}
