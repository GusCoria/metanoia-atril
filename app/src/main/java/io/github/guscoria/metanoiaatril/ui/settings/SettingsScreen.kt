package io.github.guscoria.metanoiaatril.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.backup.BackupFolder
import io.github.guscoria.metanoiaatril.data.dictionary.Dictionary
import io.github.guscoria.metanoiaatril.data.dictionary.inUse
import io.github.guscoria.metanoiaatril.data.settings.ReaderTheme
import io.github.guscoria.metanoiaatril.ui.BarTitle
import io.github.guscoria.metanoiaatril.ui.SectionTopBar
import io.github.guscoria.metanoiaatril.ui.folder.FolderDialog
import io.github.guscoria.metanoiaatril.ui.folder.folderLabel
import io.github.guscoria.metanoiaatril.ui.folder.rememberWithFolder
import io.github.guscoria.metanoiaatril.ui.library.languageName
import io.github.guscoria.metanoiaatril.ui.reader.Choice
import io.github.guscoria.metanoiaatril.ui.reader.Detail
import io.github.guscoria.metanoiaatril.ui.reader.SettingSwitch
import io.github.guscoria.metanoiaatril.ui.theme.ThemeCard
import io.github.guscoria.metanoiaatril.ui.theme.label

/** Ajustes generales: aspecto, voces, letras, cronómetro de lectura, carpeta de Atril (docs/11), diccionarios (docs/13), copias de seguridad, app y contacto. Los de lectura siguen en el panel «Aa». */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAppearance: () -> Unit,
    onOpenVoices: () -> Unit,
    onOpenFonts: () -> Unit,
    onOpenReading: () -> Unit,
    onOpenDictionaries: () -> Unit,
    onOpenBackups: () -> Unit,
    onOpenApp: () -> Unit,
    onOpenContact: () -> Unit,
) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val dictionaries by viewModel.dictionaries.collectAsStateWithLifecycle()
    var showFolder by rememberSaveable { mutableStateOf(false) }
    val openFolder = rememberWithFolder { showFolder = true }

    Scaffold(topBar = { SectionTopBar(stringResource(R.string.settings_title)) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            SettingsEntry(R.drawable.ic_settings, R.string.settings_appearance, theme?.let { stringResource(it.label) }, onOpenAppearance)
            SettingsEntry(R.drawable.ic_headphones, R.string.settings_tab_voice, stringResource(R.string.settings_voice_detail), onOpenVoices)
            SettingsEntry(R.drawable.ic_font, R.string.settings_fonts, stringResource(R.string.settings_fonts_detail), onOpenFonts)
            SettingsEntry(R.drawable.ic_timer, R.string.settings_reading, stringResource(R.string.settings_reading_detail), onOpenReading)
            SettingsEntry(R.drawable.ic_collections, R.string.folder_title, backups?.folderSummary(), openFolder)
            SettingsEntry(R.drawable.ic_book, R.string.dictionaries_title, dictionaries?.summary(), onOpenDictionaries)
            SettingsEntry(R.drawable.ic_backup, R.string.backup_title, backups?.summary(), onOpenBackups)
            SettingsEntry(R.drawable.ic_grid, R.string.settings_app, stringResource(R.string.settings_app_detail), onOpenApp)
            SettingsEntry(R.drawable.ic_mail, R.string.contact_title, stringResource(R.string.contact_detail), onOpenContact)
        }
    }

    backups?.uri?.takeIf { showFolder }?.let { FolderDialog(it, onDismiss = { showFolder = false }) }
}

/** Los idiomas en los que se puede buscar. */
@Composable
private fun List<Dictionary>.summary(): String =
    inUse().map { languageName(it.from) }.sorted().joinToString(", ")
        .ifEmpty { stringResource(if (isEmpty()) R.string.dictionaries_none else R.string.dictionaries_none_definitions) }

/** Una fila de Ajustes. Sin [onClick] solo informa. */
@Composable
internal fun SettingsEntry(@DrawableRes icon: Int?, @StringRes title: Int, value: String?, onClick: (() -> Unit)?) =
    SettingsEntry(icon, title, value, R.drawable.ic_chevron_right, onClick)

/** [end]: el icono del final, que dice adónde lleva. */
@Composable
internal fun SettingsEntry(@DrawableRes icon: Int?, @StringRes title: Int, value: String?, @DrawableRes end: Int, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick == null) Modifier.semantics(mergeDescendants = true) {} else Modifier.clickable(role = Role.Button, onClick = onClick))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(painterResource(it), contentDescription = null) }
        Column(Modifier.weight(1f).padding(start = if (icon == null) 0.dp else 16.dp, end = 16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClick != null) Icon(painterResource(end), contentDescription = null)
    }
}

