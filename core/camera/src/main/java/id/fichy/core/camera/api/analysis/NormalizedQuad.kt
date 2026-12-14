package id.fichy.core.camera.api.analysis

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

data class NormalizedPoint(
    val x: Float,
    val y: Float,
) {
    fun distanceTo(other: NormalizedPoint): Float = hypot(x - other.x, y - other.y)
}

data class NormalizedQuad(
    val topLeft: NormalizedPoint,
    val topRight: NormalizedPoint,
    val bottomRight: NormalizedPoint,
    val bottomLeft: NormalizedPoint,
) {
    val points: List<NormalizedPoint>
        get() = listOf(topLeft, topRight, bottomRight, bottomLeft)

    val area: Float
        get() {
            val corners = points
            var twiceArea = 0f
            for (index in corners.indices) {
                val current = corners[index]
                val next = corners[(index + 1) % corners.size]
                twiceArea += current.x * next.y - next.x * current.y
            }
            return abs(twiceArea) / 2f
        }

    val isConvex: Boolean
        get() {
            val corners = points
            var sign = 0
            for (index in corners.indices) {
                val a = corners[index]
                val b = corners[(index + 1) % corners.size]
                val c = corners[(index + 2) % corners.size]
                val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
                if (cross == 0f) continue
                val current = if (cross > 0f) 1 else -1
                if (sign == 0) sign = current else if (sign != current) return false
            }
            return sign != 0
        }

    val longSide: Float
        get() = max(
            max(topLeft.distanceTo(topRight), bottomLeft.distanceTo(bottomRight)),
            max(topLeft.distanceTo(bottomLeft), topRight.distanceTo(bottomRight)),
        )

    fun blendToward(target: NormalizedQuad, weight: Float): NormalizedQuad {
        fun blend(from: NormalizedPoint, to: NormalizedPoint) = NormalizedPoint(
            x = from.x + (to.x - from.x) * weight,
            y = from.y + (to.y - from.y) * weight,
        )
        return NormalizedQuad(
            topLeft = blend(topLeft, target.topLeft),
            topRight = blend(topRight, target.topRight),
            bottomRight = blend(bottomRight, target.bottomRight),
            bottomLeft = blend(bottomLeft, target.bottomLeft),
        )
    }

    fun maxCornerDistanceTo(other: NormalizedQuad): Float =
        points.zip(other.points).maxOf { (mine, theirs) -> mine.distanceTo(theirs) }
}
