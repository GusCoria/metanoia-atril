package io.github.guscoria.metanoiaatril.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Recuerda el último intent externo (Compartir / Abrir con) ya procesado. Tras una actualización o un cierre
 * forzado, Android recrea la actividad con el intent que abrió la tarea, sin marcarlo como repetido, y ese
 * libro se volvería a importar sin que el usuario lo pidiera.
 */
@Singleton
class HandledIntents @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    /** Registra la firma y devuelve true si es distinta de la última procesada. */
    suspend fun markIfNew(signature: String): Boolean {
        var isNew = false
        dataStore.edit { preferences ->
            if (preferences[LAST_SIGNATURE] != signature) {
                preferences[LAST_SIGNATURE] = signature
                isNew = true
            }
        }
        return isNew
    }

    internal companion object {
        val LAST_SIGNATURE = stringPreferencesKey("last_external_intent")
    }
}
