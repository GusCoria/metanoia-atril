package io.github.guscoria.metanoiaatril.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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

    private companion object {
        val GRID = booleanPreferencesKey("library_grid")
    }
}
