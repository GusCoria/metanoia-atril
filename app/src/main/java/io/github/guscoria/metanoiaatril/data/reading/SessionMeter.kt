package io.github.guscoria.metanoiaatril.data.reading

import kotlin.math.abs

/** Lo medido en una sesión hasta ahora. */
data class SessionProgress(val startedAt: Long, val durationMs: Long, val pages: Int)

/**
 * Mide una sesión de lectura o de escucha (docs/09). No usa un cronómetro: suma el tiempo entre un cambio de página y
 * el siguiente, y avisa a [save] cada vez. Así, si Android cierra la app, solo se pierde la página en curso.
 *
 * Un hueco de [IDLE_LIMIT_MS] o más no cuenta y empieza una sesión nueva: tanto si se dejó la misma página a la vista
 * como si se volvió más tarde a la app. Un hueco menor fuera de la app tampoco cuenta, pero continúa la sesión.
 *
 * Debe usarse desde un solo hilo.
 */
class SessionMeter(
    /** Reloj que no salta si cambia la hora del dispositivo. */
    private val elapsed: () -> Long,
    private val wallClock: () -> Long,
    private val save: (SessionProgress) -> Unit,
) {
    private var session: SessionProgress? = null
    private var lastActivity = 0L
    private var running = false

    private var page: Int? = null

    /** Página más avanzada desde el último salto: volver atrás y repetir páginas no las cuenta dos veces. */
    private var furthest = 0
    private var jumped = false

    fun resume() {
        if (running) return
        running = true
        val now = elapsed()
        if (session == null || now - lastActivity >= IDLE_LIMIT_MS) begin()
        lastActivity = now
    }

    fun suspend() {
        if (!running) return
        countTime()
        running = false
    }

    /** Cambió lo que se ve o se escucha. [newPage] es null si aún no se conoce. Parado, solo actualiza la posición. */
    fun onMoved(newPage: Int?) {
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
