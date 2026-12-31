package io.github.guscoria.metanoiaatril.ui.reader

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.tts.SleepLimit
import io.github.guscoria.metanoiaatril.ui.library.Option
import io.github.guscoria.metanoiaatril.ui.theme.sheetEdge
import io.github.guscoria.metanoiaatril.ui.theme.shrinkToFit

/** Controles de la lectura en voz alta que ve la pantalla. */
data class ListenControls(
    val state: ListenState,
    val onListen: () -> Unit,
    val onStop: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    /** Temporizador activo; null si no hay. */
    val sleepLimit: SleepLimit?,
    val onSleepLimit: (SleepLimit?) -> Unit,
    /** Últimos minutos escritos a mano, con los que abre «Otro tiempo…». */
    val customSleepMinutes: Int,
    val onCustomSleep: (Int) -> Unit,
    /** Pide elegir una frase con un toque; null cancela. */
    val onPick: (SentencePick?) -> Unit,
    /** null si el libro aún no tiene marca. */
    val onGoToMark: (() -> Unit)?,
)

/**
 * Barra inferior flotante del lector (docs/08, "lector más inmersivo"). Durante la lectura en voz alta añade una fila
 * con sus controles (RF-TTS-004). [marked]: la página que se ve tiene marcador.
 */
@Composable
fun ReaderBottomBar(
    listen: ListenControls,
    marked: Boolean,
    onToc: () -> Unit,
    onNewNote: () -> Unit,
    onBookmark: () -> Unit,
    onSettings: () -> Unit,
    onSleepTimer: () -> Unit,
    onMark: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Android 13+: la notificación con controles necesita permiso. Si se niega, la voz funciona igual, sin notificación.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { listen.onListen() }
    val context = LocalContext.current
    FloatingCard(modifier) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val listening = listen.state != ListenState.INACTIVE
            if (listening) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    BarButton(R.drawable.ic_stop, R.string.tts_stop, listen.onStop)
                    BarButton(R.drawable.ic_skip_previous, R.string.tts_previous, listen.onPrevious)
                    val playing = listen.state == ListenState.PLAYING
                    FilledIconButton(onClick = listen.onListen, modifier = Modifier.size(52.dp)) {
                        Icon(
                            painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                            contentDescription = stringResource(if (playing) R.string.tts_pause else R.string.tts_resume),
                        )
                    }
                    BarButton(R.drawable.ic_skip_next, R.string.tts_next, listen.onNext)
                    // Con un temporizador activo, el icono cambia de color y dice lo que queda.
                    IconButton(onClick = onSleepTimer) {
                        Icon(
                            painterResource(R.drawable.ic_timer),
                            contentDescription = listen.sleepLimit?.let { sleepStatus(it) } ?: stringResource(R.string.sleep_timer),
                            tint = if (listen.sleepLimit != null) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                        )
                    }
                }
            }
            // Los seis iconos miden 332 dp: en una pantalla más estrecha, sin separación, para no encogerlos.
            val narrow = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } < 340.dp
            Row(horizontalArrangement = Arrangement.spacedBy(if (narrow) 0.dp else 4.dp), verticalAlignment = Alignment.CenterVertically) {
                BarButton(R.drawable.ic_toc, R.string.reader_toc, onToc)
                BarButton(R.drawable.ic_note, R.string.notes_new, onNewNote)
                IconButton(onClick = onBookmark) {
                    Icon(
                        painterResource(if (marked) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border),
                        contentDescription = stringResource(if (marked) R.string.bookmark_remove else R.string.bookmark_add),
                        tint = if (marked) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    )
                }
                if (listening) {
                    BarButton(R.drawable.ic_pick, R.string.tts_pick) { listen.onPick(SentencePick.LISTEN) }
                } else {
                    BarButton(R.drawable.ic_headphones, R.string.tts_listen) {
                        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        if (needsPermission) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) else listen.onListen()
                    }
                    // Durante la lectura no se ofrece: la marca avanza con la voz.
                    BarButton(R.drawable.ic_flag, R.string.mark, onMark)
                }
                // "Aa" es un icono tipográfico: el lector de pantalla anuncia su función, no las letras.
                val settingsLabel = stringResource(R.string.reader_settings)
                IconButton(onClick = onSettings, modifier = Modifier.semantics { contentDescription = settingsLabel }) {
                    Text(
                        stringResource(R.string.reader_settings_short),
                        fontWeight = FontWeight.Bold,
                        // Sin su altura de línea, que no se encoge con la letra y no cabría en el botón.
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = TextUnit.Unspecified),
                        maxLines = 1,
                        autoSize = MaterialTheme.typography.bodyLarge.shrinkToFit(),
                    )
                }
            }
        }
    }
}

/** Marca "dónde me quedé": volver a ella o quitarla, si el libro tiene una, o ponerla en otra frase (docs/08, M-35; docs/14, MA-10). */
@Composable
internal fun MarkPanel(listen: ListenControls, onRemove: () -> Unit, onDismiss: () -> Unit) {
    ReaderSheet(stringResource(R.string.mark), onDismiss, MARK_MAX_HEIGHT_FRACTION) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.mark),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp).semantics { heading() },
            )
            listen.onGoToMark?.let { goToMark ->
                Option(R.drawable.ic_flag, stringResource(R.string.mark_go)) {
                    onDismiss()
                    goToMark()
                }
            }
            Option(R.drawable.ic_pick, stringResource(R.string.mark_set)) {
                onDismiss()
                listen.onPick(SentencePick.MARK)
            }
            if (listen.onGoToMark != null) {
                Option(R.drawable.ic_close, stringResource(R.string.mark_remove)) {
                    onDismiss()
                    onRemove()
                }
            }
        }
    }
}

/**
 * Sustituye a la barra mientras se elige una frase o un renglón: deja el texto libre para tocarlo. Lleva los colores de los
 * avisos ([ReaderSnackbar]): con los de la barra se confundía con el texto del libro.
 */
@Composable
fun PickSentenceHint(pick: SentencePick, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    FloatingCard(modifier.padding(horizontal = 12.dp), colors.inverseSurface) {
        // Con letra grande, «Cancelar» baja a otra línea en vez de partir las palabras: el cartel llegaba a tapar el libro entero.
        FlowRow(Modifier.padding(start = 20.dp, end = 8.dp), horizontalArrangement = Arrangement.End, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(
                    when (pick) {
                        SentencePick.LISTEN -> R.string.tts_pick_hint
                        SentencePick.MARK -> R.string.mark_set_hint
                        SentencePick.BOOKMARK -> R.string.bookmark_line_hint
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f, fill = false).padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.action_cancel), color = colors.inverseOnSurface, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun FloatingCard(modifier: Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainer, content: @Composable () -> Unit) {
    Surface(
        modifier,
        shape = RoundedCornerShape(28.dp),
        color = color,
        shadowElevation = 12.dp,
        border = sheetEdge(),
        content = content,
    )
}

@Composable
internal fun BarButton(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(painterResource(icon), contentDescription = stringResource(label)) }
}

private const val MARK_MAX_HEIGHT_FRACTION = 0.75f
