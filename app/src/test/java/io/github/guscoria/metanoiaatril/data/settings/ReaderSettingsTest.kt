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
}
