package io.github.guscoria.metanoiaatril.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReaderSettingsTest {

    @Test
    fun `un ajuste de texto desactiva los estilos del libro`() {
        val changed = ReaderSettings(publisherStyles = true).withTextOverride { it.copy(lineHeight = 2.0) }
        assertEquals(2.0, changed.lineHeight, 0.0)
        assertFalse(changed.publisherStyles)
    }

    @Test
    fun `el resto de los valores no cambia`() {
        val original = ReaderSettings(theme = ReaderTheme.AMBER, fontSize = 1.4)
        val changed = original.withTextOverride { it.copy(justify = false) }
        assertEquals(original.copy(justify = false, publisherStyles = false), changed)
    }

    @Test
    fun `dejar de fijar la voz elegida vuelve a la del sistema sin tocar las demas`() {
        val settings = ReaderSettings(ttsVoices = mapOf("es" to "a", "fr" to "c"), pinnedVoices = setOf("a", "b", "c"))
        val changed = settings.withVoicePinned("a", pinned = false)
        assertEquals(setOf("b", "c"), changed.pinnedVoices)
        assertEquals(mapOf("fr" to "c"), changed.ttsVoices)
        assertEquals(settings.ttsVoices, settings.withVoicePinned("b", pinned = false).ttsVoices)
    }

    @Test
    fun `una voz sin nombre vuelve a su numero`() {
        val named = ReaderSettings().withVoiceName("a", " Lucía ")
        assertEquals(mapOf("a" to "Lucía"), named.voiceNames)
        assertEquals(emptyMap<String, String>(), named.withVoiceName("a", " ").voiceNames)
    }

    @Test
    fun `dejar de fijar o eliminar la letra en uso elige otra`() {
        val own = ReaderSettings().withFontName("mia.ttf", " Mía ").withFontPinned("mia.ttf", pinned = true).copy(font = "mia.ttf")
        assertEquals(mapOf("mia.ttf" to "Mía"), own.importedFonts)
        assertEquals(ReaderFont.ORIGINAL.name, own.withFontPinned("mia.ttf", pinned = false).font)
        assertEquals("mia.ttf", own.withFontPinned("SERIF", pinned = false).font)
        assertEquals(ReaderSettings(font = "SERIF"), own.withoutFont("mia.ttf", "SERIF"))
        assertEquals("SERIF", own.copy(font = "SERIF").withoutFont("mia.ttf", "ORIGINAL").font)
    }
}
