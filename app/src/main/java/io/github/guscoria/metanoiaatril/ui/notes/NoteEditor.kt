package io.github.guscoria.metanoiaatril.ui.notes

import android.graphics.Typeface
import android.util.TypedValue
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.viewinterop.AndroidView
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.note.BlockType
import io.github.guscoria.metanoiaatril.data.note.InlineStyle

/** Lo que muestra la barra: qué formatos están activos donde está el cursor. */
class NoteEditorState {
    internal var view: RichEditText? = null
    var styles by mutableStateOf(emptySet<InlineStyle>())
        internal set
    var block by mutableStateOf(BlockType.PARAGRAPH)
        internal set
    var canUndo by mutableStateOf(false)
        internal set
    var canRedo by mutableStateOf(false)
        internal set

    /** Pone el cursor al final y abre el teclado. */
    fun edit() {
        val editor = view ?: return
        editor.requestFocus()
        editor.setSelection(editor.length())
        editor.context.getSystemService(InputMethodManager::class.java).showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT)
    }
}

/**
 * Campo de texto con formato. [initial] solo se lee al crearse: después manda lo que se escribe. Con [focus], toma el
 * foco con el cursor al inicio y abre el teclado (RF-NOT-010, al crear una nota) y luego llama a [onFocused].
 */
@Composable
fun NoteEditor(
    initial: String,
    onChange: (String) -> Unit,
    state: NoteEditorState,
    modifier: Modifier = Modifier,
    focus: Boolean = false,
    onFocused: () -> Unit = {},
    readOnly: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge
    // Es un campo de Android: no hereda la letra de la app.
    val typeface = LocalFontFamilyResolver.current.resolve(style.fontFamily).value as? Typeface
    val currentOnChange by rememberUpdatedState(onChange)
    val hint = stringResource(R.string.notes_text_hint)
    AndroidView(
        factory = { context ->
            RichEditText(context, colors.primary.toArgb()).apply {
                background = null
                setPadding(0, 0, 0, 0)
                setTextColor(colors.onSurface.toArgb())
                textCursorDrawable?.setTint(colors.primary.toArgb())
                setHintTextColor(colors.onSurfaceVariant.toArgb())
                this.hint = hint
                setTextSize(TypedValue.COMPLEX_UNIT_SP, style.fontSize.value)
                typeface?.let(::setTypeface)
                markdown = initial
                onContentChanged = { currentOnChange(it) }
                onFormatChanged = { styles, block ->
                    state.styles = styles
                    state.block = block
                }
                onHistoryChanged = { undo, redo ->
                    state.canUndo = undo
                    state.canRedo = redo
                }
                state.view = this
                if (focus) {
                    post {
                        requestFocus()
                        setSelection(0)
                        context.getSystemService(InputMethodManager::class.java).showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
                        onFocused()
                    }
                }
            }
        },
        update = { view ->
            // Solo lectura: se ve con su formato, pero no se puede escribir.
            view.isFocusable = !readOnly
            view.isFocusableInTouchMode = !readOnly
            view.isCursorVisible = !readOnly
            if (readOnly) view.hint = null
        },
        onRelease = { if (state.view === it) state.view = null },
        modifier = modifier,
    )
}

/** Barra de formato (RF-NOT-009). Va fuera del texto para que siga a mano con el teclado abierto. */
@Composable
fun FormatBar(state: NoteEditorState, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        // Con desplazamiento: en pantallas estrechas o con letra grande no caben todos.
        Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            StyleButton(state, InlineStyle.BOLD, R.string.format_bold) { Text("B", fontWeight = FontWeight.Bold) }
            StyleButton(state, InlineStyle.ITALIC, R.string.format_italic) { Text("I", fontStyle = FontStyle.Italic) }
            StyleButton(state, InlineStyle.UNDERLINE, R.string.format_underline) { Text("U", textDecoration = TextDecoration.Underline) }
            BlockButton(state, BlockType.BULLET, R.string.format_bullets) { Icon(painterResource(R.drawable.ic_list), null) }
            BlockButton(state, BlockType.NUMBERED, R.string.format_numbers) { Text("1.") }
            BlockButton(state, BlockType.QUOTE, R.string.format_quote) { Icon(painterResource(R.drawable.ic_quote), null) }
            IconButton(onClick = { state.view?.undo() }, enabled = state.canUndo) {
                Icon(painterResource(R.drawable.ic_undo), stringResource(R.string.action_undo))
            }
            IconButton(onClick = { state.view?.redo() }, enabled = state.canRedo) {
                Icon(painterResource(R.drawable.ic_redo), stringResource(R.string.action_redo))
            }
        }
    }
}

@Composable
private fun StyleButton(state: NoteEditorState, style: InlineStyle, label: Int, content: @Composable () -> Unit) {
    val description = stringResource(label)
    IconToggleButton(
        checked = style in state.styles,
        onCheckedChange = { state.view?.toggle(style) },
        modifier = Modifier.semanticsLabel(description),
        content = content,
    )
}

@Composable
private fun BlockButton(state: NoteEditorState, block: BlockType, label: Int, content: @Composable () -> Unit) {
    val description = stringResource(label)
    IconToggleButton(
        checked = state.block == block,
        onCheckedChange = { state.view?.toggle(block) },
        modifier = Modifier.semanticsLabel(description),
        content = content,
    )
}

private fun Modifier.semanticsLabel(label: String) = semantics { contentDescription = label }
