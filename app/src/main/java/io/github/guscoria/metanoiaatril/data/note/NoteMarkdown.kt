package io.github.guscoria.metanoiaatril.data.note

/** Formatos de párrafo del editor (RF-NOT-009). */
enum class BlockType { PARAGRAPH, BULLET, NUMBERED, QUOTE }

/** Formatos de letra del editor (RF-NOT-009). */
enum class InlineStyle { BOLD, ITALIC, UNDERLINE }

data class TextRun(val text: String, val styles: Set<InlineStyle> = emptySet())

data class TextBlock(val type: BlockType, val runs: List<TextRun>) {
    val text: String get() = runs.joinToString("") { it.text }
}

/**
 * Markdown de las notas: solo los seis formatos permitidos (RF-NOT-009). El subrayado, que Markdown no tiene, va como
 * `<u>` (D-NOT-3, opción A). Lee lo que escribe; cualquier otra marca queda como texto.
 */
object NoteMarkdown {

    fun write(blocks: List<TextBlock>): String {
        val out = StringBuilder()
        var previous: BlockType? = null
        var number = 0
        // Un párrafo vacío no existe en Markdown: se omite.
        for (block in blocks.filterNot { it.type == BlockType.PARAGRAPH && it.text.isEmpty() }) {
            if (previous != null) out.append(if (block.type == previous && block.type in LISTS) "\n" else "\n\n")
            number = if (block.type == BlockType.NUMBERED) (if (previous == BlockType.NUMBERED) number + 1 else 1) else 0
            out.append(
                when (block.type) {
                    BlockType.PARAGRAPH -> ""
                    BlockType.BULLET -> "- "
                    BlockType.NUMBERED -> "$number. "
                    BlockType.QUOTE -> "> "
                },
            )
            out.append(writeInline(block.runs))
            previous = block.type
        }
        return out.toString()
    }

    fun read(markdown: String): List<TextBlock> = markdown.lines().filter(String::isNotBlank).map { line ->
        val bullet = BULLET.matchEntire(line)
        val numbered = NUMBERED.matchEntire(line)
        val quote = QUOTE.matchEntire(line)
        when {
            bullet != null -> TextBlock(BlockType.BULLET, readInline(bullet.groupValues[1]))
            numbered != null -> TextBlock(BlockType.NUMBERED, readInline(numbered.groupValues[1]))
            quote != null -> TextBlock(BlockType.QUOTE, readInline(quote.groupValues[1]))
            else -> TextBlock(BlockType.PARAGRAPH, readInline(line))
        }
    }

    /** Texto sin marcas, para las fichas y la búsqueda. */
    fun plainText(markdown: String): String = read(markdown).joinToString("\n") { it.text }

    private fun writeInline(runs: List<TextRun>): String {
        val out = StringBuilder()
        var open = emptySet<InlineStyle>()
        for (run in runs.filter { it.text.isNotEmpty() }.spacesOutside()) {
            out.append(markers(open, run.styles))
            open = run.styles
            run.text.forEach { c -> if (c in ESCAPED) out.append('\\').append(c) else out.append(c) }
        }
        out.append(markers(open, emptySet()))
        return escapeLineStart(out.toString())
    }

    /**
     * Los espacios del borde de un tramo con formato pasan fuera de sus marcas: "**hola **mundo" no es negrita para
     * otros lectores de Markdown, "**hola** mundo" sí. Solo conservan el formato que comparten con el tramo vecino.
     */
    private fun List<TextRun>.spacesOutside(): List<TextRun> = flatMapIndexed { i, run ->
        val previous = getOrNull(i - 1)?.styles.orEmpty()
        val next = getOrNull(i + 1)?.styles.orEmpty()
        val leading = run.text.takeWhile(Char::isWhitespace)
        if (leading.length == run.text.length) return@flatMapIndexed listOf(TextRun(run.text, run.styles intersect previous intersect next))
        val trailing = run.text.takeLastWhile(Char::isWhitespace)
        listOf(
            TextRun(leading, run.styles intersect previous),
            TextRun(run.text.substring(leading.length, run.text.length - trailing.length), run.styles),
            TextRun(trailing, run.styles intersect next),
        ).filter { it.text.isNotEmpty() }
    }

    private fun markers(from: Set<InlineStyle>, to: Set<InlineStyle>): String =
        InlineStyle.entries.filter { (it in from) != (it in to) }.joinToString("") {
            when (it) {
                InlineStyle.BOLD -> "**"
                InlineStyle.ITALIC -> "*"
                InlineStyle.UNDERLINE -> if (it in to) "<u>" else "</u>"
            }
        }

    /** Un texto que empieza como "-" o "3." se leería como lista. */
    private fun escapeLineStart(text: String): String = when {
        text.startsWith("- ") || text.startsWith("+ ") -> "\\" + text
        else -> NUMBER_START.find(text)?.let { "${it.groupValues[1]}\\${text.substring(it.groupValues[1].length)}" } ?: text
    }

    private fun readInline(text: String): List<TextRun> {
        val runs = mutableListOf<TextRun>()
        val current = StringBuilder()
        var styles = emptySet<InlineStyle>()
        fun change(next: Set<InlineStyle>) {
            if (current.isNotEmpty()) runs += TextRun(current.toString(), styles)
            current.clear()
            styles = next
        }
        var i = 0
        while (i < text.length) {
            when {
                text[i] == '\\' && i + 1 < text.length -> {
                    current.append(text[i + 1])
                    i += 2
                }
                text.startsWith("**", i) -> {
                    change(styles.toggle(InlineStyle.BOLD))
                    i += 2
                }
                text[i] == '*' -> {
                    change(styles.toggle(InlineStyle.ITALIC))
                    i += 1
                }
                text.startsWith("<u>", i, ignoreCase = true) -> {
                    change(styles + InlineStyle.UNDERLINE)
                    i += 3
                }
                text.startsWith("</u>", i, ignoreCase = true) -> {
                    change(styles - InlineStyle.UNDERLINE)
                    i += 4
                }
                else -> {
                    current.append(text[i])
                    i += 1
                }
            }
        }
        change(emptySet())
        return runs
    }

    private fun Set<InlineStyle>.toggle(style: InlineStyle) = if (style in this) this - style else this + style

    private val LISTS = setOf(BlockType.BULLET, BlockType.NUMBERED)
    private const val ESCAPED = "\\*_<>`#[]"
    private val BULLET = Regex("^[-+*] (.*)$")
    private val NUMBERED = Regex("^\\d+[.)] (.*)$")
    private val QUOTE = Regex("^> ?(.*)$")
    private val NUMBER_START = Regex("^(\\d+)[.)] ")
}
