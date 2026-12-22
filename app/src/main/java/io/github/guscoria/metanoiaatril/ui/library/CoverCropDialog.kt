package io.github.guscoria.metanoiaatril.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.ui.DialogSystemBars
import kotlin.math.roundToInt

/**
 * Elegir qué parte de [image] queda de portada (docs/11, R-1): el marco con forma de portada queda fijo y la imagen se
 * mueve con un dedo y se amplía con dos. Sin tocarla, «Usar» la deja centrada, también con TalkBack.
 */
@Composable
internal fun CoverCropDialog(image: Bitmap, onCancel: () -> Unit, onUse: (CoverFrame) -> Unit) {
    val bitmap = remember(image) { image.asImageBitmap() }
    // Se conserva al girar el teléfono: el zoom y el centro valen para cualquier tamaño de pantalla.
    val saver = remember(image) {
        Saver<CoverFrame, FloatArray>(
            save = { floatArrayOf(it.zoom, it.centerX, it.centerY) },
            restore = { CoverFrame(image.width, image.height, it[0], it[1], it[2]) },
        )
    }
    var frame by rememberSaveable(image, stateSaver = saver) { mutableStateOf(CoverFrame(image.width, image.height)) }
    val hint = stringResource(R.string.collections_cover_adjust_hint)

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DialogSystemBars()
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Text(
                    stringResource(R.string.collections_cover_adjust),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp),
                )
                Text(
                    hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp),
                )
                Canvas(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .background(Color.Black)
                        .semantics { contentDescription = hint }
                        .pointerInput(image) {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val box = frameIn(size.width.toFloat(), size.height.toFloat())
                                frame = frame.moved(box.width, centroid - box.center, pan, zoom)
                            }
                        },
                ) {
                    val box = frameIn(size.width, size.height)
                    val scale = box.width / frame.cropWidth
                    drawImage(
                        bitmap,
                        dstOffset = IntOffset((box.left - frame.left * scale).roundToInt(), (box.top - frame.top * scale).roundToInt()),
                        dstSize = IntSize((image.width * scale).roundToInt(), (image.height * scale).roundToInt()),
                        filterQuality = FilterQuality.Medium,
                    )
                    // Fuera del marco, la imagen se oscurece.
                    val outside = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(Rect(Offset.Zero, size))
                        addRect(box)
                    }
                    drawPath(outside, Color.Black.copy(alpha = 0.6f))
                    drawRect(Color.White, box.topLeft, box.size, style = Stroke(2.dp.toPx()))
                }
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
                    Button(onClick = { onUse(frame) }) { Text(stringResource(R.string.action_use)) }
                }
            }
        }
    }
}

/** El marco 2:3 más grande que cabe en [width] × [height], con un margen, en el centro. */
private fun Density.frameIn(width: Float, height: Float): Rect {
    val margin = 24.dp.toPx()
    val frameWidth = minOf(width - 2 * margin, (height - 2 * margin) * 2f / 3f).coerceAtLeast(1f)
    val size = Size(frameWidth, frameWidth * 3f / 2f)
    return Rect(Offset((width - size.width) / 2f, (height - size.height) / 2f), size)
}
