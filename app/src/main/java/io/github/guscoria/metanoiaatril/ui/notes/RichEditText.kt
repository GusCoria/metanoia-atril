package io.github.guscoria.metanoiaatril.ui.notes

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.text.Editable
import android.text.InputFilter
import android.text.Layout
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.BulletSpan
import android.text.style.LeadingMarginSpan
import android.text.style.QuoteSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.widget.EditText
import io.github.guscoria.metanoiaatril.data.note.BlockType
import io.github.guscoria.metanoiaatril.data.note.InlineStyle
import io.github.guscoria.metanoiaatril.data.note.NoteMarkdown
import io.github.guscoria.metanoiaatril.data.note.TextBlock
import io.github.guscoria.metanoiaatril.data.note.TextRun

/**
 * Editor visual de las notas (RF-NOT-009) sobre el EditText de Android, que conserva el formato al escribir. Solo
 * reconoce sus propias marcas: las que añaden el teclado o el portapapeles no cuentan, y se pega siempre sin formato.
 * El contenido entra y sale en Markdown.
 */
@SuppressLint("ViewConstructor")
class RichEditText(context: Context, private val accent: Int) : EditText(context) {

    /** Se llama tras cada cambio, con el contenido en Markdown. */
    var onContentChanged: ((String) -> Unit)? = null

    /** Se llama cuando cambian los formatos activos en el cursor, para la barra. */
    var onFormatChanged: ((Set<InlineStyle>, BlockType) -> Unit)? = null

    /** Formatos elegidos sin texto seleccionado: se aplican a lo que se escriba a continuación. */
    private val pending = mutableMapOf<InlineStyle, Boolean>()
    private var changeStart = 0
    private var changeCount = 0
    private var adjusting = false

    /** Dónde queda el cursor tras escribir: si sigue ahí, los formatos pendientes siguen valiendo. */
    private var typingAt = -1

    /** Entre el aviso de Android antes del cambio y el de después: el cursor se mueve, pero no lo mueve el usuario. */
    private var changing = false

    /** Se llama cuando cambia lo que se puede deshacer o rehacer. */
    var onHistoryChanged: ((canUndo: Boolean, canRedo: Boolean) -> Unit)? = null

    /** Deshacer y rehacer (RF-NOT-010): solo mientras el editor está abierto, no se guarda. */
    private val undoStack = ArrayDeque<Snapshot>()
    private val redoStack = ArrayDeque<Snapshot>()
    private var last = Snapshot("", 0)
    private var lastChangeAt = 0L

