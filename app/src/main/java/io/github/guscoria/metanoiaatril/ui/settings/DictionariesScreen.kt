package io.github.guscoria.metanoiaatril.ui.settings

import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.dictionary.Dictionary
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryDraft
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryProblem
import io.github.guscoria.metanoiaatril.data.dictionary.LANGUAGE_CODES
import io.github.guscoria.metanoiaatril.ui.Bird
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.library.Option
import io.github.guscoria.metanoiaatril.ui.library.languageName
import io.github.guscoria.metanoiaatril.ui.reader.Label
import java.text.Collator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** Ajustes > Diccionarios: instalar, elegir y eliminar (docs/13, etapa 1). */
@Composable
fun DictionariesScreen(viewModel: DictionariesViewModel, onBack: () -> Unit) {
    val saved by viewModel.dictionaries.collectAsStateWithLifecycle()
    val step by viewModel.step.collectAsStateWithLifecycle()
    var optionsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingTranslations by rememberSaveable { mutableStateOf(false) }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::pick) }
    // Sin filtrar por tipo: así se puede decir por qué no sirve el archivo elegido.
    val install = { pickFile.launch(arrayOf("*/*")) }
    val openWeb = rememberOpenDictionariesWeb()

    Scaffold(
        topBar = { SubscreenTopBar(R.string.dictionaries_title, onBack) },
        floatingActionButton = {
            if (!saved.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.dictionaries_install)) },
                    // Material oculta el texto a los lectores de pantalla: el nombre va en el icono.
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.dictionaries_install)) },
                    onClick = install,
                    containerColor = MaterialTheme.colorScheme.primary,
                )
            }
        },
    ) { padding ->
        val dictionaries = saved ?: return@Scaffold
        if (dictionaries.isEmpty()) {
            BirdMessage(
                R.drawable.ave_garza,
                150.dp,
                stringResource(R.string.dictionaries_empty_title),
                stringResource(R.string.dictionaries_empty_body),
                Modifier.padding(padding),
            ) {
                Button(onClick = install) { Text(stringResource(R.string.dictionaries_install)) }
                TextButton(onClick = openWeb) {
                    Icon(painterResource(R.drawable.ic_open_external), contentDescription = null, Modifier.padding(end = 8.dp).size(18.dp))
                    Text(stringResource(R.string.dictionaries_get))
                }
            }
        } else {
            DictionaryList(dictionaries, padding, viewModel::activate, onOptions = { optionsFor = it }, install, openWeb, onDeleteTranslations = { deletingTranslations = true })
        }

        dictionaries.firstOrNull { it.id == optionsFor }?.let { dictionary ->
            DictionaryOptionsSheet(dictionary, onDelete = { deleting = dictionary.id }, onDismiss = { optionsFor = null })
        }
        dictionaries.firstOrNull { it.id == deleting }?.let { dictionary ->
            DeleteDialog(
                stringResource(R.string.dictionaries_delete_title),
                stringResource(R.string.dictionaries_delete_body, dictionary.name),
                onDelete = { viewModel.delete(setOf(dictionary.id)) },
                onDismiss = { deleting = null },
            )
        }
        val translations = dictionaries.filter { !it.givesDefinitions }
        if (deletingTranslations && translations.isNotEmpty()) {
            DeleteDialog(
                pluralStringResource(R.plurals.dictionaries_delete_old_title, translations.size, translations.size),
                pluralStringResource(R.plurals.dictionaries_delete_old_body, translations.size, size(translations.sizeOnDisk())),
                onDelete = { viewModel.delete(translations.map { it.id }.toSet()) },
                onDismiss = { deletingTranslations = false },
            )
        }
    }

    when (val now = step) {
        null -> Unit
        DictionaryStep.Reading -> WorkingDialog(stringResource(R.string.dictionaries_reading), viewModel::cancel) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        is DictionaryStep.Confirm -> ConfirmDialog(now.draft, onInstall = { viewModel.confirm(now.draft, it) }, viewModel::cancel)
        is DictionaryStep.Replace -> ReplaceDialog(now, onReplace = { viewModel.install(now.draft, now.language) }, viewModel::cancel)
        is DictionaryStep.Installing -> WorkingDialog(stringResource(R.string.dictionaries_installing), viewModel::cancel) {
            Text(now.draft.name)
            Text(stringResource(R.string.dictionaries_progress, count(now.words), count(now.draft.words)), style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(progress = { now.words.toFloat() / now.draft.words }, Modifier.fillMaxWidth())
        }
        is DictionaryStep.Failed -> AlertDialog(
            onDismissRequest = viewModel::cancel,
            icon = { Bird(R.drawable.ave_urraca, 92.dp) },
            title = { Text(stringResource(R.string.dictionaries_failed_title)) },
            text = { Text(stringResource(now.problem.message)) },
            confirmButton = { TextButton(onClick = viewModel::cancel) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@Composable
private fun DeleteDialog(title: String, body: String, onDelete: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(body) },
    confirmButton = {
        TextButton(
            onClick = {
                onDelete()
                onDismiss()
            },
        ) { Text(stringResource(R.string.dictionaries_delete)) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
)

/** Por idiomas; en cada uno, el círculo marca el que se usa (docs/13, D-9). Los de traducción, aparte (D-13). */
@Composable
private fun DictionaryList(
    dictionaries: List<Dictionary>,
    padding: PaddingValues,
    onActivate: (String) -> Unit,
    onOptions: (String) -> Unit,
    onInstall: () -> Unit,
    onOpenWeb: () -> Unit,
    onDeleteTranslations: () -> Unit,
) {
    val (definitions, translations) = dictionaries.partition { it.givesDefinitions }
    // Abajo, sitio para que el botón flotante no tape la última fila.
    LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 96.dp)) {
        definitions.groupBy { languageName(it.from) }.toSortedMap().forEach { (language, inLanguage) ->
            item(key = language) { GroupTitle(language) }
            items(inLanguage, key = { it.id }) { dictionary ->
                DictionaryRow(dictionary, onClick = { if (dictionary.missing) onInstall() else onActivate(dictionary.id) }, onOptions = { onOptions(dictionary.id) })
            }
        }
        if (translations.isNotEmpty()) {
            item {
                if (definitions.isNotEmpty()) HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                GroupTitle(stringResource(R.string.dictionaries_old))
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Secondary(pluralStringResource(R.plurals.dictionaries_old_detail, translations.size, size(translations.sizeOnDisk())))
                }
            }
            items(translations, key = { it.id }) { TranslationRow(it, onOptions = { onOptions(it.id) }) }
            item {
                OutlinedButton(onClick = onDeleteTranslations, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(pluralStringResource(R.plurals.dictionaries_delete_old, translations.size, translations.size))
                }
            }
        }
        item {
            HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenWeb).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_open_external), contentDescription = null, Modifier.size(24.dp))
                Column(Modifier.padding(start = 16.dp)) {
                    Text(stringResource(R.string.dictionaries_get), style = MaterialTheme.typography.bodyLarge)
                    Secondary(stringResource(R.string.dictionaries_get_detail))
                }
            }
        }
    }
}

