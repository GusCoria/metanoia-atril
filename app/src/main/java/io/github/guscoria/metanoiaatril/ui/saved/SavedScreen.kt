package io.github.guscoria.metanoiaatril.ui.saved

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import io.github.guscoria.metanoiaatril.data.note.autoTitle
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.SearchBar
import io.github.guscoria.metanoiaatril.ui.SectionTopBar
import io.github.guscoria.metanoiaatril.ui.library.ActiveChip
import io.github.guscoria.metanoiaatril.ui.library.ChipGroup
import io.github.guscoria.metanoiaatril.ui.library.Option
import io.github.guscoria.metanoiaatril.ui.library.OptionsDivider
import io.github.guscoria.metanoiaatril.ui.notes.SectionHeader
import io.github.guscoria.metanoiaatril.ui.notes.SelectionBar
import io.github.guscoria.metanoiaatril.ui.notes.highlightBar
import io.github.guscoria.metanoiaatril.ui.notes.noteDate
import io.github.guscoria.metanoiaatril.ui.reader.BookmarkSheet
import io.github.guscoria.metanoiaatril.ui.reader.ColorDot
import io.github.guscoria.metanoiaatril.ui.reader.HighlightColors
import io.github.guscoria.metanoiaatril.ui.reader.NoteTitleDialog
import io.github.guscoria.metanoiaatril.ui.reader.OwnColorSheet
import io.github.guscoria.metanoiaatril.ui.reader.OwnColorsViewModel
import io.github.guscoria.metanoiaatril.ui.reader.ReaderSnackbar
import io.github.guscoria.metanoiaatril.ui.reader.highlightColorName
import io.github.guscoria.metanoiaatril.ui.theme.shrinkToFit

/** «Mis marcadores»: las cintas y los resaltados de todos los libros (docs/14, etapa 3). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedScreen(viewModel: SavedViewModel, onOpen: (bookId: Long, placeId: String) -> Unit, onOpenNote: (String) -> Unit) {
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val shown by viewModel.list.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(filters.query.isNotEmpty()) }
    val closeSearch = {
        searching = false
        viewModel.setFilters { it.copy(query = "") }
    }
    BackHandler(enabled = searching, onBack = closeSearch)
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    // Después del de la búsqueda: "atrás" termina antes la selección.
    BackHandler(enabled = selection.isNotEmpty(), onBack = viewModel::clearSelection)
    var filterSheet by rememberSaveable { mutableStateOf(false) }
    var optionsOf by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    NoteNotice(viewModel, snackbar, onOpenNote)

    val list = shown
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) { ReaderSnackbar(it, bird = R.drawable.ave_halcon.takeIf { _ -> it.visuals.actionLabel != null }) } },
        topBar = {
            if (selection.isNotEmpty()) {
                val title = if (filters.kind == SavedKind.BOOKMARKS) R.plurals.bookmarks_selected else R.plurals.highlights_selected
                SelectionBar(selection.size, onClose = viewModel::clearSelection, title = title) {
                    IconButton(onClick = viewModel::deleteSelected) {
                        Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.saved_delete))
                    }
                }
            } else if (searching) {
                SearchBar(
                    filters.query,
                    stringResource(R.string.saved_search_hint),
                    onChange = { query -> viewModel.setFilters { it.copy(query = query) } },
                    onClose = closeSearch,
                )
            } else {
                SectionTopBar(stringResource(R.string.saved_title)) {
                    if (list?.empty == false) {
                        IconButton(onClick = { searching = true }) {
                            Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.notes_search))
                        }
                        IconButton(onClick = { filterSheet = true }) {
                            Icon(painterResource(R.drawable.ic_filter), contentDescription = stringResource(R.string.saved_view_and_filter))
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                list == null -> Unit
                list.cards.isEmpty() -> {
                    ListHeader(viewModel, filters, list)
                    NoCards(filters, list.empty, viewModel::clearFilters)
                }
                // Al cambiar de tipo o de vista se empieza desde arriba.
                else -> {
                    val scroll = rememberSaveable(filters.kind, filters.byBook, saver = LazyListState.Saver) { LazyListState() }
                    SavedCards(
                        list.cards,
                        filters.byBook,
                        selection,
                        scroll,
                        header = { ListHeader(viewModel, filters, list) },
                        onToggle = viewModel::toggleSelection,
                        onOpen = { onOpen(it.book.id, it.id) },
                        onOptions = { optionsOf = it },
                    )
                }
            }
        }
    }

    if (filterSheet && list != null) {
        FilterSheet(filters, list, viewModel::setFilters, viewModel::clearFilters, onDismiss = { filterSheet = false })
    }
    // En todos, y no solo en los que se ven: al cambiar el color, el filtro puede dejarlo fuera de la lista.
    val all by viewModel.all.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    all?.firstOrNull { it.id == optionsOf }?.let { card ->
        val close = { optionsOf = null }
        CardSheet(
            card,
            viewModel,
            onOpen = {
                close()
                onOpen(card.book.id, card.id)
            },
            onEdit = {
                close()
                editing = card.id
            },
            onOpenNote = {
                close()
                onOpenNote(it)
            },
            onDismiss = close,
        )
    }
    all?.firstOrNull { it.id == editing }?.let { card ->
        if (card is SavedCard.Page) {
            BookmarkSheet(
                card.bookmark,
                onSave = { title, description ->
                    viewModel.edit(card.id, title, description)
                    editing = null
                },
                onDismiss = { editing = null },
            )
        }
    }
    val pendingNote by viewModel.pendingNote.collectAsStateWithLifecycle()
    pendingNote?.let { NoteTitleDialog(autoTitle(it.highlight.text), onSave = viewModel::saveNote, onDismiss = viewModel::cancelNote) }
}

/** «Guardada en Mis notas», con «Ver», como en el lector. */
@Composable
private fun NoteNotice(viewModel: SavedViewModel, snackbar: SnackbarHostState, onOpenNote: (String) -> Unit) {
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val saved = stringResource(R.string.notes_saved)
    val tooLong = stringResource(R.string.selection_too_long)
    val view = stringResource(R.string.notes_view)
    LaunchedEffect(notice) {
        val noteId = (notice ?: return@LaunchedEffect).noteId
        val result = if (noteId != null) snackbar.showSnackbar(saved, view, duration = SnackbarDuration.Short) else snackbar.showSnackbar(tooLong, duration = SnackbarDuration.Long)
        viewModel.dismissNotice()
        if (noteId != null && result == SnackbarResult.ActionPerformed) onOpenNote(noteId)
    }
}

