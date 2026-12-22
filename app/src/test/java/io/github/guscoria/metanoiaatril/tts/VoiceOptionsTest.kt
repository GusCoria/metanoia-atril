package io.github.guscoria.metanoiaatril.tts

import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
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
        assertEquals(listOf("es-MX", "es-US"), spanish.offered().map { it.id })
        assertEquals(listOf("es-MX"), options.offered().map { it.id })
    }

    @Test
    fun `sin voces de Mexico ni Estados Unidos ofrece las demas en espanol`() {
        val onlySpain = options.copy(installed = listOf("es-ES", "fr-FR").map { InstalledVoice(it, Locale.forLanguageTag(it)) })
        assertEquals(listOf("es-ES"), onlySpain.offered().map { it.id })
    }

    @Test
    fun `el numero de una voz no depende de la region del libro`() {
        val fromFrance = options.copy(language = Locale.forLanguageTag("fr-FR"))
        val fromCanada = options.copy(language = Locale.forLanguageTag("fr-CA"))
        assertEquals(listOf("fr-CA", "fr-FR"), fromFrance.offered().map { it.id })
        assertEquals(fromFrance.offered(), fromCanada.offered())
    }

    @Test
    fun `Ajustes agrupa por idioma las mismas voces que ofrece el lector`() {
        val groups = options.installed.byLanguage(emptySet())
        assertEquals(listOf(listOf("es-MX"), listOf("fr-CA", "fr-FR")), groups.map { voices -> voices.map { it.id } })
        assertEquals(options.offered(), groups.first())
    }

    @Test
    fun `un idioma con codigo de tres letras es el mismo`() {
        val mixed = listOf(InstalledVoice("a", Locale.forLanguageTag("spa-MX")), InstalledVoice("b", Locale.forLanguageTag("es-ES")))
        assertEquals(listOf(listOf("a")), mixed.byLanguage(emptySet()).map { voices -> voices.map { it.id } })
    }

    @Test
    fun `sin frase de prueba se lee el nombre del idioma`() {
        assertEquals("En un lugar de la Mancha, de cuyo nombre no quiero acordarme…", sampleFor(Locale.forLanguageTag("es-MX")))
        assertEquals("Deutsch", sampleFor(Locale.forLanguageTag("de-DE")))
    }

    @Test
    fun `un fragmento usa una voz de su idioma y, si no hay, la principal`() {
        assertEquals("fr-FR", options.voiceFor(Locale.forLanguageTag("fr-FR"), chosenVoiceId = "es-MX"))
        assertEquals("fr-CA", options.voiceFor(Locale.forLanguageTag("fr"), chosenVoiceId = "es-MX"))
        assertEquals("es-MX", options.voiceFor(Locale.forLanguageTag("ja"), chosenVoiceId = "es-MX"))
        assertEquals("es-ES", options.voiceFor(Locale.forLanguageTag("ja"), chosenVoiceId = null))
    }

    @Test
    fun `una voz fijada de otra region sale al final`() {
        assertEquals(listOf("es-MX", "es-ES"), options.installed.ofLanguage(options.language, setOf("es-ES")).map { it.id })
    }

    @Test
    fun `la voz generica solo sale si es la unica de su region o si se conserva`() {
        val us = Locale.forLanguageTag("es-US")
        val voices = listOf(InstalledVoice("es-US-language", us, generic = true), InstalledVoice("es-us-x-esc-local", us))
        assertEquals(listOf("es-us-x-esc-local"), voices.ofLanguage(us, emptySet()).map { it.id })
        assertEquals(listOf("es-us-x-esc-local", "es-US-language"), voices.ofLanguage(us, setOf("es-US-language")).map { it.id })
        assertEquals(listOf("es-US-language"), voices.take(1).ofLanguage(us, emptySet()).map { it.id })
    }

    @Test
    fun `dejar de mostrar todas las fijadas suelta las voces de otro idioma`() {
        val chosen = ReaderSettings(ttsVoices = mapOf("es" to "fr-FR", "fr" to "fr-CA", "de" to "desinstalada"), showAllPinned = true)
        assertEquals(chosen.ttsVoices, chosen.withShowAllPinned(true, options.installed).ttsVoices)
        val off = chosen.withShowAllPinned(false, options.installed)
        assertEquals(mapOf("fr" to "fr-CA", "de" to "desinstalada"), off.ttsVoices)
        assertEquals(false, off.showAllPinned)
    }

    private fun VoiceOptions.offered() = installed.ofLanguage(language, emptySet())
}
