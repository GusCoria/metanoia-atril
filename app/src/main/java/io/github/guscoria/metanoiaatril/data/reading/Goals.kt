package io.github.guscoria.metanoiaatril.data.reading

/** Libros o tiempo, por mes o por año: hay una meta de cada, como mucho (docs/15, ES-6). */
enum class GoalKind(val ofTime: Boolean, val byYear: Boolean) {
    BOOKS_MONTH(ofTime = false, byYear = false),
    BOOKS_YEAR(ofTime = false, byYear = true),
    TIME_MONTH(ofTime = true, byYear = false),
    TIME_YEAR(ofTime = true, byYear = true),
    ;

    companion object {
        fun of(ofTime: Boolean, byYear: Boolean) = entries.first { it.ofTime == ofTime && it.byYear == byYear }
    }
}

/** Libros u horas (ES-7). */
val GOAL_AMOUNTS = 1..999

/** Cuánto va de una meta de [target] libros u horas. [done]: libros o milisegundos. */
data class GoalProgress(val kind: GoalKind, val target: Int, val done: Long) {
    private val total: Long get() = if (kind.ofTime) target * HOUR_MS else target.toLong()

    val met: Boolean get() = done >= total

    /** De 0 a 1, aunque se pase de la meta (ES-8). */
    val fraction: Float get() = (done.toFloat() / total).coerceAtMost(1f)
}

private const val HOUR_MS = 3_600_000L
