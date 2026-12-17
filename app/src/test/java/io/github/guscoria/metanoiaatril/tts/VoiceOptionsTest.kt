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
    fun `ofrece solo las voces del idioma, primero las de la region del libro`() {
        assertEquals(listOf("es-ES", "es-MX"), options.voices.map { it.id })
    }

    @Test
    fun `un fragmento usa una voz de su idioma y, si no hay, la principal`() {
        assertEquals("fr-FR", options.voiceFor(Locale.forLanguageTag("fr-FR"), chosenVoiceId = "es-MX"))
        assertEquals("fr-CA", options.voiceFor(Locale.forLanguageTag("fr"), chosenVoiceId = "es-MX"))
        assertEquals("es-MX", options.voiceFor(Locale.forLanguageTag("ja"), chosenVoiceId = "es-MX"))
        assertEquals("es-ES", options.voiceFor(Locale.forLanguageTag("ja"), chosenVoiceId = null))
    }
}
