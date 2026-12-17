package io.github.guscoria.metanoiaatril.ui.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.settings.ColumnMode
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import io.github.guscoria.metanoiaatril.data.settings.ReaderOrientation
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderTheme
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
    voice: VoicePanelBook,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Estado local (no saveable): el panel siempre vuelve a abrir en Texto.
    var tab by remember { mutableIntStateOf(SettingsTab.TEXT.ordinal) }
    // Altura de la ventana real (no de la pantalla): correcto también en ventana múltiple.
    val maxHeight = with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height * PANEL_MAX_HEIGHT_FRACTION).toDp() }
    Surface(
        modifier = modifier.widthIn(max = 640.dp).fillMaxWidth().heightIn(max = maxHeight),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 3.dp,
        shadowElevation = 12.dp,
    ) {
        Column {
            DragHandle(onDismiss)
            PrimaryTabRow(selectedTabIndex = tab) {
                SettingsTab.entries.forEach { entry ->
                    Tab(selected = tab == entry.ordinal, onClick = { tab = entry.ordinal }, text = { Text(stringResource(entry.label)) })
                }
            }
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (SettingsTab.entries[tab]) {
                    SettingsTab.TEXT -> TextSettings(settings, onChange)
                    SettingsTab.LAYOUT -> LayoutSettings(settings, onChange)
                    SettingsTab.DISPLAY -> DisplaySettings(settings, onChange)
                    SettingsTab.VOICE -> VoiceSettings(settings, voice, onChange)
                }
            }
        }
    }
}

/** Asa para cerrar deslizando hacia abajo, más un botón explícito (accesible sin gestos). */
@Composable
private fun DragHandle(onDismiss: () -> Unit) {
    val threshold = with(LocalDensity.current) { DISMISS_DRAG.toPx() }
    var dragged by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onVerticalDrag = { _, amount -> dragged += amount },
                    onDragEnd = { if (dragged > threshold) onDismiss() },
                )
            }
            .padding(top = 8.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .size(width = 32.dp, height = 4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
        )
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterEnd)) {
            Text(stringResource(R.string.action_close))
        }
    }
}

private const val PANEL_MAX_HEIGHT_FRACTION = 0.45f
private val DISMISS_DRAG = 48.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextSettings(s: ReaderSettings, onChange: ((ReaderSettings) -> ReaderSettings) -> Unit) {
    // El tamaño y la familia funcionan también con los estilos del libro; el resto los desactiva (ver ReaderSettings).
    SettingSlider(R.string.settings_font_size, s.fontSize, 0.5..3.0, ::percent) { v -> onChange { it.copy(fontSize = v) } }
    Label(R.string.settings_font)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReaderFont.entries.forEach { font ->
            FilterChip(selected = s.font == font, onClick = { onChange { it.copy(font = font) } }, label = { Text(stringResource(font.label)) })
        }
    }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DisplaySettings(s: ReaderSettings, onChange: ((ReaderSettings) -> ReaderSettings) -> Unit) {
    Label(R.string.settings_theme)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReaderTheme.entries.forEach { theme -> ThemeSwatch(theme, selected = s.theme == theme) { onChange { it.copy(theme = theme) } } }
    }
    Label(R.string.settings_reading_mode)
    Choice(listOf(false, true), s.scroll, { if (it) R.string.settings_mode_scroll else R.string.settings_mode_paginated }) { scroll ->
        onChange { it.copy(scroll = scroll) }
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

/** Deslizador que aplica el valor al soltarlo: cada cambio repagina el libro, no conviene hacerlo en cada fotograma. */
@Composable
internal fun SettingSlider(
    @StringRes label: Int,
    value: Double,
    range: ClosedFloatingPointRange<Double>,
    format: (Double) -> String,
    onCommit: (Double) -> Unit,
) {
    var current by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
            Text(format(current.toDouble()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = current,
            onValueChange = { current = it },
            onValueChangeFinished = { onCommit(current.toDouble()) },
            valueRange = range.start.toFloat()..range.endInclusive.toFloat(),
        )
    }
}

@Composable
private fun SettingSwitch(@StringRes label: Int, checked: Boolean, @StringRes detail: Int? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
            detail?.let { Detail(it) }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Choice(
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                enabled = enabled,
            ) { Text(stringResource(label(option))) }
        }
    }
}

/** Muestra del tema con sus colores reales y su nombre. */
@Composable
private fun ThemeSwatch(theme: ReaderTheme, selected: Boolean, onClick: () -> Unit) {
    val palette = theme.palette
    Column(
        Modifier.selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color(palette.background))
                .border(
                    if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                    else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) { Text("Aa", color = Color(palette.text), fontWeight = FontWeight.Bold) }
        Text(stringResource(theme.label), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Label(@StringRes text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
}

@Composable
internal fun Detail(@StringRes text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun percent(value: Double) = "${(value * 100).roundToInt()} %"

private fun decimal(value: Double) = "%.1f".format(value)

private fun dp(value: Double) = "${value.roundToInt()} dp"

private val ReaderFont.label: Int
    get() = when (this) {
        ReaderFont.ORIGINAL -> R.string.font_original
        ReaderFont.SERIF -> R.string.font_serif
        ReaderFont.SANS_SERIF -> R.string.font_sans_serif
        ReaderFont.OPEN_DYSLEXIC -> R.string.font_open_dyslexic
        ReaderFont.ACCESSIBLE_DFA -> R.string.font_accessible_dfa
        ReaderFont.IA_WRITER_DUOSPACE -> R.string.font_ia_writer
    }

private val ReaderTheme.label: Int
    get() = when (this) {
        ReaderTheme.LIGHT -> R.string.theme_light
        ReaderTheme.DARK -> R.string.theme_dark
        ReaderTheme.SEPIA -> R.string.theme_sepia
        ReaderTheme.BLACK -> R.string.theme_black
        ReaderTheme.CREAM -> R.string.theme_cream
        ReaderTheme.SLATE -> R.string.theme_slate
        ReaderTheme.GREEN -> R.string.theme_green
        ReaderTheme.AMBER -> R.string.theme_amber
    }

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
