package io.github.guscoria.metanoiaatril.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.db.FinishedBook
import io.github.guscoria.metanoiaatril.data.reading.GoalKind
import io.github.guscoria.metanoiaatril.data.reading.ReadingLog
import io.github.guscoria.metanoiaatril.data.reading.ReadingStats
import io.github.guscoria.metanoiaatril.data.settings.GoalSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Estadísticas, la lista de libros terminados y las metas (docs/15). */
@HiltViewModel
class StatsViewModel @Inject constructor(
    log: ReadingLog,
    private val books: BookRepository,
    private val goalSettings: GoalSettings,
    readerSettings: ReaderSettingsRepository,
) : ViewModel() {

    /** null mientras carga. */
    val stats: StateFlow<ReadingStats?> = combine(log.observeAll(), books.observeFinishedBooks()) { sessions, finished ->
        ReadingStats(sessions, finished, ZoneId.systemDefault())
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _uncounted = MutableStateFlow<FinishedBook?>(null)

    /** La lectura recién quitada de la cuenta, mientras se puede deshacer (ES-5). */
    val uncounted: StateFlow<FinishedBook?> = _uncounted.asStateFlow()

    fun uncount(reading: FinishedBook) {
        viewModelScope.launch {
            withContext(NonCancellable) { books.uncountFinished(reading) }
            _uncounted.value = reading
        }
    }

    fun onUncountedNoticeClosed(undo: Boolean) {
        val reading = _uncounted.getAndUpdate { null } ?: return
        if (undo) viewModelScope.launch { withContext(NonCancellable) { books.countFinished(reading) } }
    }

    /** Libros u horas de cada meta; null mientras cargan. */
    val goals: StateFlow<Map<GoalKind, Int>?> = goalSettings.goals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Lo escuchado también cuenta para las metas de tiempo (docs/08, M-16); null hasta leerlo. */
    val sumListening: StateFlow<Boolean?> = readerSettings.settings.map { it.sumListening }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _removedGoal = MutableStateFlow<Pair<GoalKind, Int>?>(null)

    /** La meta recién quitada, mientras se puede deshacer (ES-8). */
    val removedGoal: StateFlow<Pair<GoalKind, Int>?> = _removedGoal.asStateFlow()

    fun setGoal(kind: GoalKind, amount: Int) {
        // Deshacer ya no toca: pisaría la que se acaba de poner.
        _removedGoal.value = null
        viewModelScope.launch { withContext(NonCancellable) { goalSettings.set(kind, amount) } }
    }

    fun removeGoal(kind: GoalKind) {
        val amount = goals.value?.get(kind) ?: return
        viewModelScope.launch {
            withContext(NonCancellable) { goalSettings.set(kind, null) }
            _removedGoal.value = kind to amount
        }
    }

    fun onGoalNoticeClosed(undo: Boolean) {
        val (kind, amount) = _removedGoal.getAndUpdate { null } ?: return
        if (undo) setGoal(kind, amount)
    }
}

private const val STOP_TIMEOUT_MS = 5_000L
