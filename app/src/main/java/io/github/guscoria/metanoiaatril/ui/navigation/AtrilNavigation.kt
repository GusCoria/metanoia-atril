package io.github.guscoria.metanoiaatril.ui.navigation

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.FolderState
import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import io.github.guscoria.metanoiaatril.ui.AtrilSnackbarHost
import io.github.guscoria.metanoiaatril.ui.folder.FolderPrompt
import io.github.guscoria.metanoiaatril.ui.folder.FolderViewModel
import io.github.guscoria.metanoiaatril.ui.hideKeyboard
import io.github.guscoria.metanoiaatril.ui.library.CollectionBooksScreen
import io.github.guscoria.metanoiaatril.ui.library.CollectionsScreen
import io.github.guscoria.metanoiaatril.ui.library.CollectionsViewModel
import io.github.guscoria.metanoiaatril.ui.library.LibraryScreen
import io.github.guscoria.metanoiaatril.ui.library.LibraryViewModel
import io.github.guscoria.metanoiaatril.ui.notes.NoteScreen
import io.github.guscoria.metanoiaatril.ui.notes.NoteViewModel
import io.github.guscoria.metanoiaatril.ui.notes.NotesScreen
import io.github.guscoria.metanoiaatril.ui.notes.NotesViewModel
import io.github.guscoria.metanoiaatril.ui.notes.TrashScreen
import io.github.guscoria.metanoiaatril.ui.notes.TrashViewModel
import io.github.guscoria.metanoiaatril.ui.reader.ReaderScreen
import io.github.guscoria.metanoiaatril.ui.reader.ReaderViewModel
import io.github.guscoria.metanoiaatril.ui.saved.SavedCard
import io.github.guscoria.metanoiaatril.ui.saved.SavedScreen
import io.github.guscoria.metanoiaatril.ui.saved.SavedViewModel
import io.github.guscoria.metanoiaatril.ui.settings.AppFontScreen
import io.github.guscoria.metanoiaatril.ui.settings.AppSettingsScreen
import io.github.guscoria.metanoiaatril.ui.settings.AppearanceScreen
import io.github.guscoria.metanoiaatril.ui.settings.BackupReportScreen
import io.github.guscoria.metanoiaatril.ui.settings.BackupReportViewModel
import io.github.guscoria.metanoiaatril.ui.settings.BackupScreen
import io.github.guscoria.metanoiaatril.ui.settings.BackupViewModel
import io.github.guscoria.metanoiaatril.ui.settings.ContactScreen
import io.github.guscoria.metanoiaatril.ui.settings.DictionariesScreen
import io.github.guscoria.metanoiaatril.ui.settings.DictionariesViewModel
import io.github.guscoria.metanoiaatril.ui.settings.FontSettingsScreen
import io.github.guscoria.metanoiaatril.ui.settings.FontsViewModel
import io.github.guscoria.metanoiaatril.ui.settings.ReadingSettingsScreen
import io.github.guscoria.metanoiaatril.ui.settings.RestoreScreen
import io.github.guscoria.metanoiaatril.ui.settings.RestoreViewModel
import io.github.guscoria.metanoiaatril.ui.settings.SettingsScreen
import io.github.guscoria.metanoiaatril.ui.settings.SettingsViewModel
import io.github.guscoria.metanoiaatril.ui.settings.VoiceSettingsScreen
import io.github.guscoria.metanoiaatril.ui.stats.FinishedBooksScreen
import io.github.guscoria.metanoiaatril.ui.stats.GoalsScreen
import io.github.guscoria.metanoiaatril.ui.stats.PaceScreen
import io.github.guscoria.metanoiaatril.ui.stats.PastGoalsScreen
import io.github.guscoria.metanoiaatril.ui.stats.StatsScreen
import io.github.guscoria.metanoiaatril.ui.stats.StatsViewModel
import io.github.guscoria.metanoiaatril.ui.theme.fitting
import io.github.guscoria.metanoiaatril.ui.theme.textScale
import io.github.guscoria.metanoiaatril.ui.theme.widthOf
import java.time.LocalDate

/** Pantallas de la app. */
sealed interface Route {
    data object Library : Route

    data object Notes : Route

    /** «Mis marcadores» (docs/14, etapa 3). */
    data object Saved : Route

    data object Settings : Route

    data object Appearance : Route

    /** Ajustes > Voz. */
    data object VoiceSettings : Route

    /** Ajustes > Letra. */
    data object FontSettings : Route

