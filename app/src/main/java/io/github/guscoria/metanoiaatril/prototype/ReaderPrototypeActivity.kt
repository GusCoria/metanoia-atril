package io.github.guscoria.metanoiaatril.prototype

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commitNow
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.ui.theme.MetanoiaAtrilTheme
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.publication.Publication

/**
 * PROTOTIPO para validar la decisión D-LEC-1 (Fragment de Readium alojado en Compose) y la
 * apertura de un EPUB por referencia SAF. No es el lector definitivo.
 */
class ReaderPrototypeActivity : FragmentActivity() {

    private val viewModel: ReaderPrototypeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // La fábrica de fragmentos debe fijarse antes de super.onCreate. Si la actividad se recrea
        // (p. ej. al girar) y ya hay publicación, se usa la real; si no, una de relleno para que
        // el sistema no falle al restaurar el fragmento del navegador.
        val ready = viewModel.state.value as? ReaderPrototypeViewModel.State.Ready
        supportFragmentManager.fragmentFactory = if (ready != null) {
            EpubNavigatorFactory(ready.publication).createFragmentFactory(initialLocator = null)
        } else {
            EpubNavigatorFragment.createDummyFactory()
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MetanoiaAtrilTheme {
                PrototypeScreen()
            }
        }
    }

    @Composable
    private fun PrototypeScreen() {
        val state by viewModel.state.collectAsState()
        var persistedMessage by remember { mutableStateOf<String?>(null) }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                persistedMessage = tryPersistPermission(uri)
                viewModel.open(uri)
            }
        }

        Scaffold { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                Button(
                    onClick = { picker.launch(arrayOf("application/epub+zip")) },
                    modifier = Modifier.padding(12.dp),
                ) { Text(stringResource(R.string.prototype_pick_epub)) }

                persistedMessage?.let {
                    Text(it, modifier = Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall)
                }

                when (val s = state) {
                    ReaderPrototypeViewModel.State.Idle ->
                        Text(stringResource(R.string.prototype_idle), modifier = Modifier.padding(12.dp))
                    ReaderPrototypeViewModel.State.Loading ->
                        Text(stringResource(R.string.prototype_loading), modifier = Modifier.padding(12.dp))
                    is ReaderPrototypeViewModel.State.Error ->
                        Text(stringResource(R.string.prototype_error, s.message), modifier = Modifier.padding(12.dp))
                    is ReaderPrototypeViewModel.State.Ready -> ReaderHost(s.publication)
                }
            }
        }
    }

    @Composable
    private fun ColumnScope.ReaderHost(publication: Publication) {
        val title = publication.metadata.title ?: stringResource(R.string.prototype_untitled)
        Text(
            stringResource(R.string.prototype_title, title),
            modifier = Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.titleSmall,
        )

        AndroidView(
            modifier = Modifier.weight(1f).fillMaxSize(),
            factory = { context ->
                FragmentContainerView(context).apply { id = READER_CONTAINER_ID }
            },
        )

        // El fragmento se añade cuando el contenedor ya forma parte de la jerarquía.
        LaunchedEffect(publication) {
            if (supportFragmentManager.findFragmentByTag(READER_TAG) == null) {
                supportFragmentManager.fragmentFactory =
                    EpubNavigatorFactory(publication).createFragmentFactory(initialLocator = null)
                supportFragmentManager.commitNow {
                    replace(READER_CONTAINER_ID, EpubNavigatorFragment::class.java, null, READER_TAG)
                }
            }
        }
    }

    /** Toma el permiso persistente de lectura (la "referencia" de RF-IMP-002) e informa del resultado. */
    private fun tryPersistPermission(uri: Uri): String = try {
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        getString(R.string.prototype_persisted_yes)
    } catch (e: SecurityException) {
        getString(R.string.prototype_persisted_no, e.message ?: "SecurityException")
    }

    private companion object {
        val READER_CONTAINER_ID = View.generateViewId()
        const val READER_TAG = "reader-prototype"
    }
}
