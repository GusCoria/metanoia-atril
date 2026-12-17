package io.github.guscoria.metanoiaatril.data.reading

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionMeterTest {
    private var now = 0L
    private val saved = linkedMapOf<Long, SessionProgress>()
    private val meter = SessionMeter(elapsed = { now }, wallClock = { START + now }) { saved[it.startedAt] = it }

    private fun minutes(count: Int) {
        now += count * 60_000L
    }

    private fun session(index: Int) = saved.values.toList()[index]

    @Test
    fun `suma el tiempo y las paginas avanzadas`() {
        meter.resume()
        meter.onMoved(18)
        minutes(1)
        meter.onMoved(19)
        minutes(2)
        meter.onMoved(21)
        minutes(1)
        meter.suspend()
        assertEquals(listOf(SessionProgress(START, 4 * 60_000L, pages = 3)), saved.values.toList())
    }

    @Test
    fun `diez minutos en la misma pagina no cuentan y empieza otra sesion`() {
        meter.resume()
        meter.onMoved(1)
        minutes(3)
        meter.onMoved(2)
        minutes(10)
        meter.onMoved(3)
        minutes(1)
        meter.suspend()
        assertEquals(2, saved.size)
        assertEquals(SessionProgress(START, 3 * 60_000L, pages = 1), session(0))
        assertEquals(SessionProgress(START + 13 * 60_000L, 60_000L, pages = 1), session(1))
    }

    @Test
    fun `salir un rato corto continua la sesion sin contar ese rato`() {
        meter.resume()
        meter.onMoved(1)
        minutes(2)
        meter.suspend()
        minutes(5)
        meter.resume()
        minutes(2)
        meter.suspend()
        assertEquals(SessionProgress(START, 4 * 60_000L, pages = 0), saved.values.single())
    }

    @Test
    fun `volver mucho despues empieza otra sesion`() {
        meter.resume()
        minutes(2)
        meter.suspend()
        minutes(60)
        meter.resume()
        minutes(1)
        meter.suspend()
        assertEquals(listOf(2 * 60_000L, 60_000L), saved.values.map { it.durationMs })
    }

    @Test
    fun `saltar no cuenta paginas y repetirlas no las cuenta dos veces`() {
        meter.resume()
        meter.onMoved(10)
        minutes(1)
        meter.onMoved(11)
        meter.onMoved(10)
        meter.onMoved(11)
        assertEquals(1, session(0).pages)
        meter.onJump()
        meter.onMoved(14) // Salto corto desde el índice.
        assertEquals(1, session(0).pages)
        meter.onMoved(300) // Enlace interno, sin aviso.
        assertEquals(1, session(0).pages)
        meter.onMoved(301)
        assertEquals(2, session(0).pages)
    }

    @Test
    fun `parado no cuenta nada y las paginas que pasa la voz no son leidas`() {
        meter.onMoved(1)
        meter.resume()
        minutes(1)
        meter.suspend()
        meter.onMoved(2)
        meter.onMoved(5)
        meter.resume()
        meter.onMoved(6)
        assertEquals(SessionProgress(START, 60_000L, pages = 1), saved.values.single())
    }

    @Test
    fun `sin tiempo medido no se guarda nada`() {
        meter.resume()
        meter.onMoved(null)
        meter.suspend()
        assertTrue(saved.isEmpty())
    }

    private companion object {
        const val START = 1_000_000L
    }
}
