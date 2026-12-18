package io.github.guscoria.metanoiaatril.ui.notes

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.note.ExportedNote
import io.github.guscoria.metanoiaatril.data.note.NoteExport
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun List<NoteCard>.exported(): List<ExportedNote> = map { card -> ExportedNote(card.note, card.tags.map { it.name }) }

/**
 * Comparte las notas como un archivo .md con el menú de Android (RF-NOT-021). El archivo va a la caché y lo entrega
 * un FileProvider: no hace falta ningún permiso. Cada exportación borra la anterior.
 */
internal suspend fun Context.shareMarkdown(notes: List<ExportedNote>) {
    if (notes.isEmpty()) return
    val file = withContext(Dispatchers.IO) {
        val dir = File(cacheDir, EXPORT_DIR).apply { deleteRecursively(); mkdirs() }
        File(dir, NoteExport.fileName(notes)).apply { writeText(NoteExport.markdown(notes)) }
    }
    val uri = FileProvider.getUriForFile(this, "$packageName.export", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/markdown")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        .apply { clipData = ClipData.newRawUri(file.name, uri) }
    startActivity(Intent.createChooser(send, getString(R.string.notes_export)))
}

private const val EXPORT_DIR = "export"
