package id.fichy.camera.document

internal data class PixelPoint(val x: Float, val y: Float)

internal fun convexHull(points: List<PixelPoint>): List<PixelPoint> {
    if (points.size < 3) return points
    val sorted = points.sortedWith(compareBy({ it.x }, { it.y }))
    val lower = halfHull(sorted)
    val upper = halfHull(sorted.asReversed())
    return lower.dropLast(1) + upper.dropLast(1)
}

private fun halfHull(sorted: List<PixelPoint>): List<PixelPoint> {
    val hull = ArrayList<PixelPoint>()
    for (point in sorted) {
        while (hull.size >= 2 && cross(hull[hull.size - 2], hull[hull.size - 1], point) <= 0f) {
            hull.removeAt(hull.size - 1)
        }
        hull += point
    }
    return hull
}

private fun cross(a: PixelPoint, b: PixelPoint, c: PixelPoint): Float =
    (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
