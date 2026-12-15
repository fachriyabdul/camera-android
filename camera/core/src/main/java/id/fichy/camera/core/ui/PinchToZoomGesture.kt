package id.fichy.camera.core.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.flow.MutableSharedFlow

internal fun Modifier.pinchToZoom(
    enabled: Boolean,
    currentZoom: () -> Float,
    maxZoom: () -> Float,
    zoomTarget: MutableSharedFlow<Float>,
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var zoom = currentZoom()
        do {
            val event = awaitPointerEvent()
            if (event.changes.size >= 2) {
                val change = event.calculateZoom()
                if (change != 1f) {
                    zoom = (zoom * change).coerceIn(1f, maxZoom().coerceAtLeast(1f))
                    zoomTarget.tryEmit(zoom)
                    event.changes.forEach { it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}
