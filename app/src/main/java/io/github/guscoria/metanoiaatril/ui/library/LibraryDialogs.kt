package io.github.guscoria.metanoiaatril.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.FolderBook
import io.github.guscoria.metanoiaatril.data.book.FolderFindings
import io.github.guscoria.metanoiaatril.data.book.ImportFailure
import io.github.guscoria.metanoiaatril.data.book.ImportResult
import io.github.guscoria.metanoiaatril.data.book.MoveResult
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.ui.Bird
import io.github.guscoria.metanoiaatril.ui.NameCheckRow
import io.github.guscoria.metanoiaatril.ui.folder.folderLabel

/** Resultado de cada archivo importado (RF-IMP-001). Si solo era uno y falló, lo cuenta la urraca. */
@Composable
fun ImportResultsDialog(results: List<ImportResult>, onPickAnother: () -> Unit, onDismiss: () -> Unit) {
    val failed = results.singleOrNull() as? ImportResult.Failed
    if (failed != null) {
        // Si falla la carpeta de destino o es un error nuestro, otro archivo no lo arregla.
        val fileProblem = failed.reason in setOf(ImportFailure.UNREADABLE, ImportFailure.NOT_EPUB, ImportFailure.DAMAGED)
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.import_failed_title), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Bird(R.drawable.ave_urraca, 150.dp)
                    Text(failed.fileName, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    Text(resultMessage(failed), Modifier.padding(top = 4.dp), textAlign = TextAlign.Center)
                }
            },
            confirmButton = {
                if (fileProblem) {
                    Button(onClick = {
                        onDismiss()
                        onPickAnother()
                    }) { Text(stringResource(R.string.import_pick_another)) }
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_results_title)) },
        text = {
            LazyColumn {
                items(results) { result ->
                    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val colors = MaterialTheme.colorScheme
                        val (icon, name) = when (result) {
                            is ImportResult.Imported -> R.drawable.ic_check to result.title
                            is ImportResult.Restored -> R.drawable.ic_check to result.title
                            is ImportResult.FileReplaced -> R.drawable.ic_check to result.title
                            is ImportResult.Duplicate -> R.drawable.ic_book to result.existingTitle
                            is ImportResult.Similar, is ImportResult.Skipped -> R.drawable.ic_book to result.fileName
                            is ImportResult.Failed -> R.drawable.ic_close to result.fileName
                        }
                        Icon(painterResource(icon), contentDescription = null, tint = if (result is ImportResult.Failed) colors.error else colors.onSurface)
                        Column(Modifier.padding(start = 16.dp)) {
                            Text(name, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                            Text(
                                resultMessage(result),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (result is ImportResult.Failed) colors.error else colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

@Composable
internal fun resultMessage(result: ImportResult): String = when (result) {
    is ImportResult.Imported -> stringResource(R.string.import_result_imported)
    is ImportResult.Restored -> stringResource(R.string.import_result_restored)
    is ImportResult.FileReplaced -> stringResource(R.string.import_result_file_replaced)
    // Se resuelve antes de mostrar los resultados; si no, sería un libro sin añadir.
    is ImportResult.Similar -> stringResource(R.string.import_result_skipped, result.existing.title)
    is ImportResult.Skipped -> stringResource(R.string.import_result_skipped, result.existingTitle)
    is ImportResult.Duplicate -> stringResource(R.string.import_result_duplicate)
    is ImportResult.Failed -> stringResource(
        when (result.reason) {
            ImportFailure.UNREADABLE -> R.string.import_failure_unreadable
            ImportFailure.NOT_EPUB -> R.string.import_failure_not_epub
            ImportFailure.DAMAGED -> R.string.import_failure_damaged
            ImportFailure.DESTINATION_UNAVAILABLE -> R.string.import_failure_destination
            ImportFailure.NOT_THIS_BOOK -> R.string.find_not_same_title
            ImportFailure.NO_SPACE -> R.string.import_failure_no_space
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
            // Todo en la lista: con letra grande en horizontal, la cabecera sola llenaba el diálogo.
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                item {
                    Column(Modifier.padding(bottom = 8.dp)) {
                        if (findings.linked > 0) {
                            Text(pluralStringResource(R.plurals.books_linked, findings.linked, findings.linked), Modifier.padding(bottom = 8.dp))
                        }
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
                    }
                }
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
            if (books.isNotEmpty()) TextButton(onClick = onPostpone) { Text(stringResource(R.string.action_not_now)) }
        },
    )
}

/** Otras ediciones de libros que ya están en la biblioteca: se añaden aparte o no se importan (docs/11, D-3). */
@Composable
fun SimilarBooksDialog(similar: List<ImportResult.Similar>, onAnswer: (chosen: Set<Uri>) -> Unit) {
    similar.singleOrNull()?.let { only ->
        SimilarBookDialog(only) { add -> onAnswer(if (add) setOf(only.uri) else emptySet()) }
        return
    }
    /** Por su puesto en la lista. */
    var chosen by rememberSaveable { mutableStateOf(setOf<Int>()) }
    AlertDialog(
        onDismissRequest = { onAnswer(emptySet()) },
        title = { Text(stringResource(R.string.similar_several_title)) },
        text = {
            // Todo se desplaza: en horizontal o con letra grande, con el texto fijo no quedaría sitio para los libros.
            LazyColumn {
                item { Text(pluralStringResource(R.plurals.similar_several_detail, similar.size, similar.size)) }
                item {
                    val all = chosen.size == similar.size
                    NameCheckRow(stringResource(R.string.similar_all), all) { chosen = if (it) similar.indices.toSet() else emptySet() }
                    HorizontalDivider()
                }
                itemsIndexed(similar) { index, book ->
                    NameCheckRow(book.existing.title, index in chosen, listOfNotNull(book.existing.authors, book.fileName).joinToString("\n")) {
                        chosen = if (it) chosen + index else chosen - index
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAnswer(chosen.mapTo(HashSet()) { similar[it].uri }) }, enabled = chosen.isNotEmpty()) {
                Text(if (chosen.isEmpty()) stringResource(R.string.action_add) else stringResource(R.string.folder_add, chosen.size))
            }
        },
        dismissButton = { TextButton(onClick = { onAnswer(emptySet()) }) { Text(stringResource(R.string.folder_add_none)) } },
    )
}

@Composable
private fun SimilarBookDialog(similar: ImportResult.Similar, onAnswer: (add: Boolean) -> Unit) {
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

/** Las mismas reglas que con un solo libro; dice cuántos archivos se borran siempre, por estar dentro de Atril (docs/11, K-6). */
@Composable
fun DeleteBooksDialog(books: List<BookEntity>, missing: Set<String>, onConfirm: (alsoExternal: Boolean) -> Unit, onDismiss: () -> Unit) {
    var alsoExternal by rememberSaveable { mutableStateOf(false) }
    val inApp = books.count { it.storageLocation == StorageLocation.PRIVATE && it.hasFile(missing) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.library_delete_several, books.size, books.size)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.library_delete_several_detail))
                if (books.any { it.storageLocation == StorageLocation.EXTERNAL }) {
                    NameCheckRow(stringResource(R.string.library_delete_several_external), alsoExternal) { alsoExternal = it }
                }
                if (inApp > 0) {
                    Text(
                        pluralStringResource(R.plurals.library_delete_in_app, inApp, inApp),
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(alsoExternal) }) { Text(stringResource(R.string.library_delete_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Dónde está el archivo y a dónde moverlo (docs/11, U-1 y U-4). [onMoveToBooks]: null si ya está ahí. */
@Composable
fun MoveBookDialog(book: BookEntity, onMoveToBooks: (() -> Unit)?, onMove: (folder: Uri) -> Unit, onDismiss: () -> Unit) {
    val place = if (book.storageLocation == StorageLocation.EXTERNAL) {
        stringResource(R.string.move_from_folder, folderLabel(book.fileUri.toUri()))
    } else {
        stringResource(R.string.move_from_app)
    }
    MoveDialog(stringResource(R.string.move_title), stringResource(R.string.move_detail, book.title, place), onMoveToBooks, onMove, onDismiss)
}

/** Los mismos destinos que con un solo libro. [onMoveToBooks]: null si ya están todos ahí. */
@Composable
fun MoveBooksDialog(count: Int, onMoveToBooks: (() -> Unit)?, onMove: (folder: Uri) -> Unit, onDismiss: () -> Unit) {
    MoveDialog(pluralStringResource(R.plurals.move_books_title, count, count), stringResource(R.string.move_books_detail), onMoveToBooks, onMove, onDismiss)
}

/** Elegir el destino ya lo mueve. */
@Composable
private fun MoveDialog(title: String, text: String, onMoveToBooks: (() -> Unit)?, onMove: (folder: Uri) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            context.contentResolver.takePersistableUriPermission(treeUri, BookFiles.TREE_PERMISSIONS)
            onMove(treeUri)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { pickFolder.launch(null) }) { Text(stringResource(R.string.move_choose_folder)) }
            onMoveToBooks?.let { TextButton(onClick = it) { Text(stringResource(R.string.move_to_books)) } }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** No se puede cerrar: a medio mover, el libro no se puede abrir. Con varios se cancela entre uno y otro. */
@Composable
fun MovingDialog(moving: Moving, onCancel: () -> Unit) {
    val several = moving.total > 1
    AlertDialog(
        onDismissRequest = {},
        title = {
            Text(if (several) stringResource(R.string.move_several, moving.current, moving.total) else stringResource(R.string.move_in_progress))
        },
        text = {
            if (several) {
                Column {
                    Text(moving.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LinearProgressIndicator(progress = { moving.current.toFloat() / moving.total }, Modifier.fillMaxWidth().padding(top = 16.dp))
                }
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            // En el último ya no queda nada que cancelar.
            if (moving.current < moving.total) {
                TextButton(onClick = onCancel, enabled = !moving.cancelling) {
                    Text(stringResource(if (moving.cancelling) R.string.import_cancelling else R.string.action_cancel))
                }
            }
        },
    )
}

/** Al mover varios, cuántos pasaron y qué fue de los demás. */
@Composable
fun MoveReportDialog(report: MoveReport, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(report.title, report.moved, report.moved, report.total)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (report.stopped) {
                    MoveResult.NO_SPACE -> Text(stringResource(R.string.move_report_no_space))
                    MoveResult.DESTINATION_FAILED -> Text(stringResource(R.string.move_report_destination_failed))
                    else -> Unit
                }
                if (report.unreadable > 0) Text(pluralStringResource(R.plurals.move_report_unreadable, report.unreadable, report.unreadable))
                if (report.oldLeft > 0) Text(pluralStringResource(R.plurals.move_report_old_left, report.oldLeft, report.oldLeft))
                if (report.backupsLeft) Text(stringResource(R.string.move_report_backups_left))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

/** Qué mover a la carpeta de lo que había antes de tenerla (docs/11, K-5). Cada fila sale solo si hay algo. */
@Composable
fun LeftoversDialog(leftovers: Leftovers, onAnswer: (Leftovers) -> Unit, onDismiss: () -> Unit) {
    var inApp by rememberSaveable { mutableStateOf(leftovers.inApp.isNotEmpty()) }
    var elsewhere by rememberSaveable { mutableStateOf(leftovers.elsewhere.isNotEmpty()) }
    var backups by rememberSaveable { mutableStateOf(leftovers.backups.isNotEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.leftovers_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.leftovers_detail), Modifier.padding(bottom = 8.dp))
                if (leftovers.inApp.isNotEmpty()) {
                    NameCheckRow(stringResource(R.string.leftovers_in_app), inApp, count = leftovers.inApp.size) { inApp = it }
                }
                if (leftovers.elsewhere.isNotEmpty()) {
                    NameCheckRow(stringResource(R.string.leftovers_elsewhere), elsewhere, count = leftovers.elsewhere.size) { elsewhere = it }
                }
                if (leftovers.backups.isNotEmpty()) {
                    NameCheckRow(stringResource(R.string.leftovers_backups), backups, count = leftovers.backups.size) { backups = it }
                }
                Text(stringResource(R.string.leftovers_hint), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAnswer(
                        Leftovers(
                            leftovers.inApp.takeIf { inApp }.orEmpty(),
                            leftovers.elsewhere.takeIf { elsewhere }.orEmpty(),
                            leftovers.backups.takeIf { backups }.orEmpty(),
                        ),
                    )
                },
                enabled = inApp || elsewhere || backups,
            ) { Text(stringResource(R.string.leftovers_move)) }
        },
        dismissButton = {
            TextButton(onClick = { onAnswer(Leftovers(emptyList(), emptyList(), emptyList())) }) { Text(stringResource(R.string.leftovers_leave)) }
        },
    )
}

/** Ofrece devolver a un libro reimportado las notas que tenía; nada se asocia sin confirmar (RF-NOT-018, docs/11 E-5). */
@Composable
fun RecoverNotesDialog(
    book: BookEntity,
    notes: List<NoteEntity>,
    onConfirm: (ids: List<String>) -> Unit,
    onPostpone: () -> Unit,
) {
    var unchecked by rememberSaveable { mutableStateOf(setOf<String>()) }
    val checked = notes.map { it.id } - unchecked
    AlertDialog(
        onDismissRequest = onPostpone,
        title = { Text(stringResource(R.string.recover_title)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                item {
                    Column(Modifier.padding(bottom = 8.dp)) {
                        Text(pluralStringResource(R.plurals.recover_detail, notes.size, book.title, notes.size))
                    }
                }
                items(notes, key = { it.id }) { note ->
                    NameCheckRow(note.title.ifBlank { stringResource(R.string.recover_untitled) }, note.id !in unchecked) { on ->
                        unchecked = if (on) unchecked - note.id else unchecked + note.id
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(checked) }, enabled = checked.isNotEmpty()) { Text(stringResource(R.string.recover_confirm)) }
        },
        dismissButton = { TextButton(onClick = onPostpone) { Text(stringResource(R.string.action_not_now)) } },
    )
}
