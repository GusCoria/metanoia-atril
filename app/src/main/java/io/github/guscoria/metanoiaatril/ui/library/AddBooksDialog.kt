package io.github.guscoria.metanoiaatril.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.ui.DialogSystemBars

/**
 * «Seleccionar libros» de una colección vacía: toda la biblioteca, como en la selección de varios (docs/11, etapa 8).
 * Cada toque elige o quita un libro; «Añadir» los pone en la colección.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddBooksDialog(
    collectionName: String,
    books: List<BookEntity>,
    missing: Set<String>,
    timesFinished: Map<String, Int>,
    grid: Boolean,
    onAdd: (Set<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(setOf<Long>()) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DialogSystemBars()
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
                        }
                    },
                    title = {
                        Column {
                            Text(stringResource(R.string.collections_add_books_title, collectionName), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (chosen.isNotEmpty()) {
                                Text(
                                    pluralStringResource(R.plurals.library_selected, chosen.size, chosen.size),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                onAdd(chosen)
                                onDismiss()
                            },
                            enabled = chosen.isNotEmpty(),
                        ) { Text(stringResource(R.string.action_add)) }
                    },
                )
            },
        ) { padding ->
            Box(Modifier.padding(padding)) {
                BookCollection(
                    books,
                    missing,
                    timesFinished,
                    grid,
                    arrangement = Unit,
                    onOpenBook = {},
                    onOptions = {},
                    selection = chosen,
                    onToggle = { id -> chosen = if (id in chosen) chosen - id else chosen + id },
                    picking = true,
                )
            }
        }
    }
}