    /** Ajustes > Letra > Letra de la app (docs/08, M-25). */
    data object AppFont : Route

    /** Ajustes > Diccionarios (docs/13). */
    data object Dictionaries : Route

    /** Ajustes > Lectura. */
    data object ReadingSettings : Route

    /** Ajustes > App. */
    data object AppSettings : Route

    /** Ajustes > Contacto y donaciones. */
    data object Contact : Route

    /** Ajustes > Copias de seguridad (docs/12). */
    data object Backups : Route

    /** Ajustes > Copias de seguridad > Restaurar una copia (docs/12, etapa 3). */
    data object Restore : Route

    /** Ajustes > Copias de seguridad > Informe de actividad. */
    data object BackupReport : Route

    data object Trash : Route

    /** Desde la Biblioteca, en este mes, o desde Metas pasadas, en [period] (docs/15). */
    data class Stats(val period: StatsPeriod? = null) : Route

    /** Los libros terminados en ese mes o año. */
    data class FinishedBooks(val period: StatsPeriod) : Route

    /** El ritmo de lectura hasta ese mes o en ese año. */
    data class Pace(val period: StatsPeriod) : Route

    /** Las metas de los próximos meses. */
    data object Goals : Route

    data object PastGoals : Route

    data object Collections : Route

    /** Los libros de una colección, abierta desde la pestaña Colecciones. */
    data class CollectionBooks(val id: String) : Route

    /** Abre el libro en la cita de [noteId], o en el marcador o resaltado [placeId], en lugar de en la última posición. */
    data class Reader(val bookId: Long, val noteId: String? = null, val placeId: String? = null) : Route

    /** [isNew]: recién creada; se abre con el teclado. */
    data class Note(val id: String, val isNew: Boolean = false) : Route
}

/** Pestañas de la barra inferior (docs/10; Colecciones, docs/11; Marcadores, docs/14). */
private enum class Tab(val route: Route, @param:DrawableRes val icon: Int, @param:StringRes val label: Int) {
    LIBRARY(Route.Library, R.drawable.ic_book, R.string.library_title),
    COLLECTIONS(Route.Collections, R.drawable.ic_collections, R.string.collections_title),
    NOTES(Route.Notes, R.drawable.ic_note, R.string.notes_tab),
    SAVED(Route.Saved, R.drawable.ic_bookmark, R.string.bookmarks_title),
    SETTINGS(Route.Settings, R.drawable.ic_settings, R.string.settings_title),
}

/** Los nombres van del mismo tamaño. Con [selectedNameOnly] sale solo el de la elegida, en un hueco más ancho (docs/08, M-42). */
@Composable
private fun TabBar(selected: Tab, selectedNameOnly: Boolean, width: Dp, onSelect: (Tab) -> Unit) {
    val sides = NavigationBarDefaults.windowInsets.asPaddingValues()
    val direction = LocalLayoutDirection.current
    // Material separa las pestañas 8 dp.
    val room = width - sides.calculateLeftPadding(direction) - sides.calculateRightPadding(direction) - 8.dp * (Tab.entries.size - 1)
    val names = Tab.entries.map { stringResource(it.label) }
    val even = room / Tab.entries.size
    val asked = MaterialTheme.typography.labelMedium
    val wide = if (selectedNameOnly) (asked.widthOf(names) + LABEL_MARGIN).coerceAtMost(room - ICON_SLOT * (Tab.entries.size - 1)).coerceAtLeast(even) else even
    val style = asked.fitting(names, wide - LABEL_MARGIN)
    NavigationBar {
        Tab.entries.forEachIndexed { index, tab ->
            val name = names[index]
            val named = tab == selected || !selectedNameOnly
            val slot = Modifier.weight(if (tab == selected) wide / ((room - wide) / (Tab.entries.size - 1)) else 1f)
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                // Vacío, y no sin él: así los cinco iconos siguen a la misma altura.
                label = { Text(if (named) name else "", style = style, maxLines = 1) },
                // En la pestaña y no en el texto vacío, que TalkBack no ve.
                modifier = if (named) slot else slot.semantics { contentDescription = name },
                colors = NavigationBarItemDefaults.colors(selectedTextColor = MaterialTheme.colorScheme.onSurface),
            )
        }
    }
}

