package io.github.guscoria.metanoiaatril.ui.folder

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.AtrilFolder
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.FolderState
import io.github.guscoria.metanoiaatril.ui.Bird
import io.github.guscoria.metanoiaatril.ui.DialogSystemBars
import kotlinx.coroutines.launch

/** Almacenamiento interno del teléfono, para el selector de Android. */
private const val PHONE = "com.android.externalstorage.documents"
private const val PHONE_ROOT = "primary:"

/** Lo que pide la pantalla según cómo esté la carpeta. */
private enum class Ask(
    @param:DrawableRes val bird: Int,
    @param:StringRes val title: Int,
    @param:StringRes val text: Int,
    @param:StringRes val hint: Int,
    @param:StringRes val pick: Int,
    @param:StringRes val create: Int?,
) {
    FIRST(R.drawable.ave_cuervo, R.string.folder_first_title, R.string.folder_first_text, R.string.folder_first_hint, R.string.folder_have_it, R.string.folder_create),
    PERMISSION(R.drawable.ave_cuervo, R.string.folder_permission_title, R.string.folder_permission_text, R.string.folder_permission_hint, R.string.folder_give_permission, null),
    LOST(R.drawable.ave_carpintero, R.string.folder_lost_title, R.string.folder_lost_text, R.string.folder_lost_hint, R.string.folder_pick_again, R.string.folder_create_new),
}

/**
 * [action] con la carpeta de Atril comprobada: si falta, la pide a pantalla completa y, cuando está, sigue con [action]
 * (docs/11, K-1). «Ahora no» no hace nada.
 */
@Composable
internal fun rememberWithFolder(viewModel: FolderViewModel = hiltViewModel(), action: () -> Unit): () -> Unit {
    // Guardado: Android puede cerrar la app mientras se elige la carpeta.
    var asking by rememberSaveable { mutableStateOf<FolderState?>(null) }
    val current by rememberUpdatedState(action)
    val scope = rememberCoroutineScope()
    asking?.let { state ->
        FolderPrompt(
            state,
            viewModel,
            onReady = {
                asking = null
                current()
            },
            onDismiss = { asking = null },
        )
    }
    return {
        scope.launch {
            val state = viewModel.state()
            if (state == FolderState.READY) current() else asking = state
        }
    }
}

