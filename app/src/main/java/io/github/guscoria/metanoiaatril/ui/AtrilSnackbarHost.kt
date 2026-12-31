package io.github.guscoria.metanoiaatril.ui

import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.guscoria.metanoiaatril.ui.theme.textScale

/** Los avisos de Material. Con letra grande, el botón va debajo: al lado, partía las palabras y el aviso tapaba la pantalla. */
@Composable
internal fun AtrilSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { Snackbar(it, actionOnNewLine = textScale() > 1.5f) }
}
