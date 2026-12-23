package io.github.guscoria.metanoiaatril.data.settings

import android.net.Uri
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Destino de los libros que se importen a partir de ahora (RF-IMP-002). */
sealed interface BookDestination {
    data object Private : BookDestination

    /** Carpeta elegida con SAF; la app conserva permiso persistente de lectura y escritura sobre ella. */
    data class ExternalFolder(val treeUri: Uri) : BookDestination
}

@Singleton
class StorageSettings @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val destination: Flow<BookDestination> = dataStore.data.map { preferences ->
        preferences[EXTERNAL_TREE_URI]?.let { BookDestination.ExternalFolder(it.toUri()) } ?: BookDestination.Private
    }

    suspend fun setDestination(destination: BookDestination) {
        dataStore.edit { preferences ->
            when (destination) {
                BookDestination.Private -> preferences.remove(EXTERNAL_TREE_URI)
                is BookDestination.ExternalFolder -> preferences[EXTERNAL_TREE_URI] = destination.treeUri.toString()
            }
        }
    }

    /** Carpeta de las copias de seguridad, elegida con SAF; null si aún no se ha elegido. */
    val backupFolder: Flow<Uri?> = dataStore.data.map { it[BACKUP_TREE_URI]?.toUri() }.distinctUntilChanged()

    suspend fun setBackupFolder(treeUri: Uri) {
        dataStore.edit { it[BACKUP_TREE_URI] = treeUri.toString() }
    }

    internal companion object {
        val EXTERNAL_TREE_URI = stringPreferencesKey("book_destination_tree_uri")
        val BACKUP_TREE_URI = stringPreferencesKey("backup_tree_uri")
    }
}
