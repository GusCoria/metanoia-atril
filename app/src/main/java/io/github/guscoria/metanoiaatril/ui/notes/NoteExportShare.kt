package io.github.guscoria.metanoiaatril.ui.notes

import android.content.Context
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.note.ExportedNote
import io.github.guscoria.metanoiaatril.data.note.NoteExport
import io.github.guscoria.metanoiaatril.ui.newSharedFile
import io.github.guscoria.metanoiaatril.ui.shareFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun List<NoteCard>.exported(): List<ExportedNote> = map { card -> ExportedNote(card.note, card.tags.map { it.name }) }

/** Comparte las notas como un archivo .md con el menú de Android (RF-NOT-021). */
internal suspend fun Context.shareMarkdown(notes: List<ExportedNote>) {
    if (notes.isEmpty()) return
    val file = withContext(Dispatchers.IO) {
        newSharedFile(NoteExport.fileName(notes)).apply { writeText(NoteExport.markdown(notes)) }
    }
    shareFile(file, "text/markdown", R.string.notes_export)
}
