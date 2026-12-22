package io.github.guscoria.metanoiaatril.ui

import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/** Cierra el teclado, lo haya abierto un campo de Compose o el editor de notas (una vista de Android). */
internal fun Activity.hideKeyboard() {
    WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.ime())
}
