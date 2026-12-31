package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.tts.InstalledVoice
import io.github.guscoria.metanoiaatril.tts.TtsProblem
import io.github.guscoria.metanoiaatril.tts.VoiceTester
import io.github.guscoria.metanoiaatril.tts.byLanguage
import io.github.guscoria.metanoiaatril.tts.isSameLanguage
import io.github.guscoria.metanoiaatril.tts.openTtsSettings
import io.github.guscoria.metanoiaatril.ui.textFlush
import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pestaña Voz del panel: velocidad, tono y las voces fijadas, por idioma (docs/08, M-7 a M-9 y M-27). Probarlas y
 * fijarlas se hace en Ajustes › Voz.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceSettings(s: ReaderSettings, language: Locale, onChange: ((ReaderSettings) -> ReaderSettings) -> Unit, onOpenVoices: () -> Unit) {
    val context = LocalContext.current
    val options = rememberVoiceTester(language)?.let { it.options.collectAsStateWithLifecycle().value }
    VoiceSliders(s, options?.pitchSupported == true, onChange)
    if (options == null) return

    if (!options.canSpeak) {
        Text(stringResource(R.string.tts_no_voice, language.getDisplayLanguage(APP_LOCALE)), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = { openTtsSettings(context) }, Modifier.textFlush()) { Text(stringResource(R.string.tts_open_settings)) }
        return
    }
    val key = language.language
    // Las del idioma del libro, primero; las demás, solo con «Mostrar todas las fijadas».
    val groups = options.installed.byLanguageName(s.keptVoices)
        .filter { (_, voices) -> s.showAllPinned || isSameLanguage(voices.first().locale, language) }
        .sortedByDescending { (_, voices) -> isSameLanguage(voices.first().locale, language) }
        .map { (name, voices) -> name to voices.withIndex().filter { it.value.id in s.pinnedVoices } }
        .filter { (_, pinned) -> pinned.isNotEmpty() }
    // Una voz elegida que se desinstaló equivale a la del sistema, igual que al leer.
    val selected = s.ttsVoices[key]?.takeIf { id -> groups.any { (_, pinned) -> pinned.any { it.value.id == id } } }
    Label(R.string.settings_tts_pinned)
    FilterChip(
        selected = selected == null,
        onClick = { onChange { it.copy(ttsVoices = it.ttsVoices - key) } },
        label = { Text(stringResource(R.string.settings_tts_voice_default)) },
    )
    groups.forEach { (name, pinned) ->
        Column {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pinned.forEach { (index, voice) ->
                    FilterChip(
                        selected = selected == voice.id,
                        onClick = { onChange { it.copy(ttsVoices = it.ttsVoices + (key to voice.id)) } },
                        label = { Text(s.voiceNames[voice.id] ?: voiceLabel(index, voice)) },
                    )
                }
            }
        }
    }
    if (groups.isEmpty()) {
        Text(stringResource(R.string.settings_tts_none_pinned), style = MaterialTheme.typography.bodyMedium)
    }
    // Con «Mostrar todas las fijadas» puede haber grupos y ninguno del idioma del libro.
    val pinnedForBook = groups.any { (_, pinned) -> isSameLanguage(pinned.first().value.locale, language) }
    TextButton(onClick = onOpenVoices, Modifier.textFlush()) {
        Text(stringResource(if (pinnedForBook) R.string.settings_tts_more_voices else R.string.settings_tts_pin_voices))
    }
}

/** Las voces de cada idioma con su nombre («Español»), en orden alfabético. */
internal fun List<InstalledVoice>.byLanguageName(kept: Set<String>): List<Pair<String, List<InstalledVoice>>> =
    byLanguage(kept)
        .map { voices -> voices.first().locale.getDisplayLanguage(APP_LOCALE).replaceFirstChar { it.titlecase(APP_LOCALE) } to voices }
        .sortedWith(compareBy(Collator.getInstance(APP_LOCALE)) { it.first })

/** null hasta que la pantalla está a la vista. Se crea al volver a ella: así aparecen las voces recién instaladas. */
@Composable
internal fun rememberVoiceTester(language: Locale): VoiceTester? {
    val context = LocalContext.current
    var tester by remember { mutableStateOf<VoiceTester?>(null) }
    LifecycleResumeEffect(language) {
        val created = VoiceTester(context, language)
        tester = created
        onPauseOrDispose {
            created.close()
            tester = null
        }
    }
    return tester
}

/** Velocidad y tono (RF-TTS-006): los mismos en el lector y en Ajustes. */
@Composable
internal fun VoiceSliders(s: ReaderSettings, pitchSupported: Boolean, onChange: ((ReaderSettings) -> ReaderSettings) -> Unit) {
    SettingSlider(R.string.settings_tts_speed, s.ttsSpeed, 0.5..2.0, ::times) { v -> onChange { it.copy(ttsSpeed = tenths(v)) } }
    Detail(R.string.settings_tts_speed_detail)
    if (pitchSupported) {
        SettingSlider(R.string.settings_tts_pitch, s.ttsPitch, 0.5..2.0, ::times) { v -> onChange { it.copy(ttsPitch = tenths(v)) } }
    }
}

/** «Voz 3, México»; [index] es su lugar entre las de su idioma. */
@Composable
internal fun voiceLabel(index: Int, voice: InstalledVoice): String {
    val name = stringResource(R.string.settings_tts_voice_name, index + 1)
    val country = voice.locale.getDisplayCountry(APP_LOCALE)
    return if (country.isEmpty()) name else "$name, $country"
}

/** Por qué no se puede escuchar el libro y cómo arreglarlo (RF-TTS-002). */
@Composable
internal fun TtsProblemDialog(problem: TtsProblem, language: Locale, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tts_problem_title)) },
        text = {
            Text(
                when (problem) {
                    TtsProblem.NO_VOICE -> stringResource(R.string.tts_no_voice, language.getDisplayLanguage(APP_LOCALE))
                    TtsProblem.ENGINE -> stringResource(R.string.tts_problem_engine)
                    TtsProblem.UNSUPPORTED_BOOK -> stringResource(R.string.tts_problem_book)
                },
            )
        },
        confirmButton = {
            if (problem != TtsProblem.UNSUPPORTED_BOOK) {
                TextButton(
                    onClick = {
                        onDismiss()
                        openTtsSettings(context)
                    },
                ) { Text(stringResource(R.string.tts_open_settings)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

/** La app solo está en español; con el idioma del dispositivo se mezclarían los dos. */
internal val APP_LOCALE = Locale.forLanguageTag("es")

private fun times(value: Double) = "%.1fx".format(value)

private fun tenths(value: Double) = (value * 10).roundToInt() / 10.0