/** El selector, los colores y los filtros puestos. Va dentro de la lista: en horizontal ocuparía media pantalla. */
@Composable
private fun ListHeader(viewModel: SavedViewModel, filters: SavedFilters, list: SavedList) {
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
            SavedKind.entries.forEachIndexed { index, kind ->
                SegmentedButton(
                    selected = kind == filters.kind,
                    onClick = { viewModel.setFilters { it.copy(kind = kind) } },
                    shape = SegmentedButtonDefaults.itemShape(index, SavedKind.entries.size),
                    icon = {},
                ) {
                    Text(
                        stringResource(if (kind == SavedKind.BOOKMARKS) R.string.bookmarks_title else R.string.highlights_title),
                        maxLines = 1,
                        autoSize = LocalTextStyle.current.shrinkToFit(),
                    )
                }
            }
        }
        if (list.colors.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                list.colors.forEach { color ->
                    val label = stringResource(R.string.saved_only_color, highlightColorName(color))
                    val chosen = color == filters.color
                    ColorDot(
                        color,
                        ringed = chosen,
                        Modifier
                            .toggleable(chosen, role = Role.Checkbox) { on -> viewModel.setFilters { it.copy(color = color.takeIf { on }) } }
                            .semantics { contentDescription = label },
                    )
                }
            }
        }
        if (filters.books.isNotEmpty() || filters.since != null) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filters.books.forEach { hash ->
                    // Si el libro se fue de la biblioteca, no tiene nombre que enseñar: queda «Quitar filtros».
                    list.books.firstOrNull { it.book.contentHash == hash }?.let { ActiveChip(it.book.title) { viewModel.setFilters { f -> f.copy(books = f.books - hash) } } }
                }
                filters.since?.let { since -> ActiveChip(stringResource(since.label)) { viewModel.setFilters { it.copy(since = null) } } }
            }
        }
    }
}

/** Sin nada marcado todavía, o nada que pase la búsqueda y los filtros. */
@Composable
private fun NoCards(filters: SavedFilters, none: Boolean, onClear: () -> Unit) {
    val bookmarks = filters.kind == SavedKind.BOOKMARKS
    if (none) {
        BirdMessage(
            R.drawable.ave_golondrina,
            180.dp,
            stringResource(if (bookmarks) R.string.saved_no_bookmarks else R.string.saved_no_highlights),
            stringResource(if (bookmarks) R.string.saved_no_bookmarks_hint else R.string.saved_no_highlights_hint),
        )
    } else {
        BirdMessage(
            R.drawable.ave_carpintero,
            200.dp,
            when {
                filters.query.isNotBlank() -> stringResource(R.string.library_search_empty, filters.query.trim())
                else -> stringResource(if (bookmarks) R.string.saved_no_bookmark_matches else R.string.saved_no_highlight_matches)
            },
            body = null,
        ) {
            if (filters.any) TextButton(onClick = onClear) { Text(stringResource(R.string.library_filter_clear_all)) }
        }
    }
}

