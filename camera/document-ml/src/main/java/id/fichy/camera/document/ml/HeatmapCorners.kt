package id.fichy.camera.document.ml

import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad

internal class CornerHeatmaps(
    val channels: Int,
    val width: Int,
    val height: Int,
    val values: FloatArray,
) {
    init {
        require(values.size == channels * width * height) { "heatmap size mismatch" }
    }

    fun at(channel: Int, x: Int, y: Int): Float = values[(channel * height + y) * width + x]
}

internal class CornerPeak(val point: NormalizedPoint, val strength: Float)

internal fun decodeCorner(maps: CornerHeatmaps, channel: Int, threshold: Float): CornerPeak? {
    val width = maps.width
    val height = maps.height
    val visited = BooleanArray(width * height)
    val stack = IntArray(width * height)
    var best: CornerPeak? = null
    var bestMass = 0f

    for (start in 0 until width * height) {
        if (visited[start] || maps.at(channel, start % width, start / width) < threshold) continue
        var top = 0
        stack[top++] = start
        visited[start] = true
        var mass = 0f
        var sumX = 0f
        var sumY = 0f
        var peak = 0f
        while (top > 0) {
            val index = stack[--top]
            val x = index % width
            val y = index / width
            val value = maps.at(channel, x, y)
            mass += value
            sumX += value * (x + 0.5f)
            sumY += value * (y + 0.5f)
            if (value > peak) peak = value
            for (next in neighbours(x, y, width, height)) {
                if (visited[next] || maps.at(channel, next % width, next / width) < threshold) continue
                visited[next] = true
                stack[top++] = next
            }
        }
        if (mass > bestMass) {
            bestMass = mass
            best = CornerPeak(NormalizedPoint(sumX / mass / width, sumY / mass / height), peak)
        }
    }
    return best
}

private fun neighbours(x: Int, y: Int, width: Int, height: Int): IntArray {
    val result = IntArray(4)
    var count = 0
    if (x > 0) result[count++] = y * width + x - 1
    if (x < width - 1) result[count++] = y * width + x + 1
    if (y > 0) result[count++] = (y - 1) * width + x
    if (y < height - 1) result[count++] = (y + 1) * width + x
    return result.copyOf(count)
}

internal fun decodeQuad(maps: CornerHeatmaps, threshold: Float, minPeak: Float): Pair<NormalizedQuad?, MlRejection> {
    if (maps.channels < CORNERS) return null to MlRejection.BadOutput
    val peaks = (0 until CORNERS).map { decodeCorner(maps, it, threshold) }
    val strong = peaks.map { it != null && it.strength >= minPeak }
    if (strong.count { it } < MIN_STRONG_CORNERS) {
        val rejection = if (peaks.count { it != null } >= MIN_STRONG_CORNERS) MlRejection.WeakCorner else MlRejection.MissingCorner
        return null to rejection
    }
    val points = peaks.indices.map { peaks[it]?.point }.toMutableList()
    val hidden = strong.indexOf(false)
    if (hidden >= 0) points[hidden] = completeCorner(points, hidden)
    val corners = points.filterNotNull()
    return NormalizedQuad(corners[0], corners[1], corners[2], corners[3]) to MlRejection.None
}

private fun completeCorner(points: List<NormalizedPoint?>, hidden: Int): NormalizedPoint {
    val before = points[(hidden + 3) % CORNERS]!!
    val after = points[(hidden + 1) % CORNERS]!!
    val opposite = points[(hidden + 2) % CORNERS]!!
    return NormalizedPoint(before.x + after.x - opposite.x, before.y + after.y - opposite.y)
}

private const val CORNERS = 4
private const val MIN_STRONG_CORNERS = 3
