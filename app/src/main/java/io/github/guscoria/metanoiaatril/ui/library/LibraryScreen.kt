package io.github.guscoria.metanoiaatril.ui.library

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.LibraryFilters
import io.github.guscoria.metanoiaatril.data.book.isStarted
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.ui.AtrilSnackbarHost
import io.github.guscoria.metanoiaatril.ui.Bird
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.SearchBar
import io.github.guscoria.metanoiaatril.ui.SectionTopBar
import io.github.guscoria.metanoiaatril.ui.folder.rememberWithFolder
import io.github.guscoria.metanoiaatril.ui.notes.SelectionBar
import io.github.guscoria.metanoiaatril.ui.theme.fitting
import kotlin.math.roundToInt

/**
 * Biblioteca en cuadrícula o lista (RF-BIB-001), con orden elegible (RF-BIB-003), búsqueda (RF-BIB-004)
 * y filtros combinables (RF-BIB-005). Una colección abierta (RF-BIB-006) es un filtro más (docs/11, C-3).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    pendingImport: List<Uri>,
    onPendingImportConsumed: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onOpenStats: () -> Unit,
) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val grid by viewModel.grid.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val facets by viewModel.facets.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val openCollection = collections?.find { it.id == filters.collection }
    // Una colección vacía cambia «Importar» por «Seleccionar libros» (docs/11, «Llenar una colección vacía»).
    val emptyCollection = openCollection?.books?.isEmpty() == true
    var addingBooks by rememberSaveable { mutableStateOf(false) }
    // Atrás sale de la colección antes que de la app.
    BackHandler(enabled = openCollection != null) { viewModel.closeCollection() }
    // La búsqueda sobrevive al cambio de pestaña (el ViewModel es de la actividad): al volver se ve qué se busca.
    var searching by rememberSaveable { mutableStateOf(filters.query.isNotEmpty()) }
    val closeSearch = {
        searching = false
        viewModel.setQuery("")
    }
    BackHandler(enabled = searching, onBack = closeSearch)
    var filterSheet by rememberSaveable { mutableStateOf(false) }
    val onToggleFacet = { kind: FacetKind, value: String ->
        when (kind) {
            FacetKind.AUTHOR -> viewModel.toggleAuthor(value)
            FacetKind.LANGUAGE -> viewModel.toggleLanguage(value)
            FacetKind.PUBLISHER -> viewModel.togglePublisher(value)
        }
    }
    val shelf by viewModel.shelf.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    /** Libro cuya hoja de opciones está abierta. */
    var optionsId by rememberSaveable { mutableStateOf<Long?>(null) }
    val recovering by viewModel.recovering.collectAsStateWithLifecycle()
    val suspendedNotes by viewModel.suspendedNotes.collectAsStateWithLifecycle()

    // Varios libros a la vez (docs/11, etapa 8). Atrás termina la selección antes que la búsqueda o la colección.
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val selecting = selection.isNotEmpty()
    BackHandler(enabled = selecting, onBack = viewModel::clearSelection)
    var choosingSelectionCollections by rememberSaveable { mutableStateOf(false) }
    var movingSelection by rememberSaveable { mutableStateOf(false) }
    var deletingSelection by rememberSaveable { mutableStateOf(false) }
    val moveSelectionToBooks = rememberWithFolder {
        movingSelection = false
        viewModel.moveSelection(folder = null)
    }

    val snackbar = remember { SnackbarHostState() }
    LibraryNotices(viewModel, snackbar)
    val favoritesChanged by viewModel.favoritesChanged.collectAsStateWithLifecycle()
    val favoritesMessage = favoritesChanged?.let {
        pluralStringResource(if (it.favorite) R.plurals.library_favorites_added else R.plurals.library_favorites_removed, it.count, it.count)
    }
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(favoritesChanged) {
        if (favoritesMessage == null) return@LaunchedEffect
        val result = snackbar.showSnackbar(favoritesMessage, undo, duration = SnackbarDuration.Long)
        viewModel.onFavoritesNoticeClosed(undo = result == SnackbarResult.ActionPerformed)
    }
    // Archivos recibidos por Compartir o Abrir con.
    LaunchedEffect(pendingImport) {
        if (pendingImport.isNotEmpty()) {
            viewModel.import(pendingImport)
            onPendingImportConsumed()
        }
    }

    // application/octet-stream: algunos proveedores no reconocen el tipo EPUB; Readium rechaza lo que no lo sea.
    val pickBooks = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.import(uris)
    }
    val onPickFiles = { pickBooks.launch(arrayOf(BookFiles.EPUB_MIME, "application/octet-stream")) }
    val booksFolder by viewModel.booksFolder.collectAsStateWithLifecycle()
    val folderProgress by viewModel.folderProgress.collectAsStateWithLifecycle()
    val folderFindings by viewModel.folderFindings.collectAsStateWithLifecycle()
    // Al abrir la app y al volver a la biblioteca (docs/11, V-2).
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.searchFolder(manual = false) }
    // Recién creada o elegida: puede traer libros de otra instalación.
    LaunchedEffect(booksFolder) {
        if (booksFolder != null) {
            viewModel.searchFolder(manual = false)
            viewModel.findLeftovers()
        }
    }
    // Buscar en `libros` o elegir archivos. Sin la carpeta, antes la pide (docs/11, K-1).
    var importMenu by remember { mutableStateOf(false) }
    val onImport = rememberWithFolder { importMenu = true }
    if (importMenu) {
        OptionsSheet(stringResource(R.string.import_title), onDismiss = { importMenu = false }) {
            Option(R.drawable.ic_search, stringResource(R.string.folder_search), stringResource(R.string.folder_search_detail)) {
                importMenu = false
                viewModel.searchFolder(manual = true)
            }
            Option(R.drawable.ic_collections, stringResource(R.string.import_pick_files), stringResource(R.string.import_pick_files_detail)) {
                importMenu = false
                onPickFiles()
            }
        }
    }
    val leftovers by viewModel.leftovers.collectAsStateWithLifecycle()
    val missing by viewModel.missing.collectAsStateWithLifecycle()
    val timesFinished by viewModel.timesFinished.collectAsStateWithLifecycle()

    Scaffold(
        snackbarHost = { AtrilSnackbarHost(snackbar) },
        topBar = {
            if (selecting) {
                val allFavorite = shelf.orEmpty().filter { it.id in selection }.all { it.favorite }
                SelectionBar(selection.size, onClose = viewModel::clearSelection, title = R.plurals.library_selected) {
                    IconButton(onClick = viewModel::toggleFavoriteSelection) {
                        Icon(
                            painterResource(if (allFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border),
                            contentDescription = stringResource(if (allFavorite) R.string.library_favorite_remove else R.string.library_favorite_add),
                        )
                    }
                    IconButton(onClick = { choosingSelectionCollections = true }) {
                        Icon(painterResource(R.drawable.ic_collections), contentDescription = stringResource(R.string.collections_title))
                    }
                    IconButton(onClick = { movingSelection = true }) {
                        Icon(painterResource(R.drawable.ic_move), contentDescription = stringResource(R.string.move_title_several))
                    }
                    IconButton(onClick = { deletingSelection = true }) {
                        Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.library_delete_confirm))
                    }
                }
            } else if (searching) {
                SearchBar(filters.query, stringResource(R.string.library_search_hint), viewModel::setQuery, onClose = closeSearch)
            } else {
                SectionTopBar(stringResource(R.string.library_title)) {
                    if (!books.isNullOrEmpty()) {
                        IconButton(onClick = { searching = true }) {
                            Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.library_search))
                        }
                        IconButton(onClick = { filterSheet = true }) {
                            Icon(painterResource(R.drawable.ic_filter), contentDescription = stringResource(R.string.library_sort_and_filter))
                        }
                    }
                    // Siempre: lo leído sigue contando aunque se eliminen los libros (docs/15).
                    IconButton(onClick = onOpenStats) {
                        Icon(painterResource(R.drawable.ic_stats), contentDescription = stringResource(R.string.stats_title))
                    }
                    grid?.let { GridToggle(it, viewModel::setGrid) }
                }
            }
        },
        floatingActionButton = {
            // Con la biblioteca vacía, el botón va junto a la explicación. Mientras se eligen libros, no se importa.
            if (!books.isNullOrEmpty() && !selecting && emptyCollection) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.library_select_books)) },
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.library_select_books)) },
                    onClick = { addingBooks = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                )
            } else if (!books.isNullOrEmpty() && !selecting) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.library_import)) },
                    // Material oculta el texto a los lectores de pantalla: el nombre va en el icono.
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.library_import)) },
                    onClick = onImport,
                    containerColor = MaterialTheme.colorScheme.primary,
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val importing = importState as? ImportState.InProgress
            val progress = importing ?: folderProgress
            val progressText = if (importing != null) R.string.import_in_progress else R.string.folder_in_progress
            // Con libros, el avance va arriba y se puede seguir usando la biblioteca.
            val onCancel = viewModel::cancelImport.takeIf { importing != null }
            if (progress != null && !books.isNullOrEmpty()) ImportProgress(progress, progressText, onCancel)
            when (val current = books) {
                null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                emptyList<BookEntity>() -> if (progress != null) {
                    val text = stringResource(progressText, progress.current, progress.total)
                    BirdMessage(R.drawable.ave_pelicano, 190.dp, stringResource(R.string.import_bringing), text) {
                        ProgressBar(progress)
                        onCancel?.let { CancelImport(progress, it) }
                    }
                } else {
                    EmptyLibrary(onImport)
                }
                // Sin la vista guardada no se dibuja nada: evita que la cuadrícula aparezca un instante antes que la lista.
                else -> {
                    FilterRow(
                        filters = filters,
                        collections = collections.orEmpty(),
                        onShowAll = viewModel::showAll,
                        onToggleCollection = viewModel::toggleCollection,
                        onToggleFavorites = viewModel::toggleFavorites,
                        onToggleState = viewModel::toggleFilter,
                        onToggle = onToggleFacet,
                    )
                    val visible = shelf
                    when {
                        visible == null -> Unit
                        visible.isEmpty() -> NoMatches(filters, emptyCollection, viewModel::clearFilters)
                        else -> grid?.let {
                            BookCollection(
                                visible,
                                missing,
                                timesFinished,
                                it,
                                arrangement = filters to sort,
                                onOpenBook,
                                onOptions = { optionsId = it.id },
                                selection = selection,
                                onToggle = viewModel::toggleSelection,
                            )
                        }
                    }
                }
            }
        }
    }

    val library by viewModel.library.collectAsStateWithLifecycle()
    val pickFrom = library
    val pickInto = openCollection
    if (addingBooks && pickInto != null && pickFrom != null) {
        AddBooksDialog(
            pickInto.name,
            pickFrom.filter { book -> pickInto.books.none { it.id == book.id } },
            missing,
            timesFinished,
            grid = grid != false,
            onAdd = { viewModel.addToCollection(pickInto.id, it) },
            onDismiss = { addingBooks = false },
        )
    }

    if (filterSheet) {
        val currentFacets = facets
        val currentSort = sort
        if (currentFacets != null && currentSort != null) {
            FilterSheet(
                currentFacets,
                currentSort,
                filters,
                count = shelf.orEmpty().size,
                onSort = viewModel::setSort,
                onToggleState = viewModel::toggleFilter,
                onToggle = onToggleFacet,
                onDismiss = { filterSheet = false },
            )
        }
    }
    // Una pregunta a la vez: espera a que terminen las de la importación. Un libro que vuelve sin notas pendientes no pregunta.
    val askingNotes = books.orEmpty().any { it.id in recovering && it.contentHash in suspendedNotes }
    if (importState == ImportState.Idle && !askingNotes) {
        val findings = folderFindings
        if (findings != null) {
            FolderBooksDialog(findings, onConfirm = viewModel::addFromFolder, onPostpone = viewModel::postponeFolder)
        } else {
            leftovers?.let { LeftoversDialog(it, onAnswer = viewModel::answerLeftovers, onDismiss = viewModel::postponeLeftovers) }
        }
    }
    (importState as? ImportState.AskingSimilar)?.let { SimilarBooksDialog(it.similar, onAnswer = viewModel::answerSimilar) }
    (importState as? ImportState.Finished)?.let { finished ->
        ImportResultsDialog(finished.results, onPickAnother = onPickFiles, onDismiss = viewModel::dismissImportResults)
    }
    BookActions(viewModel, optionsId, onDismissOptions = { optionsId = null }, onOpenBook)
    if (movingSelection && selecting) {
        val chosen = shelf.orEmpty().filter { it.id in selection }
        // Hasta saberlo no se ofrece: así el botón no aparece y desaparece.
        val alreadyInBooks by produceState(initialValue = true, chosen) { value = viewModel.areInBooksFolder(chosen) }
        MoveBooksDialog(
            chosen.size,
            onMoveToBooks = moveSelectionToBooks.takeUnless { alreadyInBooks },
            onMove = {
                movingSelection = false
                viewModel.moveSelection(it)
            },
            onDismiss = { movingSelection = false },
        )
    }
    if (deletingSelection && selecting) {
        val chosen = shelf.orEmpty().filter { it.id in selection }
        val onConfirm = { alsoExternal: Boolean ->
            deletingSelection = false
            viewModel.deleteSelection(alsoExternal)
        }
        val onDismiss = { deletingSelection = false }
        val only = chosen.singleOrNull()
        if (only != null) DeleteBookDialog(only, onConfirm, onDismiss) else DeleteBooksDialog(chosen, missing, onConfirm, onDismiss)
    }
    if (choosingSelectionCollections) {
        CollectionsBatchDialog(
            shelf.orEmpty().filter { it.id in selection },
            collections.orEmpty(),
            onApply = viewModel::setSelectionCollections,
            onDismiss = { choosingSelectionCollections = false },
        )
    }
}

