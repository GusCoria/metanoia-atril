package io.github.guscoria.metanoiaatril.ui.notes

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.HorizontalDivider
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.RadioButton
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.foundation.layout.size
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.note.NoteMarkdown
import io.github.guscoria.metanoiaatril.data.note.TITLE_MAX_CHARS
import io.github.guscoria.metanoiaatril.data.note.autoTitle
import io.github.guscoria.metanoiaatril.data.note.purgeAt
import io.github.guscoria.metanoiaatril.data.note.quotation
import io.github.guscoria.metanoiaatril.ui.library.Cover
import io.github.guscoria.metanoiaatril.ui.theme.Newsreader
import io.github.guscoria.metanoiaatril.ui.theme.birdTint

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
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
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
                SearchBar(query, viewModel::onQueryChange, onClose = closeSearch)
            } else TopAppBar(
                title = { Text(stringResource(R.string.notes_title)) },
                actions = {
                    IconButton(onClick = { searching = true }) {
                        Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.notes_search))
                    }
                    IconButton(onClick = { showTags = true }) {
                        Icon(painterResource(R.drawable.ic_label), contentDescription = stringResource(R.string.tags_title))
                    }
                    IconButton(onClick = onOpenTrash) {
                        Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.trash_title))
                    }
                    ViewMenu(
                        byBook,
                        viewModel::showByBook,
                        onExport = { export(visible) }.takeIf { visible.isNotEmpty() },
                    )
                },
            )
        },
        floatingActionButton = {
            if (selection.isEmpty()) ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.notes_new)) },
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                onClick = { viewModel.createNote(onNewNote) },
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
                    modifier = Modifier.padding(horizontal = 12.dp),
                    trailingIcon = {
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.tags_filter_clear),
                            Modifier.size(InputChipDefaults.IconSize),
                        )
                    },
                )
            }
            NoteGrid(cards, filtered = filterName != null || query.isNotBlank(), byBook, selection, viewModel::toggleSelection, onOpenNote)
        }
    }
}

/** Campo de búsqueda en lugar de la barra superior; la flecha lo cierra y quita la búsqueda. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_close))
            }
        },
        title = {
            val style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                textStyle = style,
                singleLine = true,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                // La lista ya se filtra al escribir: la tecla solo deja ver los resultados.
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                decorationBox = { field ->
                    if (query.isEmpty()) Text(stringResource(R.string.notes_search_hint), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    field()
                },
            )
        },
        actions = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.notes_search_clear))
                }
            }
        },
    )
}

/** "Recientes" o "Por libro" (N-9) y exportar lo que se ve (N-16). */
@Composable
private fun ViewMenu(byBook: Boolean, onChange: (Boolean) -> Unit, onExport: (() -> Unit)?) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.notes_view_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(false to R.string.notes_view_recent, true to R.string.notes_view_by_book).forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    leadingIcon = { RadioButton(selected = byBook == value, onClick = null) },
                    onClick = {
                        onChange(value)
                        open = false
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.notes_export_visible)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_export), contentDescription = null) },
                enabled = onExport != null,
                onClick = {
                    open = false
                    onExport?.invoke()
                },
            )
        }
    }
}

