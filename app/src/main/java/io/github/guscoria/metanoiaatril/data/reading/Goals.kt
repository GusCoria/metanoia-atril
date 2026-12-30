package io.github.guscoria.metanoiaatril.data.reading

import java.io.Serializable
import java.time.LocalDate

/** Una meta de libros o de tiempo, para un mes o para un año (docs/15, ES-11 a ES-14). */
data class Goal(val ofTime: Boolean, val period: StatsPeriod) : Serializable

/**
 * Las metas guardadas: libros u horas de cada una. La del año se guarda en el año en que se pone y vale también para los
 * siguientes; un 0 dice que desde ese año ya no hay. Así, cambiarla no altera lo que se cumplió en los años pasados.
 */
data class Goals(private val saved: Map<Goal, Int>) {
    /** null: sin meta. */
    operator fun get(goal: Goal): Int? {
        if (!goal.period.byYear) return saved[goal]
        return saved.filterKeys { it.ofTime == goal.ofTime && it.period.byYear && it.period.start <= goal.period.start }
            .maxByOrNull { it.key.period.start }?.value?.takeIf { it > 0 }
    }

    /** Las de [period]: primero la de libros. */
    fun of(period: StatsPeriod): List<Goal> = listOf(Goal(false, period), Goal(true, period)).filter { this[it] != null }

    /** Los meses con alguna meta, por orden. */
    val months: List<StatsPeriod> = saved.keys.map { it.period }.filter { !it.byYear }.distinct().sortedBy { it.start }

    /** Los meses y los años terminados con metas (ES-18): lo más nuevo arriba y, en cada año, primero la del año entero. */
    fun past(today: LocalDate): List<StatsPeriod> {
        val firstYear = saved.keys.filter { it.period.byYear }.minOfOrNull { it.period.start.year } ?: today.year
        val years = (firstYear until today.year).map { StatsPeriod(LocalDate.of(it, 1, 1), byYear = true) }.filter { of(it).isNotEmpty() }
        return (years + months.filter { it.end <= today })
            .sortedWith(compareByDescending<StatsPeriod> { it.start.year }.thenByDescending { it.byYear }.thenByDescending { it.start })
    }

    val isEmpty: Boolean get() = saved.values.all { it == 0 }
}

/** Libros u horas (ES-7). */
val GOAL_AMOUNTS = 1..999

/** Cuánto va de una meta de [target] libros u horas. [done]: libros o milisegundos. */
data class GoalProgress(val ofTime: Boolean, val target: Int, val done: Long) {
    private val total: Long get() = if (ofTime) target * HOUR_MS else target.toLong()

    val met: Boolean get() = done >= total

    /** De 0 a 1, aunque se pase de la meta (ES-8). */
    val fraction: Float get() = (done.toFloat() / total).coerceAtMost(1f)
}

private const val HOUR_MS = 3_600_000L
