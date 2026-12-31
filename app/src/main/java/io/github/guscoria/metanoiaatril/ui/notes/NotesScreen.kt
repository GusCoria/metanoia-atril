package io.github.guscoria.metanoiaatril.ui.notes

import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.note.NoteMarkdown
import io.github.guscoria.metanoiaatril.data.note.TITLE_MAX_CHARS
import io.github.guscoria.metanoiaatril.data.note.autoTitle
import io.github.guscoria.metanoiaatril.data.note.purgeAt
import io.github.guscoria.metanoiaatril.data.note.quotation
import io.github.guscoria.metanoiaatril.ui.AtrilSnackbarHost
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.SearchBar
import io.github.guscoria.metanoiaatril.ui.SectionTopBar
import io.github.guscoria.metanoiaatril.ui.hideKeyboard
import io.github.guscoria.metanoiaatril.ui.library.Cover
import io.github.guscoria.metanoiaatril.ui.library.Option
import io.github.guscoria.metanoiaatril.ui.library.OptionsDivider
import io.github.guscoria.metanoiaatril.ui.library.OptionsSheet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/** Mis notas: fichas de la más reciente a la más antigua (docs/10, etapa 1). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(viewModel: NotesViewModel, onOpenNote: (String) -> Unit, onNewNote: (String) -> Unit, onOpenTrash: () -> Unit) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val tagFilter by viewModel.tagFilter.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val byBook by viewModel.byBook.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    val closeSearch = {
        searching = false
        viewModel.onQueryChange("")
    }
    BackHandler(enabled = searching, onBack = closeSearch)
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    // Después del de la búsqueda: "atrás" termina antes la selección.
    BackHandler(enabled = selection.isNotEmpty(), onBack = viewModel::clearSelection)
    var batchTagging by rememberSaveable { mutableStateOf(false) }
    if (batchTagging) {
        BatchTagDialog(tags, onCreate = viewModel::createTag, onApply = viewModel::tagSelected, onDismiss = { batchTagging = false })
    }
    var batchUntagging by rememberSaveable { mutableStateOf(false) }
    if (batchUntagging) {
        val present = cards.orEmpty().filter { it.note.id in selection }.flatMapTo(HashSet()) { card -> card.tags.map { it.tagId } }
        RemoveTagsDialog(tags.filter { it.id in present }, onRemove = viewModel::untagSelected, onDismiss = { batchUntagging = false })
    }
    var showTags by rememberSaveable { mutableStateOf(false) }
    if (showTags) {
        TagsSheet(
            tags,
            onSelect = {
                viewModel.filterByTag(it)
                showTags = false
            },
            // Se cierra para que se vea el aviso con Deshacer.
            onDelete = {
                viewModel.deleteTag(it)
                showTags = false
            },
            onDismiss = { showTags = false },
        )
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Lo que se ve y en su orden: la exportación respeta la vista, la búsqueda y el filtro (RF-NOT-021).
    val visible = remember(cards, byBook) {
        cards.orEmpty().let { list -> if (byBook) groupByBook(list).flatMap { s -> s.chapters.flatMap(ChapterNotes::cards) } else list }
    }
    fun export(notes: List<NoteCard>) {
        scope.launch { context.shareMarkdown(notes.exported()) }
    }
    val snackbar = remember { SnackbarHostState() }
    val deletedTag by viewModel.deletedTag.collectAsStateWithLifecycle()
    val tagDeleted = stringResource(R.string.tags_deleted)
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(deletedTag) {
        if (deletedTag == null) return@LaunchedEffect
        val result = snackbar.showSnackbar(tagDeleted, undo, duration = SnackbarDuration.Long)
        viewModel.onDeletedTagNoticeClosed(undo = result == SnackbarResult.ActionPerformed)
    }
    val empty = cards?.isEmpty() == true && tagFilter == null && query.isBlank()
    Scaffold(
        snackbarHost = { AtrilSnackbarHost(snackbar) },
        topBar = {
            if (selection.isNotEmpty()) {
                SelectionBar(selection.size, onClose = viewModel::clearSelection) {
                    IconButton(onClick = { batchTagging = true }) {
                        Icon(painterResource(R.drawable.ic_label), contentDescription = stringResource(R.string.notes_tag_selected))
                    }
                    IconButton(onClick = { batchUntagging = true }) {
                        Icon(painterResource(R.drawable.ic_label_off), contentDescription = stringResource(R.string.notes_untag_selected))
                    }
                    IconButton(onClick = {
                        export(visible.filter { it.note.id in selection })
                        viewModel.clearSelection()
                    }) {
                        Icon(painterResource(R.drawable.ic_export), contentDescription = stringResource(R.string.notes_export))
                    }
                    IconButton(onClick = viewModel::deleteSelected) {
                        Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.notes_delete))
                    }
                }
            } else if (searching) {
                SearchBar(query, stringResource(R.string.notes_search_hint), viewModel::onQueryChange, onClose = closeSearch)
            } else {
                SectionTopBar(stringResource(R.string.notes_title)) {
                    IconButton(onClick = { searching = true }) {
                        Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.notes_search))
                    }
                    IconButton(onClick = { showTags = true }) {
                        Icon(painterResource(R.drawable.ic_label), contentDescription = stringResource(R.string.tags_title))
                    }
                    ViewMenu(
                        byBook,
                        viewModel::showByBook,
                        onOpenTrash,
                        onExport = { export(visible) }.takeIf { visible.isNotEmpty() },
                    )
                }
            }
        },
        floatingActionButton = {
            // Sin notas, el botón va junto a la explicación.
            if (selection.isEmpty() && !empty) ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.notes_new_short)) },
                // Material oculta el texto a los lectores de pantalla: el nombre va en el icono.
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.notes_new)) },
                onClick = { viewModel.createNote(onNewNote) },
                containerColor = MaterialTheme.colorScheme.primary,
            )
        },
    ) { padding ->
        val filterName = tags.firstOrNull { it.id == tagFilter }?.name
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (filterName != null) {
                InputChip(
                    selected = true,
                    onClick = { viewModel.filterByTag(null) },
                    label = { Text(filterName) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    trailingIcon = {
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.tags_filter_clear),
                            Modifier.size(InputChipDefaults.IconSize),
                        )
                    },
                )
            }
            if (empty) {
                BirdMessage(R.drawable.ave_halcon, 180.dp, stringResource(R.string.notes_empty_title), stringResource(R.string.notes_empty_body)) {
                    Button(onClick = { viewModel.createNote(onNewNote) }) { Text(stringResource(R.string.notes_new)) }
                }
            } else {
                NoteGrid(cards, byBook, selection, viewModel::toggleSelection, onOpenNote)
            }
        }
    }
}

/** "Recientes" o "Por libro" (N-9), exportar lo que se ve (N-16) y la papelera. */
@Composable
private fun ViewMenu(byBook: Boolean, onChange: (Boolean) -> Unit, onOpenTrash: () -> Unit, onExport: (() -> Unit)?) {
    var open by remember { mutableStateOf(false) }
    fun then(action: () -> Unit) = {
        open = false
        action()
    }
    IconButton(onClick = { open = true }) {
        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.notes_view_options))
    }
    if (open) {
        OptionsSheet(stringResource(R.string.notes_title), onDismiss = { open = false }) {
            Option(R.drawable.ic_timer, stringResource(R.string.notes_view_recent), selected = !byBook, onClick = then { onChange(false) })
            Option(R.drawable.ic_book, stringResource(R.string.notes_view_by_book), selected = byBook, onClick = then { onChange(true) })
            OptionsDivider()
            Option(R.drawable.ic_export, stringResource(R.string.notes_export_visible), enabled = onExport != null, onClick = then { onExport?.invoke() })
            Option(R.drawable.ic_delete, stringResource(R.string.trash_title), onClick = then(onOpenTrash))
        }
    }
}

