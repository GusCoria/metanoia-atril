package io.github.guscoria.metanoiaatril

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.content.IntentCompat
import androidx.core.os.BundleCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.guscoria.metanoiaatril.data.backup.AutomaticBackups
import io.github.guscoria.metanoiaatril.data.settings.HandledIntents
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import io.github.guscoria.metanoiaatril.ui.navigation.AtrilNavigation
import io.github.guscoria.metanoiaatril.ui.reader.ReaderPalette
import io.github.guscoria.metanoiaatril.ui.reader.VolumeKeyHost
import io.github.guscoria.metanoiaatril.ui.reader.palette
import io.github.guscoria.metanoiaatril.ui.theme.MetanoiaAtrilTheme
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * Solo aloja la UI y recibe los EPUB de Compartir y Abrir con (RF-IMP-001).
 * Es FragmentActivity porque el lector de Readium es un Fragment.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity(), VolumeKeyHost {

    override var volumeKeyHandler: ((forward: Boolean) -> Unit)? = null

    @Inject lateinit var handledIntents: HandledIntents

    @Inject lateinit var readerSettings: ReaderSettingsRepository

    @Inject lateinit var automaticBackups: AutomaticBackups

    private var themeReady = false

    private var pendingImport by mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!isTaskRoot) {
            moveToOwnTask()
            return
        }
        enableEdgeToEdge()
        savedInstanceState?.let { pendingImport = BundleCompat.getParcelableArrayList(it, PENDING_IMPORT, Uri::class.java).orEmpty() }
        // Al recrearse (rotación) el intent original ya se procesó. Desde Recientes, o tras una actualización,
        // Android repite el intent que abrió la tarea (p. ej. un Compartir antiguo): no debe volver a importarse.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) {
            val uris = intent.epubUris()
            if (uris.isNotEmpty()) {
                lifecycleScope.launch { if (handledIntents.markIfNew(intent.signature(uris))) pendingImport = uris }
            }
        }
        keepSplashUntilThemeIsReady()
        setContent {
            // Tema global (docs/08). Hasta leer el guardado (milisegundos) sigue la pantalla de arranque,
            // para no parpadear con otro color.
            val settings by readerSettings.settings.collectAsStateWithLifecycle(initialValue = null)
            val current = settings ?: return@setContent
            val theme = current.theme
            WindowAppearance(theme.palette)
            SideEffect {
                themeReady = true
                setTouchSounds(current.touchSounds)
            }
            MetanoiaAtrilTheme(theme, current.appFont, current.appTextSize) {
                AtrilNavigation(
                    selectedTabNameOnly = current.selectedTabNameOnly,
                    pendingImport = pendingImport,
                    onPendingImportConsumed = { pendingImport = emptyList() },
                )
            }
        }
    }

    /**
     * Telegram y otras abren el archivo con startActivityForResult: Android ignora entonces singleTask y crea otro Atril
     * dentro de su ventana. Se reenvía el intent a la ventana propia, con el permiso temporal sobre el archivo.
     */
    private fun moveToOwnTask() {
        // Antes de reenviar: si no, con Atril cerrado, Android 10 entrega el intent a esta misma instancia y el libro se pierde.
        finish()
        startActivity(
            Intent(intent)
                .setClass(this, MainActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }

    /** También al volver a Atril: puede seguir abierta de un mes a otro. */
    override fun onStart() {
        super.onStart()
        automaticBackups.makeIfDue()
    }

    /** Lo recibido puede seguir esperando a que se cree la carpeta de Atril. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelableArrayList(PENDING_IMPORT, ArrayList(pendingImport))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Siempre es una acción nueva del usuario: se importa aunque repita el último archivo, y se registra.
        val uris = intent.epubUris()
        if (uris.isEmpty()) return
        pendingImport = uris
        lifecycleScope.launch { handledIntents.markIfNew(intent.signature(uris)) }
    }

    // Con el ajuste activo y el lector abierto, las teclas de volumen pasan página en lugar de cambiar el volumen.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val handler = volumeKeyHandler
        if (handler == null || !keyCode.isVolumeKey()) return super.onKeyDown(keyCode, event)
        handler(keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (volumeKeyHandler != null && keyCode.isVolumeKey()) true else super.onKeyUp(keyCode, event)

    private fun Int.isVolumeKey() = this == KeyEvent.KEYCODE_VOLUME_DOWN || this == KeyEvent.KEYCODE_VOLUME_UP

    // shortcut: indicador experimental de Compose, que lo retirará. Pasar entonces a SoundEffectOnInteraction, que hoy no
    // alcanza los diálogos, menús ni hojas.
    @OptIn(ExperimentalFoundationApi::class)
    private fun setTouchSounds(enabled: Boolean) {
        ComposeFoundationFlags.isInteractionSoundEffectOnClickEnabled = enabled
    }

    /** Sin primer fotograma, Android mantiene la pantalla de arranque. */
    private fun keepSplashUntilThemeIsReady() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (themeReady) content.viewTreeObserver.removeOnPreDrawListener(this)
                    // Android 10 puede recrear la pantalla recién instalada: la destruida no llega a tener tema y bloqueaba a la nueva.
                    return themeReady || isDestroyed
                }
            },
        )
    }

    /** Fondo de la ventana, arranque siguiente e iconos de las barras del sistema acordes con el tema. */
    @Composable
    private fun WindowAppearance(palette: ReaderPalette) {
        val view = LocalView.current
        LaunchedEffect(palette) {
            val isDark = palette.isDark
            window.setBackgroundDrawable(palette.background.toDrawable())
            // Android lo recuerda para el próximo arranque en frío. En Android 10 y 11 no existe: allí siempre es claro.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                splashScreen.setSplashScreenTheme(if (isDark) R.style.Theme_MetanoiaAtril_Splash_Dark else R.style.Theme_MetanoiaAtril)
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    private fun Intent.signature(uris: List<Uri>) = "$action|${uris.joinToString("|")}"

    /** El permiso sobre estas URI es temporal: el importador copia el archivo enseguida. */
    private fun Intent.epubUris(): List<Uri> = when (action) {
        Intent.ACTION_VIEW -> listOfNotNull(data)
        Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java))
        Intent.ACTION_SEND_MULTIPLE ->
            IntentCompat.getParcelableArrayListExtra(this, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        else -> emptyList()
    }

    private companion object {
        const val PENDING_IMPORT = "pendingImport"
    }
}
