package io.github.guscoria.metanoiaatril.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import java.io.File

/** Archivo de la caché que se puede compartir con [shareFile]. Cada uno borra el anterior. */
internal fun Context.newSharedFile(name: String): File =
    File(File(cacheDir, "export").apply { deleteRecursively(); mkdirs() }, name)

/** Menú Compartir de Android. Lo entrega un FileProvider: no hace falta ningún permiso. */
internal fun Context.shareFile(file: File, type: String, @StringRes title: Int) {
    val uri = FileProvider.getUriForFile(this, "$packageName.export", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType(type)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        .apply { clipData = ClipData.newRawUri(file.name, uri) }
    startActivity(Intent.createChooser(send, getString(title)))
}
