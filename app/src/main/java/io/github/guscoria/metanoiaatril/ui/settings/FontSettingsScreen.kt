package io.github.guscoria.metanoiaatril.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.settings.AppTextSize
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.ui.library.Option
import io.github.guscoria.metanoiaatril.ui.reader.Detail
import io.github.guscoria.metanoiaatril.ui.reader.Label
import io.github.guscoria.metanoiaatril.ui.reader.SUGGESTED_FONTS
import io.github.guscoria.metanoiaatril.ui.reader.SettingSwitch
import io.github.guscoria.metanoiaatril.ui.reader.fileFont
import io.github.guscoria.metanoiaatril.ui.reader.fontName
import io.github.guscoria.metanoiaatril.ui.reader.offeredFonts
import io.github.guscoria.metanoiaatril.ui.reader.rememberFontFamily
import io.github.guscoria.metanoiaatril.ui.theme.Newsreader
import io.github.guscoria.metanoiaatril.ui.theme.appFontFamily
import io.github.guscoria.metanoiaatril.ui.theme.textScale
import java.io.File

/** Ajustes > Letra: la de la app, y fijar las que ofrece el lector e importar, nombrar y eliminar las propias (docs/08, M-24 y M-25). */
@Composable
fun FontSettingsScreen(viewModel: FontsViewModel, onOpenAppFont: () -> Unit, onBack: () -> Unit) {
    val saved by viewModel.settings.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val failed by viewModel.failed.collectAsStateWithLifecycle()
    var optionsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var replacing by rememberSaveable { mutableStateOf<String?>(null) }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::pick) }

    Scaffold(
        topBar = { SubscreenTopBar(R.string.settings_fonts, onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.settings_fonts_import)) },
                // Material oculta el texto a los lectores de pantalla: el nombre va en el icono.
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.settings_fonts_import)) },
                // Sin filtrar por tipo: muchos gestores de archivos no reconocen las letras y las ocultarían.
                onClick = { pickFile.launch(arrayOf("*/*")) },
                containerColor = MaterialTheme.colorScheme.primary,
            )
        },
    ) { padding ->
        val settings = saved ?: return@Scaffold
        val own = settings.importedFonts.entries.sortedBy { it.value.lowercase() }.map { it.key }
        val setPinned = { id: String, pinned: Boolean -> viewModel.update { it.withFontPinned(id, pinned) } }
        // Abajo, sitio para que el botón flotante no tape la última.
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                SettingsEntry(
                    icon = null,
                    R.string.settings_app_font,
                    "${appFontName(settings.appFont, settings)} · ${stringResource(settings.appTextSize.label)}",
                    onOpenAppFont,
                )
                HorizontalDivider(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
            }
            item { Section(R.string.settings_fonts_suggested, before = R.string.settings_fonts_hint) }
            items(SUGGESTED_FONTS, key = { it }) { id -> FontRow(id, settings, onPin = { setPinned(id, it) }) }
            item {
                Section(R.string.settings_fonts_own, after = if (own.isEmpty()) R.string.settings_fonts_none else R.string.settings_fonts_own_hint)
            }
            items(own, key = { it }) { id -> FontRow(id, settings, onPin = { setPinned(id, it) }, onOptions = { optionsFor = id }) }
        }

        optionsFor?.let { id ->
            FontOptionsSheet(
                id = id,
                settings = settings,
                onTogglePin = { setPinned(id, id !in settings.pinnedFonts) },
                onRename = { renaming = id },
                onDelete = { if (settings.font == id) replacing = id else viewModel.delete(id, settings.font) },
                onDismiss = { optionsFor = null },
            )
        }
        renaming?.let { id ->
            FontDialog(
                title = R.string.settings_fonts_rename,
                fileName = id,
                family = { rememberFontFamily(id) },
                initial = settings.importedFonts[id].orEmpty(),
                confirm = R.string.action_save,
                onConfirm = { name ->
                    viewModel.update { it.withFontName(id, name) }
                    renaming = null
                },
                onDismiss = { renaming = null },
            )
        }
        replacing?.let { id ->
            ReplaceFontDialog(
                id = id,
                settings = settings,
                onDelete = { replacement ->
                    viewModel.delete(id, replacement)
                    replacing = null
                },
                onDismiss = { replacing = null },
            )
        }
    }

    draft?.let { file ->
        FontDialog(
            title = R.string.settings_fonts_add,
            fileName = file.name,
            family = { rememberDraftFamily(file) },
            initial = file.nameWithoutExtension.take(FONT_NAME_MAX_CHARS),
            confirm = R.string.action_add,
            onConfirm = viewModel::add,
            onDismiss = viewModel::discard,
        )
    }
    if (failed) {
        AlertDialog(
            onDismissRequest = viewModel::dismissFailure,
            title = { Text(stringResource(R.string.settings_fonts_invalid_title)) },
            text = { Text(stringResource(R.string.settings_fonts_invalid)) },
            confirmButton = { TextButton(onClick = viewModel::dismissFailure) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

/** Ajustes > Letra > Letra de la app: toda la app menos el texto de los libros (docs/08, M-25 y M-41). */
@Composable
fun AppFontScreen(viewModel: FontsViewModel, onBack: () -> Unit) {
    val saved by viewModel.settings.collectAsStateWithLifecycle()
    Scaffold(topBar = { SubscreenTopBar(R.string.settings_app_font, onBack) }) { padding ->
        val settings = saved ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Detail(R.string.settings_app_font_hint)
                Label(R.string.settings_app_text_size)
                AppTextSizeRow(settings.appTextSize) { size -> viewModel.update { it.copy(appTextSize = size) } }
                Detail(settings.appTextSize.label)
                // Con letra grande no hay elección: los cinco nombres no caben (docs/08, M-42).
                val large = textScale() > 1f
                SettingSwitch(
                    R.string.settings_tab_name,
                    stringResource(if (large) R.string.settings_tab_name_large else R.string.settings_tab_name_detail),
                    checked = large || settings.selectedTabNameOnly,
                    onChange = { on -> viewModel.update { it.copy(selectedTabNameOnly = on) } },
                    enabled = !large,
                )
                Label(R.string.settings_font)
            }
            Column(Modifier.selectableGroup()) {
                APP_FONTS.forEach { font ->
                    AppFontRow(font, settings, onSelect = { viewModel.update { it.copy(appFont = font) } })
                }
            }
        }
    }
}

/** La pantalla cambia al elegir: ella misma es la muestra. Las «A» no cambian y exageran la diferencia, para poder compararlas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppTextSizeRow(selected: AppTextSize, onSelect: (AppTextSize) -> Unit) {
    // Todas tan altas como la mayor.
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
        AppTextSize.entries.forEachIndexed { index, size ->
            val name = stringResource(size.label)
            SegmentedButton(
                selected = size == selected,
                onClick = { onSelect(size) },
                modifier = Modifier.fillMaxHeight(),
                shape = SegmentedButtonDefaults.itemShape(index, AppTextSize.entries.size),
                icon = {},
            ) { Text("A", Modifier.clearAndSetSemantics { contentDescription = name }, fontSize = 14.sp * size.scale * size.scale) }
        }
    }
}

private val AppTextSize.label: Int
    get() = when (this) {
        AppTextSize.SMALLEST -> R.string.settings_app_text_smallest
        AppTextSize.SMALL -> R.string.settings_app_text_small
        AppTextSize.NORMAL -> R.string.settings_app_text_normal
        AppTextSize.LARGE -> R.string.settings_app_text_large
        AppTextSize.LARGEST -> R.string.settings_app_text_largest
    }

/** Cada letra se ve escrita con ella misma. */
@Composable
private fun AppFontRow(font: ReaderFont, settings: ReaderSettings, onSelect: () -> Unit) {
    val family = appFontFamily(font) ?: Newsreader
    val selected = settings.appFont == font
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 16.dp)) {
            Text(appFontName(font, settings), style = MaterialTheme.typography.bodyLarge, fontFamily = family)
            Text(
                stringResource(if (font == ReaderFont.ORIGINAL) R.string.settings_app_font_atril_detail else R.string.settings_app_font_sample),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = family,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun appFontName(font: ReaderFont, settings: ReaderSettings): String =
    if (font == ReaderFont.ORIGINAL) stringResource(R.string.settings_app_font_atril) else fontName(font.name, settings)

/** Newsreader, la segunda: es la que ya usan los títulos. */
private val APP_FONTS = listOf(ReaderFont.ORIGINAL, ReaderFont.NEWSREADER).let { it + (ReaderFont.entries - it.toSet()) }

@Composable
private fun rememberDraftFamily(file: File) = remember(file) { fileFont(file) }

@Composable
private fun Section(title: Int, before: Int? = null, after: Int? = null) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        before?.let { Detail(it) }
        Label(title)
        after?.let { Detail(it) }
    }
}

