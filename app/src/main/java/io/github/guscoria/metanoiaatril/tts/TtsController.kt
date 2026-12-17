@file:OptIn(ExperimentalReadiumApi::class)

package io.github.guscoria.metanoiaatril.tts

import android.app.Application
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.readium.navigator.media.tts.AndroidTtsNavigator
import org.readium.navigator.media.tts.TtsNavigator
import org.readium.navigator.media.tts.TtsNavigatorFactory
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.getOrElse

/** Lectura en voz alta en curso de un libro. */
class TtsSession(val bookId: Long, val navigator: AndroidTtsNavigator)

/**
 * Dueño de la lectura en voz alta (RF-TTS-001: motor TTS de Android vía Readium). Es único en la app porque la
 * lectura debe seguir con la pantalla apagada y en segundo plano, más allá de la vida de la pantalla del lector.
 * [TtsMediaService] publica la sesión (notificación, pantalla de bloqueo).
 */
@Singleton
class TtsController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: BookRepository,
) {

    // El navegador de Readium y su reproductor Media3 deben usarse en el hilo principal.
    private val scope = MainScope()
    private var sessionJob: Job? = null

    private val _session = MutableStateFlow<TtsSession?>(null)
    val session: StateFlow<TtsSession?> = _session.asStateFlow()

    /**
     * Prepara la lectura de [publication] en [from] (o al principio) y la inicia si [play]. Devuelve false si no es
     * posible. Si [from] lleva texto, empieza en esa frase; si no, al inicio de su párrafo.
     * También sirve para saltar a otro punto: sustituye a la lectura en curso. No se usa el go() del navegador
     * porque en Readium 3.4.0 mueve la voz sin actualizar su ubicación, y el resaltado se queda en el párrafo anterior.
     */
    suspend fun start(bookId: Long, publication: Publication, from: Locator?, play: Boolean = true): Boolean {
        val replaced = _session.value
        replaced?.navigator?.pause()
        val factory = TtsNavigatorFactory(context.applicationContext as Application, publication) ?: run {
            Log.w(TAG, "El libro $bookId no admite lectura en voz alta")
            stop()
            return false
        }
        val navigator = factory.createNavigator(
            listener = object : TtsNavigator.Listener {
                override fun onStopRequested() = stop()
            },
            initialLocator = from,
        ).getOrElse { error ->
            Log.w(TAG, "No se pudo iniciar el TTS: ${error.message}")
            stop()
            return false
        }
        from?.text?.highlight?.let { navigator.skipToSentence(it) }
        // Mientras el motor arrancaba, el usuario pudo detener la lectura o pedir otro salto.
        if (_session.value !== replaced) {
            navigator.close()
            return false
        }
        sessionJob?.cancel()
        _session.value = TtsSession(bookId, navigator)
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
            // Al final del libro la lectura se detiene, sin marcarlo como terminado (doc 03, §1.1).
            navigator.playback.first { it.state is TtsNavigator.State.Ended }
            stop()
        }
        return true
    }

    fun togglePlayPause() {
        val navigator = _session.value?.navigator ?: return
        if (navigator.playback.value.playWhenReady) navigator.pause() else navigator.play()
    }

    /**
     * Readium solo sabe empezar al inicio de un párrafo: desde ahí se avanza, en pausa, hasta [sentence]. Si no aparece
     * en el párrafo, se vuelve a su inicio.
     * shortcut: si el párrafo repite una frase idéntica, se queda en la primera; comparar el contexto si molesta.
     */
    private suspend fun AndroidTtsNavigator.skipToSentence(sentence: String) {
        val paragraph = location.value.utteranceLocator.locations
        var skipped = 0
        while (!isSameSentence(location.value.utterance, sentence)) {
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
        val current = _session.value ?: return
        _session.value = null
        current.navigator.close()
    }

    private companion object {
        const val TAG = "TtsController"
        const val SKIP_TIMEOUT_MS = 1_000L
    }
}

/** El texto tocado viene del WebView y el leído, del XHTML: pueden diferir en espacios y guiones invisibles. */
internal fun isSameSentence(a: String, b: String): Boolean =
    a.filter(Char::isLetterOrDigit) == b.filter(Char::isLetterOrDigit)