/** Como [TabBar], a un lado. Se desliza si no cabe a lo alto: con letra grande, «Ajustes» quedaba fuera. */
@Composable
private fun TabRail(selected: Tab, selectedNameOnly: Boolean, width: Dp, onSelect: (Tab) -> Unit) {
    val names = Tab.entries.map { stringResource(it.label) }
    val style = MaterialTheme.typography.labelMedium.fitting(names, width / 5)
    // Todas tan anchas como la mayor: si no, la pantalla se movería al cambiar de pestaña.
    val item = Modifier.widthIn(min = style.widthOf(names) + LABEL_MARGIN)
    NavigationRail {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Tab.entries.forEachIndexed { index, tab ->
                val named = tab == selected || !selectedNameOnly
                NavigationRailItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    icon = { Icon(painterResource(tab.icon), contentDescription = if (named) null else names[index]) },
                    label = if (named) ({ Text(names[index], style = style, maxLines = 1) }) else null,
                    modifier = item,
                    colors = NavigationRailItemDefaults.colors(selectedTextColor = MaterialTheme.colorScheme.onSurface),
                )
            }
        }
    }
}

/** Para que un nombre no toque el de al lado ni el borde. */
private val LABEL_MARGIN = 8.dp

/** Lo mínimo para una pestaña sin nombre. */
private val ICON_SLOT = 40.dp

internal fun Route.key(): String = when (this) {
    Route.Library -> "library"
    Route.Notes -> "notes"
    Route.Saved -> "saved"
    Route.Settings -> "settings"
    Route.Appearance -> "appearance"
    Route.VoiceSettings -> "voice"
    Route.FontSettings -> "fonts"
    Route.AppFont -> "app-font"
    Route.Dictionaries -> "dictionaries"
    Route.ReadingSettings -> "reading"
    Route.AppSettings -> "app"
    Route.Contact -> "contact"
    Route.Backups -> "backups"
    Route.Restore -> "restore"
    Route.BackupReport -> "backup-report"
    Route.Trash -> "trash"
    is Route.Stats -> if (period == null) "stats" else "stats:${period.key()}"
    is Route.FinishedBooks -> "finished:${period.key()}"
    is Route.Pace -> "pace:${period.key()}"
    Route.Goals -> "goals"
    Route.PastGoals -> "past-goals"
    Route.Collections -> "collections"
    is Route.CollectionBooks -> "collection:$id"
    is Route.Reader -> "reader:$bookId:${noteId.orEmpty()}:${placeId.orEmpty()}"
    is Route.Note -> "note:$id:${if (isNew) "new" else ""}"
}

private fun StatsPeriod.key() = "$start:${if (byYear) "year" else "month"}"

private fun periodOf(parts: List<String>) = StatsPeriod(LocalDate.parse(parts[1]), byYear = parts[2] == "year")

internal fun routeOf(key: String): Route {
    val parts = key.split(":", limit = 4)
    return when (parts[0]) {
        "notes" -> Route.Notes
        "saved" -> Route.Saved
        "settings" -> Route.Settings
        "appearance" -> Route.Appearance
        "voice" -> Route.VoiceSettings
        "fonts" -> Route.FontSettings
        "app-font" -> Route.AppFont
        "dictionaries" -> Route.Dictionaries
        "reading" -> Route.ReadingSettings
        "app" -> Route.AppSettings
        "contact" -> Route.Contact
        "backups" -> Route.Backups
        "restore" -> Route.Restore
        "backup-report" -> Route.BackupReport
        "trash" -> Route.Trash
        "stats" -> Route.Stats(if (parts.size > 1) periodOf(parts) else null)
        "finished" -> Route.FinishedBooks(periodOf(parts))
        "pace" -> Route.Pace(periodOf(parts))
        "goals" -> Route.Goals
        "past-goals" -> Route.PastGoals
        "collections" -> Route.Collections
        "collection" -> Route.CollectionBooks(parts[1])
        "reader" -> Route.Reader(parts[1].toLong(), parts[2].ifEmpty { null }, parts[3].ifEmpty { null })
        "note" -> Route.Note(parts[1], parts.getOrNull(2) == "new")
        else -> Route.Library
    }
}

// shortcut: Saver propio en vez de rememberNavBackStack (que exige kotlinx.serialization); cambiar si las rutas crecen.
private val BackStackSaver = listSaver<SnapshotStateList<Route>, String>(
    save = { stack -> stack.map { it.key() } },
    restore = { keys -> keys.map(::routeOf).toMutableStateList() },
)

private fun SnapshotStateList<Route>.showOnly(route: Route) {
    clear()
    add(route)
}

