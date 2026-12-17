package io.github.guscoria.metanoiaatril.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.guscoria.metanoiaatril.ui.library.LibraryScreen
import io.github.guscoria.metanoiaatril.ui.library.LibraryViewModel
import io.github.guscoria.metanoiaatril.ui.reader.ReaderScreen
import io.github.guscoria.metanoiaatril.ui.reader.ReaderViewModel
import io.github.guscoria.metanoiaatril.ui.settings.SettingsScreen
import io.github.guscoria.metanoiaatril.ui.settings.SettingsViewModel

/** Pantallas de la app. */
sealed interface Route {
    data object Library : Route

    data object Settings : Route

    data class Reader(val bookId: Long) : Route
}

// shortcut: Saver propio en vez de rememberNavBackStack (que exige kotlinx.serialization); cambiar si las rutas crecen.
private val BackStackSaver = listSaver<SnapshotStateList<Route>, Long>(
    save = { stack ->
        stack.map {
            when (it) {
                Route.Library -> LIBRARY_ID
                Route.Settings -> SETTINGS_ID
                is Route.Reader -> it.bookId
            }
        }
    },
    restore = { ids ->
        ids.map {
            when (it) {
                LIBRARY_ID -> Route.Library
                SETTINGS_ID -> Route.Settings
                else -> Route.Reader(it)
            }
        }.toMutableStateList()
    },
)
private const val LIBRARY_ID = -1L
private const val SETTINGS_ID = -2L

@Composable
fun AtrilNavigation(pendingImport: List<Uri>, onPendingImportConsumed: () -> Unit) {
    val backStack = rememberSaveable(saver = BackStackSaver) { mutableListOf<Route>(Route.Library).toMutableStateList() }

    // Un libro recibido por Compartir o Abrir con se importa en la biblioteca, aunque el lector esté abierto.
    LaunchedEffect(pendingImport) {
        if (pendingImport.isNotEmpty()) backStack.retainAll(listOf(Route.Library))
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            // Un ViewModel por entrada: cada libro abierto tiene el suyo y se libera al salir.
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<Route.Library> {
                LibraryScreen(
                    viewModel = hiltViewModel<LibraryViewModel>(),
                    pendingImport = pendingImport,
                    onPendingImportConsumed = onPendingImportConsumed,
                    onOpenBook = { bookId -> backStack.add(Route.Reader(bookId)) },
                    onOpenSettings = dropUnlessResumed { backStack.add(Route.Settings) },
                )
            }
            entry<Route.Settings> {
                SettingsScreen(hiltViewModel<SettingsViewModel>(), onBack = dropUnlessResumed { backStack.removeLastOrNull() })
            }
            entry<Route.Reader> { route ->
                ReaderScreen(
                    viewModel = hiltViewModel<ReaderViewModel, ReaderViewModel.Factory>(
                        creationCallback = { factory -> factory.create(route.bookId) },
                    ),
                    onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                )
            }
        },
    )
}
