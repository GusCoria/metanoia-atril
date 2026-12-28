package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import io.github.guscoria.metanoiaatril.data.dictionary.EntryPart
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** [NOTE]: los sinónimos o el uso de un sentido, debajo de él. */
internal enum class LineKind { PRONUNCIATION, CATEGORY, SENSE, NOTE }

/** Un renglón de una entrada. [level]: cuántas listas lo contienen; [marker]: su número o su punto. */
internal data class EntryLine(val text: AnnotatedString, val kind: LineKind, val marker: String? = null, val level: Int = 0)

/**
 * El contenido de una entrada, en renglones (docs/13): solo texto, negrita, cursiva y listas. Sin imágenes, enlaces
 * ni código. Los tipos son los de StarDict; los que Atril no sabe enseñar no dan ninguno.
 */
internal fun entryLines(parts: List<EntryPart>): List<EntryLine> = parts.flatMap { (type, text) ->
    when (type) {
        'h' -> html(text)
        // Pango y XDXF: etiquetas parecidas, pero con los saltos de línea del texto.
        'g', 'x' -> html(text.replace("\n", "<br>"))
        't' -> plain(text, LineKind.PRONUNCIATION)
        'm', 'l', 'y' -> plain(text, LineKind.SENSE)
        else -> emptyList()
    }
}

private fun plain(text: String, kind: LineKind) =
    text.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { EntryLine(AnnotatedString(it), kind) }

private fun html(text: String): List<EntryLine> = HtmlLines().apply { walk(Jsoup.parseBodyFragment(text).body()) }.finish()

private val NOTE_LABEL = Regex("(Sinónimos?|Uso|Synonyms?):.*")

/**
 * El HTML, en su orden: cada bloque es un renglón y las listas llevan su número o su punto. Los de reader.dict tienen siempre
 * la misma forma y salen como en la maqueta: la pronunciación suelta, cada categoría en un `p` y sus sentidos en un `ol`, con
 * otro `ol` detrás de un sentido para lo que depende de él.
 */
private class HtmlLines {
    private val lines = mutableListOf<EntryLine>()
    private var line = AnnotatedString.Builder()
    private var level = 0
    private var kind = LineKind.SENSE
    private var marker: String? = null

    fun walk(node: Node) {
        if (node is TextNode) {
            val sound = lines.isEmpty() && (node.nextSibling() as? Element)?.isCategory == true
            return if (sound) lines += plain(node.text(), LineKind.PRONUNCIATION) else add(node.text())
        }
        val element = node as? Element ?: return
        when (val name = element.normalName()) {
            "br" -> flush()
            // La palabra ya es el título (`k`, en XDXF), y lo demás no es texto.
            "k", "img", "script", "style", "audio", "video", "object", "svg" -> Unit
            "ol", "ul" -> {
                flush()
                level++
                var number = 0
                element.children().forEach { item ->
                    // Una lista directamente dentro de otra no es un punto: no cuenta.
                    val isItem = item.normalName() == "li"
                    val note = isItem && level > 1 && NOTE_LABEL.matches(item.text())
                    marker = when {
                        note -> ""
                        !isItem -> null
                        name == "ul" -> "•"
                        "lower-alpha" in element.attr("style") -> "${letter(number++)}."
                        else -> "${++number}."
                    }
                    if (note) {
                        kind = LineKind.NOTE
                        // Alineada con el texto de su sentido.
                        level--
                    }
                    walk(item)
                    flush()
                    if (note) {
                        kind = LineKind.SENSE
                        level++
                    }
                    marker = null
                }
                level--
            }
            "b", "strong" -> line.withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { children(element) }
            // Sin esto, 10⁶ se leería 106.
            "sup" -> line.withStyle(SpanStyle(fontSize = 0.7.em, baselineShift = BaselineShift.Superscript)) { children(element) }
            "sub" -> line.withStyle(SpanStyle(fontSize = 0.7.em, baselineShift = BaselineShift.Subscript)) { children(element) }
            "i", "em" -> line.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { children(element) }
            else -> if (element.isCategory) {
                flush()
                lines += EntryLine(AnnotatedString(element.text()), LineKind.CATEGORY)
            } else if (element.isBlock) {
                flush()
                children(element)
                flush()
            } else {
                children(element)
            }
        }
    }

    fun finish(): List<EntryLine> {
        flush()
        return lines
    }

    /** «<p><b>Sustantivo</b> <i>m.</i></p>», justo antes de su lista. */
    private val Element.isCategory
        get() = normalName() == "p" && child("b") != null && childNodes().none { it is TextNode && it.text().isNotBlank() } &&
            nextElementSibling()?.normalName() == "ol"

    private fun Element.child(name: String) = children().firstOrNull()?.takeIf { it.normalName() == name }

    /** a, b… z, aa, ab… */
    private fun letter(index: Int): String = (if (index >= 26) letter(index / 26 - 1) else "") + ('a' + index % 26)

    private fun children(element: Element) = element.childNodes().forEach(::walk)

    private fun add(text: String) {
        val clean = if (line.length == 0 || line.toAnnotatedString().last() == ' ') text.trimStart() else text
        line.append(clean)
    }

    private fun flush() {
        val text = line.toAnnotatedString()
        line = AnnotatedString.Builder()
        if (text.isBlank()) return
        lines += EntryLine(text.subSequence(0, text.text.trimEnd().length), kind, marker, level)
        // Los demás renglones del mismo punto van alineados con él.
        marker = marker?.let { "" }
    }
}