/** Ancho a partir del cual la barra inferior pasa a ser lateral (tabletas y horizontal amplio). */
private val RAIL_MIN_WIDTH = 600.dp

@Composable
fun AtrilNavigation(selectedTabNameOnly: Boolean, pendingImport: List<Uri>, onPendingImportConsumed: () -> Unit) {
    val backStack = rememberSaveable(saver = BackStackSaver) { mutableListOf<Route>(Route.Library).toMutableStateList() }

    // Un libro recibido por Compartir o Abrir con se importa en la biblioteca, aunque el lector esté abierto.
    LaunchedEffect(pendingImport) {
        if (pendingImport.isNotEmpty()) backStack.showOnly(Route.Library)
    }

    // La carpeta de Atril se comprueba al abrir la app y al recibir un libro, que espera a tener dónde guardarse.
    val folder = hiltViewModel<FolderViewModel>()
    var askingFolder by rememberSaveable { mutableStateOf<FolderState?>(null) }
    var folderChecked by rememberSaveable { mutableStateOf(false) }
    var importReady by remember { mutableStateOf(false) }
    LaunchedEffect(pendingImport) {
        importReady = false
        // Tras girar la pantalla, la que ya se estaba pidiendo sigue pendiente.
        if (askingFolder != null || (folderChecked && pendingImport.isEmpty())) return@LaunchedEffect
        askingFolder = if (pendingImport.isEmpty()) folder.missingAtStart() else folder.state().takeIf { it != FolderState.READY }
        folderChecked = true
        importReady = askingFolder == null && pendingImport.isNotEmpty()
    }
    askingFolder?.let { state ->
        FolderPrompt(
            state,
            folder,
            onReady = {
                askingFolder = null
                importReady = pendingImport.isNotEmpty()
            },
            onDismiss = {
                askingFolder = null
                folder.postpone()
                onPendingImportConsumed()
            },
        )
    }

    // Fuera de las pestañas, para que viva lo que la actividad: cambiar de pestaña no corta una importación ni el borrado
    // o el traslado de un libro. Por eso los filtros y la búsqueda de la biblioteca se conservan hasta cerrar la app.
    val library = hiltViewModel<LibraryViewModel>()
    // También los de «Mis marcadores» (docs/14, MA-12).
    val saved = hiltViewModel<SavedViewModel>()
    val activity = LocalActivity.current

    // Al cambiar de pestaña se cierra el teclado: la búsqueda que lo abrió ya no se ve.
    fun showTab(route: Route) {
        activity?.hideKeyboard()
        backStack.showOnly(route)
    }

    // La barra solo acompaña a las pantallas principales; el lector y el detalle de una nota ocupan todo.
    val tab = Tab.entries.firstOrNull { listOf(it.route) == backStack.toList() }
    // Atrás desde las demás pestañas vuelve a la Biblioteca antes de salir.
    BackHandler(enabled = tab != null && tab != Tab.LIBRARY) { showTab(Route.Library) }
    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val rail = width >= RAIL_MIN_WIDTH
    val oneName = selectedTabNameOnly || textScale() > 1f

    Row(Modifier.fillMaxSize()) {
        if (tab != null && rail) TabRail(tab, oneName, width) { showTab(it.route) }
        Column(Modifier.weight(1f)) {
            // La barra ya reserva el espacio de la del sistema: las pantallas no deben volver a hacerlo.
            val taken = when {
                tab == null -> WindowInsets(0)
                rail -> WindowInsets.safeDrawing.only(WindowInsetsSides.Start)
                // Solo la de abajo: en horizontal, los tres botones van a un lado.
                else -> WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
            }
            Box(Modifier.weight(1f).consumeWindowInsets(taken)) {
                Screens(backStack, library, saved, if (importReady) pendingImport else emptyList(), onPendingImportConsumed)
                val notes = hiltViewModel<NotesViewModel>()
                val deletedNotes by notes.lastDeleted.collectAsStateWithLifecycle()
                DeletedNotice(deletedNotes, R.plurals.notes_deleted, Modifier.align(Alignment.BottomCenter)) { undo ->
                    if (undo) notes.undoDelete(deletedNotes) else notes.forgetDeleted()
                }
                val deletedPlaces by saved.deleted.collectAsStateWithLifecycle()
                DeletedNotice(
                    deletedPlaces,
                    if (deletedPlaces.firstOrNull() is SavedCard.Page) R.plurals.bookmarks_deleted else R.plurals.highlights_deleted,
                    Modifier.align(Alignment.BottomCenter),
                    saved::onDeletedNoticeClosed,
                )
            }
            if (tab != null && !rail) TabBar(tab, oneName, width) { showTab(it.route) }
        }
    }
}

