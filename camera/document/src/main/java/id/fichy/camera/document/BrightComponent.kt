package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad
import kotlin.math.max
import kotlin.math.min

internal class BrightComponent {
    var pixelCount = 0
    var lumaSum = 0L
    var minX = Int.MAX_VALUE
    var minY = Int.MAX_VALUE
    var maxX = Int.MIN_VALUE
    var maxY = Int.MIN_VALUE
    private var topLeftScore = Int.MAX_VALUE
    private var topRightScore = Int.MIN_VALUE
    private var bottomRightScore = Int.MIN_VALUE
    private var bottomLeftScore = Int.MAX_VALUE
    private var topLeftX = 0
    private var topLeftY = 0
    private var topRightX = 0
    private var topRightY = 0
    private var bottomRightX = 0
    private var bottomRightY = 0
    private var bottomLeftX = 0
    private var bottomLeftY = 0

    fun add(x: Int, y: Int, luma: Int) {
        pixelCount++
        lumaSum += luma
        minX = min(minX, x)
        minY = min(minY, y)
        maxX = max(maxX, x)
        maxY = max(maxY, y)
        val sum = x + y
        val difference = x - y
        if (sum < topLeftScore) {
            topLeftScore = sum
            topLeftX = x
            topLeftY = y
        }
        if (difference > topRightScore) {
            topRightScore = difference
            topRightX = x
            topRightY = y
        }
        if (sum > bottomRightScore) {
            bottomRightScore = sum
            bottomRightX = x
            bottomRightY = y
        }
        if (difference < bottomLeftScore) {
            bottomLeftScore = difference
            bottomLeftX = x
            bottomLeftY = y
        }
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
        val width = frame.width.toFloat()
        val height = frame.height.toFloat()
        return NormalizedQuad(
            topLeft = NormalizedPoint(topLeftX / width, topLeftY / height),
            topRight = NormalizedPoint((topRightX + 1) / width, topRightY / height),
            bottomRight = NormalizedPoint((bottomRightX + 1) / width, (bottomRightY + 1) / height),
            bottomLeft = NormalizedPoint(bottomLeftX / width, (bottomLeftY + 1) / height),
        )
    }
}
