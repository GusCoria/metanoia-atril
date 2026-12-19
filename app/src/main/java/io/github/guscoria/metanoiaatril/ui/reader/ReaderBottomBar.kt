package io.github.guscoria.metanoiaatril.ui.reader

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.tts.SleepLimit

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
    /** Pide elegir una frase con un toque; null cancela. */
    val onPick: (SentencePick?) -> Unit,
    /** null si el libro aún no tiene marca. */
    val onGoToMark: (() -> Unit)?,
)

/**
 * Barra inferior flotante del lector (docs/08, "lector más inmersivo"). Durante la lectura en voz alta añade una fila
 * con sus controles (RF-TTS-004). El icono de marcadores llegará con su fase: aún no existen. [onToc] es null si el
 * libro no trae índice.
 */
@Composable
fun ReaderBottomBar(
    listen: ListenControls,
    onToc: (() -> Unit)?,
    onNewNote: () -> Unit,
    onSettings: () -> Unit,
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
                    SleepTimerMenu(listen)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onToc != null) BarButton(R.drawable.ic_toc, R.string.reader_toc, onToc)
                BarButton(R.drawable.ic_note, R.string.notes_new, onNewNote)
                if (listening) {
                    BarButton(R.drawable.ic_pick, R.string.tts_pick) { listen.onPick(SentencePick.LISTEN) }
                } else {
                    BarButton(R.drawable.ic_headphones, R.string.tts_listen) {
                        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        if (needsPermission) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) else listen.onListen()
                    }
                    // Durante la lectura no se ofrece: la marca avanza con la voz.
                    MarkMenu(listen)
                }
                // "Aa" es un icono tipográfico: el lector de pantalla anuncia su función, no las letras.
                val settingsLabel = stringResource(R.string.reader_settings)
                IconButton(onClick = onSettings, modifier = Modifier.semantics { contentDescription = settingsLabel }) {
                    Text(stringResource(R.string.reader_settings_short), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/** Temporizador (RF-TTS-007). Con uno activo, el icono cambia de color y el menú muestra lo que queda. */
@Composable
private fun SleepTimerMenu(listen: ListenControls) {
    var open by remember { mutableStateOf(false) }
    val choose = { limit: SleepLimit? ->
        open = false
        listen.onSleepLimit(limit)
    }
    val active = when (val limit = listen.sleepLimit) {
        null -> null
        SleepLimit.EndOfChapter -> stringResource(R.string.sleep_timer_active_chapter)
        is SleepLimit.Minutes -> stringResource(R.string.sleep_timer_active_minutes, limit.left)
    }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                painterResource(R.drawable.ic_timer),
                contentDescription = active ?: stringResource(R.string.sleep_timer),
                tint = if (active != null) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(
                active ?: stringResource(R.string.sleep_timer_title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            SLEEP_MINUTES.forEach { minutes ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sleep_timer_minutes, minutes)) },
                    onClick = { choose(SleepLimit.Minutes(minutes)) },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.sleep_timer_chapter)) },
                onClick = { choose(SleepLimit.EndOfChapter) },
            )
            if (active != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.sleep_timer_off)) }, onClick = { choose(null) })
            }
        }
    }
}

/** Marca "dónde me quedé": volver a ella o ponerla en otra frase. */
@Composable
private fun MarkMenu(listen: ListenControls) {
    var open by remember { mutableStateOf(false) }
    Box {
        BarButton(R.drawable.ic_flag, R.string.mark) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.mark_go)) },
                enabled = listen.onGoToMark != null,
                onClick = {
                    open = false
                    listen.onGoToMark?.invoke()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.mark_set)) },
                onClick = {
                    open = false
                    listen.onPick(SentencePick.MARK)
                },
            )
        }
    }
}

/** Sustituye a la barra mientras se elige una frase: deja el texto libre para tocarlo. */
@Composable
fun PickSentenceHint(pick: SentencePick, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    FloatingCard(modifier.padding(horizontal = 12.dp)) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (pick == SentencePick.LISTEN) R.string.tts_pick_hint else R.string.mark_set_hint),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f, fill = false),
            )
            TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        }
    }
}

@Composable
internal fun FloatingCard(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 12.dp, content = content)
}

@Composable
private fun BarButton(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(painterResource(icon), contentDescription = stringResource(label)) }
}

private val SLEEP_MINUTES = listOf(15, 30, 45, 60)
