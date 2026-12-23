@file:OptIn(ExperimentalReadiumApi::class)

package io.github.guscoria.metanoiaatril.tts

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.util.Log
import androidx.media3.common.C
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.db.SessionKind
import io.github.guscoria.metanoiaatril.data.reading.JointSession
import io.github.guscoria.metanoiaatril.data.reading.ReadingLog
import io.github.guscoria.metanoiaatril.data.reading.SessionMeter
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.readium.navigator.media.tts.AndroidTtsNavigator
import org.readium.navigator.media.tts.TtsNavigator
import org.readium.navigator.media.tts.TtsNavigatorFactory
import org.readium.navigator.media.tts.android.AndroidTtsEngine
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.util.getOrElse
import androidx.media3.common.AudioAttributes as Media3AudioAttributes

/** Lectura en voz alta en curso de un libro. */
class TtsSession(val bookId: Long, val navigator: AndroidTtsNavigator, val listeningMeter: SessionMeter?)

/** Motivo por el que no se puede leer en voz alta, para informar al usuario (RF-TTS-002). */
enum class TtsProblem { NO_VOICE, ENGINE, UNSUPPORTED_BOOK }

/** Idioma principal del libro según sus metadatos; si no lo declara, el del dispositivo (igual que Readium). */
val Publication.speechLocale: Locale get() = metadata.language?.locale ?: Locale.getDefault()

/**
 * Dueño de la lectura en voz alta (RF-TTS-001: motor TTS de Android vía Readium). Es único en la app porque la
 * lectura debe seguir con la pantalla apagada y en segundo plano, más allá de la vida de la pantalla del lector.
 * [TtsMediaService] publica la sesión (notificación, pantalla de bloqueo).
 */
