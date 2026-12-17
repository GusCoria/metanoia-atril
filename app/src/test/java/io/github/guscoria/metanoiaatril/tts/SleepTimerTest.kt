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
}
