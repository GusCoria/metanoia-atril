package io.github.guscoria.metanoiaatril.ui.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.settings.ColumnMode
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import io.github.guscoria.metanoiaatril.data.settings.ReaderOrientation
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderTheme
import io.github.guscoria.metanoiaatril.ui.textFlush
import io.github.guscoria.metanoiaatril.ui.theme.ThemeCard
import io.github.guscoria.metanoiaatril.ui.theme.fitting
import io.github.guscoria.metanoiaatril.ui.theme.tooSmallFor
import java.util.Locale
import kotlin.math.roundToInt

private enum class SettingsTab(@param:StringRes val label: Int) {
    TEXT(R.string.settings_tab_text),
    LAYOUT(R.string.settings_tab_layout),
    DISPLAY(R.string.settings_tab_display),
    VOICE(R.string.settings_tab_voice),
}

/**
 * Panel de ajustes del lector (RF-LECT-009): tarjeta flotante que deja ver el libro (sin oscurecerlo) para
 * apreciar cada cambio al momento. Aplica y guarda cada cambio, abre siempre en "Texto" y usa deslizadores en
 * lugar de botones de incremento. No incluye "restablecer todo".
 */
@Composable
fun ReaderSettingsPanel(
    settings: ReaderSettings,
    onChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
    /** Idioma del libro. */
    language: Locale,
    onOpenVoices: () -> Unit,
    onOpenFonts: () -> Unit,
    onDismiss: () -> Unit,
    /** En horizontal: panel lateral de toda la altura (S-6). */
    side: Boolean = false,
) {
    // Se conserva al girar y al volver de Ajustes. Cerrar el panel la olvida: siempre vuelve a abrir en Texto.
    var tab by rememberSaveable { mutableIntStateOf(SettingsTab.TEXT.ordinal) }
    ReaderSheet(stringResource(R.string.reader_settings), onDismiss, PANEL_MAX_HEIGHT_FRACTION, side, expandable = true) {
        SheetTabs(SettingsTab.entries.map { stringResource(it.label) }, tab) { tab = it }
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (SettingsTab.entries[tab]) {
                SettingsTab.TEXT -> TextSettings(settings, onChange, onOpenFonts)
                SettingsTab.LAYOUT -> LayoutSettings(settings, onChange)
                SettingsTab.DISPLAY -> DisplaySettings(settings, onChange)
                SettingsTab.VOICE -> VoiceSettings(settings, language, onChange, onOpenVoices)
            }
        }
    }
}

private const val PANEL_MAX_HEIGHT_FRACTION = 0.45f

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextSettings(s: ReaderSettings, onChange: ((ReaderSettings) -> ReaderSettings) -> Unit, onOpenFonts: () -> Unit) {
    // El tamaño y la familia funcionan también con los estilos del libro; el resto los desactiva (ver ReaderSettings).
    SettingSlider(R.string.settings_font_size, s.fontSize, 0.5..3.0, ::percent) { v -> onChange { it.copy(fontSize = v) } }
    Label(R.string.settings_font)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf(ReaderFont.ORIGINAL.name) + s.offeredFonts()).forEach { font ->
            FilterChip(
                selected = s.font == font,
                onClick = { onChange { it.copy(font = font) } },
                label = { Text(fontName(font, s), fontFamily = rememberFontFamily(font)) },
            )
        }
    }
    TextButton(onClick = onOpenFonts, Modifier.textFlush()) { Text(stringResource(R.string.settings_fonts_more)) }
    val text = { change: (ReaderSettings) -> ReaderSettings -> onChange { it.withTextOverride(change) } }
    SettingSlider(R.string.settings_line_height, s.lineHeight, 1.0..2.5, ::decimal) { v -> text { it.copy(lineHeight = v) } }
    SettingSlider(R.string.settings_paragraph_spacing, s.paragraphSpacing, 0.0..2.0, ::decimal) { v -> text { it.copy(paragraphSpacing = v) } }
    SettingSlider(R.string.settings_paragraph_indent, s.paragraphIndent, 0.0..3.0, ::decimal) { v -> text { it.copy(paragraphIndent = v) } }
    SettingSlider(R.string.settings_letter_spacing, s.letterSpacing, 0.0..0.5, ::percent) { v -> text { it.copy(letterSpacing = v) } }
    SettingSlider(R.string.settings_word_spacing, s.wordSpacing, 0.0..1.0, ::percent) { v -> text { it.copy(wordSpacing = v) } }
    SettingSwitch(
        R.string.settings_publisher_styles,
        checked = s.publisherStyles,
        detail = if (s.publisherStyles) R.string.settings_publisher_styles_on else R.string.settings_publisher_styles_off,
    ) { checked -> onChange { it.copy(publisherStyles = checked) } }
}

