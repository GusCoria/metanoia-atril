package io.github.guscoria.metanoiaatril.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.COLLECTION_MAX_CHARS
import io.github.guscoria.metanoiaatril.data.book.CollectionWithBooks
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.note.tagKey
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.NameCheckRow
import io.github.guscoria.metanoiaatril.ui.NewNameField

/**
 * Crear, renombrar y eliminar colecciones (RF-BIB-006); tocar una la abre en la biblioteca (docs/11, C-2 y C-3).
 * En cuadrícula, con su imagen de portada o el conjunto de sus libros (etapa 8).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionsScreen(viewModel: CollectionsViewModel, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    var creating by rememberSaveable { mutableStateOf(false) }
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }

    val snackbar = remember { SnackbarHostState() }
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    val deletedMessage = stringResource(R.string.collections_deleted)
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(deleted) {
        if (deleted == null) return@LaunchedEffect
        val result = snackbar.showSnackbar(deletedMessage, undo, duration = SnackbarDuration.Long)
        viewModel.onDeletedNoticeClosed(undo = result == SnackbarResult.ActionPerformed)
    }

    val coverFailed by viewModel.coverFailed.collectAsStateWithLifecycle()
    val coverFailedMessage = stringResource(R.string.collections_cover_failed)
    LaunchedEffect(coverFailed) {
        if (!coverFailed) return@LaunchedEffect
        snackbar.showSnackbar(coverFailedMessage)
        viewModel.onCoverFailedShown()
    }
    // Selector de fotos de Android: sin permisos, la app solo recibe la imagen elegida (P-1).
    var coverFor by rememberSaveable { mutableStateOf<String?>(null) }
    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { image ->
        val id = coverFor
        coverFor = null
        if (image != null && id != null) viewModel.setCover(id, image)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.collections_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
        floatingActionButton = {
            // Sin colecciones, el botón va junto a la explicación.
            if (!collections.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.collections_new)) },
                    // Material oculta el texto a los lectores de pantalla: el nombre va en el icono.
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.collections_new)) },
                    onClick = { creating = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                )
            }
        },
    ) { padding ->
        when (val current = collections) {
            null -> Unit
            emptyList<CollectionWithBooks>() -> EmptyCollections(Modifier.padding(padding), onCreate = { creating = true })
            // Cuadrícula como la de la biblioteca, para que se vea la portada (etapa 8). Abajo, sitio para el botón flotante.
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(current, key = { it.id }) { collection ->
                    CollectionCell(
                        collection,
                        onOpen = { onOpen(collection.id) },
                        onRename = { renamingId = collection.id },
                        onPickCover = {
                            coverFor = collection.id
                            pickCover.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onClearCover = { viewModel.clearCover(collection.id) },
                        onDelete = { viewModel.delete(collection.id) },
                    )
                }
            }
        }
    }

    val all = collections.orEmpty()
    if (creating) {
        CollectionNameDialog(
            title = stringResource(R.string.collections_new),
            initial = "",
            taken = all.map { it.name },
            onSave = viewModel::create,
            onDismiss = { creating = false },
        )
    }
    all.find { it.id == renamingId }?.let { collection ->
        CollectionNameDialog(
            title = stringResource(R.string.collections_rename),
            initial = collection.name,
            taken = all.filter { it.id != collection.id }.map { it.name },
            onSave = { viewModel.rename(collection.id, it) },
            onDismiss = { renamingId = null },
        )
    }
}

@Composable
private fun CollectionCell(
    collection: CollectionWithBooks,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onPickCover: () -> Unit,
    onClearCover: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val count = collection.books.size
    Column(
        Modifier.combinedClickable(
            onClick = onOpen,
            onLongClick = { menu = true },
            onLongClickLabel = stringResource(R.string.collections_options, collection.name),
        ),
    ) {
        CollectionCover(collection, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
        Text(
            collection.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                pluralStringResource(R.plurals.collections_books, count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.collections_options, collection.name))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    val close = { menu = false }
                    MenuItem(R.string.collections_rename, close, onRename)
                    MenuItem(R.string.collections_cover_pick, close, onPickCover)
                    // P-4: solo si tiene una imagen elegida.
                    if (collection.coverPath != null) MenuItem(R.string.collections_cover_books, close, onClearCover)
                    MenuItem(R.string.collections_delete, close, onDelete)
                }
            }
        }
    }
}

@Composable
private fun MenuItem(@StringRes text: Int, close: () -> Unit, action: () -> Unit) = DropdownMenuItem(
    text = { Text(stringResource(text)) },
    onClick = {
        close()
        action()
    },
)

/**
 * La imagen elegida por el usuario o, si no hay, el conjunto de sus libros: una pila con las portadas de los tres últimos
 * leídos (docs/11, etapa 8). El nombre ya se lee debajo.
 */
