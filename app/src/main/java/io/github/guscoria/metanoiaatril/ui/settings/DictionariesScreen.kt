package io.github.guscoria.metanoiaatril.ui.settings

import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import io.github.guscoria.metanoiaatril.ui.theme.textScale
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
            DictionaryList(dictionaries, padding, viewModel::activate, onOptions = { optionsFor = it }, install, openWeb)
        }

        dictionaries.firstOrNull { it.id == optionsFor }?.let { dictionary ->
            DictionaryOptionsSheet(dictionary, onDelete = { deleting = dictionary.id }, onDismiss = { optionsFor = null })
        }
        dictionaries.firstOrNull { it.id == deleting }?.let { dictionary ->
            AlertDialog(
                onDismissRequest = { deleting = null },
                title = { Text(stringResource(R.string.dictionaries_delete_title)) },
                text = { Text(stringResource(R.string.dictionaries_delete_body, dictionary.name)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.delete(dictionary.id)
                            deleting = null
                        },
                    ) { Text(stringResource(R.string.dictionaries_delete)) }
                },
                dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } },
            )
        }
    }

    when (val now = step) {
        null -> Unit
        DictionaryStep.Reading -> WorkingDialog(stringResource(R.string.dictionaries_reading), viewModel::cancel) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        is DictionaryStep.Confirm -> ConfirmDialog(now.draft, onInstall = { from, to -> viewModel.confirm(now.draft, from, to) }, viewModel::cancel)
        is DictionaryStep.Replace -> ReplaceDialog(now, onReplace = { viewModel.install(now.draft, now.from, now.to) }, viewModel::cancel)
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

/** Por pares de idiomas; en cada uno, el círculo marca el que se usa (docs/13, D-6). */
@Composable
private fun DictionaryList(
    dictionaries: List<Dictionary>,
    padding: PaddingValues,
    onActivate: (String) -> Unit,
    onOptions: (String) -> Unit,
    onInstall: () -> Unit,
    onOpenWeb: () -> Unit,
) {
    // Abajo, sitio para que el botón flotante no tape la última fila.
    LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 96.dp)) {
        dictionaries.groupBy { it.pairName() }.toSortedMap().forEach { (pair, inPair) ->
            item(key = pair) { PairTitle(pair) }
            items(inPair, key = { it.id }) { dictionary ->
                DictionaryRow(dictionary, onClick = { if (dictionary.missing) onInstall() else onActivate(dictionary.id) }, onOptions = { onOptions(dictionary.id) })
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
private fun PairTitle(pair: String) = Text(
    pair,
    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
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
        IconButton(onClick = onOptions) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.dictionaries_options, dictionary.name))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DictionaryOptionsSheet(dictionary: Dictionary, onDelete: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text(dictionary.name, style = MaterialTheme.typography.titleLarge)
                Secondary(listOfNotNull(dictionary.pairName(), dictionaryDate(dictionary.date)?.capitalized()).joinToString(" · "))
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

/** Sin los dos idiomas no se puede instalar (docs/13, D-2). */
@Composable
private fun ConfirmDialog(draft: DictionaryDraft, onInstall: (String, String) -> Unit, onCancel: () -> Unit) {
    var from by rememberSaveable { mutableStateOf(draft.languages?.first) }
    var to by rememberSaveable { mutableStateOf(draft.languages?.second) }
    var choosing by rememberSaveable { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.dictionaries_install_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(draft.name, style = MaterialTheme.typography.bodyLarge)
                Secondary(stringResource(R.string.dictionaries_install_size, words(draft.words), size(draft.size)))
                Spacer(Modifier.height(12.dp))
                // Con la letra grande, uno debajo de otro: a media anchura se partirían los nombres.
                FlowRow(maxItemsInEachRow = if (textScale() > 1.3f) 1 else 2, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LanguageField(R.string.dictionaries_from, from, Modifier.weight(1f)) { choosing = R.string.dictionaries_from }
                    LanguageField(R.string.dictionaries_to, to, Modifier.weight(1f)) { choosing = R.string.dictionaries_to }
                }
                Spacer(Modifier.height(12.dp))
                Secondary(stringResource(if (draft.languages == null) R.string.dictionaries_languages_missing else R.string.dictionaries_languages_check))
            }
        },
        confirmButton = {
            val pair = from?.let { a -> to?.let { b -> a to b } }
            TextButton(onClick = { pair?.let { onInstall(it.first, it.second) } }, enabled = pair != null) { Text(stringResource(R.string.dictionaries_install)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
    choosing?.let { field ->
        val isFrom = field == R.string.dictionaries_from
        LanguageDialog(
            selected = if (isFrom) from else to,
            onChoose = {
                if (isFrom) from = it else to = it
                choosing = null
            },
            onDismiss = { choosing = null },
        )
    }
}

@Composable
private fun LanguageField(@StringRes label: Int, code: String?, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(role = Role.DropdownList, onClick = onClick).padding(vertical = 4.dp)) {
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

/** Lo abre el navegador: Atril no se conecta ni descarga nada (docs/13, D-8). */
@Composable
private fun rememberOpenDictionariesWeb(): () -> Unit {
    val context = LocalContext.current
    val web = LocalUriHandler.current
    return {
        try {
            web.openUri("https://www.wikdict.com/page/download")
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
