package io.github.guscoria.metanoiaatril.data.backup

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupNameTest {
    private val date = LocalDateTime.of(2026, 12, 3, 9, 5)

    @Test
    fun `la fecha se recupera del nombre`() {
        assertEquals("Atril 2026-12-03 09.05.zip", backupName(date))
        assertEquals(date, backupDate(backupName(date)))
        // Android añade el número si ya hay otra del mismo minuto.
        assertEquals(date, backupDate("Atril 2026-12-03 09.05 (1).zip"))
    }

    @Test
    fun `una manual y una automática no se confunden`() {
        assertEquals(date, automaticDate(automaticName(date)))
        assertNull(backupDate(automaticName(date)))
        assertNull(automaticDate(backupName(date)))
    }

    @Test
    fun `lo que no es una copia terminada no sale en la lista`() {
        listOf(
            "Atril 2026-12-03 09.05.zip.parcial",
            "Atril 2026-13-03 09.05.zip",
            "Atril.zip",
            "Fotos 2026-12-03 09.05.zip",
            "Niebla.epub",
            "",
        ).forEach { assertNull(it, backupDate(it)) }
    }
}
