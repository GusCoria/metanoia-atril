package io.github.guscoria.metanoiaatril

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.AndroidEntryPoint
import io.github.guscoria.metanoiaatril.ui.navigation.AtrilNavigation
import io.github.guscoria.metanoiaatril.ui.theme.MetanoiaAtrilTheme

/**
 * Solo aloja la UI y recibe los EPUB de Compartir y Abrir con (RF-IMP-001).
 * Es FragmentActivity porque el lector de Readium es un Fragment.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private var pendingImport by mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Al recrearse (rotación) el intent original ya se procesó.
        if (savedInstanceState == null) pendingImport = intent.epubUris()
        setContent {
            MetanoiaAtrilTheme {
                AtrilNavigation(
                    pendingImport = pendingImport,
                    onPendingImportConsumed = { pendingImport = emptyList() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingImport = intent.epubUris()
    }

    /** El permiso sobre estas URI es temporal: el importador copia el archivo enseguida. */
    private fun Intent.epubUris(): List<Uri> = when (action) {
        Intent.ACTION_VIEW -> listOfNotNull(data)
        Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java))
        Intent.ACTION_SEND_MULTIPLE ->
            IntentCompat.getParcelableArrayListExtra(this, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        else -> emptyList()
    }
}
