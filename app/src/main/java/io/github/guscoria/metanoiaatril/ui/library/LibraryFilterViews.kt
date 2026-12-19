package io.github.guscoria.metanoiaatril.ui.library

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.CollectionWithBooks
import io.github.guscoria.metanoiaatril.data.book.FilterOption
import io.github.guscoria.metanoiaatril.data.book.LibraryFacets
import io.github.guscoria.metanoiaatril.data.book.LibraryFilters
import io.github.guscoria.metanoiaatril.data.book.LibrarySort
import io.github.guscoria.metanoiaatril.data.book.SortField
import io.github.guscoria.metanoiaatril.data.book.StateFilter
import java.util.Locale

/** Qué filtro de la hoja se quita o se pone. */
enum class FacetKind { AUTHOR, LANGUAGE, PUBLISHER }

/**
 * Bajo la barra: todos, favoritos y colecciones. Lo elegido en "Ordenar y filtrar" sale
 * como chip con ✕ para quitarlo (B-7).
 */
@Composable
internal fun FilterRow(
    filters: LibraryFilters,
    collections: List<CollectionWithBooks>,
    onShowAll: () -> Unit,
    onToggleCollection: (String) -> Unit,
    onToggleFavorites: () -> Unit,
    onToggleState: (StateFilter) -> Unit,
    onToggle: (FacetKind, String) -> Unit,
    onOpenCollections: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(selected = !filters.any, onClick = onShowAll, label = { Text(stringResource(R.string.library_filter_all)) })
        // Los elegidos, al principio: así se ven sin desplazar la fila.
        filters.state?.let { state -> ActiveChip(stringResource(state.label)) { onToggleState(state) } }
        filters.authors.forEach { ActiveChip(it) { onToggle(FacetKind.AUTHOR, it) } }
        filters.languages.forEach { ActiveChip(languageName(it)) { onToggle(FacetKind.LANGUAGE, it) } }
        filters.publishers.forEach { ActiveChip(it) { onToggle(FacetKind.PUBLISHER, it) } }
        FilterChip(
            selected = filters.favorites,
            onClick = onToggleFavorites,
            label = { Text(stringResource(R.string.library_filter_favorites)) },
        )
        collections.forEach { collection ->
            key(collection.id) {
                val chosen = filters.collection == collection.id
                // La colección puede haberse abierto desde su pestaña y estar fuera de la vista.
                val requester = remember { BringIntoViewRequester() }
                LaunchedEffect(chosen) { if (chosen) requester.bringIntoView() }
                FilterChip(
                    selected = chosen,
                    onClick = { onToggleCollection(collection.id) },
                    label = { Text(collection.name) },
                    modifier = Modifier.bringIntoViewRequester(requester),
                )
            }
        }
        // Crear, renombrar y eliminar colecciones.
        AssistChip(
            onClick = onOpenCollections,
            label = { Text(stringResource(R.string.collections_title)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_collections), contentDescription = null, Modifier.size(AssistChipDefaults.IconSize)) },
        )
    }
}

@Composable
private fun ActiveChip(label: String, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = {
            Icon(
                painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.library_filter_remove, label),
                Modifier.size(InputChipDefaults.IconSize),
            )
        },
    )
}

private val StateFilter.label
    get() = when (this) {
        StateFilter.NOT_STARTED -> R.string.library_filter_not_started
        StateFilter.IN_PROGRESS -> R.string.library_filter_in_progress
        StateFilter.FINISHED -> R.string.library_filter_finished
    }

private val SortField.label
    get() = when (this) {
        SortField.ADDED -> R.string.library_sort_added
        SortField.TITLE -> R.string.library_sort_title
        SortField.AUTHOR -> R.string.library_sort_author
        SortField.LAST_READ -> R.string.library_sort_last_read
    }

/** Al elegir un criterio nuevo: A→Z para textos y lo más reciente primero para fechas. */
private val SortField.ascendingFirst get() = this == SortField.TITLE || this == SortField.AUTHOR

