package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private class EdgeLengths(quad: NormalizedQuad, private val width: Int, private val height: Int) {
    private fun length(a: NormalizedPoint, b: NormalizedPoint): Float =
        hypot((a.x - b.x) * width, (a.y - b.y) * height)

    val top = length(quad.topLeft, quad.topRight)
    val bottom = length(quad.bottomLeft, quad.bottomRight)
    val left = length(quad.topLeft, quad.bottomLeft)
    val right = length(quad.topRight, quad.bottomRight)
}

internal fun NormalizedQuad.aspectIn(width: Int, height: Int): Float {
    val edges = EdgeLengths(this, width, height)
    val horizontal = (edges.top + edges.bottom) / 2f
    val vertical = (edges.left + edges.right) / 2f
    val shorter = min(horizontal, vertical)
    if (shorter <= 0f) return Float.MAX_VALUE
    return max(horizontal, vertical) / shorter
}

internal fun NormalizedQuad.oppositeSideRatio(width: Int, height: Int): Float {
    val edges = EdgeLengths(this, width, height)
    return min(ratio(edges.top, edges.bottom), ratio(edges.left, edges.right))
}

private fun ratio(a: Float, b: Float): Float {
    val longer = max(a, b)
    return if (longer <= 0f) 0f else min(a, b) / longer
}
