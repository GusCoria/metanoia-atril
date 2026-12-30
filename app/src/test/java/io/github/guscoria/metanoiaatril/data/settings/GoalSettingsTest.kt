package io.github.guscoria.metanoiaatril.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.guscoria.metanoiaatril.data.reading.Goal
import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GoalSettingsTest {
    @get:Rule
    val dir = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO)
    private val store by lazy { PreferenceDataStoreFactory.create(scope = scope) { File(dir.root, "ajustes.preferences_pb") } }
    private val settings by lazy { GoalSettings(store) }

    @After
    fun close() = scope.cancel()

    @Test
    fun `cada mes tiene la suya y los demas se quedan sin ella`() = runBlocking {
        settings.set(listOf(books(2027, 4), books(2027, 5)), 4)
        settings.set(listOf(books(2027, 5)), 7)
        settings.set(listOf(Goal(true, month(2026, 12))), 40)

        val goals = settings.goals.first()
        assertEquals(listOf(4, 7, null), listOf(books(2027, 4), books(2027, 5), books(2027, 6)).map { goals[it] })
        assertNull("La de tiempo es otra", goals[Goal(true, month(2027, 4))])
        assertEquals(listOf(month(2026, 12), month(2027, 4), month(2027, 5)), goals.months)

        settings.remove(books(2027, 5))
        assertNull(settings.goals.first()[books(2027, 5)])
    }

    @Test
    fun `la del año se repite, y cambiarla o quitarla no toca los años pasados`() = runBlocking {
        settings.set(listOf(yearly(2026)), 12)
        assertEquals(listOf(null, 12, 12), years())

        settings.set(listOf(yearly(2027)), 20)
        assertEquals(listOf(null, 12, 20), years())

        settings.remove(yearly(2027))
        assertEquals(listOf(null, 12, null), years())
        assertFalse(settings.goals.first().isEmpty)

        settings.remove(yearly(2026))
        assertTrue(settings.goals.first().isEmpty)
    }

    @Test
    fun `las de antes pasan solo al mes y al año en curso`() = runBlocking {
        store.edit {
            it[intPreferencesKey("goal_books_month")] = 3
            it[intPreferencesKey("goal_time_year")] = 120
        }
        assertTrue("Las antiguas no se leen sin pasarlas", settings.goals.first().isEmpty)
        assertTrue(OldGoalsMigration.shouldMigrate(store.data.first()))

        store.edit { it.moveOldGoals(LocalDate.of(2026, 12, 30)) }
        val goals = settings.goals.first()
        assertEquals(listOf(3, null), listOf(books(2026, 12), books(2027, 1)).map { goals[it] })
        assertEquals(120, goals[Goal(true, year(2027))])
        assertFalse(OldGoalsMigration.shouldMigrate(store.data.first()))
    }

    @Test
    fun `lo que no vale no cuenta`() = runBlocking {
        store.updateData {
            mutablePreferencesOf(
                intPreferencesKey("goal_books_month_2027-13") to 3,
                intPreferencesKey("goal_books_month_2027-01") to 1000,
                intPreferencesKey("goal_books_month_2027-02") to 0,
                stringPreferencesKey("goal_time_month_2027-01") to "10",
            )
        }
        val goals = settings.goals.first()
        assertTrue(goals.isEmpty)
        assertEquals(emptyList<StatsPeriod>(), goals.months)
    }

    private suspend fun years() = settings.goals.first().let { goals -> listOf(2025, 2026, 2027).map { goals[yearly(it)] } }

    private fun month(year: Int, month: Int) = StatsPeriod(LocalDate.of(year, month, 1), byYear = false)

    private fun year(year: Int) = StatsPeriod(LocalDate.of(year, 1, 1), byYear = true)

    private fun books(year: Int, month: Int) = Goal(false, month(year, month))

    private fun yearly(year: Int) = Goal(false, year(year))
}
