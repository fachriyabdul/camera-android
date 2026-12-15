package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad
import kotlin.math.max
import kotlin.math.min

internal fun NormalizedQuad.aspectIn(width: Int, height: Int): Float {
    fun length(a: NormalizedPoint, b: NormalizedPoint): Float {
        val dx = (a.x - b.x) * width
        val dy = (a.y - b.y) * height
        return kotlin.math.hypot(dx, dy)
    }

    val horizontal = (length(topLeft, topRight) + length(bottomLeft, bottomRight)) / 2f
    val vertical = (length(topLeft, bottomLeft) + length(topRight, bottomRight)) / 2f
    val shorter = min(horizontal, vertical)
    if (shorter <= 0f) return Float.MAX_VALUE
    return max(horizontal, vertical) / shorter
}
