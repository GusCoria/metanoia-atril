package io.github.guscoria.metanoiaatril.ui.settings

import android.icu.text.ListFormatter
import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.backup.BackupFile
import io.github.guscoria.metanoiaatril.data.backup.BookEpub
import io.github.guscoria.metanoiaatril.data.backup.BookProgress
import io.github.guscoria.metanoiaatril.data.backup.BooksStopped
import io.github.guscoria.metanoiaatril.data.backup.Conflict
import io.github.guscoria.metanoiaatril.data.backup.DeletedHere
import io.github.guscoria.metanoiaatril.data.backup.RestoreNotice
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.note.NoteMarkdown
import io.github.guscoria.metanoiaatril.data.note.autoTitle
import io.github.guscoria.metanoiaatril.ui.AtrilSnackbarHost
import io.github.guscoria.metanoiaatril.ui.folder.rememberWithFolder
import io.github.guscoria.metanoiaatril.ui.notes.highlightBar
import io.github.guscoria.metanoiaatril.ui.reader.SettingSwitch
import java.time.LocalDateTime

/** Restaurar una copia: elegirla, ver qué trae, resolver lo que sea distinto y combinarla (RF-BCK-008 y 009, docs/12). */
@Composable
fun RestoreScreen(viewModel: RestoreViewModel, onBack: () -> Unit) {
    val folder by viewModel.folder.collectAsStateWithLifecycle()
    val undoable by viewModel.undoable.collectAsStateWithLifecycle()
    val opening by viewModel.opening.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val plan by viewModel.plan.collectAsStateWithLifecycle()
    var undoing by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = plan != null, onBack = viewModel::back)
    val snackbar = remember { SnackbarHostState() }
    val current = plan
    val conflict = current?.conflict

    Scaffold(
        topBar = {
            SubscreenTopBar(
                when {
                    current == null -> stringResource(R.string.restore_title)
                    conflict == null -> stringResource(R.string.restore_action)
                    else -> stringResource(R.string.restore_conflict_title, requireNotNull(current.step) + 1, current.merge.conflicts.size)
                },
                onBack = if (current == null) onBack else viewModel::back,
            )
        },
        snackbarHost = { AtrilSnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding)
        when {
            working -> progress?.let { SavingBooks(it, viewModel::cancelBooks, modifier) } ?: Progress(R.string.restore_working, modifier)
            opening -> Progress(R.string.restore_checking, modifier)
            current == null -> Copies(folder?.copies.orEmpty(), folder?.automatic.orEmpty(), keeps = folder?.uri != null, undoable, onUndo = { undoing = true }, onOpen = { viewModel.open(it) }, modifier)
            conflict == null -> Preview(current, undoable != null, viewModel, modifier)
            // Cada conflicto empieza arriba y con su versión más reciente marcada.
            else -> key(conflict.id) { ConflictChoice(conflict, current, viewModel, modifier) }
        }
    }

    undoable?.takeIf { undoing }?.let { date ->
        AlertDialog(
            onDismissRequest = { undoing = false },
            title = { Text(stringResource(R.string.restore_undo_title)) },
            text = { Text(stringResource(R.string.restore_undo_text, backupMoment(date))) },
            confirmButton = {
                TextButton(
                    onClick = {
                        undoing = false
                        viewModel.undo()
                    },
                ) { Text(stringResource(R.string.action_undo)) }
            },
            dismissButton = { TextButton(onClick = { undoing = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    Notice(viewModel, snackbar)
}

@Composable
private fun Notice(viewModel: RestoreViewModel, snackbar: SnackbarHostState) {
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val undone = stringResource(R.string.restore_undone)
    LaunchedEffect(notice) {
        if (notice == RestoreNotice.Undone) {
            snackbar.showSnackbar(undone)
            viewModel.dismissNotice()
        }
    }
    val (title, text) = when (val current = notice) {
        null, RestoreNotice.Undone -> return
        is RestoreNotice.Locked -> return CopyPasswordDialog(
            current.wrong,
            onOpen = {
                viewModel.dismissNotice()
                viewModel.open(current.uri, it)
            },
            onDismiss = viewModel::dismissNotice,
        )
        is RestoreNotice.Restored -> R.string.restore_done_title to listOfNotNull(
            stringResource(R.string.restore_done),
            if (current.books > 0) pluralStringResource(R.plurals.restore_done_books, current.books, current.books) else null,
            current.stopped?.let { stringResource(it.text) },
            if (current.unavailable > 0) pluralStringResource(R.plurals.restore_done_unavailable, current.unavailable, current.unavailable) else null,
            if (current.kept) null else stringResource(R.string.restore_not_kept),
        ).joinToString("\n\n")
        RestoreNotice.Failure.NOT_READ -> R.string.backup_read_failed_title to stringResource(R.string.restore_failed_read)
        RestoreNotice.Failure.NOT_VALID -> R.string.restore_failed_valid_title to stringResource(R.string.restore_failed_valid)
        RestoreNotice.Failure.NEWER -> R.string.restore_failed_newer_title to stringResource(R.string.restore_failed_newer)
        RestoreNotice.Failure.NO_SPACE -> R.string.restore_failed_title to stringResource(R.string.restore_failed_space)
        RestoreNotice.Failure.NOT_RESTORED -> R.string.restore_failed_title to stringResource(R.string.restore_failed)
    }
    AlertDialog(
        onDismissRequest = viewModel::dismissNotice,
        title = { Text(stringResource(title)) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = viewModel::dismissNotice) { Text(stringResource(R.string.action_close)) } },
    )
}

@Composable
private fun CopyPasswordDialog(wrong: Boolean, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.restore_password_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.restore_password_text))
                PasswordField(password, { password = it }, R.string.backup_password, error = if (wrong && password.isEmpty()) R.string.restore_password_wrong else null)
            }
        },
        confirmButton = { TextButton(onClick = { onOpen(password) }, enabled = password.isNotEmpty()) { Text(stringResource(R.string.restore_password_open)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@get:StringRes
private val BooksStopped.text: Int
    get() = when (this) {
        BooksStopped.CANCELLED -> R.string.restore_books_cancelled
        BooksStopped.NO_SPACE -> R.string.restore_books_no_space
        BooksStopped.FOLDER_UNAVAILABLE -> R.string.restore_books_folder
        BooksStopped.NOT_READ -> R.string.restore_books_not_read
    }

@Composable
private fun Progress(@StringRes text: Int, modifier: Modifier) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
private fun SavingBooks(progress: BookProgress, onCancel: () -> Unit, modifier: Modifier) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BookStep(progress)
        TextButton(onClick = onCancel, Modifier.align(Alignment.End)) { Text(stringResource(R.string.action_cancel)) }
    }
}

/** [keeps]: hay carpeta de Atril donde guardar la copia que se elija de otro sitio. */
@Composable
private fun Copies(
    copies: List<BackupFile>,
    automatic: List<BackupFile>,
    keeps: Boolean,
    undoable: LocalDateTime?,
    onUndo: () -> Unit,
    onOpen: (Uri) -> Unit,
    modifier: Modifier,
) {
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> uri?.let(onOpen) }
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = 24.dp)) {
        if (undoable != null) {
            item {
                SettingsEntry(R.drawable.ic_undo, R.string.restore_undo, stringResource(R.string.restore_undo_detail, backupMoment(undoable)), onUndo)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
        section(R.string.restore_in_folder, copies, onOpen)
        section(R.string.backup_automatic, automatic, onOpen)
        item {
            SettingsEntry(R.drawable.ic_collections, R.string.restore_pick_file, stringResource(if (keeps) R.string.restore_pick_file_kept else R.string.restore_pick_file_detail)) {
                // octet-stream: algunos proveedores no reconocen un ZIP; lo que no sea una copia se rechaza al leerlo.
                pickFile.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
            }
        }
    }
}

private fun LazyListScope.section(@StringRes title: Int, copies: List<BackupFile>, onOpen: (Uri) -> Unit) {
    if (copies.isEmpty()) return
    item { SectionLabel(title) }
    items(copies, key = { it.uri.toString() }) { copy ->
        CopyRow(copy, R.string.restore_action, R.drawable.ic_chevron_right, onClick = { onOpen(copy.uri) })
    }
    item { HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
}

@Composable
private fun SectionLabel(@StringRes text: Int) {
    Text(
        stringResource(text),
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall,
    )
}

/** [replacesUndo]: hay otra restauración sin deshacer, que después de esta ya no se podrá deshacer. */
@Composable
private fun Preview(plan: RestorePlan, replacesUndo: Boolean, viewModel: RestoreViewModel, modifier: Modifier) {
    val data = plan.backup.data
    val arriving = plan.arriving
    // Los libros se guardan en la carpeta de Atril: si falta, se pide antes de empezar.
    val startWithFolder = rememberWithFolder(action = viewModel::start)
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.restore_copy_from, backupMoment(plan.backup.createdAt)), style = MaterialTheme.typography.titleLarge)
        Column {
            Count(R.string.restore_books, data.books.count { it.deletedAt == null })
            Count(R.string.notes_tab, data.notes.count { it.deletedAt == null })
            Count(R.string.restore_highlights, data.highlights.size)
            Count(R.string.bookmarks_title, data.bookmarks.size)
            Count(R.string.collections_title, data.collections.size)
            Count(R.string.restore_fonts, plan.backup.fontCount)
        }
        HorizontalDivider()
        if (plan.backup.books.isNotEmpty()) {
            Books(arriving, plan)
            HorizontalDivider()
        }
        if (plan.merge.deleted.any) SettingSwitch(R.string.restore_deleted, plan.merge.deleted.text(), plan.recover, viewModel::setRecover)
        SettingSwitch(R.string.settings_title, plan.settings, R.string.restore_settings_detail, viewModel::setSettings)
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
            val text = listOfNotNull(stringResource(R.string.restore_protective), if (replacesUndo) stringResource(R.string.restore_replaces_undo) else null)
            Text(text.joinToString("\n\n"), Modifier.fillMaxWidth().padding(14.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Button(onClick = if (arriving.isEmpty()) viewModel::start else startWithFolder, Modifier.fillMaxWidth()) { Text(stringResource(R.string.restore_action)) }
    }
}

/** «36 libros llegan con su archivo», cuánto ocupan y qué pasa con los demás. */
@Composable
private fun Books(arriving: List<BookEpub>, plan: RestorePlan) {
    val size = Formatter.formatShortFileSize(LocalContext.current, arriving.sumOf { it.size })
    val details = listOfNotNull(
        if (arriving.isEmpty()) null else stringResource(R.string.restore_books_where, size),
        plan.alreadyHere.let { if (it > 0) pluralStringResource(R.plurals.restore_books_here, it, it) else null },
        plan.withoutFile.let { if (it > 0) pluralStringResource(R.plurals.restore_books_without_file, it, it) else null },
    )
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            if (arriving.isEmpty()) stringResource(R.string.restore_books_none) else pluralStringResource(R.plurals.restore_books_arriving, arriving.size, arriving.size),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (details.isNotEmpty()) {
            Text(details.joinToString(" "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Count(@StringRes label: Int, count: Int) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
        Text(count.toString(), style = MaterialTheme.typography.titleMedium)
    }
}

/** «2 resaltados y 1 nota». */
@Composable
private fun DeletedHere.text(): String {
    @Composable
    fun part(@PluralsRes text: Int, count: Int) = if (count > 0) pluralStringResource(text, count, count) else null
    val parts = listOfNotNull(
        part(R.plurals.collections_books, books),
        part(R.plurals.restore_deleted_notes, notes),
        part(R.plurals.restore_deleted_highlights, highlights),
        part(R.plurals.restore_deleted_bookmarks, bookmarks),
        part(R.plurals.restore_deleted_tags, tags),
        part(R.plurals.restore_deleted_collections, collections),
        part(R.plurals.restore_deleted_collection_books, collectionBooks),
    )
    return ListFormatter.getInstance(SPANISH).format(parts)
}

@Composable
private fun ConflictChoice(conflict: Conflict, plan: RestorePlan, viewModel: RestoreViewModel, modifier: Modifier) {
    var fromCopy by rememberSaveable { mutableStateOf(plan.choices[conflict.id] ?: conflict.copyIsNewer) }
    val isLast = plan.step == plan.merge.conflicts.lastIndex
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (conflict) {
            is Conflict.Note -> {
                val note = conflict.here
                Text(note.title.ifBlank { autoTitle(note.quote ?: NoteMarkdown.plainText(note.content)) }, style = MaterialTheme.typography.titleLarge)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Version(R.string.restore_conflict_here, note.modifiedAt, !fromCopy, onSelect = { fromCopy = false }) {
                        NoteVersion(note, conflict.hereTags, conflict.copy, conflict.copyTags)
                    }
                    Version(R.string.restore_conflict_copy, conflict.copy.modifiedAt, fromCopy, onSelect = { fromCopy = true }) {
                        NoteVersion(conflict.copy, conflict.copyTags, note, conflict.hereTags)
                    }
                }
            }
            is Conflict.Highlight -> {
                val book = conflict.bookTitle
                Text(
                    if (book == null) stringResource(R.string.highlight) else stringResource(R.string.restore_conflict_highlight_in, book),
                    style = MaterialTheme.typography.titleLarge,
                )
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Version(R.string.restore_conflict_here, conflict.here.modifiedAt, !fromCopy, onSelect = { fromCopy = false }) {
                        Text(conflict.here.text, Modifier.highlightBar(conflict.here.color), style = MaterialTheme.typography.bodyLarge)
                    }
                    Version(R.string.restore_conflict_copy, conflict.copy.modifiedAt, fromCopy, onSelect = { fromCopy = true }) {
                        Text(conflict.copy.text, Modifier.highlightBar(conflict.copy.color), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            is Conflict.Bookmark -> {
                val book = conflict.bookTitle
                Text(
                    if (book == null) stringResource(R.string.bookmark) else stringResource(R.string.restore_conflict_bookmark_in, book),
                    style = MaterialTheme.typography.titleLarge,
                )
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Version(R.string.restore_conflict_here, conflict.here.modifiedAt, !fromCopy, onSelect = { fromCopy = false }) { BookmarkVersion(conflict.here) }
                    Version(R.string.restore_conflict_copy, conflict.copy.modifiedAt, fromCopy, onSelect = { fromCopy = true }) { BookmarkVersion(conflict.copy) }
                }
            }
        }
        Button(onClick = { viewModel.resolve(fromCopy) }, Modifier.fillMaxWidth()) {
            Text(stringResource(if (isLast) R.string.restore_conflict_keep_last else R.string.restore_conflict_keep))
        }
        if (!isLast) {
            TextButton(onClick = viewModel::useNewest, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.restore_conflict_newest)) }
        }
    }
}

@Composable
private fun Version(@StringRes title: Int, modifiedAt: Long, chosen: Boolean, onSelect: () -> Unit, content: @Composable () -> Unit) {
    val shape = MaterialTheme.shapes.large
    Surface(
        Modifier.fillMaxWidth().clip(shape).selectable(chosen, role = Role.RadioButton, onClick = onSelect),
        shape = shape,
        border = if (chosen) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(backupMoment(modifiedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

/** Solo pueden cambiar el título y la descripción; sin título, el principio de la página, como en las listas. */
@Composable
private fun BookmarkVersion(bookmark: BookmarkEntity) {
    Text(bookmark.title.ifEmpty { bookmark.pageText.ifEmpty { stringResource(R.string.bookmark_no_text) } }, style = MaterialTheme.typography.titleSmall)
    if (bookmark.description.isNotEmpty()) Text(bookmark.description, style = MaterialTheme.typography.bodyLarge)
}

/** El texto y, de lo demás, solo lo que cambia respecto a [other]. */
@Composable
private fun NoteVersion(note: NoteEntity, tags: List<String>, other: NoteEntity, otherTags: List<String>) {
    val detail = MaterialTheme.typography.bodyMedium
    if (note.title != other.title) Text(note.title, style = MaterialTheme.typography.titleSmall)
    val plain = NoteMarkdown.plainText(note.content)
    // Si solo cambia el formato, el texto tal como se guarda: sin las marcas, las dos versiones se verían iguales.
    val text = if (note.content != other.content && plain == NoteMarkdown.plainText(other.content)) note.content else plain
    Text(text.ifBlank { stringResource(R.string.restore_conflict_no_text) }, style = MaterialTheme.typography.bodyLarge)
    if (tags != otherTags) {
        Text(if (tags.isEmpty()) stringResource(R.string.restore_conflict_no_tags) else stringResource(R.string.restore_conflict_tags, tags.joinToString(", ")), style = detail)
    }
    if (note.linkedBookHash != other.linkedBookHash || note.linkedChapter != other.linkedChapter) {
        val link = listOfNotNull(note.linkedBookTitle, note.linkedChapter).joinToString(" · ")
        Text(if (link.isEmpty()) stringResource(R.string.restore_conflict_no_book) else stringResource(R.string.restore_conflict_book, link), style = detail)
    }
}