/** Ningún libro pasa la búsqueda y los filtros (B-7), o la colección abierta aún no tiene libros. */
@Composable
private fun NoMatches(filters: LibraryFilters, emptyCollection: Boolean, onClear: () -> Unit) {
    // Solo se busca: el texto se borra desde su campo.
    val searchOnly = !filters.any && filters.query.isNotBlank()
    BirdMessage(
        if (emptyCollection) R.drawable.ave_tejedor else R.drawable.ave_carpintero,
        200.dp,
        title = when {
            emptyCollection -> stringResource(R.string.collections_no_books_title)
            filters.query.isNotBlank() -> stringResource(R.string.library_search_empty, filters.query.trim())
            else -> stringResource(R.string.library_filter_empty)
        },
        body = when {
            emptyCollection -> stringResource(R.string.collections_no_books)
            searchOnly -> stringResource(R.string.library_search_empty_hint)
            else -> null
        },
    ) {
        if (!searchOnly) TextButton(onClick = onClear) { Text(stringResource(R.string.library_filter_clear_all)) }
    }
}

@Composable
private fun ImportProgress(state: ImportState.InProgress, @StringRes text: Int, onCancel: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Bird(R.drawable.ave_pelicano, 56.dp)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(stringResource(text, state.current, state.total), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            ProgressBar(state)
        }
        onCancel?.let { CancelImport(state, it) }
    }
}

