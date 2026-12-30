package io.github.guscoria.metanoiaatril.data.settings

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import io.github.guscoria.metanoiaatril.data.reading.GOAL_AMOUNTS
import io.github.guscoria.metanoiaatril.data.reading.Goal
import io.github.guscoria.metanoiaatril.data.reading.Goals
import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Las metas de lectura. Viajan en las copias con los demás ajustes (docs/15, ES-10). */
@Singleton
class GoalSettings @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val goals: Flow<Goals> = dataStore.data.map { it.goals() }.distinctUntilChanged()

    /** La misma meta para todas las de [goals]. */
    suspend fun set(goals: Collection<Goal>, amount: Int) {
        dataStore.edit { prefs -> goals.forEach { prefs[it.key] = amount } }
    }

    suspend fun remove(goal: Goal) {
        dataStore.edit { prefs ->
            prefs.remove(goal.key)
            // Seguiría valiendo la de un año anterior.
            if (prefs.goals()[goal] != null) prefs[goal.key] = 0
        }
    }
}

private val KEY = Regex("goal_(books|time)_(?:month_(\\d{4}-(?:0[1-9]|1[0-2]))|year_(\\d{4}))")

private fun Preferences.goals() = Goals(
    buildMap {
        asMap().forEach { (key, value) ->
            val (what, month, year) = KEY.matchEntire(key.name)?.destructured ?: return@forEach
            val period = if (year.isEmpty()) StatsPeriod.of(YearMonth.parse(month).atDay(1), false) else StatsPeriod.of(LocalDate.of(year.toInt(), 1, 1), true)
            // Lo que no vale, de una copia dañada o cambiada, no cuenta.
            val amount = value as? Int ?: return@forEach
            if (amount in GOAL_AMOUNTS || period.byYear && amount == 0) put(Goal(what == "time", period), amount)
        }
    },
)

/** «goal_books_month»: así se guardaban hasta la 0.3.64, una de cada, y se repetían solas. */
private fun oldKey(ofTime: Boolean, byYear: Boolean) = intPreferencesKey("goal_${if (ofTime) "time" else "books"}_${if (byYear) "year" else "month"}")

private val OLD_KEYS = listOf(false, true).flatMap { ofTime -> listOf(oldKey(ofTime, false), oldKey(ofTime, true)) }

/** «goal_books_month_2027-01» o «goal_books_year_2027». */
private val Goal.key get() = intPreferencesKey("${oldKey(ofTime, period.byYear).name}_${if (period.byYear) period.start.year else YearMonth.from(period.start)}")

/** Las de antes de la 0.3.65 pasan al mes y al año de [today] (ES-13). También las trae una copia antigua. */
internal fun MutablePreferences.moveOldGoals(today: LocalDate) {
    for (ofTime in listOf(false, true)) {
        for (byYear in listOf(false, true)) {
            val old = oldKey(ofTime, byYear)
            this[Goal(ofTime, StatsPeriod.of(today, byYear)).key] = this[old] ?: continue
            remove(old)
        }
    }
}

internal object OldGoalsMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) = OLD_KEYS.any { it in currentData }

    override suspend fun migrate(currentData: Preferences): Preferences = currentData.toMutablePreferences().apply { moveOldGoals(LocalDate.now()) }

    override suspend fun cleanUp() = Unit
}
