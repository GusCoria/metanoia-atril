package io.github.guscoria.metanoiaatril.data.reading

import kotlin.math.abs

/** Lo medido en una sesión hasta ahora. */
data class SessionProgress(val startedAt: Long, val durationMs: Long, val pages: Int)

/** Lo que enseña el cronómetro del lector. [paused] vale tanto para la pausa a mano como para la de los diez minutos. */
data class ReadingClock(
    val minutes: Int,
    val pages: Int,
    val paused: Boolean,
    /** Inicio manual: espera a «Empezar» (docs/08, M-20). */
    val waiting: Boolean = false,
) {
    /** «12 min», «1 h», «1 h 05» (docs/08, M-22). */
    val time: String
        get() {
            val hours = minutes / 60
            val rest = minutes % 60
            return when {
                hours == 0 -> "$minutes min"
                rest == 0 -> "$hours h"
                else -> "$hours h ${rest.toString().padStart(2, '0')}"
            }
        }
}

/**
 * Mide una sesión de lectura o de escucha (docs/09). No usa un cronómetro: suma el tiempo entre un cambio de página y
 * el siguiente, y avisa a [save] cada vez. Así, si Android cierra la app, solo se pierde la página en curso.
 *
 * Un hueco de [IDLE_LIMIT_MS] o más no cuenta y empieza una sesión nueva: tanto si se dejó la misma página a la vista
 * como si se volvió más tarde a la app. Un hueco menor fuera de la app tampoco cuenta, pero continúa la sesión.
 *
 * También se pausa a mano ([togglePause]); pasar de página la reanuda, por si se olvidó (docs/08, M-19), salvo si
 * [resumesOnTurn] es false: la voz pasa las páginas sola.
 *
 * Debe usarse desde un solo hilo.
 */
class SessionMeter(
    /** Reloj que no salta si cambia la hora del dispositivo. */
    private val elapsed: () -> Long,
    private val wallClock: () -> Long,
    private val resumesOnTurn: Boolean = true,
    private val save: (SessionProgress) -> Unit,
) {
    private var session: SessionProgress? = null
    private var lastActivity = 0L
    private var running = false

    /** Se está leyendo o escuchando, aunque el usuario haya pausado el cronómetro. */
    private var active = false
    private var paused = false
    private var waiting = false

    private var page: Int? = null

    /** Página más avanzada desde el último salto: volver atrás y repetir páginas no las cuenta dos veces. */
    private var furthest = 0
    private var jumped = false

    /** Se abre el libro o empieza la voz: con inicio [manual] no se cuenta nada hasta [togglePause]. */
    fun arm(manual: Boolean) {
        waiting = manual
        paused = false
    }

    fun resume() {
        active = true
        if (!paused && !waiting) start()
    }

    fun suspend() {
        active = false
        stop()
    }

    /** Empieza, pausa a mano o reanuda. Si ya se había parado por los diez minutos, reanuda con una sesión nueva. */
    fun togglePause() {
        if (paused || waiting) {
            waiting = false
            unpause()
        } else if (isIdle()) {
            countTime()
        } else {
            paused = true
            stop()
        }
    }

    /** Se pasó de pantalla dentro del capítulo: puede no cambiar la página del libro, que es de tamaño fijo. */
    fun onScreenTurned() {
        if (resumesOnTurn && active && !waiting && !jumped) unpause()
    }

    fun clock(): ReadingClock {
        val idle = isIdle()
        val current = if (running && !idle) elapsed() - lastActivity else 0L
        val minutes = ((session?.durationMs ?: 0L) + current) / 60_000L
        return ReadingClock(minutes.toInt(), session?.pages ?: 0, paused || idle, waiting)
    }

    private fun isIdle() = running && elapsed() - lastActivity >= IDLE_LIMIT_MS

    private fun unpause() {
        paused = false
        if (active) start()
    }

    private fun start() {
        if (running) return
        running = true
        val now = elapsed()
        if (session == null || now - lastActivity >= IDLE_LIMIT_MS) begin()
        lastActivity = now
    }

    private fun stop() {
        if (!running) return
        countTime()
        running = false
    }

    /** Cambió lo que se ve o se escucha. [newPage] es null si aún no se conoce. Parado, solo actualiza la posición. */
    fun onMoved(newPage: Int?) {
        val previous = page
        if (newPage != null && previous != null && newPage != previous && abs(newPage - previous) <= MAX_STEP) onScreenTurned()
        if (running) countTime()
        if (newPage == null) return
        val from = page
        page = newPage
        // Un cambio grande sin aviso es un enlace interno del libro.
        if (!running || jumped || from == null || abs(newPage - from) > MAX_STEP) {
            jumped = false
            furthest = newPage
        } else if (newPage > furthest) {
            session = session?.let { it.copy(pages = it.pages + newPage - furthest) }
            furthest = newPage
            saveIfCounted()
        }
    }

    /** El próximo cambio de página es un salto (índice, marca, barra de progreso): no son páginas leídas. */
    fun onJump() {
        jumped = true
    }

    private fun begin() {
        session = SessionProgress(wallClock(), durationMs = 0, pages = 0)
    }

    private fun countTime() {
        val now = elapsed()
        val gap = now - lastActivity
        lastActivity = now
        if (gap >= IDLE_LIMIT_MS) {
            begin()
        } else {
            session = session?.let { it.copy(durationMs = it.durationMs + gap) }
            saveIfCounted()
        }
    }

    private fun saveIfCounted() {
        session?.takeIf { it.durationMs > 0 }?.let(save)
    }

    companion object {
        const val IDLE_LIMIT_MS = 10 * 60_000L

        /** Páginas de unos 1024 caracteres que puede avanzar una sola pantalla grande con letra pequeña. */
        const val MAX_STEP = 10
    }
}