    init {
        filters = arrayOf(InputFilter.LengthFilter(CONTENT_MAX_CHARS))
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
                changing = true
            }

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
                changeStart = start
                changeCount = count
            }

            override fun afterTextChanged(s: Editable) {
                changing = false
                if (adjusting) return
                adjust { afterEdit(s) }
                // Intro empieza otro paso de deshacer.
                changed(boundary = changeCount == 1 && s.getOrNull(changeStart) == '\n')
                reportFormat()
            }
        })
    }

    var markdown: String
        get() = NoteMarkdown.write(text.toBlocks())
        set(value) {
            adjust { setText(NoteMarkdown.read(value).toSpannable()) }
            last = Snapshot(markdown, 0)
            undoStack.clear()
            redoStack.clear()
            reportHistory()
        }

    fun undo() = restore(undoStack, redoStack)

    fun redo() = restore(redoStack, undoStack)

    private fun restore(from: ArrayDeque<Snapshot>, to: ArrayDeque<Snapshot>) {
        val target = from.removeLastOrNull() ?: return
        to.addLast(last)
        adjust { setText(NoteMarkdown.read(target.markdown).toSpannable()) }
        setSelection(target.cursor.coerceIn(0, length()))
        last = target
        lastChangeAt = 0
        pending.clear()
        onContentChanged?.invoke(target.markdown)
        reportHistory()
        reportFormat()
    }

    /** Guarda el estado anterior al empezar cada racha de escritura, no en cada tecla. */
    private fun changed(boundary: Boolean) {
        val now = Snapshot(markdown, selectionEnd)
        if (now.markdown != last.markdown) {
            val time = SystemClock.uptimeMillis()
            if (boundary || time - lastChangeAt > UNDO_PAUSE_MS) {
                undoStack.addLast(last)
                if (undoStack.size > HISTORY_MAX) undoStack.removeFirst()
            }
            lastChangeAt = time
            redoStack.clear()
        }
        last = now
        onContentChanged?.invoke(now.markdown)
        reportHistory()
    }

    private fun reportHistory() {
        onHistoryChanged?.invoke(undoStack.isNotEmpty(), redoStack.isNotEmpty())
    }

    fun toggle(style: InlineStyle) {
        val start = selectionStart
        val end = selectionEnd
        if (start == end) {
            pending[style] = style !in activeStyles()
        } else {
            val on = !text.covers(style, start, end)
            adjust { text.setStyle(style, start, end, on) }
            changed(boundary = true)
        }
        reportFormat()
    }

    /** Aplica el formato a los párrafos seleccionados; si ya lo tienen todos, lo quita. */
    fun toggle(block: BlockType) {
        val paragraphs = text.paragraphsIn(selectionStart, selectionEnd)
        val target = if (paragraphs.all { text.blockAt(it.first) == block }) BlockType.PARAGRAPH else block
        adjust {
            val types = text.paragraphs().map { p -> if (p in paragraphs) target else text.blockAt(p.first) }
            text.applyBlocks(types)
        }
        changed(boundary = true)
        reportFormat()
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        // El campo puede no estar listo: EditText llama a esto desde su constructor.
        @Suppress("SENSELESS_COMPARISON")
        if (pending == null) return
        if (!adjusting && !changing && !(selStart == selEnd && selStart == typingAt)) pending.clear()
        reportFormat()
    }

    /** Pegar siempre sin formato (D-NOT-2): las marcas ajenas no deben colarse en la nota. */
    override fun onTextContextMenuItem(id: Int): Boolean =
        super.onTextContextMenuItem(if (id == android.R.id.paste) android.R.id.pasteAsPlainText else id)

    private fun activeStyles(): Set<InlineStyle> {
        val at = selectionStart
        val current = InlineStyle.entries.filter { text.styleAt(it, at) }.toSet()
        return InlineStyle.entries.filter { pending[it] ?: (it in current) }.toSet()
    }

    private fun reportFormat() {
        val callback = onFormatChanged ?: return
        callback(activeStyles(), text.blockAt(text.paragraphStart(selectionStart)))
    }

    private inline fun adjust(action: () -> Unit) {
        adjusting = true
        try {
            action()
        } finally {
            adjusting = false
        }
    }

    private fun afterEdit(s: Editable) {
        val start = changeStart
        val end = (start + changeCount).coerceAtMost(s.length)
        pending.forEach { (style, on) -> s.setStyle(style, start, end, on) }
        typingAt = end
        // Intro en un elemento de lista vacío termina la lista, como en cualquier editor.
        if (changeCount == 1 && s.getOrNull(start) == '\n') {
            val previous = s.paragraphStart(start)
            if (previous == start && s.blockAt(previous) != BlockType.PARAGRAPH) {
                s.delete(start, start + 1)
                s.applyBlocks(s.paragraphs().map { if (it.first == previous) BlockType.PARAGRAPH else s.blockAt(it.first) })
                return
            }
        }
        // Un solo formato por párrafo; Android estira y desplaza las marcas al escribir. Tras Intro, el párrafo nuevo
        // hereda el formato del anterior (si no tenía uno propio).
        val newline = changeCount == 1 && s.getOrNull(start) == '\n'
        s.applyBlocks(
            s.paragraphs().map { p ->
                if (newline && p.first == start + 1 && s.blockSpanAt(p.first) == null) s.blockAt(s.paragraphStart(start)) else s.blockAt(p.first)
            },
        )
    }

    private fun List<TextBlock>.toSpannable(): Spannable {
        val out = SpannableStringBuilder()
        val styled = mutableListOf<Pair<IntRange, Set<InlineStyle>>>()
        forEachIndexed { index, block ->
            if (index > 0) out.append('\n')
            block.runs.forEach { run ->
                val start = out.length
                out.append(run.text)
                styled += (start until out.length) to run.styles
            }
        }
        // Las marcas se ponen al final: añadir texto junto a una ya puesta la estiraría.
        styled.forEach { (range, styles) -> styles.forEach { out.setStyle(it, range.first, range.last + 1, on = true) } }
        out.applyBlocks(map { it.type })
        return out
    }

    private fun Spannable.applyBlocks(types: List<BlockType>) {
        getSpans(0, length, LeadingMarginSpan::class.java).filter(::isBlockSpan).forEach(::removeSpan)
        paragraphs().zip(types).forEach { (range, type) ->
            val span = when (type) {
                BlockType.PARAGRAPH -> null
                BlockType.BULLET -> BulletBlock(gap, accent, bulletRadius)
                BlockType.NUMBERED -> NumberBlock(numberWidth, accent)
                BlockType.QUOTE -> QuoteBlock(accent, stripe, gap)
            }
            // Inclusivo por los dos lados: un párrafo vacío (marca de longitud cero) crece al escribir en él.
            span?.let { setSpan(it, range.first, range.last + 1, Spanned.SPAN_INCLUSIVE_INCLUSIVE) }
        }
    }

    private val density = resources.displayMetrics.density
    private val gap = (12 * density).toInt()
    private val bulletRadius = (3 * density).toInt()
    private val stripe = (3 * density).toInt()
    private val numberWidth = (28 * density).toInt()

    companion object {
        /** RF-NOT-008: se cuentan los caracteres visibles, no las marcas de Markdown (D-NOT-4, opción A). */
        const val CONTENT_MAX_CHARS = 500
    }
}

