@file:OptIn(ExperimentalReadiumApi::class)

package io.github.guscoria.metanoiaatril.tts

import android.app.Application
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
class TtsController @Inject constructor(@param:ApplicationContext private val context: Context) {

    // El navegador de Readium y su reproductor Media3 deben usarse en el hilo principal.
    private val scope = MainScope()
    private var endWatcher: Job? = null

    private val _session = MutableStateFlow<TtsSession?>(null)
    val session: StateFlow<TtsSession?> = _session.asStateFlow()

    /** Empieza a leer [publication] desde [from] (o desde el principio). Devuelve false si no es posible. */
    suspend fun start(bookId: Long, publication: Publication, from: Locator?): Boolean {
        stop()
        val factory = TtsNavigatorFactory(context.applicationContext as Application, publication) ?: run {
            Log.w(TAG, "El libro $bookId no admite lectura en voz alta")
            return false
        }
        val navigator = factory.createNavigator(
            listener = object : TtsNavigator.Listener {
                override fun onStopRequested() = stop()
            },
            initialLocator = from,
        ).getOrElse { error ->
            Log.w(TAG, "No se pudo iniciar el TTS: ${error.message}")
            return false
        }
        _session.value = TtsSession(bookId, navigator)
        // La app está en primer plano; Media3 promueve el servicio a primer plano al empezar a sonar.
        context.startService(Intent(context, TtsMediaService::class.java))
        navigator.play()
        // Al final del libro la lectura se detiene, sin marcarlo como terminado (doc 03, §1.1).
        endWatcher = scope.launch {
            navigator.playback.first { it.state is TtsNavigator.State.Ended }
            stop()
        }
        return true
    }

    fun togglePlayPause() {
        val navigator = _session.value?.navigator ?: return
        if (navigator.playback.value.playWhenReady) navigator.pause() else navigator.play()
    }

    fun stop() {
        endWatcher?.cancel()
        endWatcher = null
        val current = _session.value ?: return
        _session.value = null
        current.navigator.close()
    }

    private companion object {
        const val TAG = "TtsController"
    }
}
