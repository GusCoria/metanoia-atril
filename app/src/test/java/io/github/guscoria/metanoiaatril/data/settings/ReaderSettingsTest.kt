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
}