@Composable
private fun GroupTitle(text: String) = Text(
    text,
    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
    color = MaterialTheme.colorScheme.primary,
    style = MaterialTheme.typography.titleSmall,
)

@Composable
private fun DictionaryRow(dictionary: Dictionary, onClick: () -> Unit, onOptions: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val click = if (dictionary.missing) {
            Modifier.clickable(role = Role.Button, onClick = onClick)
        } else {
            Modifier.selectable(dictionary.active, role = Role.RadioButton, onClick = onClick)
        }
        Row(
            Modifier.weight(1f).then(click).padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dictionary.missing) {
                Icon(painterResource(R.drawable.ic_book), contentDescription = null)
            } else {
                RadioButton(selected = dictionary.active, onClick = null)
            }
            Column(Modifier.padding(start = 16.dp)) {
                Text(dictionary.name, style = MaterialTheme.typography.bodyLarge)
                if (dictionary.missing) {
                    Text(
                        stringResource(R.string.dictionaries_missing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Secondary(listOfNotNull(dictionaryDate(dictionary.date)?.capitalized(), size(dictionary.size)).joinToString(" · "))
                }
            }
        }
        OptionsButton(dictionary, onOptions)
    }
}

/** Sin círculo: el lector ya no lo consulta. */
@Composable
private fun TranslationRow(dictionary: Dictionary, onOptions: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).semantics(mergeDescendants = true) {}.padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_book), contentDescription = null)
            Column(Modifier.padding(start = 16.dp)) {
                Text(dictionary.name, style = MaterialTheme.typography.bodyLarge)
                Secondary(listOfNotNull(dictionary.pairName(), size(dictionary.size).takeIf { !dictionary.missing }).joinToString(" · "))
            }
        }
        OptionsButton(dictionary, onOptions)
    }
}

