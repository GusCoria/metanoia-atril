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

    @Test
    fun `pausado a mano no cuenta y otro toque sigue la misma sesion`() {
        meter.resume()
        meter.onMoved(1)
        minutes(3)
        meter.togglePause()
        minutes(5)
        assertEquals(ReadingClock(3, pages = 0, paused = true), meter.clock())
        meter.togglePause()
        minutes(2)
        assertEquals(ReadingClock(5, pages = 0, paused = false), meter.clock())
        meter.suspend()
        assertEquals(SessionProgress(START, 5 * 60_000L, pages = 0), saved.values.single())
    }

    @Test
    fun `pasar de pagina reanuda y cuenta esa pagina`() {
        meter.resume()
        meter.onMoved(18)
        minutes(1)
        meter.togglePause()
        minutes(1)
        meter.onMoved(18) // Se repagina: sigue en la misma.
        assertTrue(meter.clock().paused)
        meter.onMoved(19)
        assertEquals(ReadingClock(1, pages = 1, paused = false), meter.clock())
    }

    @Test
    fun `saltar no reanuda pero pasar de pantalla si`() {
        meter.resume()
        meter.onMoved(18)
        minutes(1)
        meter.togglePause()
        meter.onJump()
        meter.onScreenTurned()
        meter.onMoved(20)
        meter.onMoved(300) // Enlace interno, sin aviso.
        assertTrue(meter.clock().paused)
        meter.onScreenTurned()
        assertEquals(false, meter.clock().paused)
    }

    @Test
    fun `la pausa a mano sobrevive a la voz y a salir de la app`() {
        meter.resume()
        meter.onMoved(1)
        minutes(1)
        meter.togglePause()
        meter.suspend()
        meter.onMoved(2) // La pasa la voz.
        meter.resume()
        minutes(1)
        assertEquals(ReadingClock(1, pages = 0, paused = true), meter.clock())
    }

    @Test
    fun `a los diez minutos se enseña en pausa y un toque empieza otra sesion`() {
        meter.resume()
        meter.onMoved(1)
        minutes(3)
        meter.onMoved(2)
        minutes(10)
        assertEquals(ReadingClock(3, pages = 1, paused = true), meter.clock())
        meter.togglePause()
        minutes(1)
        assertEquals(ReadingClock(1, pages = 0, paused = false), meter.clock())
    }

    @Test
    fun `con inicio manual no cuenta nada hasta empezar`() {
        meter.arm(manual = true)
        meter.resume()
        meter.onMoved(1)
        minutes(3)
        meter.onMoved(2)
        meter.onScreenTurned()
        assertEquals(ReadingClock(0, pages = 0, paused = false, waiting = true), meter.clock())
        assertTrue(saved.isEmpty())
        meter.togglePause()
        minutes(2)
        meter.onMoved(3)
        assertEquals(ReadingClock(2, pages = 1, paused = false), meter.clock())
        // Una vez empezado, pasar de página reanuda como en automático.
        meter.togglePause()
        meter.onMoved(4)
        assertEquals(false, meter.clock().paused)
    }

    @Test
    fun `la voz no reanuda sola una pausa y volver a empezarla si`() {
        voice.arm(manual = false)
        voice.resume()
        voice.onMoved(1)
        minutes(1)
        voice.togglePause()
        minutes(1)
        voice.onMoved(2)
        assertEquals(ReadingClock(1, pages = 0, paused = true), voice.clock())
        voice.suspend()
        voice.arm(manual = false)
        voice.resume()
        minutes(1)
        assertEquals(ReadingClock(2, pages = 0, paused = false), voice.clock())
    }

    private val joint = JointSession()
    private val savedVoice = linkedMapOf<Long, SessionProgress>()
    private val voice = SessionMeter(elapsed = { now }, wallClock = { START + now }, resumesOnTurn = false) { savedVoice[it.startedAt] = it }

    private fun join() {
        meter.joint = joint
        voice.joint = joint
    }

    /** La voz va página a página, una por minuto. */
    private fun listen(from: Int, minutes: Int) {
        voice.resume()
        meter.suspend()
        voice.onMoved(from)
        repeat(minutes) {
            minutes(1)
            voice.onMoved(from + it + 1)
        }
        meter.resume()
        voice.suspend()
    }

    @Test
    fun `sumados, el tiempo no se reinicia al escuchar mas de diez minutos y se guardan aparte`() {
        join()
        meter.resume()
        meter.onMoved(1)
        minutes(5)
        meter.onMoved(2)
        listen(from = 2, minutes = 20)
        assertEquals(ReadingClock(25, pages = 21, paused = false), meter.clock())
        assertEquals(25, voice.clock().minutes)
        minutes(3)
        meter.onJump()
        meter.onMoved(21) // El lector va una por detrás de la voz: la 22 ya está contada.
        meter.onMoved(22)
        assertEquals(21, meter.clock().pages)
        meter.onMoved(23)
        assertEquals(22, meter.clock().pages)
        meter.suspend()
        assertEquals(28, meter.clock().minutes)
        assertEquals(listOf(5 * 60_000L, 3 * 60_000L), saved.values.map { it.durationMs })
        assertEquals(listOf(20 * 60_000L), savedVoice.values.map { it.durationMs })
    }

    @Test
    fun `sumados, vuelve a cero tras diez minutos sin leer ni escuchar`() {
        join()
        meter.resume()
        listen(from = 1, minutes = 4)
        meter.suspend()
        minutes(9)
        meter.resume()
        assertEquals(4, meter.clock().minutes)
        minutes(12)
        assertEquals(ReadingClock(4, pages = 4, paused = true), meter.clock())
        meter.suspend()
        listen(from = 5, minutes = 1)
        assertEquals(ReadingClock(1, pages = 1, paused = false), meter.clock())
    }

    @Test
    fun `sumados, la pausa a mano vale para los dos hasta pasar de pagina`() {
        join()
        voice.arm(manual = false)
        meter.resume()
        meter.onMoved(1)
        minutes(2)
        meter.togglePause()
        voice.arm(manual = false) // Empieza la voz: sigue en pausa.
        listen(from = 1, minutes = 15)
        assertEquals(ReadingClock(2, pages = 0, paused = true), meter.clock())
        meter.onMoved(2)
        minutes(1)
        assertEquals(ReadingClock(3, pages = 1, paused = false), meter.clock())
        listen(from = 2, minutes = 1)
        assertEquals(4, voice.clock().minutes)
    }

    @Test
    fun `sumados, un solo Empezar y con tiempo ya contado se ensena en pausa`() {
        join()
        meter.arm(manual = true)
        meter.resume()
        assertTrue(meter.clock().waiting)
        listen(from = 1, minutes = 3) // La voz, en automático.
        assertEquals(ReadingClock(3, pages = 3, paused = true), meter.clock())
        minutes(1)
        meter.togglePause()
        minutes(1)
        assertEquals(ReadingClock(4, pages = 3, paused = false), meter.clock())
        voice.arm(manual = true) // Ya se empezó: no lo vuelve a pedir.
        listen(from = 4, minutes = 1)
        assertEquals(5, meter.clock().minutes)
    }

    @Test
    fun `desde una hora el tiempo se escribe en horas`() {
        val times = listOf(0, 59, 60, 65, 119, 120, 605).map { ReadingClock(it, pages = 0, paused = false).time }
        assertEquals(listOf("0 min", "59 min", "1 h", "1 h 05", "1 h 59", "2 h", "10 h 05"), times)
    }

    private companion object {
        const val START = 1_000_000L
    }
}
