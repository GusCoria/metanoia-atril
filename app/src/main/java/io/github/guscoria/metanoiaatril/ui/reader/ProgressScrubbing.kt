package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import kotlin.math.abs

/** Cuánto hay que mantener pulsada la barra: lo bastante para que no se mueva por accidente. */
private const val HOLD_MS = 2_000L

/**
 * Mover la barra de progreso: mantenerla pulsada dos segundos (vibra) y arrastrar. [onMove] recibe el punto de 0 a 1, y
 * null al terminar. [inset] es el margen de la barra a cada lado. Soltar sin haber arrastrado, o perder el gesto, no cambia de página.
 */
@Composable
internal fun Modifier.progressScrubbing(
    key: Any,
    inset: Dp,
    start: () -> Float,
    onMove: (Float?) -> Unit,
    onRelease: (Float) -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    return pointerInput(key) {
        awaitEachGesture {
            // El toque en el cronómetro ya viene consumido, pero mantenerlo pulsado también debe mover la barra.
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!isHeld(down)) return@awaitEachGesture
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onMove(start().coerceIn(0f, 1f))
            var target: Float? = null
            try {
                while (true) {
                    val change = nextChange(down.id) ?: return@awaitEachGesture
                    change.consume()
                    if (!change.pressed) break
                    if (target != null || abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) {
                        val margin = inset.toPx()
                        target = ((change.position.x - margin) / (size.width - 2 * margin)).coerceIn(0f, 1f)
                        onMove(target)
                    }
                }
                target?.let(onRelease)
            } finally {
                onMove(null)
            }
        }
    }
}

/** true si el dedo sigue en el mismo sitio pasado [HOLD_MS]. */
private suspend fun AwaitPointerEventScope.isHeld(down: PointerInputChange): Boolean =
    withTimeoutOrNull(HOLD_MS) {
        while (true) {
            val change = nextChange(down.id)
            if (change == null || !change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
        }
    } == null

/** null si otro gesto se quedó con el dedo. */
private suspend fun AwaitPointerEventScope.nextChange(id: PointerId): PointerInputChange? =
    awaitPointerEvent().changes.firstOrNull { it.id == id }?.takeUnless { it.isConsumed }