@Composable
internal fun SwitchEntry(@DrawableRes icon: Int, @StringRes title: Int, detail: String, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(enabled, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = enabled, onCheckedChange = null)
    }
}

/** Ajustes > Aspecto: los temas con su paleta. */
@Composable
fun AppearanceScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    Scaffold(topBar = { SubscreenTopBar(R.string.settings_appearance, onBack) }) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 144.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val (own, more) = ReaderTheme.entries.partition { it < ReaderTheme.LIGHT }
            themes(R.string.settings_themes_atril, own, theme, viewModel::setTheme)
            themes(R.string.settings_themes_more, more, theme, viewModel::setTheme)
        }
    }
}

@Composable
internal fun SubscreenTopBar(@StringRes title: Int, onBack: () -> Unit) = SubscreenTopBar(stringResource(title), onBack)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubscreenTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { BarTitle(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
            }
        },
    )
}

/** Ajustes > App: los interruptores que no son de ningún otro apartado (docs/08, M-40). */
@Composable
fun AppSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val touchSounds by viewModel.touchSounds.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    Scaffold(topBar = { SubscreenTopBar(R.string.settings_app, onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            touchSounds?.let { SwitchEntry(R.drawable.ic_sound, R.string.settings_touch_sounds, stringResource(R.string.settings_touch_sounds_detail), it, viewModel::setTouchSounds) }
            settings?.let {
                SwitchEntry(R.drawable.ic_flag, R.string.settings_mark_on_selection, stringResource(R.string.settings_mark_on_selection_detail), it.markOnSelection) { on ->
                    viewModel.updateSettings { current -> current.copy(markOnSelection = on) }
                }
            }
        }
    }
}

/** Ajustes > Lectura: si el cronómetro empieza solo o espera a «Empezar», y si suma la voz (docs/08, M-20 y M-31). */
@Composable
fun ReadingSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val reading by viewModel.readingClockManual.collectAsStateWithLifecycle()
    val listening by viewModel.listeningClockManual.collectAsStateWithLifecycle()
    val sum by viewModel.sumListening.collectAsStateWithLifecycle()
    Scaffold(topBar = { SubscreenTopBar(R.string.settings_reading, onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.settings_clock),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            )
            reading?.let { ClockStart(R.string.settings_clock_reading, R.string.settings_clock_reading_auto, it, viewModel::setReadingClockManual) }
            listening?.let {
                ClockStart(R.string.settings_clock_listening, R.string.settings_clock_listening_auto, it, viewModel::setListeningClockManual)
            }
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            sum?.let { SettingSwitch(R.string.settings_sum_listening, it, R.string.settings_sum_listening_detail, viewModel::setSumListening) }
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Detail(R.string.settings_clock_note)
        }
    }
}

@Composable
private fun ClockStart(@StringRes title: Int, @StringRes autoDetail: Int, manual: Boolean, onChange: (Boolean) -> Unit) {
    Text(stringResource(title), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
    Choice(
        options = listOf(false, true),
        selected = manual,
        label = { if (it) R.string.settings_clock_manual else R.string.settings_clock_auto },
        onSelect = onChange,
    )
    Detail(if (manual) R.string.settings_clock_manual_detail else autoDetail)
}

private fun LazyGridScope.themes(@StringRes title: Int, themes: List<ReaderTheme>, selected: ReaderTheme?, onSelect: (ReaderTheme) -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
        )
    }
    items(themes, key = { it }) { theme -> ThemeCard(theme, selected = theme == selected, onClick = { onSelect(theme) }) }
}

/** Dónde está la carpeta de Atril, o por qué no se puede usar. */
@Composable
private fun BackupFolder.folderSummary(): String = when {
    uri == null -> stringResource(R.string.folder_none)
    copies == null -> stringResource(R.string.folder_unavailable)
    else -> folderLabel(uri)
}

@Composable
private fun BackupFolder.summary(): String = when {
    uri != null && copies == null -> stringResource(R.string.folder_unavailable)
    else -> (copies.orEmpty() + automatic).maxOfOrNull { it.createdAt }?.let { stringResource(R.string.backup_last, backupDay(it)) }
        ?: stringResource(R.string.backup_empty)
}
