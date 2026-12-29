package io.github.guscoria.metanoiaatril.ui.reader

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.RectF
import android.os.Build
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.HighlightEntity
import io.github.guscoria.metanoiaatril.data.highlight.HIGHLIGHT_COLORS
import io.github.guscoria.metanoiaatril.data.note.TITLE_MAX_CHARS
import io.github.guscoria.metanoiaatril.ui.theme.duotone
import io.github.guscoria.metanoiaatril.ui.theme.sheetEdge
import io.github.guscoria.metanoiaatril.ui.theme.textScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Hoja de acciones sobre el texto seleccionado (RF-SEL-001) y sus avisos. */
@Composable
internal fun SelectionLayer(
    viewModel: ReaderViewModel,
    state: ReaderUiState.Ready,
    selecting: Boolean,
    showMark: Boolean,
    /** Lo que mide la barra de abajo, para que los avisos no la tapen; 0 si no se ve. */
    barHeight: Int,
    onOpenNote: (String) -> Unit,
    onOpenDictionaries: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val lastColor by viewModel.lastHighlightColor.collectAsStateWithLifecycle()
    // El texto que se consulta en el diccionario. Al cerrar el panel, la selección sigue con sus acciones.
    var lookedUp by remember { mutableStateOf("") }
    var dictionaryOpen by remember { mutableStateOf(false) }
    LaunchedEffect(selecting) { if (!selecting) dictionaryOpen = false }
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
        if (apps.isEmpty()) {
            // El panel del diccionario taparía el aviso.
            dictionaryOpen = false
            viewModel.showNotice(ReaderNotice.NoOtherApp)
        } else {
            choosing = text to apps
        }
    }

    val selectionArea by state.selectionArea.collectAsStateWithLifecycle()
    val dragging by state.draggingSelection.collectAsStateWithLifecycle()
    // El aro solo marca el color de un resaltado que ya contiene la selección (S-3).
    val enclosingColor by produceState<Int?>(null, selecting, selectionArea) {
        value = if (selecting) viewModel.selectionHighlightColor() else null
    }
    val dictionaries = hiltViewModel<DictionaryViewModel>()
    val selectionText by state.selectionText.collectAsStateWithLifecycle()
    // Sin saberlo (null), la hoja espera: si no, al salir cambiaría de seis botones a siete.
    val offersDictionary by produceState<Boolean?>(null, selectionText) { value = selectionText?.let { dictionaries.offers(it) } }
    val tapped by state.tappedHighlight.collectAsStateWithLifecycle()
    val highlights by state.highlights.collectAsStateWithLifecycle()
    val highlight = highlights.firstOrNull { it.id == tapped?.id }
    BackHandler(enabled = highlight != null, onBack = viewModel::closeHighlight)
    Box(Modifier.fillMaxSize()) {
        if (selecting && !dictionaryOpen && offersDictionary != null) {
            AnchoredPanel(selectionArea, hideWhileMoving = true, dragging = dragging) { onTop ->
                SelectionSheet(
                    listOfNotNull(
                        SheetAction(R.drawable.ic_copy, R.string.selection_copy) { withText(asQuote = false, ::copy) },
                        SheetAction(R.drawable.ic_quote, R.string.selection_copy_quote) { withText(asQuote = true, ::copy) },
                        SheetAction(R.drawable.ic_book, R.string.selection_dictionary) {
                            withText(asQuote = false) {
                                lookedUp = it
                                dictionaryOpen = true
                            }
                        }.takeIf { offersDictionary == true },
                        // La selección se conserva: al volver de la otra app sigue marcada (RF-SEL-001).
                        SheetAction(R.drawable.ic_share, R.string.selection_other_app) { withText(asQuote = false, ::chooseApp) },
                        SheetAction(R.drawable.ic_highlight, R.string.selection_highlight, tint = lastColor) { viewModel.highlight() },
                        SheetAction(R.drawable.ic_note, R.string.selection_create_note, onClick = viewModel::createNote),
                        SheetAction(R.drawable.ic_flag, R.string.selection_mark, onClick = viewModel::markSelection).takeIf { showMark },
                    ),
                    onTop = onTop,
                    colors = { HighlightColors(enclosingColor, onPick = viewModel::highlight) },
                )
            }
        }
        // Hoja del resaltado tocado: color (RF-MAR-004), nota (RF-MAR-010, N-13) y eliminar (RF-MAR-008).
        highlight?.let {
            val noteId by remember(it.id) { viewModel.noteForHighlight(it.id) }.collectAsStateWithLifecycle(null)
            AnchoredPanel(tapped?.area) { onTop ->
                SelectionSheet(
                    listOf(
                        noteId?.let { id -> SheetAction(R.drawable.ic_note, R.string.highlight_view_note) { viewModel.closeHighlight(); onOpenNote(id) } }
                            ?: SheetAction(R.drawable.ic_note, R.string.selection_create_note) { viewModel.convertHighlight(it) },
                        SheetAction(R.drawable.ic_delete, R.string.highlight_delete) { viewModel.deleteHighlight(it.id) },
                    ),
                    onTop = onTop,
                    colors = { HighlightColors(it.color, action = R.string.highlight_change_to) { color -> viewModel.setHighlightColor(it.id, color) } },
                )
            }
        }
        notice?.let {
            ReaderNoticeBar(it, barHeight, viewModel::dismissNotice) {
                when (it) {
                    is ReaderNotice.NoteSaved -> onOpenNote(it.noteId)
                    is ReaderNotice.HighlightDeleted -> viewModel.undoDeleteHighlight(it.highlight)
                    is ReaderNotice.BookmarkAdded -> viewModel.editBookmark(it.bookmark)
                    is ReaderNotice.BookmarksRemoved -> viewModel.restoreBookmarks(it.bookmarks)
                    is ReaderNotice.MarkRemoved -> viewModel.restoreMark(it.mark)
                    ReaderNotice.QuoteTooLong, ReaderNotice.NoOtherApp, ReaderNotice.Copied -> Unit
                }
            }
        }
    }
    val pendingNote by viewModel.pendingNote.collectAsStateWithLifecycle()
    pendingNote?.let { NoteTitleDialog(it.suggestedTitle, onSave = viewModel::saveNote, onDismiss = viewModel::cancelNote) }
    PanelWindow(dictionaryOpen, stringResource(R.string.selection_dictionary), onDismiss = { dictionaryOpen = false }) { side ->
        DictionaryPanel(
            lookedUp,
            state.contentHash,
            state.declaredLanguage,
            side,
            onOtherApp = { chooseApp(lookedUp) },
            onOpenDictionaries = onOpenDictionaries,
            onDismiss = { dictionaryOpen = false },
        )
    }
    choosing?.let { (text, apps) ->
        AppChooser(apps, onChosen = { app -> choosing = null; context.sendToApp(app, text) }, onDismiss = { choosing = null })
    }
}

