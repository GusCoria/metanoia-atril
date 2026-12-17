package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.tts.TtsProblem
import io.github.guscoria.metanoiaatril.tts.VoiceTester
import io.github.guscoria.metanoiaatril.tts.openTtsSettings
import java.util.Locale
import kotlin.math.roundToInt

/** Lo que la pestaña Voz necesita del libro abierto. */
data class VoicePanelBook(
    val language: Locale,
    /** Texto del libro para probar las voces en su idioma. */
    val sample: () -> String,
    /** Pausa la lectura en curso para que no suene a la vez que la prueba. */
    val onBeforeTest: () -> Unit,
)

/** Pestaña Voz del panel: velocidad, tono y voz (RF-TTS-002, 003 y 006). */
@Composable
internal fun VoiceSettings(s: ReaderSettings, book: VoicePanelBook, onChange: ((ReaderSettings) -> ReaderSettings) -> Unit) {
    val context = LocalContext.current
    var tester by remember { mutableStateOf<VoiceTester?>(null) }
    // Se crea al volver a primer plano: así aparecen las voces recién instaladas desde los ajustes de Android.
    LifecycleResumeEffect(book.language) {
        val created = VoiceTester(context, book.language)
        tester = created
        onPauseOrDispose {
            created.close()
            tester = null
        }
    }

    SettingSlider(R.string.settings_tts_speed, s.ttsSpeed, 0.5..2.0, ::times) { v -> onChange { it.copy(ttsSpeed = tenths(v)) } }
    Detail(R.string.settings_tts_speed_detail)

    val options = tester?.let { it.options.collectAsStateWithLifecycle().value } ?: return
    if (options.pitchSupported) {
        SettingSlider(R.string.settings_tts_pitch, s.ttsPitch, 0.5..2.0, ::times) { v -> onChange { it.copy(ttsPitch = tenths(v)) } }
    }

    val languageName = book.language.getDisplayLanguage(APP_LOCALE)
    Text(stringResource(R.string.settings_tts_voice, languageName), style = MaterialTheme.typography.titleSmall)
    if (!options.canSpeak) {
        Text(stringResource(R.string.tts_no_voice, languageName), style = MaterialTheme.typography.bodyMedium)
    } else {
        val key = book.language.language
        // Una voz elegida que se desinstaló equivale a la predeterminada, igual que al leer.
        val selected = s.ttsVoices[key]?.takeIf { id -> options.voices.any { it.id == id } }
        val test = { id: String? ->
            book.onBeforeTest()
            tester?.test(id, book.sample(), s)
            Unit
        }
        VoiceRow(stringResource(R.string.settings_tts_voice_default), selected == null, { test(null) }) {
            onChange { it.copy(ttsVoices = it.ttsVoices - key) }
        }
        options.voices.forEachIndexed { index, voice ->
            val country = voice.locale.getDisplayCountry(APP_LOCALE)
            val name = stringResource(R.string.settings_tts_voice_name, index + 1)
            VoiceRow(if (country.isEmpty()) name else "$name · $country", selected == voice.id, { test(voice.id) }) {
                onChange { it.copy(ttsVoices = it.ttsVoices + (key to voice.id)) }
            }
        }
    }
    TextButton(onClick = { openTtsSettings(context) }) { Text(stringResource(R.string.tts_open_settings)) }
}

/** Probar no elige la voz (RF-TTS-003): son dos acciones distintas. */
@Composable
private fun VoiceRow(name: String, selected: Boolean, onTest: () -> Unit, onSelect: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).selectable(selected = selected, role = Role.RadioButton, onClick = onSelect).padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null)
            Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
        }
        IconButton(onClick = onTest) {
            Icon(painterResource(R.drawable.ic_play), contentDescription = stringResource(R.string.settings_tts_test, name))
        }
    }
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
private val APP_LOCALE = Locale.forLanguageTag("es")

private fun times(value: Double) = "%.1fx".format(value)

private fun tenths(value: Double) = (value * 10).roundToInt() / 10.0
