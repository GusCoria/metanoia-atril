package io.github.guscoria.metanoiaatril.ui.reader

import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.highlight.HIGHLIGHT_COLORS
import io.github.guscoria.metanoiaatril.data.highlight.HighlightRepository
import io.github.guscoria.metanoiaatril.data.highlight.MAX_OWN_COLORS
import io.github.guscoria.metanoiaatril.data.highlight.colorCode
import io.github.guscoria.metanoiaatril.data.highlight.colorOf
import io.github.guscoria.metanoiaatril.ui.theme.fitting
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Los colores propios de resaltado (docs/14, etapa 4): los mismos en el lector y en «Mis marcadores». */
@HiltViewModel
class OwnColorsViewModel @Inject constructor(private val highlights: HighlightRepository) : ViewModel() {
    val colors: StateFlow<List<Int>> = highlights.ownColors.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun add(color: Int) {
        viewModelScope.launch { highlights.addOwnColor(color) }
    }

    fun remove(color: Int) {
        viewModelScope.launch { highlights.removeOwnColor(color) }
    }
}

/**
 * Colores de resaltado (N-11): tocar uno resalta en ese color (N-12). Lleva un aro el color del resaltado que ya
 * contiene la selección o que se tocó (S-3). Los propios van en una segunda fila (M-6), o en la misma si hay sitio.
 * [onAdd]: el «+»; quien la usa abre [OwnColorSheet].
 */
