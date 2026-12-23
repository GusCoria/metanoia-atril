package io.github.guscoria.metanoiaatril.data.reading

/**
 * Lo leído y lo escuchado con el libro abierto, sumados para el pie (docs/08, M-31). La comparten sus dos [SessionMeter],
 * que siguen guardando cada uno lo suyo. Vuelve a cero tras [SessionMeter.IDLE_LIMIT_MS] sin leer ni escuchar.
 */
class JointSession {
    var durationMs = 0L
        private set
    var pages = 0
        private set

    /** Una sola pausa a mano y un solo «Empezar» para leer y escuchar. */
    var paused = false
    var started = false

    private var lastActivity = 0L

    /** Se está leyendo o escuchando, aunque el cronómetro esté en pausa o sin empezar. */
    fun touch(now: Long) {
        if (now - lastActivity >= SessionMeter.IDLE_LIMIT_MS) {
            durationMs = 0
            pages = 0
        }
        lastActivity = now
    }

    fun addTime(ms: Long, now: Long) {
        durationMs += ms
        lastActivity = now
    }

    private var lastPage = 0

    /** De [from], sin contarla, a [to]. Una página que acaba de sumar la voz no se cuenta otra vez al pasarla a mano. */
    fun addPages(from: Int, to: Int) {
        pages += to - if (lastPage in from..to) lastPage else from
        lastPage = to
    }
}
