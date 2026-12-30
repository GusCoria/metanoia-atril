package io.github.guscoria.metanoiaatril.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import io.github.guscoria.metanoiaatril.data.reading.GOAL_AMOUNTS
import io.github.guscoria.metanoiaatril.data.reading.GoalKind
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Las metas de lectura: libros u horas de cada una. Viajan en las copias con los demás ajustes (docs/15, ES-10). */
@Singleton
class GoalSettings @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val goals: Flow<Map<GoalKind, Int>> = dataStore.data.map { prefs ->
        buildMap { GoalKind.entries.forEach { kind -> prefs[kind.key]?.takeIf { it in GOAL_AMOUNTS }?.let { put(kind, it) } } }
    }.distinctUntilChanged()

    /** Sin [amount], la quita. */
    suspend fun set(kind: GoalKind, amount: Int?) {
        dataStore.edit { if (amount == null) it.remove(kind.key) else it[kind.key] = amount }
    }

    private val GoalKind.key get() = intPreferencesKey("goal_${name.lowercase()}")
}
