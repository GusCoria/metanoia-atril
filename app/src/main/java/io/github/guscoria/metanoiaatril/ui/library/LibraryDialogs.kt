package io.github.guscoria.metanoiaatril.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.FolderBook
import io.github.guscoria.metanoiaatril.data.book.FolderFindings
import io.github.guscoria.metanoiaatril.data.book.ImportFailure
import io.github.guscoria.metanoiaatril.data.book.ImportResult
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.settings.BookDestination
import io.github.guscoria.metanoiaatril.ui.NameCheckRow
import io.github.guscoria.metanoiaatril.ui.settings.folderLabel

/** Resultado de cada archivo importado (RF-IMP-001). */
@Composable
fun ImportResultsDialog(results: List<ImportResult>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_results_title)) },
        text = {
            LazyColumn {
                items(results) { result ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(result.fileName, style = MaterialTheme.typography.labelLarge)
                        Text(
                            resultMessage(result),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (result is ImportResult.Failed) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

@Composable
private fun resultMessage(result: ImportResult): String = when (result) {
    is ImportResult.Imported -> stringResource(R.string.import_result_imported, result.title)
    is ImportResult.Restored -> stringResource(R.string.import_result_restored, result.title)
    is ImportResult.FileReplaced -> stringResource(R.string.import_result_file_replaced, result.title)
    // Se resuelve antes de mostrar los resultados; si no, sería un libro sin añadir.
    is ImportResult.Similar -> stringResource(R.string.import_result_skipped, result.existing.title)
    is ImportResult.Skipped -> stringResource(R.string.import_result_skipped, result.existingTitle)
    is ImportResult.Duplicate -> stringResource(R.string.import_result_duplicate, result.existingTitle)
    is ImportResult.Failed -> stringResource(
        when (result.reason) {
            ImportFailure.UNREADABLE -> R.string.import_failure_unreadable
            ImportFailure.NOT_EPUB -> R.string.import_failure_not_epub
            ImportFailure.DAMAGED -> R.string.import_failure_damaged
            ImportFailure.DESTINATION_UNAVAILABLE -> R.string.import_failure_destination
            ImportFailure.UNEXPECTED -> R.string.import_failure_unexpected
        },
    )
}

/** Libros de la carpeta que no están en la biblioteca; nada se añade sin confirmar (docs/11, V-3 a V-5). */
@Composable
fun FolderBooksDialog(
    findings: FolderFindings,
    onConfirm: (chosen: List<FolderBook>, rejected: List<FolderBook>) -> Unit,
    onPostpone: () -> Unit,
) {
    val books = findings.books
    /** Huellas cuya casilla cambió el usuario respecto a la sugerencia. */
    var changed by rememberSaveable { mutableStateOf(setOf<String>()) }
    val (chosen, rejected) = books.partition { it.suggested != (it.file.hash in changed) }
    AlertDialog(
        onDismissRequest = onPostpone,
        title = { Text(stringResource(R.string.folder_search)) },
        text = {
            Column {
                Text(
                    if (books.isEmpty()) stringResource(R.string.folder_nothing_new)
                    else pluralStringResource(R.plurals.folder_found, books.size, books.size),
                )
                if (findings.unreadable > 0) {
                    Text(
                        pluralStringResource(R.plurals.folder_unreadable, findings.unreadable, findings.unreadable),
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                    items(books, key = { it.file.hash }) { book ->
                        val hash = book.file.hash
                        val detail = when {
                            book.deleted -> stringResource(R.string.folder_deleted)
                            book.similar -> stringResource(R.string.folder_similar)
                            else -> book.file.authors
                        }
                        NameCheckRow(book.file.title.orEmpty(), book in chosen, detail) {
                            changed = if (hash in changed) changed - hash else changed + hash
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (books.isEmpty()) {
                TextButton(onClick = onPostpone) { Text(stringResource(R.string.action_close)) }
            } else {
                TextButton(onClick = { onConfirm(chosen, rejected) }) {
                    Text(if (chosen.isEmpty()) stringResource(R.string.folder_add_none) else stringResource(R.string.folder_add, chosen.size))
                }
            }
        },
        dismissButton = {
            if (books.isNotEmpty()) TextButton(onClick = onPostpone) { Text(stringResource(R.string.recover_later)) }
        },
    )
}

/** Otra edición de un libro que ya está en la biblioteca: se añade aparte o no se importa (docs/11, D-3). */
@Composable
fun SimilarBookDialog(similar: ImportResult.Similar, onAnswer: (add: Boolean) -> Unit) {
    val existing = similar.existing
    val name = existing.authors?.let { stringResource(R.string.similar_book, existing.title, it) } ?: existing.title
    AlertDialog(
        onDismissRequest = { onAnswer(false) },
        title = { Text(stringResource(R.string.similar_title)) },
        text = { Text(stringResource(R.string.similar_detail, similar.fileName, name)) },
        confirmButton = { TextButton(onClick = { onAnswer(true) }) { Text(stringResource(R.string.similar_add)) } },
        dismissButton = { TextButton(onClick = { onAnswer(false) }) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Confirma marcar el libro como terminado o, si ya lo está, empezar a leerlo de nuevo (docs/03, §1.1). */
@Composable
fun ReadingStateDialog(book: BookEntity, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val finished = book.finishedAt != null
    val action = stringResource(if (finished) R.string.library_restart else R.string.library_mark_finished)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(action) },
        text = {
            Text(stringResource(if (finished) R.string.library_restart_detail else R.string.library_mark_finished_detail, book.title))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(if (finished) R.string.library_restart_confirm else R.string.library_mark_finished_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Confirma eliminar el libro; borrar el archivo de una carpeta externa se elige aparte (docs/11, E-1 y E-2). */
@Composable
fun DeleteBookDialog(book: BookEntity, onConfirm: (alsoExternal: Boolean) -> Unit, onDismiss: () -> Unit) {
    var alsoExternal by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.library_delete)) },
        text = {
            Column {
                Text(stringResource(R.string.library_delete_detail, book.title))
                if (book.storageLocation == StorageLocation.EXTERNAL) {
                    NameCheckRow(stringResource(R.string.library_delete_external), alsoExternal) { alsoExternal = it }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(alsoExternal) }) { Text(stringResource(R.string.library_delete_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Dónde está el archivo y a dónde moverlo; elegir el destino lo mueve (docs/11, U-1 y U-4). */
@Composable
fun MoveBookDialog(book: BookEntity, onMove: (BookDestination) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val external = book.storageLocation == StorageLocation.EXTERNAL
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            context.contentResolver.takePersistableUriPermission(treeUri, BookFiles.TREE_PERMISSIONS)
            onMove(BookDestination.ExternalFolder(treeUri))
        }
    }
    val place = if (external) folderLabel(book.fileUri.toUri()) else stringResource(R.string.storage_private)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.move_title)) },
        text = { Text(stringResource(R.string.move_detail, book.title, place)) },
        confirmButton = {
            if (external) {
                TextButton(onClick = { onMove(BookDestination.Private) }) { Text(stringResource(R.string.move_to_private)) }
            }
            TextButton(onClick = { pickFolder.launch(null) }) { Text(stringResource(R.string.storage_choose_folder)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Mientras se mueve el archivo no se puede abrir el libro: se cierra solo al terminar. */
@Composable
fun MovingDialog() {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.move_in_progress)) },
        text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
        confirmButton = {},
    )
}

/** Ofrece devolver a un libro reimportado las notas que tenía; nada se asocia sin confirmar (RF-NOT-018, docs/11 E-5). */
@Composable
fun RecoverNotesDialog(
    book: BookEntity,
    notes: List<NoteEntity>,
    onConfirm: (recovered: List<String>, rejected: List<String>) -> Unit,
    onPostpone: () -> Unit,
) {
    var unchecked by rememberSaveable { mutableStateOf(setOf<String>()) }
    val (rejected, recovered) = notes.map { it.id }.partition { it in unchecked }
    AlertDialog(
        onDismissRequest = onPostpone,
        title = { Text(stringResource(R.string.recover_title)) },
        text = {
            Column {
                Text(pluralStringResource(R.plurals.recover_detail, notes.size, book.title, notes.size))
                LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                    items(notes, key = { it.id }) { note ->
                        NameCheckRow(note.title.ifBlank { stringResource(R.string.recover_untitled) }, note.id !in unchecked) { on ->
                            unchecked = if (on) unchecked - note.id else unchecked + note.id
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(recovered, rejected) }) {
                Text(stringResource(if (recovered.isEmpty()) R.string.recover_none else R.string.recover_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onPostpone) { Text(stringResource(R.string.recover_later)) } },
    )
}