@Composable
private fun CollectionCover(collection: CollectionWithBooks, modifier: Modifier) {
    val quiet = modifier.clearAndSetSemantics {}
    val path = collection.coverPath
    when {
        path != null -> CoverImage(path, null, quiet)
        collection.books.isEmpty() -> Box(
            quiet.clip(COVER_SHAPE).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_collections), contentDescription = null) }
        collection.books.size == 1 -> Cover(collection.books.single(), quiet, large = true)
        else -> BoxWithConstraints(quiet) {
            val books = collection.books.take(3)
            val step = maxWidth * 0.1f
            val back = books.size - 1
            // La del último libro leído va delante; las otras asoman detrás, hacia arriba y a la derecha.
            books.asReversed().forEachIndexed { index, book ->
                val depth = back - index
                Cover(
                    book,
                    Modifier.align(Alignment.BottomStart).offset(x = step * depth, y = -step * depth).width(maxWidth - step * back).aspectRatio(2f / 3f),
                )
            }
        }
    }
}

@Composable
private fun EmptyCollections(modifier: Modifier, onCreate: () -> Unit) {
    BirdMessage(
        R.drawable.ave_tejedor,
        200.dp,
        stringResource(R.string.collections_empty_title),
        stringResource(R.string.collections_empty_body),
        modifier,
    ) { Button(onClick = onCreate) { Text(stringResource(R.string.collections_new)) } }
}

/** Nombre de una colección nueva o existente; no deja guardar uno de [taken] (C-4). */
@Composable
private fun CollectionNameDialog(title: String, initial: String, taken: List<String>, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val repeated = taken.any { tagKey(it) == tagKey(name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.replace('\n', ' ').take(COLLECTION_MAX_CHARS) },
                label = { Text(stringResource(R.string.collections_name)) },
                singleLine = true,
                isError = repeated,
                supportingText = if (repeated) {
                    { Text(stringResource(R.string.collections_repeated)) }
                } else {
                    null
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(name)
                    onDismiss()
                },
                enabled = name.isNotBlank() && !repeated,
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Colecciones de un libro, con casillas y un campo para crear otra. Cada cambio se guarda al momento (C-1). */
@Composable
internal fun CollectionPickerDialog(
    book: BookEntity,
    collections: List<CollectionWithBooks>,
    onSet: (collectionId: String, inside: Boolean) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.collections_title)) },
        text = {
            Column {
                NewNameField(stringResource(R.string.collections_new), stringResource(R.string.collections_add), COLLECTION_MAX_CHARS, onCreate)
                LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                    items(collections, key = { it.id }) { collection ->
                        NameCheckRow(collection.name, collection.books.any { it.id == book.id }) { onSet(collection.id, it) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.tags_done)) } },
    )
}

/**
 * Colecciones de varios libros (docs/11, V-4): casilla marcada si están todos, vacía si no está ninguno y con guion si
 * están algunos. Cada toque pasa por «todos», «ninguno» y lo que había. Nada cambia hasta «Aceptar».
 */
@Composable
internal fun CollectionsBatchDialog(
    books: List<BookEntity>,
    collections: List<CollectionWithBooks>,
    onApply: (inside: Map<String, Boolean>, newNames: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val ids = books.mapTo(HashSet()) { it.id }
    fun original(collection: CollectionWithBooks) = when (collection.books.count { it.id in ids }) {
        0 -> ToggleableState.Off
        ids.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    // Solo lo que cambia: true, entran todos; false, salen todos.
    var changes by rememberSaveable { mutableStateOf(mapOf<String, Boolean>()) }
    var newNames by rememberSaveable { mutableStateOf(listOf<String>()) }
    fun set(id: String, inside: Boolean?) {
        changes = if (inside == null) changes - id else changes + (id to inside)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.collections_of_books, books.size, books.size)) },
        text = {
            Column {
                NewNameField(stringResource(R.string.collections_new), stringResource(R.string.collections_add), COLLECTION_MAX_CHARS) { name ->
                    val existing = collections.find { tagKey(it.name) == tagKey(name) }
                    when {
                        name.isBlank() -> Unit
                        existing != null -> set(existing.id, if (original(existing) == ToggleableState.On) null else true)
                        newNames.none { tagKey(it) == tagKey(name) } -> newNames = newNames + name
                    }
                }
                LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                    items(newNames, key = { "nueva:$it" }) { name ->
                        TriStateRow(name, ToggleableState.On) { newNames = newNames - name }
                    }
                    items(collections, key = { it.id }) { collection ->
                        val before = original(collection)
                        val now = changes[collection.id]?.let { if (it) ToggleableState.On else ToggleableState.Off } ?: before
                        TriStateRow(collection.name, now) {
                            val next = when (now) {
                                ToggleableState.On -> ToggleableState.Off
                                ToggleableState.Off -> if (before == ToggleableState.Indeterminate) before else ToggleableState.On
                                ToggleableState.Indeterminate -> ToggleableState.On
                            }
                            set(collection.id, if (next == before) null else next == ToggleableState.On)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(changes, newNames)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_accept)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun TriStateRow(name: String, state: ToggleableState, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().triStateToggleable(state, role = Role.Checkbox, onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TriStateCheckbox(state, onClick = null, Modifier.padding(12.dp))
        Text(name, style = MaterialTheme.typography.bodyLarge)
    }
}