@Composable
private fun SavedCards(
    cards: List<SavedCard>,
    byBook: Boolean,
    selection: Set<String>,
    scroll: LazyListState,
    header: @Composable () -> Unit,
    onToggle: (String) -> Unit,
    onOpen: (SavedCard) -> Unit,
    onOptions: (String) -> Unit,
) {
    val selecting = selection.isNotEmpty()

    @Composable
    fun Card(card: SavedCard) {
        CardRow(card, (card.id in selection).takeIf { selecting }, showBook = !byBook, { onToggle(card.id) }, { onOpen(card) }, { onOptions(card.id) })
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
    val books = remember(cards, byBook) { if (byBook) cards.byBook() else emptyList() }
    LazyColumn(Modifier.fillMaxSize(), scroll, contentPadding = PaddingValues(bottom = 16.dp)) {
        if (!selecting) item(key = "header") { header() }
        if (!byBook) items(cards, key = { it.id }) { Card(it) }
        books.forEach { section ->
            item(key = "book:${section.book.id}") { SectionHeader(section.book.title, section.book) }
            section.chapters.forEach { chapter ->
                chapter.chapter?.let {
                    item {
                        Text(
                            it,
                            Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).semantics { heading() },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                items(chapter.cards, key = { it.id }) { Card(it) }
            }
        }
    }
}

/** [selected]: null si no se están eligiendo varios. */
@Composable
private fun CardRow(card: SavedCard, selected: Boolean?, showBook: Boolean, onToggle: () -> Unit, onOpen: () -> Unit, onOptions: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val touch = if (selected != null) {
        Modifier.background(if (selected) colors.secondaryContainer else Color.Transparent).toggleable(selected, role = Role.Checkbox) { onToggle() }
    } else {
        Modifier.combinedClickable(
            onClickLabel = stringResource(R.string.notes_go_to_page),
            onLongClickLabel = stringResource(R.string.notes_select),
            onLongClick = onToggle,
            onClick = onOpen,
        )
    }
    Row(
        Modifier.fillMaxWidth().then(touch).padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (card is SavedCard.Page) Icon(painterResource(R.drawable.ic_bookmark), contentDescription = null, tint = colors.primary)
        Column(Modifier.weight(1f)) {
            when (card) {
                is SavedCard.Page -> {
                    Text(card.bookmark.shownTitle(), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (card.bookmark.description.isNotEmpty()) {
                        Text(
                            card.bookmark.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                is SavedCard.Passage -> {
                    // Con la sangría que tenga el archivo entre párrafos se vería un hueco.
                    val text = card.highlight.text.replace(WHITESPACE, " ")
                    val description = stringResource(R.string.highlight_of, highlightColorName(card.highlight.color)) + ". " + text
                    Text(
                        buildAnnotatedString {
                            val background = Color(card.highlight.color)
                            withStyle(SpanStyle(color = if (background.luminance() < DARK_LUMINANCE) Color.White else HIGHLIGHTED_TEXT, background = background)) {
                                append(text)
                            }
                        },
                        Modifier.semantics { contentDescription = description },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val place = if (showBook) {
                listOf(card.book.title, card.chapter)
            } else {
                listOf(card.page?.let { stringResource(R.string.reader_book_page_unknown_total, it) })
            }
            Text(
                (place + noteDate(card.createdAt)).filterNotNull().joinToString(" · "),
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected != null) {
            Checkbox(checked = selected, onCheckedChange = null, Modifier.padding(12.dp))
        } else {
            IconButton(onClick = onOptions) { Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.notes_more)) }
        }
    }
}

/** Sin título, el principio de la página (docs/14, MA-8). */
@Composable
private fun BookmarkEntity.shownTitle(): String = title.ifEmpty { pageText }.ifEmpty { stringResource(R.string.bookmark_no_text) }

/** Los tres puntos: lo guardado, entero, y qué hacer con ello. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardSheet(
    card: SavedCard,
    viewModel: SavedViewModel,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onOpenNote: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val ownColors = hiltViewModel<OwnColorsViewModel>()
    var addingColor by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val bookmark = (card as? SavedCard.Page)?.bookmark
                // Sin título, el texto de debajo ya es el principio de la página.
                bookmark?.title?.ifEmpty { null }?.let { Text(it, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall) }
                val page = card.page?.let { stringResource(R.string.reader_book_page_unknown_total, it) }
                Text(
                    listOfNotNull(card.book.title, card.chapter, page).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                bookmark?.description?.ifEmpty { null }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                val text = when (card) {
                    is SavedCard.Page -> card.bookmark.pageText.ifEmpty { stringResource(R.string.bookmark_no_text) }
                    is SavedCard.Passage -> card.highlight.text.trim().replace(LINE_BREAK, "\n")
                }
                val bar = (card as? SavedCard.Passage)?.highlight?.color ?: colors.outlineVariant.toArgb()
                Text(text, Modifier.highlightBar(bar), style = MaterialTheme.typography.titleMedium)
                if (card is SavedCard.Passage) {
                    HighlightColors(card.highlight.color, R.string.highlight_change_to, ownColors, onAdd = { addingColor = true }) { viewModel.setColor(card.id, it) }
                }
            }
            OptionsDivider()
            Option(R.drawable.ic_book_open, stringResource(R.string.notes_go_to_page), onClick = onOpen)
            when (card) {
                is SavedCard.Page -> Option(R.drawable.ic_note, stringResource(R.string.saved_edit_bookmark), onClick = onEdit)
                is SavedCard.Passage -> {
                    val noteId by remember(card.id) { viewModel.noteFor(card.id) }.collectAsStateWithLifecycle(null)
                    Option(R.drawable.ic_note, stringResource(if (noteId != null) R.string.highlight_view_note else R.string.selection_create_note)) {
                        noteId?.let(onOpenNote) ?: run {
                            onDismiss()
                            viewModel.createNote(card)
                        }
                    }
                }
            }
            Option(R.drawable.ic_delete, stringResource(if (card is SavedCard.Page) R.string.bookmark_delete else R.string.highlight_delete)) {
                onDismiss()
                viewModel.delete(listOf(card))
            }
        }
    }
    // Después de la otra: al girar se abren las dos a la vez, y la última queda encima.
    if (addingColor) OwnColorSheet(ownColors, onDismiss = { addingColor = false })
}

/** «Ver y filtrar» (docs/14, MA-12). Cada cambio se aplica al momento. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(
    filters: SavedFilters,
    list: SavedList,
    onChange: ((SavedFilters) -> SavedFilters) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Text(
                stringResource(R.string.saved_view_and_filter),
                Modifier.padding(horizontal = 24.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            Option(R.drawable.ic_timer, stringResource(R.string.notes_view_recent), selected = !filters.byBook) { onChange { it.copy(byBook = false) } }
            Option(R.drawable.ic_book, stringResource(R.string.notes_view_by_book), selected = filters.byBook) { onChange { it.copy(byBook = true) } }
            OptionsDivider()
            Column(Modifier.padding(horizontal = 24.dp)) {
                ChipGroup(R.string.saved_date) {
                    (listOf(null) + SavedSince.entries).forEach { since ->
                        FilterChip(
                            selected = filters.since == since,
                            onClick = { onChange { it.copy(since = since) } },
                            label = { Text(stringResource(since?.label ?: R.string.saved_any_date)) },
                        )
                    }
                }
                ChipGroup(R.string.saved_book) {
                    list.books.forEach { (book, count) ->
                        val hash = book.contentHash
                        FilterChip(
                            selected = hash in filters.books,
                            onClick = { onChange { it.copy(books = if (hash in it.books) it.books - hash else it.books + hash) } },
                            label = { Text(stringResource(R.string.library_filter_option, book.title, count)) },
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClear, Modifier.weight(1f, fill = false), enabled = filters.any) { Text(stringResource(R.string.library_filter_clear_all)) }
            Button(onClick = onDismiss) { Text(stringResource(R.string.saved_show, list.cards.size), maxLines = 1) }
        }
    }
}

private val SavedSince.label
    get() = when (this) {
        SavedSince.WEEK -> R.string.saved_last_week
        SavedSince.MONTH -> R.string.saved_last_month
        SavedSince.YEAR -> R.string.saved_last_year
    }

/** Sobre el color de un resaltado: los de la paleta son claros en todos los temas. */
private val HIGHLIGHTED_TEXT = Color(0xFF1D1D1D)

/** Por debajo, el blanco se lee mejor que [HIGHLIGHTED_TEXT]; solo pasa con colores propios. */
private const val DARK_LUMINANCE = 0.2f
private val WHITESPACE = Regex("\\s+")
private val LINE_BREAK = Regex("\\s*\\n\\s*")