/** Con [onOptions], la letra es del usuario: tocarla o mantenerla pulsada abre sus opciones. */
@Composable
private fun FontRow(id: String, settings: ReaderSettings, onPin: (Boolean) -> Unit, onOptions: (() -> Unit)? = null) {
    val name = fontName(id, settings)
    val family = rememberFontFamily(id)
    val pinned = id in settings.pinnedFonts
    val options = stringResource(R.string.settings_fonts_options)
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (onOptions == null) {
                    Modifier
                } else {
                    Modifier.combinedClickable(onClickLabel = options, onLongClickLabel = options, onLongClick = onOptions, onClick = onOptions)
                },
            )
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontFamily = family)
            Text(
                stringResource(R.string.settings_fonts_sample),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = family,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconToggleButton(checked = pinned, onCheckedChange = onPin) {
            Icon(
                painterResource(if (pinned) R.drawable.ic_pin else R.drawable.ic_pin_outline),
                contentDescription = stringResource(R.string.settings_voice_pin, name),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontOptionsSheet(
    id: String,
    settings: ReaderSettings,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    fun then(action: () -> Unit) = {
        onDismiss()
        action()
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp)) {
                Text(fontName(id, settings), style = MaterialTheme.typography.titleLarge, fontFamily = rememberFontFamily(id))
                Text(id, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp))
            val pinned = id in settings.pinnedFonts
            Option(
                if (pinned) R.drawable.ic_pin else R.drawable.ic_pin_outline,
                stringResource(if (pinned) R.string.settings_fonts_unpin else R.string.settings_fonts_pin),
                onClick = then(onTogglePin),
            )
            Option(R.drawable.ic_note, stringResource(R.string.settings_fonts_rename), onClick = then(onRename))
            Option(
                R.drawable.ic_delete,
                stringResource(R.string.settings_fonts_delete),
                stringResource(R.string.settings_fonts_delete_detail),
                onClick = then(onDelete),
            )
        }
    }
}

