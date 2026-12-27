package io.github.guscoria.metanoiaatril.ui.reader

import android.os.Build
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/*
 * Lo que ocupan las barras del sistema, estén a la vista o no: así, ocultarlas no mueve el texto. En Android 10, AndroidX
 * imita la animación de ocultarlas y, mientras dura, dice que no ocupan nada aunque se le pida ignorar si se ven. El
 * área de lectura cambiaba de tamaño, el lector se volvía a crear y se perdía la selección. Ahí se pregunta a la ventana.
 */

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun fixedSystemBars() = WindowInsets.systemBarsIgnoringVisibility.fixed(WindowInsetsCompat.Type.systemBars())

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun fixedStatusBars() = WindowInsets.statusBarsIgnoringVisibility.fixed(WindowInsetsCompat.Type.statusBars())

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun fixedNavigationBars() = WindowInsets.navigationBarsIgnoringVisibility.fixed(WindowInsetsCompat.Type.navigationBars())

@Composable
private fun WindowInsets.fixed(type: Int): WindowInsets {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return this
    val view = LocalView.current
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    // Las de Compose solo avisan de que hay que volver a preguntar, por ejemplo al cambiar de tamaño la ventana.
    return remember(view, getLeft(density, direction), getTop(density), getRight(density, direction), getBottom(density)) {
        ViewCompat.getRootWindowInsets(view)?.getInsetsIgnoringVisibility(type)
            ?.let { WindowInsets(it.left, it.top, it.right, it.bottom) } ?: this
    }
}
