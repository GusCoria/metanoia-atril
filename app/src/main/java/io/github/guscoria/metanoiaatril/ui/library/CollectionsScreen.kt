package io.github.guscoria.metanoiaatril.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.COLLECTION_MAX_CHARS
import io.github.guscoria.metanoiaatril.data.book.CollectionWithBooks
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.note.tagKey
import io.github.guscoria.metanoiaatril.ui.AtrilSnackbarHost
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.SectionTopBar
import io.github.guscoria.metanoiaatril.ui.NameCheckRow
import io.github.guscoria.metanoiaatril.ui.NewNameField

/**
 * Pestaña Colecciones: crear, renombrar, fijar en la biblioteca y eliminar colecciones (RF-BIB-006); tocar una muestra
 * sus libros (docs/11, «Colecciones en la barra»). En cuadrícula, con su imagen de portada o el conjunto de sus libros.
 */
@Composable
fun CollectionsScreen(viewModel: CollectionsViewModel, onOpen: (String) -> Unit) {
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
    // Selector de fotos de Android: sin permisos, la app solo recibe la imagen elegida (P-1). Después se encuadra (R-1).
    var coverFor by rememberSaveable { mutableStateOf<String?>(null) }
    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { image ->
        val id = coverFor
        coverFor = null
        if (image != null && id != null) viewModel.pickCover(id, image)
    }
    val grid by viewModel.grid.collectAsStateWithLifecycle()
    var optionsId by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        snackbarHost = { AtrilSnackbarHost(snackbar) },
        // Como la biblioteca (A-1): título grande con filete doble y el mismo botón de cuadrícula o lista (A-4).
        topBar = {
            SectionTopBar(stringResource(R.string.collections_title)) {
                grid?.let { if (!collections.isNullOrEmpty()) GridToggle(it, viewModel::setGrid) }
            }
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
            // Sin la vista guardada no se dibuja nada, como en la biblioteca.
            else -> grid?.let { isGrid ->
                val side = if (isGrid) 16.dp else 0.dp
                LazyVerticalGrid(
                    columns = if (isGrid) GridCells.Adaptive(minSize = 104.dp) else GridCells.Fixed(1),
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(start = side, end = side, top = 4.dp, bottom = 88.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isGrid) 14.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isGrid) 18.dp else 0.dp),
                ) {
                    items(current, key = { it.id }) { collection ->
                        // Como un libro (A-2): tocar la abre y mantenerla pulsada muestra sus opciones.
                        Box(
                            Modifier.combinedClickable(
                                onClick = { onOpen(collection.id) },
                                onLongClick = { optionsId = collection.id },
                                onLongClickLabel = stringResource(R.string.collections_options, collection.name),
                            ),
                        ) {
                            if (isGrid) CollectionCell(collection) else CollectionRow(collection)
                        }
                    }
                }
            }
        }
    }

    collections.orEmpty().find { it.id == optionsId }?.let { collection ->
        CollectionOptionsSheet(
            collection,
            onTogglePin = { viewModel.setPinned(collection.id, !collection.pinned) },
            onRename = { renamingId = collection.id },
            onPickCover = {
                coverFor = collection.id
                pickCover.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onClearCover = { viewModel.clearCover(collection.id) },
            onDelete = { viewModel.delete(collection.id) },
            onDismiss = { optionsId = null },
        )
    }

    val draft by viewModel.draft.collectAsStateWithLifecycle()
    draft?.let { CoverCropDialog(it.image, onCancel = viewModel::cancelCover, onUse = viewModel::useCover) }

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

/** Como la ficha de un libro: portada, nombre y, en lugar del autor, cuántos libros tiene. */
@Composable
private fun CollectionCell(collection: CollectionWithBooks) {
    Column {
        Box {
            CollectionCover(collection, Modifier.fillMaxWidth().aspectRatio(2f / 3f), large = true)
            if (collection.pinned) PinnedBadge(Modifier.align(Alignment.TopEnd).padding(5.dp))
        }
        Text(
            collection.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        BookCount(collection)
    }
}

@Composable
private fun CollectionRow(collection: CollectionWithBooks) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        CollectionCover(collection, Modifier.size(width = 58.dp, height = 87.dp), large = false)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(collection.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            BookCount(collection)
        }
        if (collection.pinned) Icon(painterResource(R.drawable.ic_pin), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

/** Fijada en la biblioteca (docs/08, M-23). Solo informa; TalkBack lo lee en [BookCount]. */
@Composable
private fun PinnedBadge(modifier: Modifier) {
    Box(
        modifier
            .size(30.dp)
            .background(MaterialTheme.colorScheme.surface, CircleShape)
            .padding(2.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_pin), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
    }
}

@Composable
internal fun BookCount(collection: CollectionWithBooks) {
    val count = collection.books.size
    val text = pluralStringResource(R.plurals.collections_books, count, count)
    val spoken = if (collection.pinned) stringResource(R.string.collections_count_pinned, text) else text
    Text(
        text,
        modifier = Modifier.semantics { contentDescription = spoken },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * La imagen elegida por el usuario o, si no hay, el conjunto de sus libros: una pila con las portadas de los tres últimos
 * leídos (docs/11, etapa 8). Sin libros, tela con su nombre si [large], como un libro sin portada (A-3). El nombre ya se
 * lee al lado.
 */
@Composable
internal fun CollectionCover(collection: CollectionWithBooks, modifier: Modifier, large: Boolean) {
    val quiet = modifier.clearAndSetSemantics {}
    val path = collection.coverPath
    when {
        path != null -> CoverImage(path, null, quiet)
        collection.books.isEmpty() -> ClothCover(collection.id, collection.name, quiet, large)
        collection.books.size == 1 -> Cover(collection.books.single(), quiet, large)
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
            // Todo en la lista: con letra grande en horizontal, la cabecera sola llenaba el diálogo.
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                item {
                    Column(Modifier.padding(bottom = 8.dp)) {
                        NewNameField(stringResource(R.string.collections_new), stringResource(R.string.collections_add), COLLECTION_MAX_CHARS, onCreate)
                    }
                }
                items(collections, key = { it.id }) { collection ->
                    NameCheckRow(collection.name, collection.books.any { it.id == book.id }) { onSet(collection.id, it) }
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
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                item {
                    Column(Modifier.padding(bottom = 8.dp)) {
                        NewNameField(stringResource(R.string.collections_new), stringResource(R.string.collections_add), COLLECTION_MAX_CHARS) { name ->
                            val existing = collections.find { tagKey(it.name) == tagKey(name) }
                            when {
                                name.isBlank() -> Unit
                                existing != null -> set(existing.id, if (original(existing) == ToggleableState.On) null else true)
                                newNames.none { tagKey(it) == tagKey(name) } -> newNames = newNames + name
                            }
                        }
                    }
                }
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
