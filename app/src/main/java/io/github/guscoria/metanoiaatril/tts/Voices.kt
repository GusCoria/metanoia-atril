@file:OptIn(ExperimentalReadiumApi::class)

package io.github.guscoria.metanoiaatril.tts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import java.util.Locale
import java.util.MissingResourceException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.readium.navigator.media.tts.android.AndroidTtsEngine
import org.readium.navigator.media.tts.android.AndroidTtsPreferences
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.util.Language

/** Voz instalada. Android no informa si es femenina o masculina (RF-TTS-002): se distinguen escuchándolas. */
data class InstalledVoice(val id: String, val locale: Locale)

/** Voces instaladas en el dispositivo, vistas desde un libro en [language]. */
data class VoiceOptions(
    val language: Locale,
    /** De todos los idiomas. */
    val installed: List<InstalledVoice>,
    /** La que el motor usa para [language]. */
    val defaultVoiceId: String?,
    /** false: no hay voz para [language]. Es true si el motor no enumera sus voces pero dice admitir el idioma. */
    val canSpeak: Boolean,
    val pitchSupported: Boolean,
) {
    /**
     * Las del idioma del libro. En español, solo las de México y Estados Unidos, en ese orden (S-5, decisión del
     * usuario 2026-12-18); las demás regiones, solo si no hay ninguna de esas. En otros idiomas, primero la región
     * del libro.
     */
    val voices: List<InstalledVoice> = installed
        .filter { isSameLanguage(it.locale, language) }
        .let { same ->
            val regions = PREFERRED_REGIONS[language.language].orEmpty()
            same.filter { it.locale.country in regions }
                .sortedWith(compareBy({ regions.indexOf(it.locale.country) }, { it.id }))
                .ifEmpty { same.sortedWith(compareBy({ it.locale.country != language.country }, { it.locale.country }, { it.id })) }
        }

    /**
     * Voz para un fragmento en [fragment] cuando el usuario no eligió ninguna para ese idioma. Sin voz instalada, lo
     * lee la principal: [chosenVoiceId] o la predeterminada (RF-TTS-011).
     */
    fun voiceFor(fragment: Locale, chosenVoiceId: String?): String? {
        if (isSameLanguage(fragment, language)) return defaultVoiceId
        val compatible = installed.firstOrNull { it.locale == fragment } ?: installed.firstOrNull { isSameLanguage(it.locale, fragment) }
        return compatible?.id ?: chosenVoiceId ?: defaultVoiceId
    }
}

/**
 * Voces instaladas y prueba de cada una (RF-TTS-002/003). Usa su propia conexión con el motor, porque Readium no dice
 * qué voces están instaladas (el motor puede ofrecer un idioma sin tenerlo) ni permite probarlas. Hay que cerrarlo con [close].
 */
class VoiceTester(context: Context, private val language: Locale) {

    private val _options = MutableStateFlow<VoiceOptions?>(null)

    /** null mientras el motor arranca. */
    val options: StateFlow<VoiceOptions?> = _options.asStateFlow()

    private val engine: TextToSpeech = TextToSpeech(context.applicationContext) { status -> onReady(status) }

    private fun onReady(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            _options.value = VoiceOptions(language, emptyList(), null, canSpeak = false, pitchSupported = false)
            return
        }
        val all = engine.voices.orEmpty()
        val installed = all
            // Las voces en línea enviarían el texto del libro a un servidor: no se ofrecen.
            .filter { !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
            .map { InstalledVoice(it.name, it.locale) }
        val compatible = installed.filter { isSameLanguage(it.locale, language) }
        // Solo si ya está instalado: con setLanguage, el motor de Google descarga por su cuenta el idioma que falta.
        if (compatible.isNotEmpty()) engine.language = language
        val engineDefault = engine.voice?.name
        _options.value = VoiceOptions(
            language = language,
            installed = installed,
            defaultVoiceId = compatible.firstOrNull { it.id == engineDefault }?.id ?: compatible.firstOrNull()?.id,
            canSpeak = compatible.isNotEmpty() || (all.isEmpty() && engine.isLanguageAvailable(language) >= TextToSpeech.LANG_AVAILABLE),
            pitchSupported = engine.setPitch(1f) == TextToSpeech.SUCCESS,
        )
    }

    /** Lee [sample] con [voiceId] (null = la predeterminada) y la velocidad y el tono de [settings]. */
    fun test(voiceId: String?, sample: String, settings: ReaderSettings) {
        engine.stop()
        engine.language = language
        val id = voiceId ?: options.value?.defaultVoiceId
        engine.voices.orEmpty().firstOrNull { it.name == id }?.let { engine.voice = it }
        engine.setSpeechRate(settings.ttsSpeed.toFloat())
        engine.setPitch(settings.ttsPitch.toFloat())
        engine.speak(sample, TextToSpeech.QUEUE_FLUSH, null, "voice-test")
    }

    fun close() = engine.shutdown()
}

internal fun ReaderSettings.toTtsPreferences() = AndroidTtsPreferences(
    speed = ttsSpeed,
    pitch = ttsPitch,
    voices = ttsVoices.entries.associate { (language, id) -> Language(language) to AndroidTtsEngine.Voice.Id(id) },
)

private val PREFERRED_REGIONS = mapOf("es" to listOf("MX", "US"))

/** Compara sin región. Algunos motores usan códigos de tres letras ("spa") y los libros, de dos ("es"). */
internal fun isSameLanguage(a: Locale, b: Locale): Boolean =
    a.language == b.language || (iso3(a) != null && iso3(a) == iso3(b))

private fun iso3(locale: Locale): String? = try {
    locale.isO3Language.ifEmpty { null }
} catch (_: MissingResourceException) {
    null
}

/** Abre los ajustes de voz de Android, donde se instalan las voces (RF-TTS-002). */
fun openTtsSettings(context: Context) {
    try {
        context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
    } catch (_: ActivityNotFoundException) {
        // La acción no es pública y algún fabricante puede no tenerla: se abren los ajustes generales.
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}
