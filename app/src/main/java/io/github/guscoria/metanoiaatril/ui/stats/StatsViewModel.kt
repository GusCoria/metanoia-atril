package io.github.guscoria.metanoiaatril.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.FinishedBook
import io.github.guscoria.metanoiaatril.data.reading.BookWords
import io.github.guscoria.metanoiaatril.data.reading.Goal
import io.github.guscoria.metanoiaatril.data.reading.Goals
import io.github.guscoria.metanoiaatril.data.reading.ReadingLog
import io.github.guscoria.metanoiaatril.data.reading.ReadingStats
import io.github.guscoria.metanoiaatril.data.reading.WordCounter
import io.github.guscoria.metanoiaatril.data.settings.GoalSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Estadísticas, los libros terminados, las metas y el ritmo de lectura (docs/15). */
@HiltViewModel
class StatsViewModel @Inject constructor(
    log: ReadingLog,
    private val books: BookRepository,
    private val goalSettings: GoalSettings,
    private val words: WordCounter,
    readerSettings: ReaderSettingsRepository,
) : ViewModel() {

    /** null mientras carga. */
    val stats: StateFlow<ReadingStats?> = combine(log.observeAll(), books.observeFinishedBooks()) { sessions, finished ->
        ReadingStats(sessions, finished, ZoneId.systemDefault())
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Los libros leídos, para el ritmo de cada uno; null mientras cargan. */
    val readBooks: StateFlow<List<BookEntity>?> = books.observeReadBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Se completa según se cuentan los libros; los ya contados salen enseguida (ES-16). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val bookWords: StateFlow<BookWords> = books.observeReadBooks()
        .distinctUntilChangedBy { read -> read.map { it.contentHash to it.fileUri } }
        .transformLatest { read ->
            val counted = mutableMapOf<String, Double>()
            read.forEach { book ->
                words.perPage(book)?.let {
                    counted[book.contentHash] = it
                    emit(BookWords(counted.toMap()))
                }
            }
            emit(BookWords(counted.toMap(), complete = true))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BookWords())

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

    /** null mientras cargan. */
    val goals: StateFlow<Goals?> = goalSettings.goals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Lo escuchado también cuenta para las metas de tiempo (docs/08, M-16); null hasta leerlo. */
    val sumListening: StateFlow<Boolean?> = readerSettings.settings.map { it.sumListening }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _removedGoal = MutableStateFlow<Pair<Goal, Int>?>(null)

    /** La meta recién quitada, mientras se puede deshacer (ES-8). */
    val removedGoal: StateFlow<Pair<Goal, Int>?> = _removedGoal.asStateFlow()

    fun setGoals(chosen: List<Goal>, amount: Int) {
        // Deshacer ya no toca: pisaría la que se acaba de poner.
        _removedGoal.value = null
        viewModelScope.launch { withContext(NonCancellable) { goalSettings.set(chosen, amount) } }
    }

    fun removeGoal(goal: Goal) {
        val amount = goals.value?.get(goal) ?: return
        viewModelScope.launch {
            withContext(NonCancellable) { goalSettings.remove(goal) }
            _removedGoal.value = goal to amount
        }
    }

    fun onGoalNoticeClosed(undo: Boolean) {
        val (goal, amount) = _removedGoal.getAndUpdate { null } ?: return
        if (undo) setGoals(listOf(goal), amount)
    }
}

private const val STOP_TIMEOUT_MS = 5_000L
