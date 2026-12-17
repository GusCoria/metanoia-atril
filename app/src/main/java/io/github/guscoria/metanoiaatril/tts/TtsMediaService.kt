@file:OptIn(ExperimentalReadiumApi::class)

package io.github.guscoria.metanoiaatril.tts

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dagger.hilt.android.AndroidEntryPoint
import io.github.guscoria.metanoiaatril.MainActivity
import javax.inject.Inject
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.readium.r2.shared.ExperimentalReadiumApi

/**
 * Servicio de reproducción (RF-TTS-008): mientras hay una lectura en voz alta, publica una sesión Media3. Media3
 * se encarga de la notificación con controles, de los controles de la pantalla de bloqueo y de mantener el servicio
 * en primer plano mientras suena. Termina cuando la lectura se detiene.
 */
@AndroidEntryPoint
class TtsMediaService : MediaSessionService() {

    @Inject lateinit var controller: TtsController

    private val scope = MainScope()
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            controller.session.collect { session ->
                mediaSession?.let { removeSession(it); it.release() }
                mediaSession = null
                if (session == null) {
                    stopSelf()
                    return@collect
                }
                mediaSession = MediaSession.Builder(this@TtsMediaService, SentencePlayer(session.navigator.asMedia3Player()))
                    .setId("tts-${session.bookId}")
                    .setSessionActivity(openAppIntent())
                    .setCallback(TrustedControllersOnly())
                    .build()
                    .also(::addSession)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        scope.cancel()
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    /**
     * El reproductor de Readium no ofrece anterior ni siguiente. Aquí se anuncian, y van de frase en frase como en el
     * lector: así aparecen en la notificación y la pantalla de bloqueo, y responden los botones de los auriculares.
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    private inner class SentencePlayer(player: Player) : ForwardingPlayer(player) {
        override fun getAvailableCommands(): Player.Commands = super.getAvailableCommands().buildUpon()
            .addAll(Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_NEXT)
            .build()

        override fun isCommandAvailable(command: Int): Boolean = availableCommands.contains(command)

        override fun seekToPrevious() = controller.previousSentence()

        override fun seekToNext() = controller.nextSentence()
    }

    /**
     * El servicio debe estar exportado (Media3), así que cualquier app podría intentar controlar la lectura.
     * Solo se aceptan controladores de confianza (sistema: notificación, pantalla de bloqueo, Bluetooth) y la propia app.
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    private inner class TrustedControllersOnly : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult =
            if (controller.isTrusted || controller.packageName == packageName) {
                super.onConnect(session, controller)
            } else {
                MediaSession.ConnectionResult.reject()
            }
    }

    /** Tocar la notificación vuelve a la app (MainActivity es singleTask: no crea otra instancia). */
    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
