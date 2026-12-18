package io.github.guscoria.metanoiaatril.ui.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.COLLECTION_MAX_CHARS
import io.github.guscoria.metanoiaatril.data.book.CollectionWithBooks
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.note.tagKey
import io.github.guscoria.metanoiaatril.ui.NameCheckRow
import io.github.guscoria.metanoiaatril.ui.NewNameField
import io.github.guscoria.metanoiaatril.ui.theme.birdTint

/** Crear, renombrar y eliminar colecciones (RF-BIB-006); tocar una la abre en la biblioteca (docs/11, C-2 y C-3). */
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
                ExtendedFloatingActionButton(onClick = { creating = true }, containerColor = MaterialTheme.colorScheme.primary) {
                    Text(stringResource(R.string.collections_new))
                }
            }
        },
    ) { padding ->
        when (val current = collections) {
            null -> Unit
            emptyList<CollectionWithBooks>() -> EmptyCollections(Modifier.padding(padding), onCreate = { creating = true })
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                // Margen inferior para que el botón flotante no tape la última.
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                items(current, key = { it.id }) { collection ->
                    CollectionRow(
                        collection,
                        onOpen = { onOpen(collection.id) },
                        onRename = { renamingId = collection.id },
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
private fun CollectionRow(collection: CollectionWithBooks, onOpen: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val count = collection.books.size
    ListItem(
        modifier = Modifier.clickable(onClick = onOpen),
        leadingContent = {
            val size = Modifier.size(width = 40.dp, height = 60.dp)
            collection.books.firstOrNull()?.let { Cover(it, size) } ?: Box(size, contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_collections), contentDescription = null)
            }
        },
        headlineContent = { Text(collection.name) },
        supportingContent = { Text(pluralStringResource(R.plurals.collections_books, count, count)) },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        painterResource(R.drawable.ic_more_vert),
                        contentDescription = stringResource(R.string.collections_options, collection.name),
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.collections_rename)) },
                        onClick = {
                            menu = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.collections_delete)) },
                        onClick = {
                            menu = false
                            onDelete()
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun EmptyCollections(modifier: Modifier, onCreate: () -> Unit) {
    Column(
        // Con desplazamiento: en horizontal o con letra grande no cabe entero.
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(R.drawable.ave_tejedor),
            contentDescription = null,
            modifier = Modifier.width(180.dp),
            colorFilter = ColorFilter.colorMatrix(MaterialTheme.colorScheme.birdTint()),
        )
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.collections_empty_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.collections_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onCreate) { Text(stringResource(R.string.collections_new)) }
    }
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
