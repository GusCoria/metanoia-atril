package io.github.guscoria.metanoiaatril.ui.reader

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.highlight.HIGHLIGHT_COLORS
import androidx.annotation.ColorInt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.guscoria.metanoiaatril.ui.theme.duotone
import kotlinx.coroutines.launch

/** Hoja de acciones sobre el texto seleccionado (RF-SEL-001) y sus avisos. */
@Composable
internal fun SelectionLayer(viewModel: ReaderViewModel, selecting: Boolean, onOpenNote: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val lastColor by viewModel.lastHighlightColor.collectAsStateWithLifecycle()
    BackHandler(enabled = selecting, onBack = viewModel::clearSelection)

    fun withText(asQuote: Boolean, action: (String) -> Unit) {
        scope.launch { viewModel.selectedText(asQuote)?.let(action) }
    }

    fun copy(text: String) {
        context.copyToClipboard(text)
        viewModel.clearSelection()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) viewModel.showNotice(ReaderNotice.Copied)
    }

    // Texto y apps entre las que elegir: la lista se muestra aunque haya una sola, para que nada salga sin elegirlo.
    var choosing by remember { mutableStateOf<Pair<String, List<ResolveInfo>>?>(null) }
    fun chooseApp(text: String) {
        val apps = context.processTextApps()
        if (apps.isEmpty()) viewModel.showNotice(ReaderNotice.NoOtherApp) else choosing = text to apps
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            selecting,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            SelectionSheet(
                listOf(
                    SheetAction(R.drawable.ic_copy, R.string.selection_copy) { withText(asQuote = false, ::copy) },
                    SheetAction(R.drawable.ic_quote, R.string.selection_copy_quote) { withText(asQuote = true, ::copy) },
                    // La selección se conserva: al volver de la otra app sigue marcada (RF-SEL-001).
                    SheetAction(R.drawable.ic_share, R.string.selection_other_app) { withText(asQuote = false, ::chooseApp) },
                    SheetAction(R.drawable.ic_highlight, R.string.selection_highlight) { viewModel.highlight() },
                    SheetAction(R.drawable.ic_note, R.string.selection_create_note, viewModel::createNote),
                ),
                colors = { HighlightColors(lastColor, onPick = viewModel::highlight) },
            )
        }
        notice?.let { ReaderNoticeBar(it, onOpenNote, viewModel::dismissNotice) }
    }
    choosing?.let { (text, apps) ->
        AppChooser(apps, onChosen = { app -> choosing = null; context.sendToApp(app, text) }, onDismiss = { choosing = null })
    }
}

@Composable
private fun AppChooser(apps: List<ResolveInfo>, onChosen: (ResolveInfo) -> Unit, onDismiss: () -> Unit) {
    val packageManager = LocalContext.current.packageManager
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        title = { Text(stringResource(R.string.selection_other_app_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                apps.forEach { app ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { onChosen(app) }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val icon = remember(app) { app.loadIcon(packageManager).toBitmap().asImageBitmap() }
                        Image(icon, contentDescription = null, modifier = Modifier.size(32.dp))
                        Text(app.loadLabel(packageManager).toString(), Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
    )
}

private class SheetAction(@param:DrawableRes val icon: Int, @param:StringRes val label: Int, val onClick: () -> Unit)

/** No es modal: los tiradores de la selección siguen funcionando por encima. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectionSheet(actions: List<SheetAction>, colors: @Composable () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 3.dp,
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                actions.forEach { action ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clickable(role = Role.Button, onClick = action.onClick)
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(painterResource(action.icon), contentDescription = null)
                        Text(
                            stringResource(action.label),
                            Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            colors()
        }
    }
}

/**
 * Colores de resaltado (N-11): tocar uno resalta en ese color (N-12). El último elegido, el de "Resaltar", lleva un
 * aro.
 */
@Composable
internal fun HighlightColors(@ColorInt selected: Int?, onPick: (Int) -> Unit) {
    val names = stringArrayResource(R.array.highlight_color_names)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        HIGHLIGHT_COLORS.forEachIndexed { index, color ->
            val ring = if (color == selected) MaterialTheme.colorScheme.primary else Color.Transparent
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = names[index]) { onPick(color) }
                    .semantics { contentDescription = names[index] }
                    .padding(6.dp)
                    .border(3.dp, ring, CircleShape)
                    .padding(5.dp)
                    .background(Color(color), CircleShape),
            )
        }
    }
}

/** El halcón se lleva la nota (docs/diseno/DISENO.md). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderNoticeBar(notice: ReaderNotice, onOpenNote: (String) -> Unit, onDismiss: () -> Unit) {
    val host = remember { SnackbarHostState() }
    val message = stringResource(
        when (notice) {
            is ReaderNotice.NoteSaved -> R.string.notes_saved
            ReaderNotice.QuoteTooLong -> R.string.selection_too_long
            ReaderNotice.NoOtherApp -> R.string.selection_no_other_app
            ReaderNotice.Copied -> R.string.selection_copied
        },
    )
    val view = stringResource(R.string.notes_view)
    LaunchedEffect(notice) {
        val action = (notice as? ReaderNotice.NoteSaved)?.let { view }
        val duration = if (notice == ReaderNotice.QuoteTooLong) SnackbarDuration.Long else SnackbarDuration.Short
        val result = host.showSnackbar(message, action, duration = duration)
        onDismiss()
        if (result == SnackbarResult.ActionPerformed && notice is ReaderNotice.NoteSaved) onOpenNote(notice.noteId)
    }
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(bottom = FOOTER_HEIGHT)) {
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter)) { data ->
            Snackbar(
                Modifier.padding(12.dp),
                action = data.visuals.actionLabel?.let { label ->
                    { TextButton(onClick = data::performAction) { Text(label, color = MaterialTheme.colorScheme.inversePrimary) } }
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (notice is ReaderNotice.NoteSaved) {
                        val colors = MaterialTheme.colorScheme
                        Image(
                            painterResource(R.drawable.ave_halcon),
                            contentDescription = null,
                            modifier = Modifier.padding(end = 12.dp).size(40.dp),
                            // Sobre el fondo oscuro del aviso, el ave va en el color del texto.
                            colorFilter = ColorFilter.colorMatrix(duotone(dark = colors.inverseOnSurface, light = colors.inverseSurface)),
                        )
                    }
                    Text(data.visuals.message)
                }
            }
        }
    }
}

internal fun Context.copyToClipboard(text: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
}

private fun processTextIntent() = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")

/** Apps que consultan un texto (WordReference, traductores...), como en el menú de selección de Android. */
private fun Context.processTextApps(): List<ResolveInfo> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.queryIntentActivities(processTextIntent(), PackageManager.ResolveInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.queryIntentActivities(processTextIntent(), 0)
    }

/** "Otra app" (docs/03, §4): el texto sale solo hacia la app que el usuario eligió, y en solo lectura. */
private fun Context.sendToApp(app: ResolveInfo, text: String) {
    val intent = processTextIntent()
        .setClassName(app.activityInfo.packageName, app.activityInfo.name)
        .putExtra(Intent.EXTRA_PROCESS_TEXT, text)
        .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // La app se desinstaló mientras la lista estaba abierta.
        Log.w("SelectionSheet", "No se pudo abrir ${app.activityInfo.packageName}", e)
    }
}