@Composable
private fun Screens(
    backStack: SnapshotStateList<Route>,
    library: LibraryViewModel,
    saved: SavedViewModel,
    pendingImport: List<Uri>,
    onPendingImportConsumed: () -> Unit,
) {
    val activity = LocalActivity.current

    // Toda navegación cierra el teclado: si no, se queda abierto sobre la pantalla siguiente. La que lo necesita (una
    // nota nueva) lo abre ella misma, después.
    fun open(route: Route) {
        activity?.hideKeyboard()
        backStack.add(route)
    }

    fun back() {
        activity?.hideKeyboard()
        backStack.removeLastOrNull()
    }
    NavDisplay(
        backStack = backStack,
        onBack = ::back,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            // Un ViewModel por entrada: cada libro abierto tiene el suyo y se libera al salir.
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<Route.Library> {
                LibraryScreen(
                    viewModel = library,
                    pendingImport = pendingImport,
                    onPendingImportConsumed = onPendingImportConsumed,
                    onOpenBook = { bookId -> open(Route.Reader(bookId)) },
                    onOpenStats = dropUnlessResumed { open(Route.Stats()) },
                )
            }
            entry<Route.Stats> { route ->
                StatsScreen(
                    hiltViewModel<StatsViewModel>(),
                    route.period,
                    onBack = dropUnlessResumed { back() },
                    onOpenFinished = { open(Route.FinishedBooks(it)) },
                    onOpenPace = { open(Route.Pace(it)) },
                    onOpenGoals = dropUnlessResumed { open(Route.Goals) },
                    onOpenPastGoals = dropUnlessResumed { open(Route.PastGoals) },
                )
            }
            entry<Route.FinishedBooks> { route ->
                FinishedBooksScreen(hiltViewModel<StatsViewModel>(), route.period, onBack = dropUnlessResumed { back() })
            }
            entry<Route.Pace> { route -> PaceScreen(hiltViewModel<StatsViewModel>(), route.period, onBack = dropUnlessResumed { back() }) }
            entry<Route.PastGoals> {
                PastGoalsScreen(hiltViewModel<StatsViewModel>(), onBack = dropUnlessResumed { back() }, onOpen = { open(Route.Stats(it)) })
            }
            entry<Route.Goals> { GoalsScreen(hiltViewModel<StatsViewModel>(), onBack = dropUnlessResumed { back() }) }
            entry<Route.Collections> {
                CollectionsScreen(hiltViewModel<CollectionsViewModel>(), onOpen = { id -> open(Route.CollectionBooks(id)) })
            }
            entry<Route.CollectionBooks> { route ->
                CollectionBooksScreen(
                    library,
                    route.id,
                    onBack = dropUnlessResumed { back() },
                    onOpenBook = { bookId -> open(Route.Reader(bookId)) },
                )
            }
            entry<Route.Notes> {
                NotesScreen(
                    hiltViewModel<NotesViewModel>(),
                    onOpenNote = { id -> open(Route.Note(id)) },
                    onNewNote = { id -> open(Route.Note(id, isNew = true)) },
                    onOpenTrash = { open(Route.Trash) },
                )
            }
            entry<Route.Saved> {
                SavedScreen(
                    saved,
                    onOpen = { bookId, placeId -> open(Route.Reader(bookId, placeId = placeId)) },
                    onOpenNote = { id -> open(Route.Note(id)) },
                )
            }
            entry<Route.Trash> {
                TrashScreen(
                    hiltViewModel<TrashViewModel>(),
                    onBack = dropUnlessResumed { back() },
                    onOpenNote = { id -> open(Route.Note(id)) },
                )
            }
            entry<Route.Settings> {
                SettingsScreen(
                    hiltViewModel<SettingsViewModel>(),
                    onOpenAppearance = dropUnlessResumed { open(Route.Appearance) },
                    onOpenVoices = dropUnlessResumed { open(Route.VoiceSettings) },
                    onOpenFonts = dropUnlessResumed { open(Route.FontSettings) },
                    onOpenReading = dropUnlessResumed { open(Route.ReadingSettings) },
                    onOpenDictionaries = dropUnlessResumed { open(Route.Dictionaries) },
                    onOpenBackups = dropUnlessResumed { open(Route.Backups) },
                    onOpenApp = dropUnlessResumed { open(Route.AppSettings) },
                    onOpenContact = dropUnlessResumed { open(Route.Contact) },
                )
            }
            entry<Route.VoiceSettings> {
                VoiceSettingsScreen(hiltViewModel<SettingsViewModel>(), onBack = dropUnlessResumed { back() })
            }
            entry<Route.FontSettings> {
                FontSettingsScreen(
                    hiltViewModel<FontsViewModel>(),
                    onOpenAppFont = dropUnlessResumed { open(Route.AppFont) },
                    onBack = dropUnlessResumed { back() },
                )
            }
            entry<Route.AppFont> {
                AppFontScreen(hiltViewModel<FontsViewModel>(), onBack = dropUnlessResumed { back() })
            }
            entry<Route.Dictionaries> {
                DictionariesScreen(hiltViewModel<DictionariesViewModel>(), onBack = dropUnlessResumed { back() })
            }
            entry<Route.ReadingSettings> {
                ReadingSettingsScreen(hiltViewModel<SettingsViewModel>(), onBack = dropUnlessResumed { back() })
            }
            entry<Route.AppSettings> {
                AppSettingsScreen(hiltViewModel<SettingsViewModel>(), onBack = dropUnlessResumed { back() })
            }
            entry<Route.Contact> {
                ContactScreen(onBack = dropUnlessResumed { back() })
            }
            entry<Route.Backups> {
                BackupScreen(
                    hiltViewModel<BackupViewModel>(),
                    onRestore = dropUnlessResumed { open(Route.Restore) },
                    onReport = dropUnlessResumed { open(Route.BackupReport) },
                    onBack = dropUnlessResumed { back() },
                )
            }
            entry<Route.BackupReport> {
                BackupReportScreen(hiltViewModel<BackupReportViewModel>(), onBack = dropUnlessResumed { back() })
            }
            entry<Route.Restore> {
                RestoreScreen(hiltViewModel<RestoreViewModel>(), onBack = dropUnlessResumed { back() })
            }
            entry<Route.Appearance> {
                AppearanceScreen(hiltViewModel<SettingsViewModel>(), onBack = dropUnlessResumed { back() })
            }
            entry<Route.Note> { route ->
                NoteScreen(
                    viewModel = hiltViewModel<NoteViewModel, NoteViewModel.Factory>(
                        creationCallback = { factory -> factory.create(route.id) },
                    ),
                    isNew = route.isNew,
                    onBack = dropUnlessResumed { back() },
                    onGoToPage = { bookId ->
                        // Un solo lector abierto: si la nota se abrió desde él, se sustituye por el que va a la cita.
                        backStack.removeAll { it is Route.Reader }
                        open(Route.Reader(bookId, route.id))
                    },
                )
            }
            entry<Route.Reader> { route ->
                ReaderScreen(
                    viewModel = hiltViewModel<ReaderViewModel, ReaderViewModel.Factory>(
                        creationCallback = { factory -> factory.create(route.bookId, route.noteId, route.placeId) },
                    ),
                    onBack = dropUnlessResumed { back() },
                    onOpenNote = { id -> open(Route.Note(id)) },
                    onNewNote = { id -> open(Route.Note(id, isNew = true)) },
                    onOpenVoices = dropUnlessResumed { open(Route.VoiceSettings) },
                    onOpenFonts = dropUnlessResumed { open(Route.FontSettings) },
                    onOpenDictionaries = dropUnlessResumed { open(Route.Dictionaries) },
                )
            }
        },
    )
}

/**
 * "Nota eliminada" con Deshacer (docs/10, N-4), y lo mismo con marcadores y resaltados (RF-MAR-008). Va aquí porque al
 * eliminar una nota se vuelve a la pantalla anterior, y para que el aviso siga al cambiar de pestaña.
 */
@Composable
private fun DeletedNotice(deleted: List<Any>, @PluralsRes text: Int, modifier: Modifier, onClosed: (undo: Boolean) -> Unit) {
    val host = remember { SnackbarHostState() }
    val message = pluralStringResource(text, deleted.size, deleted.size)
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(deleted) {
        if (deleted.isEmpty()) return@LaunchedEffect
        val result = host.showSnackbar(message, undo, duration = SnackbarDuration.Long)
        onClosed(result == SnackbarResult.ActionPerformed)
    }
    AtrilSnackbarHost(host, modifier.windowInsetsPadding(WindowInsets.navigationBars))
}