/** Título de la nota al crearla (S-4). Vacío u "Omitir": el automático, que se muestra como sugerencia. */
@Composable
internal fun NoteTitleDialog(suggestion: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.note_title_dialog)) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.replace('\n', ' ').take(TITLE_MAX_CHARS) },
                label = { Text(stringResource(R.string.note_title_optional)) },
                placeholder = { Text(suggestion, maxLines = 2) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave(title) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(title) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = { onSave("") }) { Text(stringResource(R.string.note_title_skip)) } },
    )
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

/** [tint]: color de un punto junto al icono; en "Resaltar", el color que usará (S-3). */
private class SheetAction(
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
    @param:ColorInt val tint: Int? = null,
    val onClick: () -> Unit,
)

/** No es modal: los tiradores de la selección siguen funcionando por encima. */
@Composable
private fun SelectionSheet(actions: List<SheetAction>, onTop: Boolean, colors: @Composable () -> Unit) {
    val corners = if (onTop) RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp) else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    // En dos filas, como en la maqueta (siete acciones: cuatro y tres); en horizontal taparía media página.
    val window = LocalWindowInfo.current.containerSize
    val wanted = if (window.width > window.height) actions.size else if (actions.size > 6) 4 else minOf(actions.size, 3)
    // Con letra grande, menos columnas: las etiquetas de una palabra se partían.
    val fitting = with(LocalDensity.current) { window.width.toDp() } / (ACTION_MIN_WIDTH * textScale())
    val columns = wanted.coerceAtMost(fitting.toInt().coerceAtLeast(2))
    val title = stringResource(R.string.selection_actions)
    Surface(
        // TalkBack avisa de que ha salido: si no, habría que encontrarla después de todo el capítulo.
        Modifier.fillMaxWidth().semantics { paneTitle = title },
        shape = corners,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 12.dp,
        border = sheetEdge(),
    ) {
        val bars = if (onTop) fixedStatusBars() else fixedNavigationBars()
        Column(Modifier.windowInsetsPadding(bars).padding(horizontal = 16.dp, vertical = 8.dp)) {
            actions.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { action -> SheetButton(action, beside = columns == 2, Modifier.weight(1f)) }
                    // Para que la última fila conserve las columnas.
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            colors()
        }
    }
}

