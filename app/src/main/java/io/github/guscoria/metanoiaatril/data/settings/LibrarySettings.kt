package io.github.guscoria.metanoiaatril.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.guscoria.metanoiaatril.data.book.LibrarySort
import io.github.guscoria.metanoiaatril.data.book.SortField
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Última vista elegida en la biblioteca (RF-BIB-001). */
@Singleton
class LibrarySettings @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    /** true: cuadrícula; false: lista. */
    val grid: Flow<Boolean> = dataStore.data.map { it[GRID] ?: true }

    suspend fun setGrid(grid: Boolean) {
        dataStore.edit { it[GRID] = grid }
    }

    /** Último orden elegido (RF-BIB-003); sin guardar, última lectura descendente (O-2). */
    val sort: Flow<LibrarySort> = dataStore.data.map { prefs ->
        LibrarySort(
            field = SortField.entries.firstOrNull { it.name == prefs[SORT_FIELD] } ?: SortField.LAST_READ,
            ascending = prefs[SORT_ASCENDING] ?: false,
        )
    }

    suspend fun setSort(sort: LibrarySort) {
        dataStore.edit {
            it[SORT_FIELD] = sort.field.name
            it[SORT_ASCENDING] = sort.ascending
        }
    }

    private companion object {
        val GRID = booleanPreferencesKey("library_grid")
        val SORT_FIELD = stringPreferencesKey("library_sort_field")
        val SORT_ASCENDING = booleanPreferencesKey("library_sort_ascending")
    }
}