@Composable
private fun LayoutSettings(s: ReaderSettings, onChange: ((ReaderSettings) -> ReaderSettings) -> Unit) {
    Label(R.string.settings_margins)
    SettingSlider(R.string.settings_margin_left, s.marginLeftDp.toDouble(), 0.0..64.0, ::dp) { v -> onChange { it.copy(marginLeftDp = v.roundToInt()) } }
    SettingSlider(R.string.settings_margin_right, s.marginRightDp.toDouble(), 0.0..64.0, ::dp) { v -> onChange { it.copy(marginRightDp = v.roundToInt()) } }
    SettingSlider(R.string.settings_margin_top, s.marginTopDp.toDouble(), 0.0..96.0, ::dp) { v -> onChange { it.copy(marginTopDp = v.roundToInt()) } }
    SettingSlider(R.string.settings_margin_bottom, s.marginBottomDp.toDouble(), 0.0..96.0, ::dp) { v -> onChange { it.copy(marginBottomDp = v.roundToInt()) } }
    SettingSwitch(R.string.settings_justify, s.justify) { checked -> onChange { it.withTextOverride { c -> c.copy(justify = checked) } } }
    SettingSwitch(R.string.settings_hyphenate, s.hyphenate) { checked -> onChange { it.withTextOverride { c -> c.copy(hyphenate = checked) } } }
    Label(R.string.settings_columns)
    Choice(
        options = ColumnMode.entries,
        selected = s.columns,
        label = { it.label },
        enabled = !s.scroll,
    ) { mode -> onChange { it.copy(columns = mode) } }
    // ReadiumCSS exige un ancho mínimo (60em) para dos columnas; en móviles se queda en una.
    Detail(if (s.scroll) R.string.settings_columns_only_paginated else R.string.settings_columns_wide_only)
}

