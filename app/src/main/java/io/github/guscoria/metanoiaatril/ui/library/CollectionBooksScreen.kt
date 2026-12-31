package io.github.guscoria.metanoiaatril.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.ui.AtrilSnackbarHost
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.SectionTopBar

/**
 * Los libros de una colección, abierta desde su pestaña, en el orden de la biblioteca (docs/11, «Colecciones en la
 * barra»). Mantener pulsado un libro da su hoja de siempre, con «Quitar de esta colección»; «Seleccionar libros»
 * ofrece los que aún no están en ella.
 */
@Composable
fun CollectionBooksScreen(viewModel: LibraryViewModel, collectionId: String, onBack: () -> Unit, onOpenBook: (Long) -> Unit) {
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val library by viewModel.library.collectAsStateWithLifecycle()
    val grid by viewModel.grid.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val collection = collections?.find { it.id == collectionId }
    // Ya no existe (se eliminó y la app volvió a esta pantalla al reabrirse): se vuelve a Colecciones.
    LaunchedEffect(collections, collection) { if (collections != null && collection == null) onBack() }
    val all = library
    if (collection == null || all == null) return

    val inside = collection.books.mapTo(HashSet()) { it.id }
    val books = all.filter { it.id in inside }
    val others = all.filter { it.id !in inside }
    val missing by viewModel.missing.collectAsStateWithLifecycle()
    val timesFinished by viewModel.timesFinished.collectAsStateWithLifecycle()
    var optionsId by rememberSaveable { mutableStateOf<Long?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    LibraryNotices(viewModel, snackbar)

    Scaffold(
        snackbarHost = { AtrilSnackbarHost(snackbar) },
        topBar = {
            SectionTopBar(collection.name, onBack = onBack) {
                grid?.let { if (books.isNotEmpty()) GridToggle(it, viewModel::setGrid) }
            }
        },
        floatingActionButton = {
            if (others.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.library_select_books)) },
                    // Material oculta el texto a los lectores de pantalla: el nombre va en el icono.
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.library_select_books)) },
                    onClick = { adding = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            if (books.isEmpty()) {
                BirdMessage(
                    R.drawable.ave_tejedor,
                    200.dp,
                    stringResource(R.string.collections_no_books_title),
                    // Con la biblioteca vacía no hay nada que seleccionar.
                    stringResource(R.string.collections_no_books).takeIf { others.isNotEmpty() },
                )
            } else {
                // Sin la vista guardada no se dibuja nada, como en la biblioteca.
                grid?.let {
                    BookCollection(
                        books,
                        missing,
                        timesFinished,
                        it,
                        arrangement = sort ?: Unit,
                        onOpenBook,
                        onOptions = { book -> optionsId = book.id },
                        selection = emptySet(),
                        onToggle = {},
                    )
                }
            }
        }
    }

    BookActions(viewModel, optionsId, onDismissOptions = { optionsId = null }, onOpenBook, collectionId = collection.id)
    if (adding) {
        AddBooksDialog(
            collection.name,
            others,
            missing,
            timesFinished,
            grid = grid != false,
            onAdd = { viewModel.addToCollection(collection.id, it) },
            onDismiss = { adding = false },
        )
    }
}