@Composable
private fun NoteGrid(
    cards: List<NoteCard>?,
    filtered: Boolean,
    byBook: Boolean,
    selection: Set<String>,
    onToggle: (String) -> Unit,
    onOpenNote: (String) -> Unit,
) {
    // Mientras hay selección, tocar una ficha la marca o desmarca en lugar de abrirla.
    val open = { id: String -> if (selection.isEmpty()) onOpenNote(id) else onToggle(id) }
    when (val current = cards) {
        null -> Unit
        emptyList<NoteCard>() -> if (filtered) {
            Text(
                stringResource(R.string.notes_no_match),
                Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            EmptyNotes(Modifier)
        }
        // Al cambiar de vista se empieza desde arriba.
        else -> key(byBook) { LazyVerticalStaggeredGrid(
            // Una columna en el teléfono; más en tableta u horizontal.
            columns = StaggeredGridCells.Adaptive(minSize = 340.dp),
            modifier = Modifier.fillMaxSize(),
            // Abajo, sitio para que el botón "Nueva nota" no tape la última ficha.
            contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 88.dp),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!byBook) {
                items(current, key = { it.note.id }) { card ->
                    NoteCardView(card, onClick = { open(card.note.id) }, selected = card.note.id in selection, onLongClick = { onToggle(card.note.id) })
                }
            } else {
                groupByBook(current).forEach { section ->
                    item(key = "section:" + ((section as? NoteSection.Book)?.book?.id ?: section::class.simpleName), span = StaggeredGridItemSpan.FullLine) {
                        SectionHeader(section)
                    }
                    section.chapters.forEach { chapter ->
                        chapter.chapter?.let {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        items(chapter.cards, key = { it.note.id }) { card ->
                            // En su libro sobra la cabecera; los no disponibles la conservan con sus datos.
                            NoteCardView(
                                card,
                                onClick = { open(card.note.id) },
                                showBook = section !is NoteSection.Book,
                                selected = card.note.id in selection,
                                onLongClick = { onToggle(card.note.id) },
                            )
                        }
                    }
                }
            }
        } }
    }
}

