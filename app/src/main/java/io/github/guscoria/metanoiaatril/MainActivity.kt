package io.github.guscoria.metanoiaatril

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.guscoria.metanoiaatril.data.settings.HandledIntents
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import io.github.guscoria.metanoiaatril.ui.navigation.AtrilNavigation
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

    private var pendingImport by mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Al recrearse (rotación) el intent original ya se procesó. Desde Recientes, o tras una actualización,
        // Android repite el intent que abrió la tarea (p. ej. un Compartir antiguo): no debe volver a importarse.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) {
            val uris = intent.epubUris()
            if (uris.isNotEmpty()) {
                lifecycleScope.launch { if (handledIntents.markIfNew(intent.signature(uris))) pendingImport = uris }
            }
        }
        setContent {
            // Tema global (docs/08). Hasta leer el guardado (milisegundos) se muestra solo el fondo de la ventana,
            // para no parpadear con el tema predeterminado.
            val settings by readerSettings.settings.collectAsStateWithLifecycle(initialValue = null)
            val theme = settings?.theme ?: return@setContent
            SystemBarsAppearance(isDark = theme.palette.isDark)
            MetanoiaAtrilTheme(theme) {
                AtrilNavigation(
                    pendingImport = pendingImport,
                    onPendingImportConsumed = { pendingImport = emptyList() },
                )
            }
        }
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

    /** Iconos de las barras del sistema legibles sobre el fondo del tema. */
    @Composable
    private fun SystemBarsAppearance(isDark: Boolean) {
        val view = LocalView.current
        LaunchedEffect(isDark) {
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
}