@Composable
private fun SheetButton(action: SheetAction, beside: Boolean, modifier: Modifier) {
    val button = modifier.clickable(role = Role.Button, onClick = action.onClick).padding(vertical = 12.dp, horizontal = 4.dp)
    val label = stringResource(action.label)
    val style = MaterialTheme.typography.bodyMedium
    if (beside) {
        // Con letra grande: debajo del icono, la hoja crecía hasta tapar la selección.
        Row(button, verticalAlignment = Alignment.CenterVertically) {
            SheetIcon(action)
            Text(label, Modifier.padding(start = 8.dp), style = style)
        }
    } else {
        Column(button, horizontalAlignment = Alignment.CenterHorizontally) {
            SheetIcon(action)
            Text(label, Modifier.padding(top = 8.dp), style = style, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SheetIcon(action: SheetAction) {
    Box {
        Icon(painterResource(action.icon), contentDescription = null)
        action.tint?.let { color ->
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 4.dp, y = 2.dp)
                    .size(10.dp)
                    .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    .background(Color(color), CircleShape),
            )
        }
    }
}

/**
 * Colores de resaltado (N-11): tocar uno resalta en ese color (N-12). Lleva un aro el color del resaltado que ya
 * contiene la selección o que se tocó (S-3).
 */
@Composable
internal fun HighlightColors(@ColorInt selected: Int?, @StringRes action: Int = R.string.highlight_in, onPick: (Int) -> Unit) {
    val names = stringArrayResource(R.array.highlight_color_names).map { stringResource(action, it) }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        HIGHLIGHT_COLORS.forEachIndexed { index, color ->
            ColorDot(
                color,
                ringed = color == selected,
                Modifier
                    .clickable(role = Role.Button, onClickLabel = names[index]) { onPick(color) }
                    .semantics { contentDescription = names[index] },
            )
        }
    }
}

/** Un color de resaltado para tocarlo; [ringed], con un aro. */
@Composable
internal fun ColorDot(@ColorInt color: Int, ringed: Boolean, modifier: Modifier) {
    val ring = if (ringed) MaterialTheme.colorScheme.primary else Color.Transparent
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .then(modifier)
            .padding(3.dp)
            .border(3.dp, ring, CircleShape)
            .padding(5.dp)
            .background(Color(color), CircleShape),
    )
}

/** El halcón se lleva la nota (docs/diseno/DISENO.md). */
@Composable
private fun ReaderNoticeBar(
    notice: ReaderNotice,
    barHeight: Int,
    onDismiss: () -> Unit,
    onAction: () -> Unit,
) {
    val host = remember { SnackbarHostState() }
    val message = when (notice) {
        is ReaderNotice.NoteSaved -> stringResource(R.string.notes_saved)
        ReaderNotice.QuoteTooLong -> stringResource(R.string.selection_too_long)
        ReaderNotice.NoOtherApp -> stringResource(R.string.selection_no_other_app)
        ReaderNotice.Copied -> stringResource(R.string.selection_copied)
        is ReaderNotice.HighlightDeleted -> stringResource(R.string.highlight_deleted)
        is ReaderNotice.BookmarkAdded -> stringResource(R.string.bookmark_added)
        is ReaderNotice.BookmarksRemoved -> pluralStringResource(R.plurals.bookmarks_removed, notice.bookmarks.size, notice.bookmarks.size)
        is ReaderNotice.MarkRemoved -> stringResource(R.string.mark_removed)
    }
    val undoable = notice is ReaderNotice.HighlightDeleted || notice is ReaderNotice.BookmarksRemoved || notice is ReaderNotice.MarkRemoved
    val action = when {
        notice is ReaderNotice.NoteSaved -> stringResource(R.string.notes_view)
        notice is ReaderNotice.BookmarkAdded -> stringResource(R.string.bookmark_edit)
        undoable -> stringResource(R.string.action_undo)
        else -> null
    }
    LaunchedEffect(notice) {
        val duration = if (undoable || notice == ReaderNotice.QuoteTooLong) SnackbarDuration.Long else SnackbarDuration.Short
        val result = host.showSnackbar(message, action, duration = duration)
        onDismiss()
        if (result == SnackbarResult.ActionPerformed) onAction()
    }
    val aboveBar = if (barHeight > 0) with(LocalDensity.current) { barHeight.toDp() } + BAR_MARGIN else 0.dp
    Box(Modifier.fillMaxSize().windowInsetsPadding(fixedNavigationBars()).padding(bottom = footerHeight() + aboveBar)) {
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter)) { data ->
            ReaderSnackbar(data, bird = R.drawable.ave_halcon.takeIf { notice is ReaderNotice.NoteSaved })
        }
    }
}

