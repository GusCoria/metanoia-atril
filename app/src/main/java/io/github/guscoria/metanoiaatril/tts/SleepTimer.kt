package io.github.guscoria.metanoiaatril.tts

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Cuándo debe pausarse sola la lectura en voz alta (RF-TTS-007). */
sealed interface SleepLimit {
    data object EndOfChapter : SleepLimit

    /** Minutos de escucha que quedan, redondeados hacia arriba. */
    data class Minutes(val left: Int) : SleepLimit
}

/** Duraciones que se pueden escribir a mano (docs/08, M-33). */
val CUSTOM_SLEEP_MINUTES = 1..180

/** null si [text] no es un número de [CUSTOM_SLEEP_MINUTES]. */
fun sleepMinutesOrNull(text: String): Int? = text.toIntOrNull()?.takeIf { it in CUSTOM_SLEEP_MINUTES }

/** Temporizador de la lectura. Solo cuenta el tiempo escuchado: en pausa, se detiene. Al cumplirse, se quita. */
class SleepTimer {

    private val _limit = MutableStateFlow<SleepLimit?>(null)

    /** null: sin temporizador. */
    val limit: StateFlow<SleepLimit?> = _limit.asStateFlow()

    private val _ended = MutableStateFlow(false)

    /**
     * Pausó la voz y todavía no se ha seguido leyendo ni escuchando: el pie conserva lo escuchado (docs/08, M-30). Poner
     * otro temporizador no lo cambia.
     */
    val ended: StateFlow<Boolean> = _ended.asStateFlow()

    fun clearEnded() {
        _ended.value = false
    }

    private var secondsLeft = 0

    fun set(limit: SleepLimit?) {
        secondsLeft = (limit as? SleepLimit.Minutes)?.let { it.left * 60 } ?: 0
        _limit.value = limit
    }

    /** Descuenta un segundo escuchado. Devuelve true si se llegó al límite. */
    fun onSecondPlayed(): Boolean {
        if (_limit.value !is SleepLimit.Minutes) return false
        secondsLeft--
        _limit.value = if (secondsLeft > 0) SleepLimit.Minutes((secondsLeft + 59) / 60) else null
        if (secondsLeft == 0) _ended.value = true
        return secondsLeft == 0
    }

    /** La voz pasó de un capítulo a otro. Devuelve true si se llegó al límite; retroceder no cuenta. */
    fun onChapterChanged(from: Int, to: Int): Boolean {
        if (_limit.value != SleepLimit.EndOfChapter || to <= from) return false
        _limit.value = null
        _ended.value = true
        return true
    }
}
