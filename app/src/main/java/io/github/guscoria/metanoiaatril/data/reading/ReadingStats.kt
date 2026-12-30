package io.github.guscoria.metanoiaatril.data.reading

import io.github.guscoria.metanoiaatril.data.db.FinishedBook
import io.github.guscoria.metanoiaatril.data.db.ReadingSessionEntity
import io.github.guscoria.metanoiaatril.data.db.SessionKind
import java.io.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** El mes o el año que se ve en Estadísticas (docs/15, ES-1). [start]: su primer día. */
data class StatsPeriod(val start: LocalDate, val byYear: Boolean) : Serializable {
    /** El primer día del siguiente. */
    val end: LocalDate get() = if (byYear) start.plusYears(1) else start.plusMonths(1)

    operator fun contains(day: LocalDate) = day >= start && day < end

    companion object {
        /** El que contiene [day]. */
        fun of(day: LocalDate, byYear: Boolean) = StatsPeriod(if (byYear) day.withDayOfYear(1) else day.withDayOfMonth(1), byYear)
    }
}

/** Lo leído y lo escuchado van siempre por separado (docs/08, M-16). */
data class ReadingTime(val readMs: Long, val listenedMs: Long)

data class PeriodStats(
    val time: ReadingTime,
    /** Solo las leídas: las que pasa la voz no cuentan (ES-3). */
    val pages: Int,
    val finished: Int,
    /** Un valor por día; vacío en un año. */
    val days: List<ReadingTime>,
    /** Libros terminados cada mes; vacío en un mes. */
    val months: List<Int>,
) {
    /** Cuánto va de una meta de [target] libros u horas. [sumListening]: el tiempo escuchado también cuenta (docs/08, M-16). */
    fun progress(ofTime: Boolean, target: Int, sumListening: Boolean) = GoalProgress(
        ofTime,
        target,
        done = when {
            !ofTime -> finished.toLong()
            sumListening -> time.readMs + time.listenedMs
            else -> time.readMs
        },
    )
}

/** El ritmo de lectura, sin la voz (docs/15, ES-16); null lo que no se sabe. [counting]: faltan palabras por contar. */
data class Pace(val msPerPage: Long?, val wordsPerMinute: Int?, val counting: Boolean)

/** Por debajo de esto por página no se lee, se hojea: serían más de 1500 palabras por minuto. */
private const val SKIMMED_MS = 10_000L

/** Lo que enseña Estadísticas (docs/15). Una sesión pertenece entera al día en que empezó (docs/09), en la hora de [zone]. */
class ReadingStats(sessions: List<ReadingSessionEntity>, finished: List<FinishedBook>, private val zone: ZoneId) {
    private val sessions = sessions.map { day(it.startedAt) to it }
    private val finished = finished.map { day(it.readAt) to it }

    /** null si todavía no hay nada que contar. */
    val firstDay: LocalDate? = (this.sessions.map { it.first } + this.finished.map { it.first }).minOrNull()

    fun finishedIn(period: StatsPeriod): List<FinishedBook> = finished.filter { it.first in period }.map { it.second }

    fun of(period: StatsPeriod): PeriodStats {
        val inPeriod = sessions.filter { it.first in period }
        val finishedDays = finished.map { it.first }.filter { it in period }
        val byDay = inPeriod.groupBy({ it.first }, { it.second })
        return PeriodStats(
            time = inPeriod.map { it.second }.time(),
            pages = inPeriod.sumOf { (_, session) -> if (session.kind == SessionKind.READ) session.pages else 0 },
            finished = finishedDays.size,
            days = if (period.byYear) emptyList() else List(period.start.lengthOfMonth()) { byDay[period.start.plusDays(it.toLong())].orEmpty().time() },
            months = if (period.byYear) List(12) { month -> finishedDays.count { it.monthValue == month + 1 } } else emptyList(),
        )
    }

    /** El ritmo en [period], de todos los libros o solo de [book]. */
    fun pace(period: StatsPeriod, words: BookWords, book: String? = null): Pace {
        val read = readIn(period).filter { book == null || it.bookHash == book }
        val pages = read.sumOf { it.pages }
        val counted = read.filter { it.bookHash in words.perPage }
        val countedMs = counted.sumOf { it.durationMs }
        val countedWords = counted.sumOf { it.pages * words.perPage.getValue(it.bookHash) }
        return Pace(
            msPerPage = if (pages > 0) read.sumOf { it.durationMs } / pages else null,
            wordsPerMinute = if (countedMs > 0 && countedWords > 0) (countedWords * 60_000 / countedMs).roundToInt() else null,
            counting = !words.complete && counted.size < read.size,
        )
    }

    /** Las huellas de los libros de los que se pasó alguna página en [period], primero los más leídos. */
    fun booksReadIn(period: StatsPeriod): List<String> = readIn(period).groupBy { it.bookHash }
        .filterValues { sessions -> sessions.any { it.pages > 0 } }
        .entries.sortedByDescending { (_, sessions) -> sessions.sumOf { it.durationMs } }.map { it.key }

    /** Sin las sesiones de pasar páginas deprisa: buscar por dónde se iba no es leer, y falsearía la media. */
    private fun readIn(period: StatsPeriod) = sessions
        .filter { (day, session) -> session.kind == SessionKind.READ && day in period && session.durationMs >= session.pages * SKIMMED_MS }
        .map { it.second }

    private fun List<ReadingSessionEntity>.time(): ReadingTime {
        val (read, listened) = partition { it.kind == SessionKind.READ }
        return ReadingTime(read.sumOf { it.durationMs }, listened.sumOf { it.durationMs })
    }

    private fun day(time: Long): LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
}