/** Añadir una letra o cambiarle el nombre, con una muestra. */
@Composable
private fun FontDialog(
    title: Int,
    fileName: String,
    family: @Composable () -> FontFamily,
    initial: String,
    confirm: Int,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(fileName, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.replace('\n', ' ').take(FONT_NAME_MAX_CHARS) },
                    label = { Text(stringResource(R.string.settings_fonts_name)) },
                    singleLine = true,
                )
                Text(
                    stringResource(R.string.settings_fonts_add_sample),
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = family(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** RF-LECT-006: la letra en uso no se elimina sin elegir antes otra. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReplaceFontDialog(id: String, settings: ReaderSettings, onDelete: (String) -> Unit, onDismiss: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(ReaderFont.ORIGINAL.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_fonts_in_use, fontName(id, settings))) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_fonts_in_use_detail))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf(ReaderFont.ORIGINAL.name) + settings.offeredFonts() - id).forEach { font ->
                        FilterChip(
                            selected = chosen == font,
                            onClick = { chosen = font },
                            label = { Text(fontName(font, settings), fontFamily = rememberFontFamily(font)) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDelete(chosen) }) { Text(stringResource(R.string.settings_fonts_delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Cabe en un chip del lector. */
private const val FONT_NAME_MAX_CHARS = 30
