package io.github.guscoria.metanoiaatril.ui.folder

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.book.AtrilFolder
import io.github.guscoria.metanoiaatril.data.book.FolderState
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Pedir y comprobar la carpeta de Atril (docs/11). */
@HiltViewModel
class FolderViewModel @Inject constructor(private val folder: AtrilFolder, private val settings: StorageSettings) : ViewModel() {

    suspend fun state(): FolderState = folder.state()

    /** Qué pedir al abrir la app; null si nada. Si se perdió se dice siempre; si no existe, hasta el primer «Ahora no» (K-1). */
    suspend fun missingAtStart(): FolderState? =
        folder.state().takeIf { it == FolderState.LOST || (it != FolderState.READY && !settings.folderPostponed.first()) }

    suspend fun use(tree: Uri): Boolean = folder.use(tree)

    suspend fun createdFolder(): Uri? = settings.createdFolder.first()

    suspend fun setCreatedFolder(created: Uri) = settings.setCreatedFolder(created)

    fun postpone() {
        viewModelScope.launch { settings.postponeFolder() }
    }
}