@Composable
private fun DisplaySettings(s: ReaderSettings, onChange: ((ReaderSettings) -> ReaderSettings) -> Unit) {
    Label(R.string.settings_theme)
    // De cuatro en cuatro, como en la maqueta; deslizando salen los demás, sin alejar los otros ajustes. Empieza en el elegido.
    val groups = ReaderTheme.entries.chunked(4)
    val themes = rememberLazyListState(initialFirstVisibleItemIndex = s.theme.ordinal / 4)
    LazyRow(Modifier.selectableGroup(), state = themes, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(groups) { group ->
            Column(Modifier.fillParentMaxWidth(0.92f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                group.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { theme ->
                            ThemeCard(theme, selected = s.theme == theme, onClick = { onChange { it.copy(theme = theme) } }, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
    Label(R.string.settings_reading_mode)
    Choice(listOf(false, true), s.scroll, { if (it) R.string.settings_mode_scroll else R.string.settings_mode_paginated }) { scroll ->
        onChange { it.copy(scroll = scroll) }
    }
    if (s.scroll) {
        Label(R.string.settings_tap_edge)
        Detail(R.string.settings_tap_edge_scroll)
    } else {
        SettingSlider(
            R.string.settings_tap_edge, s.tapEdge, 0.1..0.3, ::percent,
            steps = 3, // De 5 en 5 %.
            preview = { TapEdgePreview(it.toFloat()) },
        ) { v -> onChange { it.copy(tapEdge = (v * 100).roundToInt() / 100.0) } }
    }
    Label(R.string.settings_orientation)
    Choice(ReaderOrientation.entries, s.orientation, { it.label }) { orientation -> onChange { it.copy(orientation = orientation) } }
    SettingSwitch(R.string.settings_keep_screen_on, s.keepScreenOn) { checked -> onChange { it.copy(keepScreenOn = checked) } }
    SettingSwitch(R.string.settings_distraction_free, s.distractionFree, R.string.settings_distraction_free_detail) { checked ->
        onChange { it.copy(distractionFree = checked) }
    }
    SettingSwitch(R.string.settings_progress_scrubbing, s.progressScrubbing, R.string.settings_progress_scrubbing_detail) { checked ->
        onChange { it.copy(progressScrubbing = checked) }
    }
    SettingSwitch(R.string.settings_volume_keys, s.volumeKeys) { checked -> onChange { it.copy(volumeKeys = checked) } }
}

/** La página a lo ancho, con sus dos bordes marcados: cambia mientras se mueve el deslizador (docs/08, M-29). */
@Composable
private fun TapEdgePreview(edge: Float) {
    val colors = MaterialTheme.colorScheme
    val lines = colors.onBackground.copy(alpha = 0.15f)
    Row(
        Modifier
            .padding(top = 4.dp)
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.background)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
            .drawBehind {
                val gap = size.height / 7
                repeat(6) { drawRect(lines, Offset(gap, gap * (it + 0.8f)), Size(size.width - 2 * gap, gap * 0.4f)) }
            }
            .clearAndSetSemantics {}, // El porcentaje del deslizador ya lo dice.
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val side = Modifier.weight(edge).fillMaxHeight().background(colors.primary.copy(alpha = 0.3f)).wrapContentSize()
        Icon(painterResource(R.drawable.ic_chevron_right), null, side.rotate(180f), tint = colors.primary)
        Text(
            stringResource(R.string.settings_tap_edge_center),
            Modifier.weight(1 - 2 * edge).wrapContentWidth().background(colors.background, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
        Icon(painterResource(R.drawable.ic_chevron_right), null, side, tint = colors.primary)
    }
    Detail(R.string.settings_tap_edge_detail)
}

/** Deslizador que aplica el valor al soltarlo: cada cambio repagina el libro, no conviene hacerlo en cada fotograma. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingSlider(
    @StringRes label: Int,
    value: Double,
    range: ClosedFloatingPointRange<Double>,
    format: (Double) -> String,
    steps: Int = 0,
    /** Recibe el valor mientras se mueve. */
    preview: @Composable (Double) -> Unit = {},
    onMove: (Double) -> Unit = {},
    onCommit: (Double) -> Unit,
) {
    var current by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val interaction = remember { MutableInteractionSource() }
    val name = stringResource(label)
    val shown = format(current.toDouble())
    Column {
        // Para TalkBack, nombre y valor los dice el propio deslizador.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(shown, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = current,
            onValueChange = {
                current = it
                onMove(it.toDouble())
            },
            modifier = Modifier.semantics {
                // Con contentDescription, TalkBack hace dos paradas.
                text = AnnotatedString(name)
                stateDescription = shown
            },
            onValueChangeFinished = { onCommit(current.toDouble()) },
            valueRange = range.start.toFloat()..range.endInclusive.toFloat(),
            steps = steps,
            interactionSource = interaction,
            thumb = { SliderDefaults.Thumb(interaction, thumbSize = DpSize(6.dp, 26.dp)) },
            track = { SliderDefaults.Track(it, Modifier.height(5.dp), drawStopIndicator = null, thumbTrackGapSize = 0.dp) },
        )
        preview(current.toDouble())
    }
}

@Composable
internal fun SettingSwitch(@StringRes label: Int, checked: Boolean, @StringRes detail: Int? = null, onChange: (Boolean) -> Unit) =
    SettingSwitch(label, detail?.let { stringResource(it) }, checked, onChange)

@Composable
internal fun SettingSwitch(@StringRes label: Int, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
            detail?.let { Detail(it) }
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/**
 * Botones de elegir una opción. Las etiquetas encogen juntas y, si quedaran más pequeñas que la letra normal, van una
 * debajo de otra con su tamaño (docs/08, M-42).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> Choice(
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
) {
    val names = options.map { stringResource(label(it)) }
    val asked = MaterialTheme.typography.labelLarge
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Material deja 12 dp a cada lado de la etiqueta.
        val style = asked.fitting(names, maxWidth / options.size - 24.dp)
        if (style.tooSmallFor(asked)) {
            ChoiceColumn(names, options.indexOf(selected), asked, enabled) { onSelect(options[it]) }
        } else {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == selected,
                        onClick = { onSelect(option) },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        enabled = enabled,
                        icon = {},
                    ) { Text(names[index], style = style, maxLines = 1) }
                }
            }
        }
    }
}

/** Los colores son los de los botones en fila de Material. */
@Composable
private fun ChoiceColumn(names: List<String>, selected: Int, style: TextStyle, enabled: Boolean, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val line = colors.outline.copy(alpha = if (enabled) 1f else 0.12f)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, line, shape).selectableGroup()) {
        names.forEachIndexed { index, name ->
            if (index > 0) HorizontalDivider(color = line)
            val chosen = index == selected
            Text(
                name,
                Modifier
                    .fillMaxWidth()
                    .background(if (chosen) colors.secondaryContainer else Color.Transparent)
                    .selectable(chosen, enabled, Role.RadioButton) { onSelect(index) }
                    .heightIn(min = 48.dp)
                    .wrapContentHeight()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                color = (if (chosen) colors.onSecondaryContainer else colors.onSurface).copy(alpha = if (enabled) 1f else 0.38f),
                style = style,
            )
        }
    }
}

@Composable
internal fun Label(@StringRes text: Int) {
    Text(
        stringResource(text),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
internal fun Detail(@StringRes text: Int) = Detail(stringResource(text))

@Composable
private fun Detail(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun percent(value: Double) = "${(value * 100).roundToInt()} %"

private fun decimal(value: Double) = "%.1f".format(value)

private fun dp(value: Double) = "${value.roundToInt()} dp"

private val ColumnMode.label: Int
    get() = when (this) {
        ColumnMode.AUTO -> R.string.settings_columns_auto
        ColumnMode.ONE -> R.string.settings_columns_one
        ColumnMode.TWO -> R.string.settings_columns_two
    }

private val ReaderOrientation.label: Int
    get() = when (this) {
        ReaderOrientation.AUTO -> R.string.settings_orientation_auto
        ReaderOrientation.PORTRAIT -> R.string.settings_orientation_portrait
        ReaderOrientation.LANDSCAPE -> R.string.settings_orientation_landscape
    }
