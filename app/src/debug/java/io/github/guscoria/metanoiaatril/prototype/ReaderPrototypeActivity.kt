package io.github.guscoria.metanoiaatril.prototype

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.guscoria.metanoiaatril.R
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.util.DirectionalNavigationAdapter
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.shared.util.toAbsoluteUrl
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser

/**
 * PROTOTIPO, solo debug (docs/05, punto 4). Comprueba con Readium 3.4:
 * 1. abrir un EPUB elegido por SAF (sin permisos de almacenamiento);
 * 2. márgenes en los cuatro lados con el relleno del contenedor (D-LEC-3);
 * 3. guardar y restaurar el Locator completo (D-LEC-9) al rotar y al reabrir.
 *
 * No es código de la Fase 1: guarda en SharedPreferences y no tiene ViewModel.
 * Uso: `am start -n io.github.guscoria.metanoiaatril/.prototype.ReaderPrototypeActivity [--ez pick true]`.
 */
@OptIn(ExperimentalReadiumApi::class)
class ReaderPrototypeActivity : FragmentActivity() {

    private val prefs by lazy { getSharedPreferences("reader_prototype", MODE_PRIVATE) }

    private val pickEpub = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            finish()
            return@registerForActivityResult
        }
        // Permiso persistente: permite reabrir el libro tras reiniciar la app sin volver a elegirlo.
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        prefs.edit { putString(KEY_URI, uri.toString()).remove(KEY_LOCATOR) }
        open(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val publication = openedPublication
        // Readium exige fijar la fábrica antes de super.onCreate para que el FragmentManager pueda restaurar el navegador.
        supportFragmentManager.fragmentFactory =
            if (savedInstanceState != null && publication != null) navigatorFactory(publication)
            else EpubNavigatorFragment.createDummyFactory()
        super.onCreate(savedInstanceState)
        setContentView(buildLayout())

        when {
            // Cambio de configuración (rotación): el fragmento ya fue restaurado.
            savedInstanceState != null && publication != null -> observeNavigator()
            // El proceso murió y la publicación en memoria se perdió: se cierra, como indica la guía de Readium.
            savedInstanceState != null -> finish()
            intent.getBooleanExtra(EXTRA_PICK, false) -> pickEpub.launch(arrayOf(EPUB_MIME))
            else -> prefs.getString(KEY_URI, null)?.let { open(it.toUri()) } ?: pickEpub.launch(arrayOf(EPUB_MIME))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            openedPublication?.close()
            openedPublication = null
        }
    }

    /** Contenedor con margen en los cuatro lados, sumado a las barras del sistema (D-LEC-3). */
    private fun buildLayout(): FrameLayout {
        val container = FragmentContainerView(this).apply { id = R.id.prototype_navigator_container }
        val margin = (MARGIN_DP * resources.displayMetrics.density).toInt()
        return FrameLayout(this).apply {
            addView(container)
            ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                view.setPadding(bars.left + margin, bars.top + margin, bars.right + margin, bars.bottom + margin)
                WindowInsetsCompat.CONSUMED
            }
        }
    }

    private fun open(uri: Uri) {
        lifecycleScope.launch {
            val publication = openPublication(uri) ?: return@launch
            openedPublication?.close()
            openedPublication = publication
            supportFragmentManager.fragmentFactory = navigatorFactory(publication)
            supportFragmentManager.beginTransaction()
                .replace(R.id.prototype_navigator_container, EpubNavigatorFragment::class.java, Bundle(), NAVIGATOR_TAG)
                .commitNow()
            observeNavigator()
        }
    }

    private suspend fun openPublication(uri: Uri): Publication? {
        val httpClient = DefaultHttpClient()
        val assetRetriever = AssetRetriever(contentResolver, httpClient)
        val opener = PublicationOpener(
            publicationParser = DefaultPublicationParser(this, httpClient, assetRetriever, pdfFactory = null),
        )
        val url = uri.toAbsoluteUrl() ?: return fail("URI no válida: $uri")
        val asset = assetRetriever.retrieve(url).getOrElse { return fail("No se pudo leer el archivo: ${it.message}") }
        return opener.open(asset, allowUserInteraction = false)
            .getOrElse {
                asset.close()
                return fail("No se pudo abrir el EPUB: ${it.message}")
            }
    }

    private fun navigatorFactory(publication: Publication) =
        EpubNavigatorFactory(publication).createFragmentFactory(initialLocator = savedLocator())

    private fun savedLocator(): Locator? =
        prefs.getString(KEY_LOCATOR, null)?.let { Locator.fromJSON(JSONObject(it)) }

    private fun observeNavigator() {
        val navigator = supportFragmentManager.findFragmentByTag(NAVIGATOR_TAG) as? EpubNavigatorFragment ?: return
        // Toques en los bordes y teclas de dirección cambian de página.
        navigator.addInputListener(DirectionalNavigationAdapter(navigator))
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                navigator.currentLocator.collect { locator ->
                    val json = locator.toJSON().toString()
                    Log.d(TAG, "Locator: $json")
                    prefs.edit { putString(KEY_LOCATOR, json) }
                }
            }
        }
    }

    private fun fail(message: String): Nothing? {
        Log.e(TAG, message)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        return null
    }

    private companion object {
        const val TAG = "ReaderPrototype"
        const val NAVIGATOR_TAG = "EpubNavigatorFragment"
        const val EPUB_MIME = "application/epub+zip"
        const val EXTRA_PICK = "pick"
        const val KEY_URI = "uri"
        const val KEY_LOCATOR = "locator"
        const val MARGIN_DP = 24

        /** Sobrevive a la rotación (no a la muerte del proceso). En la Fase 1 lo sustituirá un repositorio. */
        var openedPublication: Publication? = null
    }
}