/** Aviso del lector, con un [bird] delante si lo lleva. */
@Composable
internal fun ReaderSnackbar(data: SnackbarData, @DrawableRes bird: Int? = null) {
    val colors = MaterialTheme.colorScheme
    // No es el Snackbar de Material: recorta lo que pase de un renglón de alto, y el ave lo pasa.
    Surface(
        Modifier.padding(12.dp).widthIn(max = 600.dp).fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.inverseSurface,
        contentColor = colors.inverseOnSurface,
        shadowElevation = 6.dp,
    ) {
        Row(Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            bird?.let {
                Image(
                    painterResource(it),
                    contentDescription = null,
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp, end = 12.dp).size(56.dp),
                    // Sobre el fondo contrario del aviso, el ave va en el color del texto.
                    colorFilter = ColorFilter.colorMatrix(duotone(dark = colors.inverseOnSurface, light = colors.inverseSurface)),
                )
            }
            Text(data.visuals.message, Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
            data.visuals.actionLabel?.let { label ->
                TextButton(onClick = data::performAction) {
                    Text(label, color = colors.inverseOnSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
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

/**
 * Hoja anclada abajo o, si allí tapa más el texto de [area] (en píxeles de la ventana), arriba: como el menú flotante
 * de Android. Con [hideWhileMoving], la hoja se esconde mientras [area] cambia (se arrastran los tiradores) y vuelve
 * cuando lleva [SETTLE_MS] quieta: así no salta de arriba abajo durante el arrastre (S-1). Con [dragging], tampoco
 * vuelve aunque el dedo se pare: no se ha soltado (S-12).
 */
@Composable
private fun AnchoredPanel(
    area: RectF?,
    hideWhileMoving: Boolean = false,
    dragging: Boolean = false,
    content: @Composable (onTop: Boolean) -> Unit,
) {
    var layer by remember { mutableStateOf(Rect.Zero) }
    // La mayor medida: arriba y abajo la hoja no mide igual, y así no salta de un lado al otro.
    var panelHeight by remember { mutableIntStateOf(0) }
    // La primera posición se acepta en el acto: la hoja aparece sin esperar al seleccionar.
    var settled by remember { mutableStateOf(area) }
    if (settled == null && area != null) settled = area
    LaunchedEffect(area) {
        delay(SETTLE_MS)
        settled = area
    }
    val placed = if (hideWhileMoving) settled else area
    val onTop = placed != null && panelOnTop(placed.top - layer.top, placed.bottom - layer.top, layer.height, panelHeight.toFloat())
    val shown = remember { MutableTransitionState(false) }.apply { targetState = !hideWhileMoving || (area == settled && !dragging) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { layer = it.boundsInWindow() }) {
        AnimatedVisibility(
            shown,
            enter = slideInVertically { if (onTop) -it else it },
            modifier = Modifier
                .align(if (onTop) Alignment.TopCenter else Alignment.BottomCenter)
                .onSizeChanged { panelHeight = maxOf(panelHeight, it.height) },
        ) { content(onTop) }
    }
}

private const val SETTLE_MS = 500L

/** Lo que ocupa «Diccionario», la palabra más larga, con letra normal. */
private val ACTION_MIN_WIDTH = 86.dp

/**
 * Un panel del lector en su propia ventana, para que quede por encima de los tiradores de la selección, que Android dibuja en
 * las suyas. Como en los demás, un toque fuera lo cierra; la página y la selección no se mueven.
 */
@Composable
private fun PanelWindow(open: Boolean, title: String, onDismiss: () -> Unit, content: @Composable (side: Boolean) -> Unit) {
    val shown = remember { MutableTransitionState(false) }.apply { targetState = open }
    if (!shown.currentState && !shown.targetState) return
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, windowTitle = title)) {
        val view = LocalView.current
        DisposableEffect(view) {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                window.setDimAmount(0f)
                // Siguen ocultas, como en el libro mientras se selecciona (S-8).
                WindowCompat.getInsetsController(window, view).run {
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                }
            }
            onDispose {}
        }
        // En horizontal, a la derecha y con toda la altura (S-6).
        val size = LocalWindowInfo.current.containerSize
        val side = size.width > size.height
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } })
            AnimatedVisibility(
                shown,
                enter = if (side) slideInHorizontally { it } else slideInVertically { it },
                exit = if (side) slideOutHorizontally { it } else slideOutVertically { it },
                modifier = Modifier.align(if (side) Alignment.CenterEnd else Alignment.BottomCenter),
            ) { content(side) }
        }
    }
}

/** true: la hoja va arriba porque abajo taparía más el texto entre [top] y [bottom] de una capa de [height]. */
internal fun panelOnTop(top: Float, bottom: Float, height: Float, panel: Float): Boolean {
    val coveredBelow = (bottom - (height - panel)).coerceAtLeast(0f)
    val coveredAbove = (panel - top).coerceAtLeast(0f)
    return coveredBelow > coveredAbove
}