/** Cabecera de un grupo de la vista por libro. */
@Composable
private fun SectionHeader(section: NoteSection) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        val book = (section as? NoteSection.Book)?.book
        book?.let { Cover(it, Modifier.width(36.dp).aspectRatio(COVER_RATIO)) }
        Column(Modifier.padding(start = if (book != null) 12.dp else 0.dp)) {
            Text(
                when (section) {
                    is NoteSection.Book -> section.book.title
                    is NoteSection.Unavailable -> stringResource(R.string.notes_group_unavailable)
                    is NoteSection.NoBook -> stringResource(R.string.notes_group_no_book)
                },
                style = MaterialTheme.typography.titleMedium,
            )
            book?.authors?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Ficha de una nota en las listas. [extra] va al final (en la papelera, la fecha de borrado). */
@Composable
internal fun NoteCardView(
    card: NoteCard,
    onClick: () -> Unit,
    showBook: Boolean = true,
    /** Elegida en la selección múltiple (RF-NOT-020). */
    selected: Boolean = false,
    /** Mantener pulsada: empieza o cambia la selección. */
    onLongClick: (() -> Unit)? = null,
    extra: @Composable () -> Unit = {},
) {
    val shape = CardDefaults.outlinedShape
    OutlinedCard(
        modifier = Modifier
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = stringResource(R.string.notes_select))
            .semantics { this.selected = selected },
        shape = shape,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else CardDefaults.outlinedCardBorder(),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surface,
        ),
    ) {
        if (showBook) BookHeader(card, coverWidth = 28.dp)
        card.note.quote?.let {
            Text(
                "«${it.trim()}»",
                Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp).highlightBar(card.note.highlightColor),
                fontFamily = Newsreader,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // El título automático repite las primeras palabras de la cita o del texto (docs/10, N-5): solo se
        // muestra si se cambió.
        card.note.title.takeIf { it.isNotBlank() && it != autoTitle(card.note.quote ?: NoteMarkdown.plainText(card.note.content)) }?.let {
            Text(
                it,
                Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        card.note.content.takeIf(String::isNotBlank)?.let { MyText(NoteMarkdown.plainText(it), Modifier.padding(horizontal = 12.dp)) }
        TagChips(card.tags.map { it.name }, Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp))
        NoteFooter(card.note, Modifier.padding(12.dp))
        extra()
    }
}

@Composable
private fun EmptyNotes(modifier: Modifier) {
    Column(
        // Con desplazamiento: en horizontal o con letra grande no cabe entero.
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(R.drawable.ave_halcon),
            contentDescription = null,
            modifier = Modifier.width(120.dp),
            colorFilter = ColorFilter.colorMatrix(MaterialTheme.colorScheme.birdTint()),
        )
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.notes_empty_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.notes_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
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
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.flush() }
    Scaffold(
        bottomBar = { if (!inTrash) FormatBar(editor, Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (inTrash) {
                        TextButton(onClick = { viewModel.restore(onBack) }) { Text(stringResource(R.string.trash_restore)) }
                        TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.trash_delete_forever)) }
                    } else card?.let { current ->
                        IconButton(onClick = { context.shareNote(current.note) }) {
                            Icon(painterResource(R.drawable.ic_share), contentDescription = stringResource(R.string.notes_share))
                        }
                        IconButton(onClick = { viewModel.delete(onBack) }) {
                            Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.notes_delete))
                        }
                        ExportMenu(onExport = { scope.launch { viewModel.exported()?.let { context.shareMarkdown(listOf(it)) } } })
                    }
                },
            )
        },
    ) { padding ->
        val current = card ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            BookHeader(current, coverWidth = 44.dp)
            if (inTrash) {
                current.note.purgeAt()?.let {
                    Text(
                        stringResource(R.string.trash_purge_on, noteDate(it)),
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            TitleField(current.note, viewModel::onTitleChange, enabled = !inTrash)
            current.note.quote?.let {
                Text(
                    "«${it.trim()}»",
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp).highlightBar(current.note.highlightColor),
                    fontFamily = Newsreader,
                    fontSize = 21.sp,
                    lineHeight = 33.sp,
                )
            }
            // Asociada a otro libro o a ninguno: la ubicación original queda como referencia (RF-NOT-006).
            if (current.note.bookTitle != null && !current.note.inOriginalBook) {
                Text(
                    stringResource(R.string.notes_origin, listOfNotNull(current.note.bookTitle, current.note.chapter).joinToString(" · ")),
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                stringResource(R.string.notes_my_text),
                Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            // Se crea una vez con el texto guardado: lo que llega después de la base de datos es lo mismo que se escribió.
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
            TagChips(current.tags.map { it.name }, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
            NoteFooter(current.note, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
            if (current.note.modifiedAt - current.note.createdAt > EDITED_AFTER_MS) {
                Text(
                    stringResource(R.string.notes_edited, noteDate(current.note.modifiedAt)),
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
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
                if (current.note.linkedBookHash == null) {
                    TextButton(onClick = { linking = true }) { Text(stringResource(R.string.notes_link)) }
                } else {
                    TextButton(onClick = { linking = true }) { Text(stringResource(R.string.notes_change_link)) }
                    TextButton(onClick = viewModel::unlink) { Text(stringResource(R.string.notes_unlink)) }
                }
            }
        }
    }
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

/** "Mi texto" en la ficha: lo del usuario, separado de las palabras del autor. */
@Composable
private fun MyText(text: String, modifier: Modifier) {
    Column(modifier.padding(top = 10.dp)) {
        Text(stringResource(R.string.notes_my_text), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}

/** Portada, título, autor y capítulo asociados. Sin el libro se conservan los datos guardados en la nota (RF-NOT-017). */
@Composable
private fun BookHeader(card: NoteCard, coverWidth: Dp) {
    val note = card.note
    val bookTitle = note.linkedBookTitle ?: return
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        card.book?.let { Cover(it, Modifier.width(coverWidth).aspectRatio(COVER_RATIO)) }
        Column(Modifier.padding(start = if (card.book != null) 12.dp else 0.dp)) {
            Text(bookTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val details = if (card.book == null) {
                listOfNotNull(note.linkedBookAuthors, stringResource(R.string.notes_book_unavailable))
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
    else -> DateUtils.formatDateTime(LocalContext.current, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
}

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
private fun Modifier.highlightBar(color: Int?): Modifier =
    if (color == null) this else drawBehind {
        drawRoundRect(Color(color), size = Size(4.dp.toPx(), size.height), cornerRadius = CornerRadius(2.dp.toPx()))
    }.padding(start = 12.dp)

/** Menú del detalle: "Exportar" la nota como archivo .md (N-16); "Compartir" sigue enviando texto. */
@Composable
private fun ExportMenu(onExport: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.notes_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.notes_export)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_export), contentDescription = null) },
                onClick = {
                    open = false
                    onExport()
                },
            )
        }
    }
}