@Singleton
class TtsController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: BookRepository,
    private val settingsRepository: ReaderSettingsRepository,
    private val readingLog: ReadingLog,
) {

    // El navegador de Readium y su reproductor Media3 deben usarse en el hilo principal.
    private val scope = MainScope()
    private var sessionJob: Job? = null

    /** Mide el tiempo escuchado. Se conserva entre saltos del mismo libro, que sustituyen la sesión de voz. */
    private var listeningMeter: SessionMeter? = null
    private var listeningBookId: Long? = null

    /** Voz elegida para el idioma del libro en curso; lee también los fragmentos en idiomas sin voz. */
    private var chosenVoiceId: String? = null

    private val audioManager = context.getSystemService(AudioManager::class.java)

    /**
     * Perder el foco (otra app, una llamada) pausa, y recuperarlo no reanuda (RF-TTS-009). Los avisos breves, como el
     * sonido de una notificación (LOSS_TRANSIENT_CAN_DUCK), no pausan: decisión del usuario.
     */
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .setOnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause()
        }
        .build()

    private val _session = MutableStateFlow<TtsSession?>(null)
    val session: StateFlow<TtsSession?> = _session.asStateFlow()

    /** Se conserva al saltar a otro punto y se quita al detener la lectura. */
    val sleepTimer = SleepTimer()

    private val _problem = MutableStateFlow<TtsProblem?>(null)

    /** Último fallo, hasta que el usuario lo cierra con [dismissProblem]. */
    val problem: StateFlow<TtsProblem?> = _problem.asStateFlow()

    fun dismissProblem() {
        _problem.value = null
    }

    private fun fail(problem: TtsProblem, detail: String) {
        Log.w(TAG, detail)
        stop()
        _problem.value = problem
    }

    /**
     * Prepara la lectura de [publication] en [from] (o al principio) y la inicia si [play]. Devuelve false si no es
     * posible. Si [from] lleva texto, empieza en la frase que lo contiene; si no, al inicio de su párrafo.
     * También sirve para saltar a otro punto: sustituye a la lectura en curso. No se usa el go() del navegador
     * porque en Readium 3.4.0 mueve la voz sin actualizar su ubicación, y el resaltado se queda en el párrafo anterior.
     * [joint]: la sesión del libro abierto si lo escuchado se suma a lo leído.
     */
    suspend fun start(bookId: Long, publication: Publication, from: Locator?, joint: JointSession?, play: Boolean = true): Boolean {
        val replaced = _session.value
        replaced?.navigator?.pause()
        // Sin esta comprobación se leería con una voz de otro idioma, o con una en línea, que envía el texto a un servidor.
        val language = publication.speechLocale
        val tester = VoiceTester(context, language)
        val voices = try {
            tester.options.filterNotNull().first()
        } finally {
            tester.close()
        }
        if (!voices.canSpeak) {
            fail(TtsProblem.NO_VOICE, "Sin voz para ${language.toLanguageTag()}")
            return false
        }
        val factory = TtsNavigatorFactory(
            context.applicationContext as Application,
            publication,
            voiceSelector = { fragment, available ->
                val id = voices.voiceFor(fragment?.locale ?: language, chosenVoiceId)
                available.firstOrNull { it.id.value == id }
            },
        ) ?: run {
            fail(TtsProblem.UNSUPPORTED_BOOK, "El libro $bookId no admite lectura en voz alta")
            return false
        }
        val navigator = factory.createNavigator(
            listener = object : TtsNavigator.Listener {
                override fun onStopRequested() = stop()
            },
            initialLocator = from,
            initialPreferences = settingsRepository.settings.first().toTtsPreferences(),
        ).getOrElse { error ->
            val unsupported = error is TtsNavigatorFactory.Error.UnsupportedPublication
            fail(if (unsupported) TtsProblem.UNSUPPORTED_BOOK else TtsProblem.ENGINE, "No se pudo iniciar el TTS: ${error.message}")
            return false
        }
        // Readium 3.4.0 no pausa en las pérdidas temporales (llamadas) e ignora si se le deniega el foco. Con este uso
        // deja de gestionarlo, y lo hace handleAudioFocus; la sesión sigue publicando los atributos correctos.
        navigator.asMedia3Player().setAudioAttributes(
            Media3AudioAttributes.Builder().setUsage(C.USAGE_VOICE_COMMUNICATION_SIGNALLING).build(),
            false,
        )
        from?.text?.takeUnless { it.highlight.isNullOrBlank() }?.let { navigator.skipToSentence(it) }
        // Mientras el motor arrancaba, el usuario pudo detener la lectura o pedir otro salto.
        if (_session.value !== replaced) {
            navigator.close()
            return false
        }
        sessionJob?.cancel()
        listeningMeter?.suspend()
        val newListening = replaced?.bookId != bookId
        if (listeningBookId != bookId) {
            listeningMeter = repository.getBook(bookId)?.let { readingLog.meter(it.contentHash, SessionKind.LISTEN) }
            listeningBookId = bookId
        }
        listeningMeter?.joint = joint
        // Saltar a otra frase no es empezar de nuevo: conserva la pausa a mano.
        if (newListening) listeningMeter?.arm(settingsRepository.settings.first().listeningClockManual)
        listeningMeter?.onJump()
        _session.value = TtsSession(bookId, navigator, listeningMeter)
        replaced?.navigator?.close()
        // La app está en primer plano; Media3 promueve el servicio a primer plano al empezar a sonar.
        context.startService(Intent(context, TtsMediaService::class.java))
        if (play) navigator.play()
        sessionJob = scope.launch {
            // Aquí y no en el lector: también debe guardarse con la pantalla apagada.
            launch {
                navigator.location.map { it.utteranceLocator }.distinctUntilChanged()
                    .collect { repository.saveTtsPosition(bookId, it) }
            }
            launch { applySettings(navigator, language) }
            launch { handleFailures(navigator, language) }
            launch { handleAudioFocus(navigator) }
            launch { handleSleepTimer(navigator) }
            listeningMeter?.let { launch { measureListening(navigator, publication, it) } }
            // Al final del libro la lectura se detiene, sin marcarlo como terminado (doc 03, §1.1).
            navigator.playback.first { it.state is TtsNavigator.State.Ended }
            stop()
        }
        return true
    }

    /** Los cambios del panel se aplican al momento. Cambiar la velocidad pausa la lectura (RF-TTS-006). */
    private suspend fun applySettings(navigator: AndroidTtsNavigator, language: Locale) {
        settingsRepository.settings.distinctUntilChanged().collect { settings ->
            chosenVoiceId = settings.ttsVoices[language.language]
            val preferences = settings.toTtsPreferences()
            val current = navigator.settings.value
            if (preferences.speed != current.speed) navigator.pause()
            navigator.submitPreferences(
                preferences.copy(language = current.language.takeIf { current.overrideContentLanguage }),
            )
        }
    }

    /** Se observa el estado, y no los botones, porque también se reanuda desde la notificación o los auriculares. */
    private suspend fun handleAudioFocus(navigator: AndroidTtsNavigator) {
        navigator.playback.map { it.playWhenReady }.distinctUntilChanged().collect { playing ->
            if (!playing) {
                audioManager.abandonAudioFocusRequest(focusRequest)
            } else if (audioManager.requestAudioFocus(focusRequest) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                navigator.pause() // Por ejemplo, durante una llamada.
            }
        }
    }

    private suspend fun measureListening(navigator: AndroidTtsNavigator, publication: Publication, meter: SessionMeter) = coroutineScope {
        val pages = publication.positions().size
        launch {
            navigator.location.map { it.utteranceLocator }.distinctUntilChanged().collect { locator ->
                // La voz no informa de la página, pero sí del progreso total, que Readium reparte por igual entre ellas.
                // El margen evita caer en la página anterior por el redondeo.
                meter.onMoved(locator.locations.totalProgression?.let { (it * pages + 1e-6).toInt().coerceAtMost(pages - 1) + 1 })
            }
        }
        navigator.playback.map { it.playWhenReady }.distinctUntilChanged()
            .collect { playing -> if (playing) meter.resume() else meter.suspend() }
    }

    /** Pausa la lectura al llegar al límite del temporizador (RF-TTS-007). */
    private suspend fun handleSleepTimer(navigator: AndroidTtsNavigator) = coroutineScope {
        launch {
            navigator.playback.map { it.playWhenReady }.distinctUntilChanged().collectLatest { playing ->
                if (playing) sleepTimer.clearEnded()
                while (playing) {
                    delay(1_000)
                    if (sleepTimer.onSecondPlayed()) navigator.pause()
                }
            }
        }
        // Capítulo = archivo del EPUB (D-TTS-6). Se pausa ya en el siguiente: al reanudar, empieza ahí.
        var chapter = navigator.playback.value.index
        navigator.playback.map { it.index }.distinctUntilChanged().collect { current ->
            // En pausa, avanzar a mano hasta otro capítulo no gasta el temporizador.
            if (navigator.playback.value.playWhenReady && sleepTimer.onChapterChanged(chapter, current)) navigator.pause()
            chapter = current
        }
    }

    private suspend fun handleFailures(navigator: AndroidTtsNavigator, language: Locale) {
        navigator.playback.map { it.state }.distinctUntilChanged().collect { state ->
            if (state !is TtsNavigator.State.Failure) return@collect
            val cause = (state.error as? TtsNavigator.Error.EngineError<*>)?.cause
            val missing = (cause as? AndroidTtsEngine.Error.LanguageMissingData)?.language?.locale
            if (missing != null && !isSameLanguage(missing, language)) {
                // RF-TTS-011: un fragmento en otro idioma sin voz se lee con la principal.
                // shortcut: Readium solo permite forzarla para el resto de la lectura, no para un fragmento.
                val preferences = settingsRepository.settings.first().toTtsPreferences()
                navigator.submitPreferences(preferences.copy(language = navigator.settings.value.language))
                navigator.play()
                return@collect
            }
            val noVoice = missing != null || cause == AndroidTtsEngine.Error.NotInstalledYet
            fail(if (noVoice) TtsProblem.NO_VOICE else TtsProblem.ENGINE, "Fallo del TTS: ${cause?.message ?: state.error.message}")
        }
    }

    fun pause() {
        _session.value?.navigator?.pause()
    }

    fun togglePlayPause() {
        val navigator = _session.value?.navigator ?: return
        if (navigator.playback.value.playWhenReady) navigator.pause() else navigator.play()
    }

    /**
     * Readium solo sabe empezar al inicio de un párrafo: desde ahí se avanza, en pausa, hasta la frase que contiene
     * [mark]. Si no aparece en el párrafo, se vuelve a su inicio.
     * shortcut: si el párrafo repite una frase idéntica, se queda en la primera; comparar más contexto si molesta.
     */
    private suspend fun AndroidTtsNavigator.skipToSentence(mark: Locator.Text) {
        val text = mark.highlight.orEmpty()
        val paragraph = location.value.utteranceLocator.locations
        var skipped = 0
        while (!containsMark(location.value.utterance, text, mark.before.orEmpty())) {
            val before = location.value
            if (hasNextUtterance()) {
                skipToNextUtterance()
                withTimeoutOrNull(SKIP_TIMEOUT_MS) { location.first { it != before } }
            }
            if (location.value != before) skipped++
            if (location.value == before || location.value.utteranceLocator.locations != paragraph) {
                repeat(skipped) { skipToPreviousUtterance() }
                return
            }
        }
    }

    fun nextSentence() {
        _session.value?.navigator?.skipToNextUtterance()
    }

    fun previousSentence() {
        _session.value?.navigator?.skipToPreviousUtterance()
    }

    fun stop() {
        sessionJob?.cancel()
        sessionJob = null
        listeningMeter?.suspend()
        sleepTimer.set(null)
        sleepTimer.clearEnded()
        val current = _session.value ?: return
        _session.value = null
        current.navigator.close()
        audioManager.abandonAudioFocusRequest(focusRequest)
    }

    private companion object {
        const val TAG = "TtsController"
        const val SKIP_TIMEOUT_MS = 1_000L
    }
}

/**
 * La frase leída [utterance] contiene [mark]: entera (una frase tocada) o desde la mitad (la marca puesta desde la
 * selección), y entonces lo que la precede en la frase es el final de [before]. El texto tocado viene del WebView y el
 * leído, del XHTML: se comparan solo letras y números, porque pueden diferir en espacios y guiones invisibles.
 */
internal fun containsMark(utterance: String, mark: String, before: String): Boolean {
    val sentence = utterance.letters()
    val text = mark.letters().ifEmpty { return false }
    val context = before.letters()
    var at = sentence.indexOf(text)
    while (at >= 0) {
        if (context.endsWith(sentence.substring(0, at))) return true
        at = sentence.indexOf(text, at + 1)
    }
    return false
}

private fun String.letters() = filter(Char::isLetterOrDigit)
