package id.fichy.camera.samples

import id.fichy.camera.document.DocumentLock
import id.fichy.camera.document.coverContentRect
import kotlin.math.abs

private const val REFOCUS_DISTANCE = 0.08f
private const val REFOCUS_INTERVAL_MILLIS = 2_000L

internal data class FocusTarget(val x: Float, val y: Float)

internal fun ScanSnapshot.focusTarget(viewWidth: Float, viewHeight: Float): FocusTarget? {
    val quad = when (val current = lock) {
        is DocumentLock.Locked -> current.quad
        is DocumentLock.Tracking -> current.quad
        DocumentLock.Searching -> return null
    }
    val content = coverContentRect(viewWidth, viewHeight, previewAspect) ?: return null
    val centerX = quad.points.map { it.x }.average().toFloat()
    val centerY = quad.points.map { it.y }.average().toFloat()
    return FocusTarget(
        x = ((content.left + centerX * content.width) / viewWidth).coerceIn(0f, 1f),
        y = ((content.top + centerY * content.height) / viewHeight).coerceIn(0f, 1f),
    )
}

internal class FocusThrottle {
    private var last: FocusTarget? = null
    private var lastMillis = 0L

    fun shouldRefocus(target: FocusTarget, nowMillis: Long): Boolean {
        val previous = last
        val moved = previous == null ||
            abs(previous.x - target.x) > REFOCUS_DISTANCE ||
            abs(previous.y - target.y) > REFOCUS_DISTANCE
        val due = nowMillis - lastMillis >= REFOCUS_INTERVAL_MILLIS
        if (!moved && !due) return false
        last = target
        lastMillis = nowMillis
        return true
    }
}