/** Se cancela entre libros: con uno solo, o ya en el último, no queda nada que cancelar. */
@Composable
private fun CancelImport(state: ImportState.InProgress, onCancel: () -> Unit) {
    if (state.current < state.total) {
        TextButton(onClick = onCancel, enabled = !state.cancelling) {
            Text(stringResource(if (state.cancelling) R.string.import_cancelling else R.string.action_cancel))
        }
    }
}

@Composable
private fun ProgressBar(state: ImportState.InProgress) {
    val modifier = Modifier.fillMaxWidth().height(8.dp)
    // Con un solo libro no hay avance que medir.
    if (state.total > 1) {
        LinearProgressIndicator(progress = { state.current.toFloat() / state.total }, modifier)
    } else {
        LinearProgressIndicator(modifier)
    }
}

@Composable
private fun EmptyLibrary(onImport: () -> Unit) {
    BirdMessage(R.drawable.ave_cuervo, 200.dp, stringResource(R.string.library_empty_title), stringResource(R.string.library_empty_body)) {
        Button(onClick = onImport) { Text(stringResource(R.string.library_import)) }
    }
}

/**
 * Lista y cuadrícula comparten contenedor: la lista es una cuadrícula de una columna. Mantener pulsado abre las opciones;
 * mientras se eligen varios (V-1), tocar o mantener pulsado elige o quita. Con [picking], cada toque elige o quita
 * aunque no haya ninguno elegido (para llenar una colección). [missing]: archivos que no están. [timesFinished]: cuántas
 * veces se ha terminado cada libro, por su huella.
 */
