package io.github.guscoria.metanoiaatril.ui.library

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Biblioteca en cuadrícula o lista (RF-BIB-001), con lo último leído primero.
 * Orden, filtros y colecciones llegan en la Fase 4 (RF-BIB-003..006).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    pendingImport: List<Uri>,
    onPendingImportConsumed: () -> Unit,
    onOpenBook: (Long) -> Unit,
) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val grid by viewModel.grid.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    var showStorageDialog by rememberSaveable { mutableStateOf(false) }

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.library_title)) },
                actions = {
                    grid?.let { isGrid ->
                        IconButton(onClick = { viewModel.setGrid(!isGrid) }) {
                            Icon(
                                painterResource(if (isGrid) R.drawable.ic_list else R.drawable.ic_grid),
                                contentDescription = stringResource(if (isGrid) R.string.library_show_list else R.string.library_show_grid),
                            )
                        }
                    }
                    TextButton(onClick = { showStorageDialog = true }) {
                        Text(stringResource(R.string.library_storage_location))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { pickBooks.launch(arrayOf(BookFiles.EPUB_MIME, "application/octet-stream")) },
            ) { Text(stringResource(R.string.library_import)) }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            (importState as? ImportState.InProgress)?.let { ImportProgress(it) }
            when (val current = books) {
                null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                emptyList<BookEntity>() -> EmptyLibrary()
                // Sin la vista guardada no se dibuja nada: evita que la cuadrícula aparezca un instante antes que la lista.
                else -> grid?.let { BookCollection(current, it, onOpenBook) }
            }
        }
    }

    (importState as? ImportState.Finished)?.let { finished ->
        ImportResultsDialog(finished.results, onDismiss = viewModel::dismissImportResults)
    }
    if (showStorageDialog) {
        destination?.let { current ->
            StorageLocationDialog(
                current = current,
                onSelect = viewModel::setDestination,
                onDismiss = { showStorageDialog = false },
            )
        }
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
private fun EmptyLibrary() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.library_empty_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.library_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Lista y cuadrícula comparten contenedor: la lista es una cuadrícula de una columna. */
@Composable
private fun BookCollection(books: List<BookEntity>, grid: Boolean, onOpenBook: (Long) -> Unit) {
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
            if (grid) {
                BookCell(book, onClick = { onOpenBook(book.id) })
            } else {
                Column {
                    BookRow(book, onClick = { onOpenBook(book.id) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun BookCell(book: BookEntity, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Box {
            Cover(book, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
            if (book.isStarted) {
                ProgressBadge(book.percent, Modifier.align(Alignment.BottomStart).padding(6.dp))
            }
        }
        Text(
            book.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Authors(book, style = MaterialTheme.typography.bodySmall)
    }
}

/** Porcentaje con un libro abierto, sobre la portada (RF-BIB-002). */
@Composable
private fun ProgressBadge(percent: Int, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(8.dp)) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_book_open), contentDescription = null, modifier = Modifier.size(14.dp))
            Text(
                stringResource(R.string.library_progress, percent),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun BookRow(book: BookEntity, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(book, Modifier.size(width = 48.dp, height = 72.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Authors(book)
            if (book.isStarted) {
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
private fun Cover(book: BookEntity, modifier: Modifier) {
    val cover by produceState<ImageBitmap?>(null, book.coverPath) {
        value = book.coverPath?.let { path ->
            withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path)?.asImageBitmap() }
        }
    }
    val clipped = modifier.clip(RoundedCornerShape(4.dp))
    cover?.let {
        Image(it, stringResource(R.string.library_cover_description, book.title), clipped, contentScale = ContentScale.Crop)
    } ?: Box(clipped.background(MaterialTheme.colorScheme.surfaceVariant)) // Sin portada: no se inventa una (RF-IMP-003).
}

private val BookEntity.isStarted get() = locatorJson != null

private val BookEntity.percent get() = (progression * 100).roundToInt()