private class BoldStyle : StyleSpan(Typeface.BOLD)

private class ItalicStyle : StyleSpan(Typeface.ITALIC)

private class UnderlineStyle : UnderlineSpan()

private class BulletBlock(gap: Int, color: Int, radius: Int) : BulletSpan(gap, color, radius)

private class QuoteBlock(color: Int, stripe: Int, gap: Int) : QuoteSpan(color, stripe, gap)

/** Número de un elemento de lista ordenada: se calcula al dibujar, así que nunca hay que renumerar. */
private class NumberBlock(private val width: Int, private val color: Int) : LeadingMarginSpan {
    override fun getLeadingMargin(first: Boolean) = width

    override fun drawLeadingMargin(
        c: Canvas, p: Paint, x: Int, dir: Int, top: Int, baseline: Int, bottom: Int,
        text: CharSequence, start: Int, end: Int, first: Boolean, layout: Layout?,
    ) {
        if (!first || text !is Spanned) return
        var number = 1
        var paragraph = start
        while (paragraph > 0) {
            val previous = TextUtils.lastIndexOf(text, '\n', paragraph - 2) + 1
            if (text.getSpans(previous, previous, NumberBlock::class.java).isEmpty()) break
            number++
            paragraph = previous
        }
        val label = "$number."
        val oldColor = p.color
        p.color = color
        val left = if (dir > 0) x.toFloat() else x - width.toFloat()
        c.drawText(label, left + (width - p.measureText(label)) / 2, baseline.toFloat(), p)
        p.color = oldColor
    }
}

private fun isBlockSpan(span: Any) = span is BulletBlock || span is QuoteBlock || span is NumberBlock

internal fun Spanned.blockSpanAt(position: Int): Any? =
    getSpans(position, position, LeadingMarginSpan::class.java).firstOrNull {
        val start = getSpanStart(it)
        val end = getSpanEnd(it)
        // Un párrafo vacío tiene una marca de longitud cero.
        isBlockSpan(it) && start <= position && (end > position || end == length || start == end)
    }