@Composable
private fun OptionsButton(dictionary: Dictionary, onClick: () -> Unit) = IconButton(onClick = onClick) {
    Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.dictionaries_options, dictionary.name))
}

private fun List<Dictionary>.sizeOnDisk() = filter { !it.missing }.sumOf { it.size }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DictionaryOptionsSheet(dictionary: Dictionary, onDelete: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text(dictionary.name, style = MaterialTheme.typography.titleLarge)
                Secondary(listOfNotNull(if (dictionary.givesDefinitions) languageName(dictionary.from) else dictionary.pairName(), dictionaryDate(dictionary.date)?.capitalized()).joinToString(" · "))
                Secondary("${words(dictionary.words)} · ${size(dictionary.size)}")
            }
            if (dictionary.about.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
                Text(dictionary.about, Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.bodyMedium)
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
            Option(R.drawable.ic_delete, stringResource(R.string.dictionaries_delete), stringResource(R.string.dictionaries_delete_detail)) {
                onDismiss()
                onDelete()
            }
        }
    }
}

/** Sin el idioma no se puede instalar (docs/13, D-11). Si por su nombre es de traducción, antes avisa (D-12). */
@Composable
private fun ConfirmDialog(draft: DictionaryDraft, onInstall: (String) -> Unit, onCancel: () -> Unit) {
    var warned by rememberSaveable { mutableStateOf(false) }
    var language by rememberSaveable { mutableStateOf(draft.languages?.first) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    draft.languages?.takeIf { (from, to) -> from != to && !warned }?.let { (from, to) ->
        return AlertDialog(
            onDismissRequest = {},
            icon = { Bird(R.drawable.ave_urraca, 92.dp) },
            title = { Text(stringResource(R.string.dictionaries_translation_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.dictionaries_translation, languageName(from).lowercase(SPANISH), languageName(to).lowercase(SPANISH)))
                    Text(stringResource(R.string.dictionaries_translation_other_app))
                }
            },
            confirmButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.dictionaries_translation_cancel)) } },
            // El nombre puede engañar: «pt-br» es portugués de Brasil, y no de portugués a bretón.
            dismissButton = { TextButton(onClick = { warned = true }) { Text(stringResource(R.string.dictionaries_translation_go_on)) } },
        )
    }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.dictionaries_install_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(draft.name, style = MaterialTheme.typography.bodyLarge)
                Secondary(stringResource(R.string.dictionaries_install_size, words(draft.words), size(draft.size)))
                Spacer(Modifier.height(12.dp))
                LanguageField(R.string.dictionaries_language, language) { choosing = true }
                Spacer(Modifier.height(12.dp))
                Secondary(stringResource(if (draft.languages == null) R.string.dictionaries_language_missing else R.string.dictionaries_language_check))
            }
        },
        confirmButton = {
            TextButton(onClick = { language?.let(onInstall) }, enabled = language != null) { Text(stringResource(R.string.dictionaries_install)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
    if (choosing) {
        LanguageDialog(
            selected = language,
            onChoose = {
                language = it
                choosing = false
            },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun LanguageField(@StringRes label: Int, code: String?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(role = Role.DropdownList, onClick = onClick).padding(vertical = 4.dp)) {
        Label(label)
        Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(code?.let(::languageName) ?: stringResource(R.string.dictionaries_choose), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null)
        }
        HorizontalDivider()
    }
}

@Composable
private fun LanguageDialog(selected: String?, onChoose: (String) -> Unit, onDismiss: () -> Unit) {
    val list = rememberLazyListState(LANGUAGES.indexOfFirst { it.first == selected }.coerceAtLeast(0))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dictionaries_choose_language)) },
        text = {
            LazyColumn(state = list) {
                items(LANGUAGES, key = { it.first }) { (code, name) ->
                    Row(
                        Modifier.fillMaxWidth().selectable(code == selected, role = Role.RadioButton, onClick = { onChoose(code) }).padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = code == selected, onClick = null)
                        Text(name, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Los que Android sabe nombrar en español, por orden alfabético. */
private val LANGUAGES: List<Pair<String, String>> by lazy {
    LANGUAGE_CODES.map { it to languageName(it) }.filter { (code, name) -> !name.equals(code, ignoreCase = true) }
        .distinctBy { it.second }.sortedWith(compareBy(Collator.getInstance(SPANISH)) { it.second })
}

@Composable
private fun ReplaceDialog(step: DictionaryStep.Replace, onReplace: () -> Unit, onCancel: () -> Unit) {
    val old = dictionaryDate(step.old.date)
    val new = dictionaryDate(step.draft.date)
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.dictionaries_replace_title)) },
        text = {
            Text(
                if (old == null || new == null || old == new) {
                    stringResource(R.string.dictionaries_replace, step.old.name)
                } else {
                    stringResource(R.string.dictionaries_replace_dates, step.old.name, old, new)
                },
            )
        },
        confirmButton = { TextButton(onClick = onReplace) { Text(stringResource(R.string.dictionaries_replace_confirm)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** No se cierra tocando fuera: para dejarlo está «Cancelar». */
@Composable
private fun WorkingDialog(title: String, onCancel: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(title) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() } },
        confirmButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Lo abre el navegador: Atril no se conecta ni descarga nada (docs/13, D-14). */
@Composable
private fun rememberOpenDictionariesWeb(): () -> Unit {
    val context = LocalContext.current
    val web = LocalUriHandler.current
    return {
        try {
            web.openUri("https://www.reader-dict.com/es/list")
        } catch (e: IllegalArgumentException) {
            // Así avisa Compose de que no hay ningún navegador.
            Toast.makeText(context, R.string.dictionaries_no_browser, Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
private fun Secondary(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun size(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
private fun words(count: Int): String = pluralStringResource(R.plurals.dictionaries_words, count, count(count))

/** «68 702», con un espacio que no se parte. */
private fun count(number: Int): String = "%,d".format(Locale.US, number).replace(',', '\u00A0')

/** «Inglés → Español». */
internal fun Dictionary.pairName() = "${languageName(from)} → ${languageName(to)}"

private val MONTH = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", SPANISH)
private val ANY_DATE = DateTimeFormatter.ofPattern("uuuu-M-d", Locale.ROOT)

/** «noviembre de 2026»; tal cual si no es una fecha, y null si no la trae. StarDict las escribe con puntos o con guiones. */
internal fun dictionaryDate(date: String): String? = try {
    LocalDate.parse(date.replace('.', '-'), ANY_DATE).format(MONTH)
} catch (e: DateTimeParseException) {
    date.ifEmpty { null }
}

private fun String.capitalized() = replaceFirstChar { it.titlecase(SPANISH) }

private val DictionaryProblem.message: Int
    get() = when (this) {
        DictionaryProblem.NOT_ZIP -> R.string.dictionaries_failed_not_zip
        DictionaryProblem.NOT_STARDICT -> R.string.dictionaries_failed_not_stardict
        DictionaryProblem.SEVERAL -> R.string.dictionaries_failed_several
        DictionaryProblem.DAMAGED -> R.string.dictionaries_failed_damaged
        DictionaryProblem.NO_SPACE -> R.string.dictionaries_failed_space
        DictionaryProblem.OTHER -> R.string.dictionaries_failed_other
    }