@Composable
private fun NoteGrid(
    cards: List<NoteCard>?,
    byBook: Boolean,
    selection: Set<String>,
    onToggle: (String) -> Unit,
    onOpenNote: (String) -> Unit,
) {
    val selecting = selection.isNotEmpty()

    @Composable
    fun Note(card: NoteCard, showBook: Boolean = true) {
        val id = card.note.id
        if (selecting) {
            SelectRow(card, id in selection) { onToggle(id) }
        } else {
            NoteCardView(card, onClick = { onOpenNote(id) }, onLongClick = { onToggle(id) }, showBook = showBook, flat = byBook)
        }
    }
    when (val current = cards) {
        null -> Unit
        emptyList<NoteCard>() -> BirdMessage(R.drawable.ave_carpintero, 200.dp, stringResource(R.string.notes_no_match), body = null)
        // Al cambiar de vista se empieza desde arriba.
        else -> key(byBook) { LazyVerticalStaggeredGrid(
            // Las fichas, en una columna en el teléfono y más en tableta u horizontal; lo demás son filas.
            columns = if (byBook || selecting) StaggeredGridCells.Fixed(1) else StaggeredGridCells.Adaptive(minSize = 340.dp),
            modifier = Modifier.fillMaxSize(),
            // Abajo, sitio para que el botón "Nueva nota" no tape la última ficha.
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            if (!byBook) {
                items(current, key = { it.note.id }) { Note(it) }
            } else {
                groupByBook(current).forEach { section ->
                    item(key = "section:" + ((section as? NoteSection.Book)?.book?.id ?: section::class.simpleName), span = StaggeredGridItemSpan.FullLine) {
                        SectionHeader(section)
                    }
                    section.chapters.forEach { chapter ->
                        chapter.chapter?.let {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    it,
                                    Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        // En su libro sobra la cabecera; los no disponibles la conservan con sus datos.
                        items(chapter.cards, key = { it.note.id }) { Note(it, showBook = section !is NoteSection.Book) }
                    }
                }
            }
        } }
    }
}

/** Nota en la selección múltiple (RF-NOT-020): casilla y título. */
@Composable
internal fun SelectRow(card: NoteCard, selected: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .toggleable(selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = selected, onCheckedChange = null)
        Text(
            card.note.listTitle,
            Modifier.padding(start = 16.dp),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** El título, o el automático si se dejó vacío. */
internal val NoteEntity.listTitle: String
    get() = title.ifBlank { automaticTitle }

internal val NoteEntity.automaticTitle: String
    get() = autoTitle(quote ?: NoteMarkdown.plainText(content))

@Composable
private fun SectionHeader(section: NoteSection) {
    val title = when (section) {
        is NoteSection.Book -> section.book.title
        is NoteSection.NotRecovered -> stringResource(R.string.notes_not_recovered)
        is NoteSection.Unavailable -> stringResource(R.string.notes_group_unavailable)
        is NoteSection.NoBook -> stringResource(R.string.notes_group_no_book)
    }
    SectionHeader(title, (section as? NoteSection.Book)?.book)
}

/** Cabecera de un grupo de la vista por libro. */
@Composable
internal fun SectionHeader(title: String, book: BookEntity?) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        book?.let { Cover(it, Modifier.width(44.dp).aspectRatio(COVER_RATIO)) }
        Column(Modifier.padding(start = if (book != null) 12.dp else 0.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            book?.authors?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Ficha de una nota. Con [flat], sin marco y separada por una línea: las de un libro van bajo su cabecera. */
@Composable
private fun NoteCardView(card: NoteCard, onClick: () -> Unit, onLongClick: () -> Unit, showBook: Boolean, flat: Boolean) {
    val touch = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = stringResource(R.string.notes_select))
    if (flat) {
        Column(touch) {
            NoteCardContent(card, showBook, side = 16.dp)
            HorizontalDivider()
        }
    } else {
        val shape = RoundedCornerShape(14.dp)
        OutlinedCard(
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp).clip(shape).then(touch),
            shape = shape,
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) { NoteCardContent(card, showBook, side = 12.dp) }
    }
}

@Composable
private fun NoteCardContent(card: NoteCard, showBook: Boolean, side: Dp) {
    val note = card.note
    val padded = Modifier.padding(horizontal = side)
    if (showBook) BookHeader(card, coverWidth = 28.dp)
    // El título automático repite las primeras palabras de la cita o del texto (docs/10, N-5): solo se muestra si se
    // cambió.
    note.title.takeIf { it.isNotBlank() && it != note.automaticTitle }?.let {
        Text(it, padded.padding(top = 10.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    note.quote?.let {
        Text(
            "«${it.trim()}»",
            padded.padding(top = 10.dp).highlightBar(note.highlightColor),
            fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
            fontSize = MaterialTheme.typography.titleLarge.fontSize * 17 / 22,
            lineHeight = QUOTE_LINE_HEIGHT,
            maxLines = 8,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val text = note.content.takeIf(String::isNotBlank)?.let(NoteMarkdown::plainText)
    // Sin cita, toda la nota es del usuario: no hace falta separarla.
    if (note.quote == null && text != null) {
        Text(text, padded.padding(top = 10.dp), style = MaterialTheme.typography.bodyLarge, maxLines = 6, overflow = TextOverflow.Ellipsis)
    }
    TagChips(card.tags.map { it.name }, padded.padding(top = 10.dp))
    NoteFooter(note, padded.padding(vertical = 10.dp))
    if (note.quote != null && text != null) {
        HorizontalDivider()
        Column(padded.padding(top = 8.dp, bottom = 12.dp)) {
            MyTextLabel()
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "Mi texto": lo del usuario, separado de las palabras del autor. */
@Composable
private fun MyTextLabel(modifier: Modifier = Modifier) {
    Text(stringResource(R.string.notes_my_text), modifier, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
}

/** Detalle y edición de una nota (RF-NOT-016, RF-NOT-010). [isNew]: recién creada, se abre lista para escribir. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteScreen(viewModel: NoteViewModel, isNew: Boolean, onBack: () -> Unit, onGoToPage: (bookId: Long) -> Unit) {
    val card by viewModel.card.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val editor = remember { NoteEditorState() }
    // Una sola vez: al girar o volver a la nota no se abre otra vez el teclado.
    var focusEditor by rememberSaveable { mutableStateOf(isNew) }
    var linking by rememberSaveable { mutableStateOf(false) }
    if (linking) LinkBookDialog(viewModel, onDismiss = { linking = false })
    var tagging by rememberSaveable { mutableStateOf(false) }
    if (tagging) TagPickerDialog(viewModel, onDismiss = { tagging = false })
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete) {
        ConfirmDialog(
            text = stringResource(R.string.trash_delete_one_confirm),
            confirm = stringResource(R.string.trash_delete_forever),
            onConfirm = { viewModel.deleteForever(onBack) },
            onDismiss = { confirmDelete = false },
        )
    }
    // RF-NOT-019: en la papelera no se edita, ni se cambian etiquetas ni asociación.
    val inTrash = card?.note?.deletedAt != null
    // La cita basta: el título automático la repite y el texto es opcional. Salen si ya los hay o al pedirlos (el
    // título, con Editar), y después se quedan, para que no desaparezcan al borrar lo escrito.
    var editing by rememberSaveable { mutableStateOf(isNew) }
    val opened = card?.note
    val hasTitle = remember(opened?.id) { opened != null && (opened.quote == null || opened.title != opened.automaticTitle) }
    val hasText = remember(opened?.id) { opened != null && (opened.quote == null || opened.content.isNotBlank()) }
    val showText = hasText || (editing && !inTrash)
    var editingTitle by rememberSaveable { mutableStateOf(false) }
    fun edit() {
        editing = true
        if (showText) editor.edit() else focusEditor = true
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.flush() }
    // Salir sin pulsar «Guardar» descarta lo escrito, y se confirma, también con el atrás del teléfono (RF-NOT-010).
    // Con el teclado abierto, Android usa el primer atrás para cerrarlo.
    val unconfirmed = viewModel.unconfirmed.collectAsStateWithLifecycle().value && !inTrash
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    fun leave() {
        if (!unconfirmed) return onBack()
        scope.launch { if (viewModel.hasUnsaved()) confirmLeave = true else viewModel.discard(onBack) }
    }
    BackHandler(enabled = unconfirmed, onBack = ::leave)
    val activity = LocalActivity.current
    val snackbar = remember { SnackbarHostState() }
    val stored = stringResource(R.string.notes_stored)
    if (confirmLeave) {
        ConfirmDialog(
            text = stringResource(R.string.notes_leave_confirm),
            confirm = stringResource(R.string.notes_leave),
            onConfirm = { viewModel.discard(onBack) },
            onDismiss = { confirmLeave = false },
        )
    }
    Scaffold(
        snackbarHost = { AtrilSnackbarHost(snackbar) },
        bottomBar = { if (showText && !inTrash) FormatBar(editor, Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = ::leave) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (inTrash) {
                        TextButton(onClick = { viewModel.restore(onBack) }) { Text(stringResource(R.string.trash_restore)) }
                        TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.trash_delete_forever)) }
                    } else if (unconfirmed) {
                        Button(
                            onClick = {
                                activity?.hideKeyboard()
                                scope.launch {
                                    viewModel.confirm().join()
                                    snackbar.showSnackbar(stored)
                                }
                            },
                            modifier = Modifier.padding(end = 12.dp),
                        ) { Text(stringResource(R.string.action_save)) }
                    } else card?.let { current ->
                        IconButton(onClick = {
                            editingTitle = true
                            edit()
                        }) {
                            Icon(painterResource(R.drawable.ic_note), contentDescription = stringResource(R.string.notes_edit))
                        }
                        // Con lo último que se escribió, aunque aún no se haya guardado.
                        IconButton(onClick = { scope.launch { viewModel.exported()?.let { context.shareNote(it.note) } } }) {
                            Icon(painterResource(R.drawable.ic_share), contentDescription = stringResource(R.string.notes_share))
                        }
                        IconButton(onClick = { viewModel.delete(onBack) }) {
                            Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.notes_delete))
                        }
                        NoteMenu(
                            note = current.note,
                            onLink = { linking = true },
                            onUnlink = viewModel::unlink,
                            onExport = { scope.launch { viewModel.exported()?.let { context.shareMarkdown(listOf(it)) } } },
                        )
                    }
                },
            )
        },
    ) { padding ->
        val current = card ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            BookHeader(current, coverWidth = 44.dp, large = true)
            if (inTrash) PurgeDate(current.note, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
            if (hasTitle || (editingTitle && !inTrash)) TitleField(current.note, viewModel::onTitleChange, enabled = !inTrash)
            current.note.quote?.let {
                Text(
                    "«${it.trim()}»",
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp).highlightBar(current.note.highlightColor),
                    fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                    fontSize = MaterialTheme.typography.titleLarge.fontSize,
                    lineHeight = QUOTE_LINE_HEIGHT,
                )
                NoteFooter(current.note, Modifier.padding(16.dp))
                HorizontalDivider()
                if (showText) MyTextLabel(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp))
            }
            if (showText) {
                // Se crea una vez con el texto guardado: lo que llega después de la base de datos es lo mismo que se
                // escribió.
                key(current.note.id) {
                    NoteEditor(
                        initial = current.note.content,
                        onChange = viewModel::onContentChange,
                        state = editor,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        focus = focusEditor,
                        onFocused = { focusEditor = false },
                        readOnly = inTrash,
                    )
                }
                if (editing && current.note.quote != null) {
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 2.dp, color = MaterialTheme.colorScheme.primary)
                }
            } else if (!inTrash) {
                TextButton(onClick = ::edit, Modifier.padding(start = 4.dp, top = 8.dp)) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(20.dp))
                    Text(stringResource(R.string.notes_add_text), Modifier.padding(start = 8.dp))
                }
            }
            TagChips(current.tags.map { it.name }, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
            if (current.note.quote == null) {
                NoteFooter(current.note, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
            }
            if (current.note.modifiedAt - current.note.createdAt > EDITED_AFTER_MS) {
                Text(
                    stringResource(R.string.notes_edited, noteDate(current.note.modifiedAt)),
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val goTo = when {
                current.book == null -> null
                current.note.linkedChapterHref != null -> R.string.notes_go_to_chapter
                current.note.inOriginalBook && current.note.locatorJson != null -> R.string.notes_go_to_page
                else -> null
            }
            if (!inTrash) FlowRow(Modifier.padding(horizontal = 4.dp)) {
                if (goTo != null && current.book != null) {
                    TextButton(onClick = { onGoToPage(current.book.id) }) { Text(stringResource(goTo)) }
                }
                TextButton(onClick = { tagging = true }) { Text(stringResource(R.string.tags_title)) }
            }
        }
    }
}

/** Fecha en que la papelera la borrará, no una cuenta atrás (RF-NOT-019). */
@Composable
internal fun PurgeDate(note: NoteEntity, modifier: Modifier = Modifier) {
    val date = note.purgeAt()?.let { localDate(it).format(LONG_DATE) } ?: return
    Text(
        stringResource(R.string.trash_purge_on, date),
        modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Título editable (RF-NOT-007, hasta 50 caracteres). Lo que se escribe manda; mientras no se toque sigue a la base de
 * datos.
 */
@Composable
private fun TitleField(note: NoteEntity, onChange: (String) -> Unit, enabled: Boolean) {
    var title by rememberSaveable(note.id) { mutableStateOf(note.title) }
    var touched by rememberSaveable(note.id) { mutableStateOf(false) }
    LaunchedEffect(note.title) { if (!touched) title = note.title }
    val style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    BasicTextField(
        value = title,
        onValueChange = {
            // Lo que se pega de más se recorta (RF-NOT-008).
            title = it.replace('\n', ' ').take(TITLE_MAX_CHARS)
            touched = true
            onChange(title)
        },
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp),
        textStyle = style,
        enabled = enabled,
        singleLine = true,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { field ->
            if (title.isEmpty() && enabled) Text(stringResource(R.string.notes_title_hint), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
            field()
        },
    )
}

/** Las citas, con más aire que el resto del texto. */
private val QUOTE_LINE_HEIGHT = 1.59.em

/** Portada, título, autor y capítulo asociados. Sin el libro se conservan los datos guardados en la nota (RF-NOT-017). */
@Composable
private fun BookHeader(card: NoteCard, coverWidth: Dp, large: Boolean = false) {
    val note = card.note
    val bookTitle = note.linkedBookTitle ?: return
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = if (large) 16.dp else 12.dp, vertical = if (large) 14.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        card.book?.let { Cover(it, Modifier.width(coverWidth).aspectRatio(COVER_RATIO)) }
        Column(Modifier.padding(start = if (card.book != null) 12.dp else 0.dp)) {
            Text(bookTitle, style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val details = if (card.book == null) {
                listOfNotNull(note.linkedBookAuthors, stringResource(if (card.notRecovered) R.string.notes_not_recovered else R.string.notes_book_unavailable))
            } else {
                listOfNotNull(note.linkedBookAuthors, note.linkedChapter)
            }
            if (details.isNotEmpty()) {
                Text(
                    details.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NoteFooter(note: NoteEntity, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val style = MaterialTheme.typography.bodySmall
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        // La página es de la ubicación original: en otro libro no significa nada.
        Text(note.page?.takeIf { note.inOriginalBook }?.let { stringResource(R.string.notes_page, it) }.orEmpty(), style = style, color = color)
        Text(noteDate(note.createdAt), style = style, color = color)
    }
}

@Composable
internal fun noteDate(time: Long): String = when {
    DateUtils.isToday(time) -> stringResource(R.string.notes_today)
    DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS) -> stringResource(R.string.notes_yesterday)
    // Sin el año si es el actual.
    else -> localDate(time).let { it.format(if (it.year == LocalDate.now().year) SHORT_DATE else SHORT_DATE_YEAR) }
}

private fun localDate(time: Long): LocalDate = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()

// En español, como los textos de la app, aunque el teléfono esté en otro idioma.
private val SPANISH = Locale.forLanguageTag("es")
private val SHORT_DATE = DateTimeFormatter.ofPattern("d MMM", SPANISH)
private val SHORT_DATE_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", SPANISH)
private val LONG_DATE = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", SPANISH)

/** Comparte la nota como texto, con el mismo formato que "Copiar como cita". */
private fun Context.shareNote(note: NoteEntity) {
    val text = listOfNotNull(
        note.quote?.let { quotation(it, note.bookAuthors, note.bookTitle) },
        note.content.takeIf(String::isNotBlank)?.let(NoteMarkdown::plainText),
    ).joinToString("\n\n")
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
}

private const val COVER_RATIO = 2f / 3f

/** Por debajo, la edición es parte de la creación y no se menciona. */
private const val EDITED_AFTER_MS = 60_000L

/** Barra con el color del resaltado del que viene la cita (docs/10, N-14). */
internal fun Modifier.highlightBar(color: Int?): Modifier =
    if (color == null) this else drawBehind {
        drawRoundRect(Color(color), size = Size(4.dp.toPx(), size.height), cornerRadius = CornerRadius(2.dp.toPx()))
    }.padding(start = 12.dp)

/** Menú del detalle: el libro, solo en las notas de Mis notas (RF-NOT-006), y "Exportar" como archivo .md (N-16); "Compartir" sigue enviando texto. */
@Composable
private fun NoteMenu(note: NoteEntity, onLink: () -> Unit, onUnlink: () -> Unit, onExport: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun then(action: () -> Unit) = {
        open = false
        action()
    }
    IconButton(onClick = { open = true }) {
        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.notes_more))
    }
    if (open) {
        OptionsSheet(stringResource(R.string.notes_options), onDismiss = { open = false }) {
            if (note.bookHash == null) {
                val linked = note.linkedBookHash != null
                Option(R.drawable.ic_book, stringResource(if (linked) R.string.notes_change_link else R.string.notes_link), onClick = then(onLink))
                if (linked) Option(R.drawable.ic_close, stringResource(R.string.notes_unlink), onClick = then(onUnlink))
            }
            Option(R.drawable.ic_export, stringResource(R.string.notes_export), onClick = then(onExport))
        }
    }
}