internal fun Spanned.blockAt(position: Int): BlockType = when (blockSpanAt(position)) {
    is BulletBlock -> BlockType.BULLET
    is NumberBlock -> BlockType.NUMBERED
    is QuoteBlock -> BlockType.QUOTE
    else -> BlockType.PARAGRAPH
}

internal fun CharSequence.paragraphStart(position: Int): Int = TextUtils.lastIndexOf(this, '\n', position - 1) + 1

/** Párrafos como rangos sin el salto de línea final (un párrafo vacío es un rango vacío). */
internal fun CharSequence.paragraphs(): List<IntRange> {
    val out = mutableListOf<IntRange>()
    var start = 0
    while (true) {
        val end = TextUtils.indexOf(this, '\n', start).takeIf { it >= 0 } ?: length
        out += start until end
        if (end == length) return out
        start = end + 1
    }
}

private fun CharSequence.paragraphsIn(start: Int, end: Int): List<IntRange> =
    paragraphs().filter { it.first <= end && (it.last + 1) >= start }

private fun InlineStyle.spanClass(): Class<out Any> = when (this) {
    InlineStyle.BOLD -> BoldStyle::class.java
    InlineStyle.ITALIC -> ItalicStyle::class.java
    InlineStyle.UNDERLINE -> UnderlineStyle::class.java
}

private fun InlineStyle.newSpan(): Any = when (this) {
    InlineStyle.BOLD -> BoldStyle()
    InlineStyle.ITALIC -> ItalicStyle()
    InlineStyle.UNDERLINE -> UnderlineStyle()
}

/** El carácter anterior al cursor decide el formato con el que se sigue escribiendo. */
private fun Spanned.styleAt(style: InlineStyle, position: Int): Boolean {
    val at = (position - 1).coerceAtLeast(0)
    return getSpans(at, at + 1, style.spanClass()).any { getSpanStart(it) <= at && getSpanEnd(it) > at }
}

private fun Spanned.covers(style: InlineStyle, start: Int, end: Int): Boolean =
    (start until end).all { i -> getSpans(i, i + 1, style.spanClass()).any { getSpanStart(it) <= i && getSpanEnd(it) > i } }

private fun Spannable.setStyle(style: InlineStyle, start: Int, end: Int, on: Boolean) {
    if (start >= end) return
    getSpans(start, end, style.spanClass()).forEach { span ->
        val spanStart = getSpanStart(span)
        val spanEnd = getSpanEnd(span)
        if (spanEnd <= start || spanStart >= end) return@forEach
        removeSpan(span)
        if (spanStart < start) setSpan(style.newSpan(), spanStart, start, Spanned.SPAN_EXCLUSIVE_INCLUSIVE)
        if (spanEnd > end) setSpan(style.newSpan(), end, spanEnd, Spanned.SPAN_EXCLUSIVE_INCLUSIVE)
    }
    if (on) setSpan(style.newSpan(), start, end, Spanned.SPAN_EXCLUSIVE_INCLUSIVE)
}

internal fun Spanned.toBlocks(): List<TextBlock> = paragraphs().map { range ->
    val runs = mutableListOf<TextRun>()
    var i = range.first
    val end = range.last + 1
    while (i < end) {
        val next = nextSpanTransition(i, end, Any::class.java)
        val styles = InlineStyle.entries.filter { style ->
            getSpans(i, next, style.spanClass()).any { getSpanStart(it) <= i && getSpanEnd(it) >= next }
        }.toSet()
        val piece = subSequence(i, next).toString()
        if (runs.lastOrNull()?.styles == styles) runs[runs.lastIndex] = TextRun(runs.last().text + piece, styles) else runs += TextRun(piece, styles)
        i = next
    }
    TextBlock(blockAt(range.first), runs)
}

private data class Snapshot(val markdown: String, val cursor: Int)

/** Una pausa más larga empieza otro paso de deshacer. */
private const val UNDO_PAUSE_MS = 1_000L
private const val HISTORY_MAX = 100
