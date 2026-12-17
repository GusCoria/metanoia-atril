package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.compose.AndroidFragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R

@Composable
fun ReaderScreen(viewModel: ReaderViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize()) {
        when (val current = state) {
            ReaderUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            // El fragmento solo se crea cuando la publicación ya está en ReaderSession.
            ReaderUiState.Ready -> ReaderContent()
            is ReaderUiState.Error -> ReaderErrorMessage(current.reason, onBack)
        }
    }
}

/**
 * Márgenes en los cuatro lados (D-LEC-3) sumados a las barras del sistema. Se aplican aquí, antes de
 * crear el WebView: si su tamaño cambia después, Readium conserva columnas del ancho anterior y las páginas quedan desplazadas.
 */
@Composable
private fun ReaderContent() {
    // shortcut: fondo blanco fijo igual al tema por defecto de Readium; seguirá al tema del lector en la etapa 4.
    Box(Modifier.fillMaxSize().background(Color.White)) {
        AndroidFragment<ReaderFragment>(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                .padding(READER_MARGIN),
        )
    }
}

private val READER_MARGIN = 24.dp

@Composable
private fun ReaderErrorMessage(reason: ReaderError, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(
                when (reason) {
                    ReaderError.BOOK_NOT_FOUND -> R.string.reader_error_not_found
                    ReaderError.FILE_UNAVAILABLE -> R.string.reader_error_unavailable
                    ReaderError.DAMAGED -> R.string.reader_error_damaged
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onBack) { Text(stringResource(R.string.action_back)) }
    }
}