@Composable
internal fun BookCollection(
    books: List<BookEntity>,
    missing: Set<String>,
    timesFinished: Map<String, Int>,
    grid: Boolean,
    arrangement: Any,
    onOpenBook: (Long) -> Unit,
    onOptions: (BookEntity) -> Unit,
    selection: Set<Long>,
    onToggle: (Long) -> Unit,
    picking: Boolean = false,
) {
    val state = rememberLazyGridState()
    // Con otros filtros u otro orden se vuelve arriba; si no, la lista seguiría al libro que estaba el primero.
    var shown by remember { mutableStateOf(arrangement) }
    LaunchedEffect(books) {
        if (shown != arrangement) {
            shown = arrangement
            state.scrollToItem(0)
        }
    }
    val side = if (grid) 16.dp else 0.dp
    LazyVerticalGrid(
        // Adaptable: tres portadas por fila en un teléfono y más en tableta u horizontal.
        columns = if (grid) GridCells.Adaptive(minSize = 104.dp) else GridCells.Fixed(1),
        modifier = Modifier.fillMaxSize(),
        state = state,
        // Arriba, sitio para la sombra de las portadas; abajo, para que el botón flotante no tape el último libro.
        contentPadding = PaddingValues(start = side, end = side, top = 4.dp, bottom = 88.dp),
        horizontalArrangement = Arrangement.spacedBy(if (grid) 14.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(if (grid) 18.dp else 0.dp),
    ) {
        val selecting = picking || selection.isNotEmpty()
        items(books, key = { it.id }) { book ->
            val chosen = book.id in selection
            Box(
                Modifier
                    .combinedClickable(
                        onClickLabel = if (selecting) stringResource(if (chosen) R.string.library_unselect else R.string.library_select) else null,
                        onLongClickLabel = if (selecting) null else stringResource(R.string.library_book_options),
                        onLongClick = { if (selecting) onToggle(book.id) else onOptions(book) },
                        onClick = { if (selecting) onToggle(book.id) else onOpenBook(book.id) },
                    )
                    .semantics { if (selecting) selected = chosen },
            ) {
                val hasFile = book.hasFile(missing)
                if (grid) BookCell(book, hasFile, chosen) else BookRow(book, hasFile, chosen, timesFinished[book.contentHash] ?: 0)
            }
        }
    }
}

/** Cuadrícula o lista: el mismo botón en la biblioteca y en las colecciones (docs/11, A-4). */
@Composable
internal fun GridToggle(grid: Boolean, onSet: (Boolean) -> Unit) {
    IconButton(onClick = { onSet(!grid) }) {
        Icon(
            painterResource(if (grid) R.drawable.ic_list else R.drawable.ic_grid),
            contentDescription = stringResource(if (grid) R.string.library_show_list else R.string.library_show_grid),
        )
    }
}

@Composable
private fun BookCell(book: BookEntity, hasFile: Boolean, chosen: Boolean) {
    Column {
        Box {
            val finished = book.finishedAt != null
            val border = if (finished) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, COVER_SHAPE) else Modifier
            Cover(book, Modifier.fillMaxWidth().aspectRatio(2f / 3f).then(border), large = true)
            if (chosen) ChosenMark()
            if (finished || book.isStarted) StateBadge(book, Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 7.dp))
            if (book.favorite) {
                // Mismo fondo que el porcentaje, para que se lea sobre cualquier portada (F-2).
                Surface(Modifier.align(Alignment.TopEnd).padding(6.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    FavoriteIcon(Modifier.padding(4.dp).size(16.dp))
                }
            }
        }
        Text(
            book.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Authors(book)
        if (!hasFile) NoFile(stringResource(R.string.library_no_file))
    }
}

/** Sobre la portada: porcentaje con un libro abierto o, en color, "Terminado" con uno cerrado (RF-BIB-002). */
@Composable
private fun StateBadge(book: BookEntity, modifier: Modifier) {
    val finished = book.finishedAt != null
    val finishedText = stringResource(R.string.library_finished)
    val color = if (finished) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    // Lo que queda en la portada más estrecha: iguales en todas.
    val style = MaterialTheme.typography.labelMedium.fitting(listOf(finishedText, stringResource(R.string.library_progress, 100)), 66.dp)
    Surface(modifier, shape = RoundedCornerShape(6.dp), color = color) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(if (finished) R.drawable.ic_book_finished else R.drawable.ic_book_open),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                if (finished) finishedText else stringResource(R.string.library_progress, book.percent),
                style = style,
                maxLines = 1,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun BookRow(book: BookEntity, hasFile: Boolean, chosen: Boolean, timesFinished: Int) {
    val finished = book.finishedAt != null
    val background = when {
        chosen -> MaterialTheme.colorScheme.secondaryContainer
        finished -> MaterialTheme.colorScheme.primaryContainer
        else -> Color.Transparent
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Cover(book, Modifier.size(width = 58.dp, height = 87.dp))
            if (chosen) ChosenMark()
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(book.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Authors(book)
            if (!hasFile) {
                NoFile(if (book.isStarted && !finished) stringResource(R.string.library_no_file_progress, book.percent) else stringResource(R.string.library_no_file_detail))
            }
            val state = book.readingState(timesFinished)
            if (state != null && (finished || hasFile)) {
                Text(
                    state,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (book.favorite) FavoriteIcon(Modifier.size(24.dp))
    }
}

/** Libro elegido: la portada se tiñe y lleva una ✓. No es un borde, porque el borde ya marca los terminados. */
@Composable
private fun BoxScope.ChosenMark() {
    Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), COVER_SHAPE))
    Surface(Modifier.align(Alignment.TopStart).padding(6.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
        Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.padding(3.dp).size(16.dp))
    }
}

@Composable
private fun FavoriteIcon(modifier: Modifier) {
    Icon(
        painterResource(R.drawable.ic_favorite),
        contentDescription = stringResource(R.string.library_favorite),
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier,
    )
}

@Composable
private fun Authors(book: BookEntity) {
    Text(
        book.authors ?: stringResource(R.string.library_no_author),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Vino de una copia de seguridad y falta importar su EPUB (docs/12). */
@Composable
private fun NoFile(text: String) {
    Text(text, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
}

/** «Terminado», «34 %» o, si ya se terminó antes, «Releyendo, 2.ª lectura · 34 %» (docs/15, ES-9); null sin abrir. */
@Composable
internal fun BookEntity.readingState(timesFinished: Int): String? = when {
    finishedAt != null -> stringResource(R.string.library_finished)
    !isStarted -> null
    timesFinished > 0 -> stringResource(R.string.library_rereading, timesFinished + 1, percent)
    else -> stringResource(R.string.library_progress, percent)
}

/** Tiene su EPUB: ni vino sin él de una copia de seguridad ni faltaba en la última revisión ([missing]). */
internal fun BookEntity.hasFile(missing: Set<String>) = hasFile && fileUri !in missing

internal val BookEntity.percent get() = (progression * 100).roundToInt()
