package id.fichy.camera.document

import kotlin.math.hypot

internal fun minAreaRectangle(hull: List<PixelPoint>): List<PixelPoint> {
    if (hull.isEmpty()) return emptyList()
    var best: List<PixelPoint>? = null
    var bestArea = Float.MAX_VALUE
    for (index in hull.indices) {
        val from = hull[index]
        val to = hull[(index + 1) % hull.size]
        val length = hypot(to.x - from.x, to.y - from.y)
        if (length <= 0f) continue
        val ux = (to.x - from.x) / length
        val uy = (to.y - from.y) / length
        val nx = -uy
        val ny = ux
        var minA = Float.MAX_VALUE
        var maxA = -Float.MAX_VALUE
        var minB = Float.MAX_VALUE
        var maxB = -Float.MAX_VALUE
        for (point in hull) {
            val a = point.x * ux + point.y * uy
            val b = point.x * nx + point.y * ny
            if (a < minA) minA = a
            if (a > maxA) maxA = a
            if (b < minB) minB = b
            if (b > maxB) maxB = b
        }
        val area = (maxA - minA) * (maxB - minB)
        if (area < bestArea) {
            bestArea = area
            best = listOf(
                PixelPoint(ux * minA + nx * minB, uy * minA + ny * minB),
                PixelPoint(ux * maxA + nx * minB, uy * maxA + ny * minB),
                PixelPoint(ux * maxA + nx * maxB, uy * maxA + ny * maxB),
                PixelPoint(ux * minA + nx * maxB, uy * minA + ny * maxB),
            )
        }
    }
    return best ?: boundingBox(hull)
}

private fun boundingBox(points: List<PixelPoint>): List<PixelPoint> {
    val minX = points.minOf { it.x }
    val maxX = points.maxOf { it.x }
    val minY = points.minOf { it.y }
    val maxY = points.maxOf { it.y }
    return listOf(PixelPoint(minX, minY), PixelPoint(maxX, minY), PixelPoint(maxX, maxY), PixelPoint(minX, maxY))
}
