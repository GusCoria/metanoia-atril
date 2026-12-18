package io.github.guscoria.metanoiaatril.tts

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceOptionsTest {
    private val options = VoiceOptions(
        language = Locale.forLanguageTag("es-ES"),
        installed = listOf("es-MX", "fr-CA", "es-ES", "fr-FR").map { InstalledVoice(it, Locale.forLanguageTag(it)) },
        defaultVoiceId = "es-ES",
        canSpeak = true,
        pitchSupported = true,
    )

    @Test
    fun `en espanol ofrece solo Mexico y Estados Unidos, aunque el libro sea de Espana`() {
        val spanish = options.copy(installed = listOf("es-US", "es-ES", "fr-FR", "es-MX").map { InstalledVoice(it, Locale.forLanguageTag(it)) })
        assertEquals(listOf("es-MX", "es-US"), spanish.voices.map { it.id })
        assertEquals(listOf("es-MX"), options.voices.map { it.id })
    }

    @Test
    fun `sin voces de Mexico ni Estados Unidos ofrece las demas en espanol`() {
        val onlySpain = options.copy(installed = listOf("es-ES", "fr-FR").map { InstalledVoice(it, Locale.forLanguageTag(it)) })
        assertEquals(listOf("es-ES"), onlySpain.voices.map { it.id })
    }

    @Test
    fun `en otros idiomas primero la region del libro`() {
        val french = options.copy(language = Locale.forLanguageTag("fr-FR"))
        assertEquals(listOf("fr-FR", "fr-CA"), french.voices.map { it.id })
    }

    @Test
    fun `un fragmento usa una voz de su idioma y, si no hay, la principal`() {
        assertEquals("fr-FR", options.voiceFor(Locale.forLanguageTag("fr-FR"), chosenVoiceId = "es-MX"))
        assertEquals("fr-CA", options.voiceFor(Locale.forLanguageTag("fr"), chosenVoiceId = "es-MX"))
        assertEquals("es-MX", options.voiceFor(Locale.forLanguageTag("ja"), chosenVoiceId = "es-MX"))
        assertEquals("es-ES", options.voiceFor(Locale.forLanguageTag("ja"), chosenVoiceId = null))
    }
}