@Composable
internal fun HighlightColors(
    @ColorInt selected: Int?,
    @StringRes action: Int,
    ownColors: OwnColorsViewModel,
    onAdd: () -> Unit,
    onPick: (Int) -> Unit,
) {
    val own by ownColors.colors.collectAsStateWithLifecycle()
    val window = LocalWindowInfo.current.containerSize
    // null: el «+», siempre al final.
    val rows = if (own.isEmpty() || window.width > window.height) listOf(HIGHLIGHT_COLORS + own + null) else listOf(HIGHLIGHT_COLORS, own + null)
    val columns = maxOf(rows.first().size, MAX_OWN_COLORS + 1)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rows.forEach { row ->
            Row {
                row.forEach { color ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (color == null) {
                            AddColor(onAdd)
                        } else {
                            val label = stringResource(action, highlightColorName(color))
                            val touch = if (color in own) {
                                Modifier.combinedClickable(
                                    role = Role.Button,
                                    onLongClickLabel = stringResource(R.string.own_color_remove),
                                    onLongClick = { ownColors.remove(color) },
                                ) { onPick(color) }
                            } else {
                                Modifier.clickable(role = Role.Button) { onPick(color) }
                            }
                            val current = color == selected
                            ColorDot(
                                color,
                                ringed = current,
                                touch.semantics {
                                    contentDescription = label
                                    if (current) this.selected = true
                                },
                            )
                        }
                    }
                }
                // Para que las dos filas queden en columna.
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Un color de resaltado para tocarlo; [ringed], con un aro. */
@Composable
internal fun ColorDot(@ColorInt color: Int, ringed: Boolean, modifier: Modifier) {
    val ring = if (ringed) MaterialTheme.colorScheme.primary else Color.Transparent
    Box(
        Modifier
            // Seis por fila no caben del todo en 320 dp: mejor que se rocen a que se deformen.
            .requiredSize(48.dp)
            .clip(CircleShape)
            .then(modifier)
            .padding(3.dp)
            .border(3.dp, ring, CircleShape)
            .padding(5.dp)
            .background(Color(color), CircleShape)
            // Un color propio puede ser igual que el fondo.
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    )
}

@Composable
private fun AddColor(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.requiredSize(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(
            painterResource(R.drawable.ic_add),
            contentDescription = stringResource(R.string.own_color_add),
            Modifier.size(32.dp).border(1.dp, colors.outline, CircleShape).padding(6.dp),
            tint = colors.onSurface,
        )
    }
}

/** «amarillo» o, si no es de la paleta, «color #9FD3C7». */
@Composable
internal fun highlightColorName(@ColorInt color: Int): String =
    stringArrayResource(R.array.highlight_color_names).getOrNull(HIGHLIGHT_COLORS.indexOf(color))
        ?: stringResource(R.string.highlight_color_code, colorCode(color))

/** Crear un color propio (RF-MAR-003): rojo, verde y azul, o su código, con una muestra de cómo se leerá en este tema. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OwnColorSheet(ownColors: OwnColorsViewModel, onDismiss: () -> Unit) {
    val own by ownColors.colors.collectAsStateWithLifecycle()
    var color by rememberSaveable { mutableIntStateOf(colorOf(FIRST_CODE)) }
    // A medio escribir, la muestra sigue con el último color completo.
    var code by rememberSaveable { mutableStateOf(FIRST_CODE) }
    var slid by rememberSaveable { mutableIntStateOf(0) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // Los botones, fuera de lo que se desplaza: con el teclado abierto siguen a la vista.
        Column(Modifier.imePadding()) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.own_color_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                ColorSample(color)
                Column {
                    CHANNELS.forEach { (label, shift) ->
                        fun set(value: Double) {
                            color = color and (0xFF shl shift).inv() or (value.roundToInt() shl shift)
                            code = colorCode(color)
                        }
                        SettingSlider(label, (color shr shift and 0xFF).toDouble(), 0.0..255.0, { it.roundToInt().toString() }, onMove = ::set) {
                            set(it)
                            slid++
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(32.dp).background(Color(color), CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    // Tras mover una barra, un campo nuevo: en el mismo, TalkBack leería el cambio del código antes que el valor.
                    key(slid) {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { typed ->
                                // Sin pasarlo a mayúsculas: cambiar lo que se escribe reinicia el teclado, y se perdían letras.
                                code = typed.filter { it in HEX_DIGITS }.take(CODE_LENGTH)
                                if (code.length == CODE_LENGTH) color = colorOf(code)
                            },
                            label = { Text(stringResource(R.string.own_color_code)) },
                            prefix = { Text("#") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Done,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (own.isNotEmpty()) {
                    val hint = if (own.size < MAX_OWN_COLORS) R.string.own_color_hint else R.string.own_color_hint_full
                    Text(stringResource(hint), color = muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
            BoxWithConstraints(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                val cancel = stringResource(R.string.action_cancel)
                val save = stringResource(R.string.action_save)
                // Los dos nombres juntos, sin los márgenes de los botones.
                val style = MaterialTheme.typography.labelLarge.fitting(listOf(cancel + save), maxWidth - 80.dp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton(onClick = onDismiss) { Text(cancel, style = style, maxLines = 1) }
                    Button(
                        onClick = {
                            ownColors.add(color)
                            onDismiss()
                        },
                        enabled = code.length == CODE_LENGTH,
                    ) { Text(save, style = style, maxLines = 1) }
                }
            }
        }
    }
}

/** Una frase resaltada como en el libro: el fondo y el texto de la app son los del tema de lectura. */
@Composable
private fun ColorSample(@ColorInt color: Int) {
    val (before, highlighted, after) = stringResource(R.string.own_color_sample).split('|')
    val colors = MaterialTheme.colorScheme
    Text(
        buildAnnotatedString {
            append(before)
            withStyle(SpanStyle(background = Color(color).copy(alpha = HIGHLIGHT_ALPHA.toFloat()))) { append(highlighted) }
            append(after)
        },
        Modifier.fillMaxWidth().background(colors.background, MaterialTheme.shapes.small).padding(12.dp),
        color = colors.onBackground,
        style = MaterialTheme.typography.titleMedium,
    )
}

/** Opacidad de los resaltados sobre la página del libro. */
internal const val HIGHLIGHT_ALPHA = 0.45

private val CHANNELS = listOf(R.string.own_color_red to 16, R.string.own_color_green to 8, R.string.own_color_blue to 0)

/** El de la maqueta: claro y distinto de los cinco de la paleta. */
private const val FIRST_CODE = "9FD3C7"

private const val CODE_LENGTH = 6
private const val HEX_DIGITS = "0123456789abcdefABCDEF"
