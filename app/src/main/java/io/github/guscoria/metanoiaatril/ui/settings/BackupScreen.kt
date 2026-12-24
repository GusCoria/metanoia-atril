package io.github.guscoria.metanoiaatril.ui.settings

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.backup.BackupFile
import io.github.guscoria.metanoiaatril.data.backup.BackupNotice
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.ui.Bird
import io.github.guscoria.metanoiaatril.ui.library.Option
import io.github.guscoria.metanoiaatril.ui.newSharedFile
import io.github.guscoria.metanoiaatril.ui.reader.Detail
import io.github.guscoria.metanoiaatril.ui.reader.Label
import io.github.guscoria.metanoiaatril.ui.shareFile
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/** Ajustes > Copias de seguridad: las manuales, en la carpeta que elija el usuario (RF-BCK-004, docs/12). */
@Composable
fun BackupScreen(viewModel: BackupViewModel, onRestore: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loaded by viewModel.folder.collectAsStateWithLifecycle()
    val creating by viewModel.creating.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    var optionsFor by remember { mutableStateOf<BackupFile?>(null) }
    var deleting by remember { mutableStateOf<BackupFile?>(null) }
    // Guardado: Android puede cerrar la app mientras se elige la carpeta.
    var createAfterPicking by rememberSaveable { mutableStateOf(false) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            // Permiso persistente: sin él la carpeta deja de ser accesible al reiniciar la app.
            context.contentResolver.takePersistableUriPermission(uri, BookFiles.TREE_PERMISSIONS)
            viewModel.setFolder(uri, createAfterPicking)
        }
    }

    fun pick(thenCreate: Boolean) {
        createAfterPicking = thenCreate
        pickFolder.launch(null)
    }

    val snackbar = remember { SnackbarHostState() }
    val created = stringResource(R.string.backup_created)
    LaunchedEffect(notice) {
        if (notice == BackupNotice.CREATED) {
            snackbar.showSnackbar(created)
            viewModel.dismissNotice()
        }
    }

    Scaffold(
        topBar = { SubscreenTopBar(R.string.backup_title, onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val folder = loaded ?: return@Scaffold
        val copies = folder.copies.orEmpty()
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Detail(R.string.backup_content)
                    Label(R.string.backup_manual)
                }
                SettingsEntry(
                    R.drawable.ic_collections,
                    R.string.backup_folder,
                    when {
                        folder.uri == null -> stringResource(R.string.backup_folder_none)
                        folder.copies == null -> stringResource(R.string.backup_folder_unavailable)
                        else -> folderLabel(folder.uri)
                    },
                ) { pick(thenCreate = false) }
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Detail(R.string.backup_not_encrypted)
                    if (creating) {
                        Creating(onCancel = viewModel::cancel)
                    } else {
                        Button(onClick = { if (folder.copies == null) pick(thenCreate = true) else viewModel.create() }) {
                            Text(stringResource(R.string.backup_create))
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp))
                SettingsEntry(R.drawable.ic_undo, R.string.restore_title, stringResource(R.string.restore_detail), onRestore)
            }
            if (copies.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Bird(R.drawable.ave_nido, 112.dp)
                        if (folder.copies != null) Detail(R.string.backup_empty)
                    }
                }
            } else {
                item {
                    HorizontalDivider(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
                    Text(
                        pluralStringResource(
                            R.plurals.backup_total,
                            copies.size,
                            copies.size,
                            Formatter.formatShortFileSize(context, copies.sumOf { it.size }),
                        ),
                        Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(copies, key = { it.uri.toString() }) { copy -> CopyRow(copy, R.string.backup_options, R.drawable.ic_more_vert, onClick = { optionsFor = copy }) }
            }
        }
    }

    optionsFor?.let { copy ->
        CopyOptionsSheet(
            copy = copy,
            onShare = {
                scope.launch {
                    val file = context.newSharedFile(copy.name)
                    if (viewModel.read(copy, file)) context.shareFile(file, "application/zip", R.string.backup_share)
                }
            },
            onDelete = { deleting = copy },
            onDismiss = { optionsFor = null },
        )
    }
    deleting?.let { copy ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.backup_delete_title)) },
            text = { Text(stringResource(R.string.backup_delete_text, copy.createdAt.format(DATE_TIME))) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(copy)
                        deleting = null
                    },
                ) { Text(stringResource(R.string.backup_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    notice?.failure?.let { (title, text) ->
        AlertDialog(
            onDismissRequest = viewModel::dismissNotice,
            title = { Text(stringResource(title)) },
            text = { Text(stringResource(text)) },
            confirmButton = { TextButton(onClick = viewModel::dismissNotice) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@Composable
private fun Creating(onCancel: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.backup_creating), style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        }
    }
}

/** Una copia de la lista. [action]: lo que hace tocarla, para los lectores de pantalla. */
@Composable
internal fun CopyRow(copy: BackupFile, @StringRes action: Int, @DrawableRes icon: Int, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(action), role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_backup), contentDescription = null)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(copy.createdAt.format(DATE_TIME), style = MaterialTheme.typography.bodyLarge)
            Text(copy.sizeText(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(painterResource(icon), contentDescription = null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CopyOptionsSheet(copy: BackupFile, onShare: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    fun then(action: () -> Unit) = {
        onDismiss()
        action()
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp)) {
                Text(copy.createdAt.format(DATE_TIME), style = MaterialTheme.typography.titleLarge)
                Text(copy.sizeText(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp))
            Option(R.drawable.ic_share, stringResource(R.string.backup_share), stringResource(R.string.backup_share_detail), then(onShare))
            Option(R.drawable.ic_delete, stringResource(R.string.backup_delete), stringResource(R.string.backup_delete_detail), then(onDelete))
        }
    }
}

@Composable
private fun BackupFile.sizeText(): String = Formatter.formatShortFileSize(LocalContext.current, size)

/** Título y texto; null si no es un fallo. */
private val BackupNotice.failure: Pair<Int, Int>?
    get() = when (this) {
        BackupNotice.CREATED -> null
        BackupNotice.NO_SPACE -> R.string.backup_failed_title to R.string.backup_failed_space
        BackupNotice.FOLDER_UNAVAILABLE -> R.string.backup_failed_title to R.string.backup_failed_folder
        BackupNotice.NOT_CREATED -> R.string.backup_failed_title to R.string.backup_failed
        BackupNotice.NOT_DELETED -> R.string.backup_delete_failed_title to R.string.backup_file_unavailable
        BackupNotice.NOT_READ -> R.string.backup_read_failed_title to R.string.backup_file_unavailable
    }

// En español, como los textos de la app, aunque el teléfono esté en otro idioma.
internal val SPANISH: Locale = Locale.forLanguageTag("es")
private val DATE_TIME = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy, H:mm", SPANISH)
private val DATE = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", SPANISH)

internal fun backupDay(date: LocalDateTime): String = date.format(DATE)

internal fun backupMoment(date: LocalDateTime): String = date.format(DATE_TIME)

internal fun backupMoment(millis: Long): String = backupMoment(LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()))
