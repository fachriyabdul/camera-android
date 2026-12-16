package id.fichy.camera.document.quality

import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad
import id.fichy.camera.core.api.analysis.SharpnessMap

internal fun NormalizedQuad.contains(x: Float, y: Float): Boolean {
    val first = cross(topLeft, topRight, x, y)
    val second = cross(topRight, bottomRight, x, y)
    val third = cross(bottomRight, bottomLeft, x, y)
    val fourth = cross(bottomLeft, topLeft, x, y)
    return (first >= 0f && second >= 0f && third >= 0f && fourth >= 0f) ||
        (first <= 0f && second <= 0f && third <= 0f && fourth <= 0f)
}

internal fun SharpnessMap.medianInside(quad: NormalizedQuad): Float? {
    val scores = ArrayList<Float>()
    for (row in 0 until rows) {
        for (column in 0 until columns) {
            val score = at(column, row) ?: continue
            if (quad.contains((column + 0.5f) / columns, (row + 0.5f) / rows)) scores.add(score)
        }
    }
    if (scores.isEmpty()) return null
    scores.sort()
    return scores[scores.size / 2]
}

private fun cross(from: NormalizedPoint, to: NormalizedPoint, x: Float, y: Float): Float =
    (to.x - from.x) * (y - from.y) - (to.y - from.y) * (x - from.x)
