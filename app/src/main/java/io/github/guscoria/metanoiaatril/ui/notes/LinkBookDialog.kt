package io.github.guscoria.metanoiaatril.ui.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.BookEntity

/** Elegir libro y después capítulo de su índice (RF-NOT-004, RF-NOT-006). */
@Composable
fun LinkBookDialog(viewModel: NoteViewModel, onDismiss: () -> Unit) {
    val library by viewModel.library.collectAsStateWithLifecycle()
    var book by remember { mutableStateOf<BookEntity?>(null) }
    // null mientras se lee el índice.
    var chapters by remember { mutableStateOf<List<Chapter>?>(null) }
    LaunchedEffect(book) {
        chapters = null
        book?.let { chapters = viewModel.chapters(it) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (book == null) R.string.notes_pick_book else R.string.notes_pick_chapter)) },
        text = {
            val chosen = book
            val list = chapters
            Box(Modifier.heightIn(max = 420.dp)) {
                when {
                    chosen == null -> LazyColumn {
                        items(library, key = { it.id }) { item ->
                            Row(item.title, item.authors) { book = item }
                        }
                    }
                    list == null -> CircularProgressIndicator(Modifier.align(Alignment.Center).padding(24.dp))
                    else -> LazyColumn {
                        // El capítulo es opcional: la nota puede quedar asociada solo al libro.
                        item {
                            Row(stringResource(R.string.notes_no_chapter), null) {
                                viewModel.link(chosen, null)
                                onDismiss()
                            }
                        }
                        items(list) { chapter ->
                            Row(chapter.title, null, indent = chapter.depth) {
                                viewModel.link(chosen, chapter)
                                onDismiss()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun Row(title: String, subtitle: String?, indent: Int = 0, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = (indent * 16).dp, top = 10.dp, bottom = 10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
