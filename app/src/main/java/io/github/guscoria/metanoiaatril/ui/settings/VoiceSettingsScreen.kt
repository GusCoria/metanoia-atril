package io.github.guscoria.metanoiaatril.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.tts.InstalledVoice
import io.github.guscoria.metanoiaatril.tts.openTtsSettings
import io.github.guscoria.metanoiaatril.tts.sampleFor
import io.github.guscoria.metanoiaatril.tts.withShowAllPinned
import io.github.guscoria.metanoiaatril.ui.reader.APP_LOCALE
import io.github.guscoria.metanoiaatril.ui.reader.Detail
import io.github.guscoria.metanoiaatril.ui.reader.Label
import io.github.guscoria.metanoiaatril.ui.reader.VoiceSliders
import io.github.guscoria.metanoiaatril.ui.reader.byLanguageName
import io.github.guscoria.metanoiaatril.ui.reader.rememberVoiceTester
import io.github.guscoria.metanoiaatril.ui.reader.voiceLabel

/** Ajustes > Voz: probar las voces instaladas, fijar las que ofrece el lector y ponerles nombre (docs/08, M-7 a M-10, M-17, M-26 y M-27). */
@Composable
fun VoiceSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val saved by viewModel.settings.collectAsStateWithLifecycle()
    val tester = rememberVoiceTester(APP_LOCALE)
    val options = tester?.let { it.options.collectAsStateWithLifecycle().value }
    val speaking = tester?.let { it.speaking.collectAsStateWithLifecycle().value }
    var expanded by rememberSaveable { mutableStateOf(listOf<String>()) }
    var namingId by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(topBar = { SubscreenTopBar(R.string.settings_tab_voice, onBack) }) { padding ->
        val settings = saved ?: return@Scaffold
        // Las fijadas al entrar siguen a la vista aunque se dejen de fijar: así se puede deshacer un toque sin querer.
        val pinnedAtStart = rememberSaveable { settings.pinnedVoices.toList() }
        val languages = options?.installed.orEmpty().byLanguageName(settings.keptVoices + pinnedAtStart)
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceSliders(settings, options?.pitchSupported == true, viewModel::updateSettings)
                }
                if (options != null) {
                    SwitchEntry(R.drawable.ic_headphones, R.string.settings_voices_show_all, stringResource(R.string.settings_voices_show_all_detail), settings.showAllPinned) { show ->
                        viewModel.updateSettings { it.withShowAllPinned(show, options.installed) }
                    }
                }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label(R.string.settings_voices_installed)
                    if (options != null && languages.isEmpty()) {
                        Text(stringResource(R.string.settings_voices_none), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Detail(R.string.settings_voices_hint)
                    }
                }
            }
            languages.forEach { (language, voices) ->
                val open = language in expanded
                item(key = language) {
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    LanguageRow(language, voices, settings, open) { expanded = if (open) expanded - language else expanded + language }
                }
                if (open) {
                    itemsIndexed(voices, key = { _, voice -> voice.id }) { index, voice ->
                        VoiceRow(
                            voice = voice,
                            label = voiceLabel(index, voice),
                            number = stringResource(R.string.settings_tts_voice_name, index + 1),
                            settings = settings,
                            speaking = speaking == voice.id,
                            onTest = {
                                viewModel.pauseListening()
                                tester?.toggleTest(voice, settings)
                            },
                            onPin = { pinned -> viewModel.updateSettings { it.withVoicePinned(voice.id, pinned) } },
                            onName = { namingId = voice.id },
                        )
                    }
                }
            }
            item {
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                AndroidVoicesRow { openTtsSettings(context) }
            }
        }
        languages.firstNotNullOfOrNull { (_, voices) -> voices.withIndex().find { it.value.id == namingId } }?.let { (index, voice) ->
            VoiceNameDialog(
                label = voiceLabel(index, voice),
                initial = settings.voiceNames[voice.id].orEmpty(),
                onSave = { name -> viewModel.updateSettings { it.withVoiceName(voice.id, name) } },
                onDismiss = { namingId = null },
            )
        }
    }
}

@Composable
private fun LanguageRow(language: String, voices: List<InstalledVoice>, settings: ReaderSettings, open: Boolean, onToggle: () -> Unit) {
    val pinned = voices.count { it.id in settings.pinnedVoices }
    val count = pluralStringResource(R.plurals.settings_voices_count, voices.size, voices.size)
    val state = stringResource(if (open) R.string.state_expanded else R.string.state_collapsed)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = state }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(language, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (pinned == 0) count else "$count, " + pluralStringResource(R.plurals.settings_voices_pinned, pinned, pinned),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(painterResource(if (open) R.drawable.ic_expand_less else R.drawable.ic_expand_more), contentDescription = null)
    }
}

/** Tocarla la prueba, sin elegirla ni fijarla (RF-TTS-003); mantenerla pulsada le pone nombre. */
@Composable
private fun VoiceRow(
    voice: InstalledVoice,
    label: String,
    number: String,
    settings: ReaderSettings,
    speaking: Boolean,
    onTest: () -> Unit,
    onPin: (Boolean) -> Unit,
    onName: () -> Unit,
) {
    val name = settings.voiceNames[voice.id]
    val pinned = voice.id in settings.pinnedVoices
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (speaking) colors.secondaryContainer else Color.Transparent)
            .combinedClickable(
                onClickLabel = stringResource(if (speaking) R.string.tts_stop else R.string.settings_tts_test),
                onLongClickLabel = stringResource(R.string.settings_voice_name),
                onLongClick = onName,
                onClick = onTest,
            )
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(if (speaking) R.drawable.ic_stop else R.drawable.ic_play), contentDescription = null, tint = colors.primary)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(name ?: number, style = MaterialTheme.typography.bodyLarge)
            val country = voice.locale.getDisplayCountry(APP_LOCALE)
            val detail = if (name == null) country else label
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            if (speaking) Text(sampleFor(voice.locale), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
        }
        IconToggleButton(checked = pinned, onCheckedChange = onPin) {
            Icon(
                painterResource(if (pinned) R.drawable.ic_pin else R.drawable.ic_pin_outline),
                contentDescription = stringResource(R.string.settings_voice_pin, name ?: label),
            )
        }
    }
}

@Composable
private fun AndroidVoicesRow(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(stringResource(R.string.tts_open_settings), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.settings_voices_android_detail),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(painterResource(R.drawable.ic_open_external), contentDescription = null)
    }
}

@Composable
private fun VoiceNameDialog(label: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_voice_name)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.replace('\n', ' ').take(VOICE_NAME_MAX_CHARS) },
                label = { Text(label) },
                singleLine = true,
                supportingText = { Text(stringResource(R.string.settings_voice_name_hint)) },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(name)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Cabe en un chip del lector. */
private const val VOICE_NAME_MAX_CHARS = 30
