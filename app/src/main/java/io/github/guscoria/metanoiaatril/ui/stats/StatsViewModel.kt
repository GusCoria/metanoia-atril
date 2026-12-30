package io.github.guscoria.metanoiaatril.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.db.FinishedBook
import io.github.guscoria.metanoiaatril.data.reading.ReadingLog
import io.github.guscoria.metanoiaatril.data.reading.ReadingStats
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Estadísticas y la lista de libros terminados (docs/15, etapa 1). */
@HiltViewModel
class StatsViewModel @Inject constructor(log: ReadingLog, private val books: BookRepository) : ViewModel() {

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
}

private const val STOP_TIMEOUT_MS = 5_000L
