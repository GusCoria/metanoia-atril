package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import io.github.guscoria.metanoiaatril.data.dictionary.EntryPart
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** [NOTE]: la aclaración de un sentido, debajo de su traducción. */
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

private fun html(text: String): List<EntryLine> {
    val body = Jsoup.parseBodyFragment(text).body()
    return freeDict(body) ?: HtmlLines().apply { walk(body) }.finish()
}

/**
 * Las entradas de FreeDict y WikDict, que siempre tienen la misma forma: pronunciación, categoría y sentidos, cada uno con sus
 * aclaraciones sueltas y sus traducciones dentro de `div`. Se enseñan como en la maqueta: la traducción y, debajo, la
 * aclaración. Con cualquier otra cosa, null: se enseña tal como viene.
 */
private fun freeDict(body: Element): List<EntryLine>? {
    val root = body.children().singleOrNull() ?: return null
    val category = root.children().firstOrNull { it.normalName() == "div" && it.child("font")?.hasClass("grammar") == true } ?: return null
    val before = root.childNodes().takeWhile { it !== category }
    if (before.isNotEmpty() && before.filterIsInstance<Element>().any { it.normalName() !in setOf("font", "br") }) return null
    val pronunciation = before.joinToString("") { (it as? TextNode)?.text() ?: (it as? Element)?.text().orEmpty() }.trim()
    val meaning = meaning(root.childNodes().dropWhile { it !== category }.drop(1)) ?: return null
    val senses = when {
        meaning.senses.isNotEmpty() -> meaning.senses
        // Solo definiciones, sin traducción: cada una es un sentido.
        meaning.translations.isEmpty() -> meaning.glosses.map { Meaning(listOf(it)) }
        else -> listOf(meaning)
    }
    return buildList {
        if (pronunciation.isNotEmpty()) add(EntryLine(AnnotatedString(pronunciation), LineKind.PRONUNCIATION))
        add(EntryLine(AnnotatedString(category.text()), LineKind.CATEGORY))
        senses.forEachIndexed { i, sense ->
            val marker = if (senses.size > 1) "${i + 1}." else null
            val main = sense.translations.ifEmpty { sense.glosses }.joinToString(if (sense.translations.isEmpty()) "; " else ", ")
            add(EntryLine(AnnotatedString(main), LineKind.SENSE, marker))
            if (sense.translations.isNotEmpty() && sense.glosses.isNotEmpty()) {
                add(EntryLine(AnnotatedString(sense.glosses.joinToString("; ")), LineKind.NOTE, marker?.let { "" }))
            }
        }
    }
}

private class Meaning(val glosses: List<String>, val translations: List<String> = emptyList(), val senses: List<Meaning> = emptyList())

private fun meaning(nodes: List<Node>): Meaning? {
    val glosses = mutableListOf<String>()
    val translations = mutableListOf<String>()
    var senses = emptyList<Meaning>()
    for (node in nodes) {
        val items = (node as? Element)?.takeIf { it.normalName() == "ol" }?.children()
        when {
            node is TextNode -> node.text().trim().ifEmpty { null }?.let(glosses::add)
            node is Element && node.isPlain("div") -> translations += node.text()
            items == null -> return null
            items.all { it.isPlain("li") } -> glosses += items.map { it.text() }
            items.all { it.normalName() == "li" && it.childNodeSize() == 1 && it.child("div")?.isPlain("div") == true } -> translations += items.map { it.text() }
            senses.isEmpty() -> senses = items.map { item ->
                if (item.normalName() != "li") return null
                // Un sentido no puede tener otros dentro: así no hay dos niveles de números.
                meaning(item.childNodes())?.takeIf { it.senses.isEmpty() } ?: return null
            }
            else -> return null
        }
    }
    return Meaning(glosses, translations, senses).takeIf { senses.isEmpty() || (glosses.isEmpty() && translations.isEmpty()) }
}

private fun Element.child(name: String) = children().firstOrNull()?.takeIf { it.normalName() == name }

/** Un [name] solo con texto. */
private fun Element.isPlain(name: String) = normalName() == name && childrenSize() == 0 && hasText()

/** Cualquier otro HTML, en su orden: cada bloque es un renglón y las listas llevan su número o su punto. */
private class HtmlLines {
    private val lines = mutableListOf<EntryLine>()
    private var line = AnnotatedString.Builder()
    private var level = 0
    private var marker: String? = null

    fun walk(node: Node) {
        if (node is TextNode) return add(node.text())
        val element = node as? Element ?: return
        when (val name = element.normalName()) {
            "br" -> flush()
            // La palabra ya es el título (`k`, en XDXF), y lo demás no es texto.
            "k", "img", "script", "style", "audio", "video", "object", "svg" -> Unit
            "ol", "ul" -> {
                flush()
                level++
                element.children().forEachIndexed { i, item ->
                    marker = if (name == "ol") "${i + 1}." else "•"
                    walk(item)
                    flush()
                    marker = null
                }
                level--
            }
            "b", "strong" -> line.withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { children(element) }
            "i", "em" -> line.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { children(element) }
            else -> if (element.isBlock) {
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

    private fun children(element: Element) = element.childNodes().forEach(::walk)

    private fun add(text: String) {
        val clean = if (line.length == 0 || line.toAnnotatedString().last() == ' ') text.trimStart() else text
        line.append(clean)
    }

    private fun flush() {
        val text = line.toAnnotatedString()
        line = AnnotatedString.Builder()
        if (text.isBlank()) return
        lines += EntryLine(text.subSequence(0, text.text.trimEnd().length), LineKind.SENSE, marker, level)
        // Los demás renglones del mismo punto van alineados con él.
        marker = marker?.let { "" }
    }
}
