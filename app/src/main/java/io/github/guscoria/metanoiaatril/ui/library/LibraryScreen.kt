package io.github.guscoria.metanoiaatril.ui.library

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.LibrarySort
import io.github.guscoria.metanoiaatril.data.book.SortField
import io.github.guscoria.metanoiaatril.data.book.isStarted
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.ui.SearchBar
import io.github.guscoria.metanoiaatril.ui.theme.Newsreader
import io.github.guscoria.metanoiaatril.ui.theme.birdTint
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    pendingCollection: String?,
    onPendingCollectionConsumed: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onOpenCollections: () -> Unit,
) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val grid by viewModel.grid.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val facets by viewModel.facets.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val openCollection = collections?.find { it.id == filters.collection }
    // Atrás sale de la colección antes que de la app.
    BackHandler(enabled = openCollection != null) { viewModel.closeCollection() }
    var searching by rememberSaveable { mutableStateOf(false) }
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
    /** Libro cuyo cambio de estado (terminado o empezar de nuevo) espera confirmación. */
    var confirming by remember { mutableStateOf<BookEntity?>(null) }

    /** Libro cuyas colecciones se están eligiendo. */
    var choosingCollections by rememberSaveable { mutableStateOf<Long?>(null) }

    /** Libro cuya eliminación espera confirmación. */
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val suspendedNotes by viewModel.suspendedNotes.collectAsStateWithLifecycle()
    val recovering by viewModel.recovering.collectAsStateWithLifecycle()

    val snackbar = remember { SnackbarHostState() }
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val noticeMessage = notice?.let { stringResource(it) }
    LaunchedEffect(noticeMessage) {
        if (noticeMessage == null) return@LaunchedEffect
        snackbar.showSnackbar(noticeMessage, duration = SnackbarDuration.Long)
        viewModel.onNoticeShown()
    }
    /** Libro cuya ubicación se está eligiendo. */
    var movingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val moving by viewModel.moving.collectAsStateWithLifecycle()

    // Colección tocada en la pantalla Colecciones.
    LaunchedEffect(pendingCollection) {
        if (pendingCollection != null) {
            viewModel.openCollection(pendingCollection)
            onPendingCollectionConsumed()
        }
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
    val onImport = { pickBooks.launch(arrayOf(BookFiles.EPUB_MIME, "application/octet-stream")) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (searching) {
                SearchBar(filters.query, stringResource(R.string.library_search_hint), viewModel::setQuery, onClose = closeSearch)
            } else TopAppBar(
                title = { Text(stringResource(R.string.library_title)) },
                actions = {
                    if (!books.isNullOrEmpty()) {
                        IconButton(onClick = { searching = true }) {
                            Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.library_search))
                        }
                        sort?.let { SortMenu(it, viewModel::setSort) }
                        IconButton(onClick = onOpenCollections) {
                            Icon(painterResource(R.drawable.ic_collections), contentDescription = stringResource(R.string.collections_title))
                        }
                    }
                    grid?.let { isGrid ->
                        IconButton(onClick = { viewModel.setGrid(!isGrid) }) {
                            Icon(
                                painterResource(if (isGrid) R.drawable.ic_list else R.drawable.ic_grid),
                                contentDescription = stringResource(if (isGrid) R.string.library_show_list else R.string.library_show_grid),
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            // Con la biblioteca vacía, el botón va junto a la explicación.
            if (!books.isNullOrEmpty()) {
                ExtendedFloatingActionButton(onClick = onImport, containerColor = MaterialTheme.colorScheme.primary) {
                    Text(stringResource(R.string.library_import))
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            (importState as? ImportState.InProgress)?.let { ImportProgress(it) }
            when (val current = books) {
                null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                emptyList<BookEntity>() -> EmptyLibrary(onImport)
                // Sin la vista guardada no se dibuja nada: evita que la cuadrícula aparezca un instante antes que la lista.
                else -> {
                    FilterRow(
                        filters = filters,
                        collectionName = openCollection?.name,
                        onCloseCollection = { viewModel.closeCollection() },
                        onOpenSheet = { filterSheet = true },
                        onToggleFavorites = viewModel::toggleFavorites,
                        onToggleState = viewModel::toggleFilter,
                        onToggle = onToggleFacet,
                    )
                    val visible = shelf
                    when {
                        visible == null -> Unit
                        visible.isEmpty() -> NoMatches(emptyCollection = openCollection?.books?.isEmpty() == true, viewModel::clearFilters)
                        else -> grid?.let {
                            BookCollection(
                                visible,
                                it,
                                onOpenBook,
                                onChangeState = { book -> confirming = book },
                                onToggleFavorite = { book -> viewModel.setFavorite(book.id, !book.favorite) },
                                onChooseCollections = { book -> choosingCollections = book.id },
                                suspendedCount = { book -> suspendedNotes[book.contentHash]?.size ?: 0 },
                                onRecoverNotes = { book -> viewModel.askToRecoverNotes(book.id) },
                                onMove = { book -> movingId = book.id },
                                onDelete = { book -> deletingId = book.id },
                            )
                        }
                    }
                }
            }
        }
    }

    if (filterSheet) {
        facets?.let { FilterSheet(it, filters, onToggleFacet, onDismiss = { filterSheet = false }) }
    }
    (importState as? ImportState.AskingSimilar)?.let { SimilarBookDialog(it.similar, onAnswer = viewModel::answerSimilar) }
    (importState as? ImportState.Finished)?.let { finished ->
        ImportResultsDialog(finished.results, onDismiss = viewModel::dismissImportResults)
    }
    books?.find { it.id == choosingCollections }?.let { book ->
        CollectionPickerDialog(
            book,
            collections.orEmpty(),
            onSet = { id, inside -> viewModel.setInCollection(book, id, inside) },
            onCreate = { viewModel.addToNewCollection(book, it) },
            onDismiss = { choosingCollections = null },
        )
    }
    if (moving) MovingDialog()
    books?.find { it.id == movingId }?.let { book ->
        MoveBookDialog(
            book,
            onMove = { destination ->
                movingId = null
                viewModel.moveBook(book, destination)
            },
            onDismiss = { movingId = null },
        )
    }
    books?.find { it.id == deletingId }?.let { book ->
        DeleteBookDialog(
            book,
            onConfirm = { alsoExternal ->
                deletingId = null
                viewModel.deleteBook(book, alsoExternal)
            },
            onDismiss = { deletingId = null },
        )
    }
    // Uno a uno: el primero que siga teniendo notas pendientes.
    books?.firstOrNull { it.id in recovering && it.contentHash in suspendedNotes }?.let { book ->
        key(book.id) {
            RecoverNotesDialog(
                book,
                suspendedNotes.getValue(book.contentHash),
                onConfirm = { recovered, rejected -> viewModel.recoverNotes(book.id, recovered, rejected) },
                onPostpone = { viewModel.postponeRecovery(book.id) },
            )
        }
    }
    confirming?.let { book ->
        ReadingStateDialog(
            book,
            onConfirm = {
                confirming = null
                if (book.finishedAt == null) viewModel.markFinished(book.id) else viewModel.restart(book.id) { onOpenBook(book.id) }
            },
            onDismiss = { confirming = null },
        )
    }
}

/** Botón "Ordenar": tocar el criterio elegido invierte el sentido (O-1). */
@Composable
private fun SortMenu(sort: LibrarySort, onSort: (LibrarySort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_sort), contentDescription = stringResource(R.string.library_sort))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SortField.entries.forEach { field ->
                val chosen = field == sort.field
                val direction = stringResource(if (sort.ascending) R.string.library_sort_ascending else R.string.library_sort_descending)
                DropdownMenuItem(
                    text = { Text(stringResource(field.label)) },
                    trailingIcon = if (chosen) {
                        { Icon(painterResource(if (sort.ascending) R.drawable.ic_arrow_upward else R.drawable.ic_arrow_downward), contentDescription = null) }
                    } else {
                        null
                    },
                    onClick = {
                        open = false
                        onSort(if (chosen) sort.copy(ascending = !sort.ascending) else LibrarySort(field, ascending = field.ascendingFirst))
                    },
                    modifier = Modifier.semantics {
                        selected = chosen
                        if (chosen) stateDescription = direction
                    },
                )
            }
        }
    }
}

private val SortField.label
    get() = when (this) {
        SortField.ADDED -> R.string.library_sort_added
        SortField.TITLE -> R.string.library_sort_title
        SortField.AUTHOR -> R.string.library_sort_author
        SortField.LAST_READ -> R.string.library_sort_last_read
    }

/** Al elegir un criterio nuevo: A→Z para textos y lo más reciente primero para fechas. */
private val SortField.ascendingFirst get() = this == SortField.TITLE || this == SortField.AUTHOR

/** Ningún libro pasa la búsqueda y los filtros (B-7), o la colección abierta aún no tiene libros. */
@Composable
private fun NoMatches(emptyCollection: Boolean, onClear: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(if (emptyCollection) R.string.collections_no_books else R.string.library_filter_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onClear) { Text(stringResource(R.string.library_filter_clear_all)) }
    }
}

