package io.github.guscoria.metanoiaatril.data.reading

import io.github.guscoria.metanoiaatril.data.db.FinishedBook
import io.github.guscoria.metanoiaatril.data.db.ReadingSessionEntity
import io.github.guscoria.metanoiaatril.data.db.SessionKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** El mes o el año que se ve en Estadísticas (docs/15, ES-1). [start]: su primer día. */
data class StatsPeriod(val start: LocalDate, val byYear: Boolean) {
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
)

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

    /** Cuánto va de la meta en el mes o el año de [today]. [sumListening]: el tiempo escuchado también cuenta (docs/08, M-16). */
    fun progress(kind: GoalKind, target: Int, today: LocalDate, sumListening: Boolean): GoalProgress {
        val now = of(StatsPeriod.of(today, kind.byYear))
        val done = when {
            !kind.ofTime -> now.finished.toLong()
            sumListening -> now.time.readMs + now.time.listenedMs
            else -> now.time.readMs
        }
        return GoalProgress(kind, target, done)
    }

    private fun List<ReadingSessionEntity>.time(): ReadingTime {
        val (read, listened) = partition { it.kind == SessionKind.READ }
        return ReadingTime(read.sumOf { it.durationMs }, listened.sumOf { it.durationMs })
    }

    private fun day(time: Long): LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
}
