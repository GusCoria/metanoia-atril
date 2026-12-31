package io.github.guscoria.metanoiaatril.ui

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import io.github.guscoria.metanoiaatril.ui.stats.SPANISH

// Para TalkBack, con palabras: las voces no dicen «2 h 50» como «2 horas y 50 minutos», ni «1:43» como un tiempo (docs/15).
private val WORDS = MeasureFormat.getInstance(SPANISH, MeasureFormat.FormatWidth.WIDE)

/** «2 horas y 50 minutos», «0 minutos». */
internal fun spokenTime(minutes: Int): String = spoken(Measure(minutes / 60, MeasureUnit.HOUR), Measure(minutes % 60, MeasureUnit.MINUTE))

/** «1 minuto y 43 segundos». */
internal fun spokenPace(seconds: Int): String = spoken(Measure(seconds / 60, MeasureUnit.MINUTE), Measure(seconds % 60, MeasureUnit.SECOND))

private fun spoken(vararg parts: Measure): String =
    WORDS.formatMeasures(*parts.filter { it.number.toInt() > 0 }.ifEmpty { listOf(parts.last()) }.toTypedArray())
