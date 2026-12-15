package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad
import kotlin.math.max
import kotlin.math.min

internal class BrightComponent(height: Int) {
    var pixelCount = 0
    var lumaSum = 0L
    var minX = Int.MAX_VALUE
    var minY = Int.MAX_VALUE
    var maxX = Int.MIN_VALUE
    var maxY = Int.MIN_VALUE
    private val rowMin = IntArray(height) { Int.MAX_VALUE }
    private val rowMax = IntArray(height) { Int.MIN_VALUE }

    fun add(x: Int, y: Int, luma: Int) {
        pixelCount++
        lumaSum += luma
        minX = min(minX, x)
        minY = min(minY, y)
        maxX = max(maxX, x)
        maxY = max(maxY, y)
        rowMin[y] = min(rowMin[y], x)
        rowMax[y] = max(rowMax[y], x)
    }

    fun touchedSides(frame: LumaFrame, margin: Float): String {
        val marginX = max(1, (frame.width * margin).toInt())
        val marginY = max(1, (frame.height * margin).toInt())
        return buildString {
            if (minX < marginX) append('L')
            if (minY < marginY) append('T')
            if (maxX >= frame.width - marginX) append('R')
            if (maxY >= frame.height - marginY) append('B')
        }
    }

    fun toQuad(frame: LumaFrame): NormalizedQuad {
        val corners = minAreaRectangle(convexHull(outline()))
        val width = frame.width.toFloat()
        val height = frame.height.toFloat()
        fun normalized(point: PixelPoint) = NormalizedPoint(point.x / width, point.y / height)
        return NormalizedQuad(
            topLeft = normalized(corners.minBy { it.x + it.y }),
            topRight = normalized(corners.maxBy { it.x - it.y }),
            bottomRight = normalized(corners.maxBy { it.x + it.y }),
            bottomLeft = normalized(corners.minBy { it.x - it.y }),
        )
    }

    private fun outline(): List<PixelPoint> {
        val points = ArrayList<PixelPoint>()
        for (y in minY..maxY) {
            if (rowMin[y] > rowMax[y]) continue
            val left = rowMin[y].toFloat()
            val right = rowMax[y] + 1f
            points += PixelPoint(left, y.toFloat())
            points += PixelPoint(left, y + 1f)
            points += PixelPoint(right, y.toFloat())
            points += PixelPoint(right, y + 1f)
        }
        return points
    }
}