@Composable
private fun ImportProgress(state: ImportState.InProgress) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.import_in_progress, state.current, state.total), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
private fun EmptyLibrary(onImport: () -> Unit) {
    Column(
        // Con desplazamiento: en horizontal o con letra grande no cabe entero.
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(R.drawable.ave_cuervo),
            contentDescription = null,
            modifier = Modifier.width(170.dp),
            colorFilter = ColorFilter.colorMatrix(MaterialTheme.colorScheme.birdTint()),
        )
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.library_empty_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.library_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onImport) { Text(stringResource(R.string.library_import)) }
    }
}

/** Lista y cuadrícula comparten contenedor: la lista es una cuadrícula de una columna. */
@Composable
private fun BookCollection(
    books: List<BookEntity>,
    grid: Boolean,
    onOpenBook: (Long) -> Unit,
    onChangeState: (BookEntity) -> Unit,
    onToggleFavorite: (BookEntity) -> Unit,
    onChooseCollections: (BookEntity) -> Unit,
    suspendedCount: (BookEntity) -> Int,
    onRecoverNotes: (BookEntity) -> Unit,
    onMove: (BookEntity) -> Unit,
    onDelete: (BookEntity) -> Unit,
) {
    val side = if (grid) 16.dp else 0.dp
    LazyVerticalGrid(
        // Adaptable: tres portadas por fila en un teléfono y más en tableta u horizontal.
        columns = if (grid) GridCells.Adaptive(minSize = 104.dp) else GridCells.Fixed(1),
        modifier = Modifier.fillMaxSize(),
        // Margen inferior para que el botón flotante no tape el último libro.
        contentPadding = PaddingValues(start = side, end = side, bottom = 88.dp),
        horizontalArrangement = Arrangement.spacedBy(if (grid) 12.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(if (grid) 16.dp else 0.dp),
    ) {
        items(books, key = { it.id }) { book ->
            BookWithMenu(
                book,
                onClick = { onOpenBook(book.id) },
                onChangeState = { onChangeState(book) },
                onToggleFavorite = { onToggleFavorite(book) },
                onChooseCollections = { onChooseCollections(book) },
                suspendedCount = suspendedCount(book),
                onRecoverNotes = { onRecoverNotes(book) },
                onMove = { onMove(book) },
                onDelete = { onDelete(book) },
            ) {
                if (grid) {
                    BookCell(book)
                } else {
                    BookRow(book)
                    HorizontalDivider()
                }
            }
        }
    }
}

/** Tocar abre el libro; mantenerlo pulsado muestra su menú. */
@Composable
private fun BookWithMenu(
    book: BookEntity,
    onClick: () -> Unit,
    onChangeState: () -> Unit,
    onToggleFavorite: () -> Unit,
    onChooseCollections: () -> Unit,
    suspendedCount: Int,
    onRecoverNotes: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier.combinedClickable(
                onClick = onClick,
                onLongClick = { open = true },
                onLongClickLabel = stringResource(R.string.library_book_options),
            ),
        ) { content() }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(if (book.finishedAt == null) R.string.library_mark_finished else R.string.library_restart)) },
                onClick = {
                    open = false
                    onChangeState()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(if (book.favorite) R.string.library_favorite_remove else R.string.library_favorite_add)) },
                onClick = {
                    open = false
                    onToggleFavorite()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.collections_choose)) },
                onClick = {
                    open = false
                    onChooseCollections()
                },
            )
            if (suspendedCount > 0) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.recover_menu, suspendedCount)) },
                    onClick = {
                        open = false
                        onRecoverNotes()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.move_title)) },
                onClick = {
                    open = false
                    onMove()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_delete)) },
                onClick = {
                    open = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun BookCell(book: BookEntity) {
    Column {
        Box {
            val finished = book.finishedAt != null
            val border = if (finished) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, COVER_SHAPE) else Modifier
            Cover(book, Modifier.fillMaxWidth().aspectRatio(2f / 3f).then(border))
            if (finished || book.isStarted) StateBadge(book, Modifier.align(Alignment.BottomStart).padding(6.dp))
            if (book.favorite) {
                // Mismo fondo que el porcentaje, para que se lea sobre cualquier portada (F-2).
                Surface(Modifier.align(Alignment.TopEnd).padding(6.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    FavoriteIcon(Modifier.padding(4.dp).size(16.dp))
                }
            }
        }
        Text(
            book.title,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = Newsreader),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Authors(book, style = MaterialTheme.typography.bodySmall)
    }
}

/** Sobre la portada: porcentaje con un libro abierto o, en color, "Terminado" con uno cerrado (RF-BIB-002). */
@Composable
private fun StateBadge(book: BookEntity, modifier: Modifier) {
    val finished = book.finishedAt != null
    val color = if (finished) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    Surface(modifier, shape = RoundedCornerShape(8.dp), color = color) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(if (finished) R.drawable.ic_book_finished else R.drawable.ic_book_open),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                if (finished) stringResource(R.string.library_finished) else stringResource(R.string.library_progress, book.percent),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun BookRow(book: BookEntity) {
    val finished = book.finishedAt != null
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (finished) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(book, Modifier.size(width = 48.dp, height = 72.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (book.favorite) FavoriteIcon(Modifier.padding(start = 6.dp).size(16.dp))
            }
            Authors(book)
            if (finished) {
                StateBadge(book, Modifier.padding(top = 4.dp))
            } else if (book.isStarted) {
                Text(
                    stringResource(R.string.library_progress, book.percent),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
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
private fun Authors(book: BookEntity, style: TextStyle = MaterialTheme.typography.bodyMedium) {
    Text(
        book.authors ?: stringResource(R.string.library_no_author),
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun Cover(book: BookEntity, modifier: Modifier) {
    val cover by produceState<ImageBitmap?>(null, book.coverPath) {
        value = book.coverPath?.let { path ->
            withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path)?.asImageBitmap() }
        }
    }
    val clipped = modifier.clip(COVER_SHAPE)
    cover?.let {
        Image(it, stringResource(R.string.library_cover_description, book.title), clipped, contentScale = ContentScale.Crop)
    } ?: Box(clipped.background(MaterialTheme.colorScheme.surfaceVariant)) // Sin portada: no se inventa una (RF-IMP-003).
}

private val COVER_SHAPE = RoundedCornerShape(4.dp)

private val BookEntity.percent get() = (progression * 100).roundToInt()