/** Crear la carpeta de Atril, elegirla o darle permiso. [onReady]: ya se puede guardar en ella. */
@Composable
internal fun FolderPrompt(missing: FolderState, viewModel: FolderViewModel, onReady: () -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var ask by rememberSaveable {
        mutableStateOf(
            when (missing) {
                FolderState.WITHOUT_PERMISSION -> Ask.PERMISSION
                FolderState.LOST -> Ask.LOST
                else -> Ask.FIRST
            },
        )
    }
    var failed by rememberSaveable { mutableStateOf(false) }
    val pick = rememberFolderPicker(viewModel) { ready ->
        failed = !ready
        if (ready) onReady()
    }
    val create = rememberLauncherForActivityResult(CreateFolder) { created ->
        if (created != null) {
            // Si se sale sin dar el permiso, ya no se ofrece crear otra.
            ask = Ask.PERMISSION
            scope.launch {
                viewModel.setCreatedFolder(created)
                pick(created)
            }
        }
    }
    val pickIt = {
        scope.launch { pick(viewModel.createdFolder() ?: DocumentsContract.buildDocumentUri(PHONE, PHONE_ROOT + AtrilFolder.NAME)) }
        Unit
    }
    val createIt = { create.launch(AtrilFolder.NAME) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DialogSystemBars()
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            BoxWithConstraints(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                Column(
                    // Con desplazamiento: en horizontal o con letra grande no cabe entero.
                    Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).widthIn(max = 480.dp).padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Bird(ask.bird, 150.dp)
                        Text(
                            stringResource(ask.title),
                            Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                        Explanation(ask.text)
                        if (ask != Ask.LOST) FolderTree(AtrilFolder.NAME)
                        Explanation(ask.hint)
                        if (failed) {
                            Text(
                                stringResource(R.string.folder_failed),
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        // Si se perdió, lo más probable es que siga en el teléfono: primero elegirla.
                        val createFirst = ask == Ask.FIRST
                        Button(onClick = if (createFirst) createIt else pickIt, Modifier.fillMaxWidth()) {
                            Text(stringResource(if (createFirst) R.string.folder_create else ask.pick))
                        }
                        ask.create?.let { create ->
                            OutlinedButton(onClick = if (createFirst) pickIt else createIt, Modifier.fillMaxWidth()) {
                                Text(stringResource(if (createFirst) ask.pick else create))
                            }
                        }
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_not_now)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Explanation(@StringRes text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** Ajustes > Carpeta de Atril: dónde está y para qué sirve cada parte. */
@Composable
internal fun FolderDialog(folder: Uri, onDismiss: () -> Unit, viewModel: FolderViewModel = hiltViewModel()) {
    var failed by rememberSaveable { mutableStateOf(false) }
    val pick = rememberFolderPicker(viewModel) { ready -> failed = !ready }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folder_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FolderTree(folderLabel(folder))
                Text(stringResource(R.string.folder_detail))
                if (failed) {
                    Text(
                        stringResource(R.string.folder_failed),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
        dismissButton = { TextButton(onClick = { pick(folder) }) { Text(stringResource(R.string.folder_pick_other)) } },
    )
}

/** La carpeta [name] con lo que lleva dentro. */
@Composable
private fun FolderTree(name: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TreeRow(R.drawable.ic_collections, name, null)
            Column(Modifier.padding(start = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TreeRow(R.drawable.ic_book, AtrilFolder.BOOKS, R.string.folder_books_detail)
                TreeRow(R.drawable.ic_backup, AtrilFolder.BACKUPS, R.string.folder_backups_detail)
            }
        }
    }
}

@Composable
private fun TreeRow(@DrawableRes icon: Int, name: String, @StringRes detail: Int?) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null)
        Column {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            detail?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** Abre el selector de carpetas en una dada y prepara la que se elija; [onPicked] dice si se puede usar. */
@Composable
private fun rememberFolderPicker(viewModel: FolderViewModel, onPicked: (Boolean) -> Unit): (Uri) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            // Permiso persistente: sin él la carpeta deja de ser accesible al reiniciar la app.
            context.contentResolver.takePersistableUriPermission(tree, BookFiles.TREE_PERMISSIONS)
            scope.launch { onPicked(viewModel.use(tree)) }
        }
    }
    return launcher::launch
}

/**
 * Crear una carpeta con el nombre ya puesto, en la raíz del teléfono. Android no documenta este uso del selector: si en
 * algún teléfono falla, se crea a mano en él y se elige con «Ya la tengo» (docs/11).
 */
private object CreateFolder : ActivityResultContracts.CreateDocument(DocumentsContract.Document.MIME_TYPE_DIR) {
    override fun createIntent(context: Context, input: String): Intent = super.createIntent(context, input)
        .putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(PHONE, PHONE_ROOT))
}

/**
 * Nombre legible de la carpeta elegida, p. ej. "primary:Documentos/Libros" → "Documentos/Libros". Android 10 deja elegir
 * también una tarjeta entera o todo el almacenamiento ("primary:"): sin carpeta, el nombre es el que les da Android.
 */
@Composable
internal fun folderLabel(uri: Uri): String {
    val id = DocumentsContract.getTreeDocumentId(uri)
    val volume = id.substringBefore(':')
    val context = LocalContext.current
    return id.substringAfter(':').ifBlank {
        context.getSystemService(StorageManager::class.java).storageVolumes
            .find { if (it.isPrimary) "$volume:" == PHONE_ROOT else it.uuid == volume }
            ?.getDescription(context) ?: volume
    }
}