/**
 * "Ordenar y filtrar": orden, estado e idioma con chips; autor y editorial, que pueden ser muchos, en su propia
 * lista con el número de libros (B-3..B-6). Cada cambio se aplica al momento. Una sección sin valores no sale (B-9).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilterSheet(
    facets: LibraryFacets,
    sort: LibrarySort,
    filters: LibraryFilters,
    count: Int,
    onSort: (LibrarySort) -> Unit,
    onToggleState: (StateFilter) -> Unit,
    onToggle: (FacetKind, String) -> Unit,
    onDismiss: () -> Unit,
) {
    /** Lista abierta dentro de la hoja: autores o editoriales. */
    var list by rememberSaveable { mutableStateOf<FacetKind?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        when (list) {
            FacetKind.AUTHOR ->
                OptionList(R.string.library_filter_authors, facets.authors, filters.authors, { list = null }) { onToggle(FacetKind.AUTHOR, it) }
            FacetKind.PUBLISHER ->
                OptionList(R.string.library_filter_publishers, facets.publishers, filters.publishers, { list = null }) { onToggle(FacetKind.PUBLISHER, it) }
            else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 16.dp)) {
                Text(
                    stringResource(R.string.library_sort_and_filter),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                ChipGroup(R.string.library_sort_by) {
                    SortField.entries.forEach { SortChip(it, sort, onSort) }
                }
                ChipGroup(R.string.library_filter_state) {
                    StateFilter.entries.forEach { state ->
                        FilterChip(selected = filters.state == state, onClick = { onToggleState(state) }, label = { Text(stringResource(state.label)) })
                    }
                }
                if (facets.languages.isNotEmpty()) {
                    ChipGroup(R.string.library_filter_languages) {
                        facets.languages.forEach { (language, books) ->
                            FilterChip(
                                selected = language in filters.languages,
                                onClick = { onToggle(FacetKind.LANGUAGE, language) },
                                label = { Text(stringResource(R.string.library_filter_option, languageName(language), books)) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (facets.authors.isNotEmpty()) {
                    ListEntry(R.string.library_filter_authors, R.string.library_filter_all, filters.authors) { list = FacetKind.AUTHOR }
                }
                if (facets.publishers.isNotEmpty()) {
                    ListEntry(R.string.library_filter_publishers, R.string.library_filter_all_publishers, filters.publishers) { list = FacetKind.PUBLISHER }
                }
                Button(onClick = onDismiss, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(pluralStringResource(R.plurals.library_filter_show, count, count))
                }
            }
        }
    }
}

@Composable
private fun ChipGroup(@StringRes title: Int, chips: @Composable FlowRowScope.() -> Unit) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 2.dp).semantics { heading() },
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), content = chips)
}

/** Tocar el criterio elegido invierte el sentido (O-1). */
@Composable
private fun SortChip(field: SortField, sort: LibrarySort, onSort: (LibrarySort) -> Unit) {
    val chosen = field == sort.field
    val direction = stringResource(if (sort.ascending) R.string.library_sort_ascending else R.string.library_sort_descending)
    FilterChip(
        selected = chosen,
        onClick = { onSort(if (chosen) sort.copy(ascending = !sort.ascending) else LibrarySort(field, ascending = field.ascendingFirst)) },
        label = { Text(stringResource(field.label)) },
        trailingIcon = if (chosen) {
            {
                Icon(
                    painterResource(if (sort.ascending) R.drawable.ic_arrow_upward else R.drawable.ic_arrow_downward),
                    contentDescription = direction,
                    Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

@Composable
private fun ListEntry(@StringRes title: Int, @StringRes none: Int, chosen: Set<String>, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                chosen.joinToString(", ").ifEmpty { stringResource(none) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}

@Composable
private fun OptionList(@StringRes title: Int, options: List<FilterOption>, chosen: Set<String>, onBack: () -> Unit, onToggle: (String) -> Unit) {
    Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
        }
        Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    }
    LazyColumn(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        items(options, key = { it.value }) { option ->
            val checked = option.value in chosen
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle(option.value) })
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                Text(stringResource(R.string.library_filter_option, option.value, option.count), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** "es" → "Español" (B-6); si Android no conoce el código, se muestra tal cual. */
internal fun languageName(code: String): String {
    val spanish = Locale.forLanguageTag("es")
    val name = Locale.forLanguageTag(code).getDisplayLanguage(spanish)
    return if (name.isBlank()) code else name.replaceFirstChar { it.titlecase(spanish) }
}
