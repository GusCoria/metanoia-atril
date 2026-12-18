package io.github.guscoria.metanoiaatril.data.note

import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Nota que se exporta, con los nombres de sus etiquetas. */
data class ExportedNote(val note: NoteEntity, val tags: List<String>)

/**
 * Exportación a Markdown (RF-NOT-021, docs/10 N-15). Los nombres de los datos van en español y fijos en el código, no en
 * los recursos: son parte del formato, que servirá para importar (RF-NOT-022).
 */
object NoteExport {

    /** Una nota empieza por su título y no lleva índice; varias, índice y un encabezado por nota. */
    fun markdown(notes: List<ExportedNote>, zone: ZoneId = ZoneId.systemDefault()): String {
        if (notes.size == 1) return section(notes.single(), "#", zone)
        val titles = notes.map { title(it.note) }
        val anchors = anchors(titles)
        val index = titles.indices.joinToString("\n") { "- [${escape(titles[it])}](#${anchors[it]})" }
        return (listOf(index) + notes.map { section(it, "##", zone) }).joinToString("\n\n")
    }

    /** El de la nota si es una, `notas.md` si son varias. */
    fun fileName(notes: List<ExportedNote>): String {
        val name = notes.singleOrNull()?.let { title(it.note) }?.replace(UNSAFE_IN_FILE_NAME, " ")?.trim()?.take(MAX_NAME)
        return "${name?.ifBlank { null } ?: "notas"}.md"
    }

    private fun section(exported: ExportedNote, heading: String, zone: ZoneId): String {
        val note = exported.note
        val quote = note.quote?.trim()?.takeIf(String::isNotEmpty)?.lines()?.joinToString("\n") { "> ${escape(it)}".trimEnd() }
        return listOfNotNull(
            "$heading ${escape(title(note))}",
            quote,
            note.content.trim().takeIf(String::isNotEmpty),
            // Con "*": el texto escribe sus listas con "-", y Markdown uniría las dos si llevaran el mismo signo.
            details(exported, zone).joinToString("\n") { (name, value) -> "* $name: $value" },
        ).joinToString("\n\n")
    }

    /** Los datos vacíos se omiten. La página solo vale en el libro donde se creó la nota (RF-NOT-006). */
    private fun details(exported: ExportedNote, zone: ZoneId): List<Pair<String, String>> {
        val note = exported.note
        val created = date(note.createdAt, zone)
        val modified = date(note.modifiedAt, zone).takeIf { it != created }
        val original = if (note.bookTitle != null && !note.inOriginalBook) listOfNotNull(note.bookTitle, note.chapter).joinToString(" · ") else null
        return listOfNotNull(
            note.linkedBookTitle?.let { "Libro" to it },
            note.linkedBookAuthors?.let { "Autor" to it },
            note.linkedChapter?.let { "Capítulo" to it },
            note.page?.takeIf { note.inOriginalBook }?.let { "Página" to it.toString() },
            original?.let { "Original" to it },
            exported.tags.takeIf { it.isNotEmpty() }?.let { "Etiquetas" to it.joinToString(", ") },
            "Creada" to created,
            modified?.let { "Modificada" to it },
        ).map { (name, value) -> name to escape(value) }
    }

    /** Las notas sin título llevan el automático (docs/10, N-5). */
    private fun title(note: NoteEntity): String =
        note.title.ifBlank { autoTitle(note.quote ?: NoteMarkdown.plainText(note.content)) }.ifBlank { "Nota" }

    private fun date(time: Long, zone: ZoneId) = DATE.format(Instant.ofEpochMilli(time).atZone(zone))

    /**
     * Anclas de los encabezados como las hacen GitHub y la mayoría de editores: minúsculas, sin puntuación, guiones
     * en lugar de espacios y un número si se repiten.
     */
    internal fun anchors(titles: List<String>): List<String> {
        val seen = mutableMapOf<String, Int>()
        return titles.map { title ->
            val base = Normalizer.normalize(title.lowercase(), Normalizer.Form.NFC)
                .filter { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '_' }
                .replace(' ', '-')
            val count = seen.merge(base, 1, Int::plus)!! - 1
            if (count == 0) base else "$base-$count"
        }
    }

    /** Lo que Markdown leería como marca se escribe tal cual. */
    private fun escape(text: String): String = text.replace(SPECIAL) { "\\" + it.value }

    private val SPECIAL = Regex("[\\\\*_<>`#\\[\\]]")
    private val UNSAFE_IN_FILE_NAME = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+")
    private const val MAX_NAME = 80
    private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
}
