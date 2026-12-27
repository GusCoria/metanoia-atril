package io.github.guscoria.metanoiaatril.data.settings

import android.net.Uri
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.guscoria.metanoiaatril.data.backup.BackupKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** `libros` y `respaldos`, dentro de la carpeta que eligió el usuario y vistas con el permiso que dio sobre ella. */
data class AtrilFolders(val books: Uri, val backups: Uri)

/** Dónde está la carpeta de Atril (docs/11, «Carpeta de Atril y varios libros a la vez»). */
@Singleton
class StorageSettings @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    /** null si aún no se ha creado ni elegido. */
    val folders: Flow<AtrilFolders?> = dataStore.data.map {
        val books = it[BOOKS_FOLDER_URI] ?: return@map null
        val backups = it[BACKUPS_FOLDER_URI] ?: return@map null
        AtrilFolders(books.toUri(), backups.toUri())
    }.distinctUntilChanged()

    suspend fun setFolders(folders: AtrilFolders) {
        dataStore.edit {
            it[BOOKS_FOLDER_URI] = folders.books.toString()
            it[BACKUPS_FOLDER_URI] = folders.backups.toString()
            it.remove(CREATED_FOLDER_URI)
        }
    }

    /** La carpeta recién creada, mientras falta el permiso para usarla: así no se crea otra. */
    val createdFolder: Flow<Uri?> = dataStore.data.map { it[CREATED_FOLDER_URI]?.toUri() }

    suspend fun setCreatedFolder(folder: Uri) {
        dataStore.edit { it[CREATED_FOLDER_URI] = folder.toString() }
    }

    /** «Ahora no» en la primera pantalla: no vuelve a salir sola (K-1). */
    val folderPostponed: Flow<Boolean> = dataStore.data.map { it[FOLDER_POSTPONED] ?: false }

    suspend fun postponeFolder() {
        dataStore.edit { it[FOLDER_POSTPONED] = true }
    }

    /** La carpeta de las copias de antes de la 0.3.28; null si no se eligió ninguna. */
    val oldBackupsFolder: Flow<Uri?> = dataStore.data.map { it[OLD_BACKUP_TREE_URI]?.toUri() }

    /** Ya se preguntó si mover a la carpeta lo que había antes (K-5). */
    val leftoversAsked: Flow<Boolean> = dataStore.data.map { it[LEFTOVERS_ASKED] ?: false }

    suspend fun setLeftoversAsked() {
        dataStore.edit { it[LEFTOVERS_ASKED] = true }
    }

    /** «Incluir los libros» en las copias de seguridad (docs/12, L-1). */
    val backupBooks: Flow<Boolean> = dataStore.data.map { it[BACKUP_BOOKS] ?: false }.distinctUntilChanged()

    suspend fun setBackupBooks(include: Boolean) {
        dataStore.edit { it[BACKUP_BOOKS] = include }
    }

    /** La de las copias de seguridad con contraseña; null si no tienen (docs/12, C-6). */
    // shortcut: va sin cifrar, junto a las notas que protege; si la app guarda algo más secreto, usar el almacén de claves de Android.
    val backupKey: Flow<BackupKey?> = dataStore.data.map { it[BACKUP_KEY] }.distinctUntilChanged().map { it?.let(BackupKey::decode) }

    suspend fun setBackupKey(key: BackupKey?) {
        dataStore.edit { if (key == null) it.remove(BACKUP_KEY) else it[BACKUP_KEY] = key.encoded() }
    }

    /** Las automáticas se guardan también en `respaldos` (docs/12, C-7). */
    val automaticInFolder: Flow<Boolean> = dataStore.data.map { it[AUTOMATIC_IN_FOLDER] ?: true }.distinctUntilChanged()

    suspend fun setAutomaticInFolder(enabled: Boolean) {
        dataStore.edit { it[AUTOMATIC_IN_FOLDER] = enabled }
    }

    /** El mes de la última automática dentro de la app, como `2026-12`; null si aún no hay ninguna. */
    val automaticMonth: Flow<String?> = dataStore.data.map { it[AUTOMATIC_MONTH] }

    suspend fun setAutomaticMonth(month: String) {
        dataStore.edit { it[AUTOMATIC_MONTH] = month }
    }

    /** Igual, en `respaldos`. No se mira la carpeta: si el usuario borra la de este mes, no vuelve a aparecer. */
    val automaticFolderMonth: Flow<String?> = dataStore.data.map { it[AUTOMATIC_FOLDER_MONTH] }

    suspend fun setAutomaticFolderMonth(month: String) {
        dataStore.edit { it[AUTOMATIC_FOLDER_MONTH] = month }
    }

    internal companion object {
        private val BOOKS_FOLDER_URI = stringPreferencesKey("atril_books_folder_uri")
        private val BACKUPS_FOLDER_URI = stringPreferencesKey("atril_backups_folder_uri")
        private val CREATED_FOLDER_URI = stringPreferencesKey("atril_created_folder_uri")
        private val FOLDER_POSTPONED = booleanPreferencesKey("atril_folder_postponed")
        private val LEFTOVERS_ASKED = booleanPreferencesKey("atril_leftovers_asked")

        /** Depende del espacio de cada teléfono. */
        private val BACKUP_BOOKS = booleanPreferencesKey("atril_backup_books")

        /** Nunca puede salir en una copia: la abriría. */
        private val BACKUP_KEY = stringPreferencesKey("atril_backup_key")

        private val AUTOMATIC_IN_FOLDER = booleanPreferencesKey("atril_automatic_in_folder")
        private val AUTOMATIC_MONTH = stringPreferencesKey("atril_automatic_month")
        private val AUTOMATIC_FOLDER_MONTH = stringPreferencesKey("atril_automatic_folder_month")

        /** Las carpetas de antes de la 0.3.28. La de copias solo sirve para ofrecer moverlas (K-5). */
        val OLD_BOOKS_TREE_URI = stringPreferencesKey("book_destination_tree_uri")
        val OLD_BACKUP_TREE_URI = stringPreferencesKey("backup_tree_uri")

        /** Solo valen en este teléfono: no van en las copias de seguridad. */
        val DEVICE_ONLY = setOf<Preferences.Key<*>>(
            BOOKS_FOLDER_URI,
            BACKUPS_FOLDER_URI,
            CREATED_FOLDER_URI,
            FOLDER_POSTPONED,
            LEFTOVERS_ASKED,
            BACKUP_BOOKS,
            BACKUP_KEY,
            AUTOMATIC_IN_FOLDER,
            AUTOMATIC_MONTH,
            AUTOMATIC_FOLDER_MONTH,
            OLD_BOOKS_TREE_URI,
            OLD_BACKUP_TREE_URI,
        )
    }
}
