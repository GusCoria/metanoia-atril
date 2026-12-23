package io.github.guscoria.metanoiaatril.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {
    private val timer = SleepTimer()

    @Test
    fun avisaUnaVezAlCumplirseLaDuracion() {
        timer.set(SleepLimit.Minutes(2))
        repeat(60) { assertFalse(timer.onSecondPlayed()) }
        assertEquals(SleepLimit.Minutes(1), timer.limit.value)
        repeat(59) { assertFalse(timer.onSecondPlayed()) }
        assertTrue(timer.onSecondPlayed())
        assertNull(timer.limit.value)
        assertFalse(timer.onSecondPlayed())
    }

    @Test
    fun soloAceptaMinutosDentroDelLimite() {
        assertEquals(listOf(1, 20, 180), listOf("1", "020", "180").map(::sleepMinutesOrNull))
        assertEquals(listOf(null, null, null, null), listOf("", "0", "181", "2a").map(::sleepMinutesOrNull))
    }

    @Test
    fun elFinalDelCapituloIgnoraElTiempoYRetroceder() {
        timer.set(SleepLimit.EndOfChapter)
        assertFalse(timer.onSecondPlayed())
        assertFalse(timer.onChapterChanged(from = 3, to = 2))
        assertTrue(timer.onChapterChanged(from = 2, to = 3))
        assertNull(timer.limit.value)
    }

    @Test
    fun cambiarDeCapituloNoAfectaALaDuracion() {
        timer.set(SleepLimit.Minutes(15))
        assertFalse(timer.onChapterChanged(from = 1, to = 2))
        assertEquals(SleepLimit.Minutes(15), timer.limit.value)
    }

    @Test
    fun recuerdaQueSeCumplioHastaSeguirAunqueSePongaOtro() {
        timer.set(SleepLimit.Minutes(1))
        repeat(59) { timer.onSecondPlayed() }
        assertFalse(timer.ended.value)
        timer.onSecondPlayed()
        assertTrue(timer.ended.value)
        timer.set(SleepLimit.EndOfChapter)
        assertTrue(timer.ended.value)
        timer.clearEnded()
        assertFalse(timer.ended.value)
        timer.onChapterChanged(from = 1, to = 2)
        assertTrue(timer.ended.value)
    }
}
