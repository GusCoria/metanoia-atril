@file:OptIn(ExperimentalReadiumApi::class)

package io.github.guscoria.metanoiaatril.tts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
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
data class InstalledVoice(
    val id: String,
    val locale: Locale,
    /** La genérica de su región («es-US-language»): suena igual que otra de las que tienen nombre propio (docs/08, M-26). */
    val generic: Boolean = false,
)

/**
 * Las voces de [language], siempre en el mismo orden: su número («Voz 3») es el mismo en Ajustes y en el lector. En
 * español, solo las de México y Estados Unidos, en ese orden (S-5, decisión del usuario 2026-12-18); las demás regiones,
 * solo si no hay ninguna de esas. La genérica de una región solo se ofrece si es la única de ella (M-26). Una voz de
 * [kept] sale siempre, al final: pudo elegirse antes de esas reglas.
 */
internal fun List<InstalledVoice>.ofLanguage(language: Locale, kept: Set<String>): List<InstalledVoice> {
    val same = filter { isSameLanguage(it.locale, language) }.sortedWith(compareBy({ it.locale.country }, { it.id }))
    val regions = PREFERRED_REGIONS.entries.firstOrNull { isSameLanguage(Locale.forLanguageTag(it.key), language) }?.value.orEmpty()
    val unique = same.filterNot { voice -> voice.generic && same.any { !it.generic && it.locale.country == voice.locale.country } }
    val offered = unique.filter { it.locale.country in regions }.sortedBy { regions.indexOf(it.locale.country) }.ifEmpty { unique }
    return offered + same.filter { it.id in kept && it !in offered }
}

/** Una lista de voces por idioma. */
internal fun List<InstalledVoice>.byLanguage(kept: Set<String>): List<List<InstalledVoice>> =
    groupBy { iso3(it.locale) ?: it.locale.language }.values.map { it.ofLanguage(it.first().locale, kept) }

/**
 * Al apagarlo, el lector deja de ofrecer las voces de otros idiomas: los libros que usaban una vuelven a la del sistema,
 * para que no suene una voz distinta de la que se ve elegida.
 */
internal fun ReaderSettings.withShowAllPinned(show: Boolean, installed: List<InstalledVoice>): ReaderSettings {
    if (show) return copy(showAllPinned = true)
    val locales = installed.associate { it.id to it.locale }
    return copy(
        showAllPinned = false,
        ttsVoices = ttsVoices.filter { (language, id) -> locales[id]?.let { isSameLanguage(it, Locale.forLanguageTag(language)) } != false },
    )
}

/** Frase de prueba (docs/08, M-10); en un idioma sin frase, su nombre en ese idioma («Deutsch»). */
internal fun sampleFor(language: Locale): String =
    SAMPLES.entries.firstOrNull { isSameLanguage(Locale.forLanguageTag(it.key), language) }?.value
        ?: language.getDisplayLanguage(language)

private val SAMPLES = mapOf(
    "es" to "En un lugar de la Mancha, de cuyo nombre no quiero acordarme…",
    "en" to "It was the best of times, it was the worst of times…",
    "fr" to "Longtemps, je me suis couché de bonne heure.",
)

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

    private val _speaking = MutableStateFlow<String?>(null)

    /** Identificador de la voz que se está probando. */
    val speaking: StateFlow<String?> = _speaking.asStateFlow()

    private val engine: TextToSpeech = TextToSpeech(context.applicationContext) { status -> onReady(status) }

    init {
        // El fin de una prueba puede llegar cuando ya suena la siguiente: solo cuenta el de la voz en curso.
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String) = Unit

                override fun onDone(utteranceId: String) = ended(utteranceId)

                @Deprecated("Obligatorio en la clase base")
                override fun onError(utteranceId: String) = ended(utteranceId)

                override fun onStop(utteranceId: String, interrupted: Boolean) = ended(utteranceId)
            },
        )
    }

    private fun ended(voiceId: String) {
        _speaking.compareAndSet(voiceId, null)
    }

    private fun onReady(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            _options.value = VoiceOptions(language, emptyList(), null, canSpeak = false, pitchSupported = false)
            return
        }
        val all = engine.voices.orEmpty()
        val installed = all
            // Las voces en línea enviarían el texto del libro a un servidor: no se ofrecen.
            .filter { !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
            .map { InstalledVoice(it.name, it.locale, generic = FEATURE_GENERIC in it.features) }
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

    /** Prueba [voice] con la frase de su idioma y la velocidad y el tono de [settings]; si ya sonaba, la detiene. */
    fun toggleTest(voice: InstalledVoice, settings: ReaderSettings) {
        val wasSpeaking = _speaking.value == voice.id
        engine.stop()
        _speaking.value = null
        val installed = engine.voices.orEmpty().firstOrNull { it.name == voice.id }
        if (wasSpeaking || installed == null) return
        engine.voice = installed
        engine.setSpeechRate(settings.ttsSpeed.toFloat())
        engine.setPitch(settings.ttsPitch.toFloat())
        _speaking.value = voice.id
        if (engine.speak(sampleFor(voice.locale), TextToSpeech.QUEUE_FLUSH, null, voice.id) != TextToSpeech.SUCCESS) ended(voice.id)
    }

    fun close() = engine.shutdown()
}

internal fun ReaderSettings.toTtsPreferences() = AndroidTtsPreferences(
    speed = ttsSpeed,
    pitch = ttsPitch,
    voices = ttsVoices.entries.associate { (language, id) -> Language(language) to AndroidTtsEngine.Voice.Id(id) },
)

/** Marca del motor de Google en las voces genéricas. Otro motor que no la use enseña todas las suyas. */
private const val FEATURE_GENERIC = "legacySetLanguageVoice"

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
