package id.fichy.core.camera.detection

import id.fichy.core.camera.api.analysis.LumaFrame
import id.fichy.core.camera.api.analysis.NormalizedPoint
import id.fichy.core.camera.api.analysis.NormalizedQuad
import kotlin.math.max
import kotlin.math.min

class ReceiptQuadDetector(
    private val minAreaFraction: Float = ReceiptDetectionConfig.MIN_AREA_FRACTION,
    private val minContrast: Int = ReceiptDetectionConfig.MIN_CONTRAST,
    private val minFillRatio: Float = ReceiptDetectionConfig.MIN_FILL_RATIO,
    private val minAspect: Float = ReceiptDetectionConfig.MIN_ASPECT,
    private val maxAspect: Float = ReceiptDetectionConfig.MAX_ASPECT,
    private val borderMargin: Float = ReceiptDetectionConfig.BORDER_MARGIN,
    private val maxTouchedSides: Int = ReceiptDetectionConfig.MAX_TOUCHED_SIDES,
) {

    var lastRejection: ReceiptRejection = ReceiptRejection.None
        private set

    var lastTouchedSides = ""
        private set

    fun detect(frame: LumaFrame): NormalizedQuad? {
        lastRejection = ReceiptRejection.None
        lastTouchedSides = ""
        val threshold = otsuThreshold(frame) ?: return reject(ReceiptRejection.LowContrast)
        val component = largestBrightComponent(frame, threshold) ?: return reject(ReceiptRejection.NoRegion)

        val quad = component.toQuad(frame)
        lastTouchedSides = component.touchedSides(frame, borderMargin)
        if (lastTouchedSides.length > maxTouchedSides) return reject(ReceiptRejection.TouchesBorder)
        if (!quad.isConvex) return reject(ReceiptRejection.NotConvex)
        if (quad.area < minAreaFraction) return reject(ReceiptRejection.TooSmall)

        val frameArea = frame.width.toFloat() * frame.height
        val fillRatio = component.pixelCount / (quad.area * frameArea)
        if (fillRatio < minFillRatio) return reject(ReceiptRejection.LowFill)

        val aspect = quad.aspectIn(frame.width, frame.height)
        if (aspect < minAspect || aspect > maxAspect) return reject(ReceiptRejection.BadAspect)

        return quad
    }

    private fun reject(reason: ReceiptRejection): NormalizedQuad? {
        lastRejection = reason
        return null
    }

    private fun otsuThreshold(frame: LumaFrame): Int? {
        val histogram = IntArray(LEVELS)
        for (value in frame.luma) histogram[value.toInt() and 0xFF]++
        val total = frame.luma.size.toLong()
        var weightedSum = 0L
        for (level in 0 until LEVELS) weightedSum += level.toLong() * histogram[level]

        var backgroundCount = 0L
        var backgroundSum = 0L
        var bestVariance = -1.0
        var bestThreshold = -1
        var bestContrast = 0.0
        for (level in 0 until LEVELS) {
            backgroundCount += histogram[level]
            if (backgroundCount == 0L) continue
            val foregroundCount = total - backgroundCount
            if (foregroundCount == 0L) break
            backgroundSum += level.toLong() * histogram[level]
            val backgroundMean = backgroundSum.toDouble() / backgroundCount
            val foregroundMean = (weightedSum - backgroundSum).toDouble() / foregroundCount
            val difference = foregroundMean - backgroundMean
            val variance = backgroundCount.toDouble() * foregroundCount * difference * difference
            if (variance > bestVariance) {
                bestVariance = variance
                bestThreshold = level
                bestContrast = difference
            }
        }
        return bestThreshold.takeIf { it >= 0 && bestContrast >= minContrast }
    }

    private fun largestBrightComponent(frame: LumaFrame, threshold: Int): Component? {
        val width = frame.width
        val height = frame.height
        val visited = BooleanArray(width * height)
        val stack = IntArray(width * height)
        var best: Component? = null

        for (start in 0 until width * height) {
            if (visited[start] || frame.luma[start].toInt() and 0xFF <= threshold) continue
            val component = floodFill(frame, threshold, start, visited, stack)
            if (best == null || component.pixelCount > best.pixelCount) best = component
        }
        return best
    }

    private fun floodFill(
        frame: LumaFrame,
        threshold: Int,
        start: Int,
        visited: BooleanArray,
        stack: IntArray,
    ): Component {
        val width = frame.width
        val height = frame.height
        val component = Component()
        var top = 0
        stack[top++] = start
        visited[start] = true

        while (top > 0) {
            val index = stack[--top]
            val x = index % width
            val y = index / width
            component.add(x, y)

            if (x > 0) top = push(frame, threshold, index - 1, visited, stack, top)
            if (x < width - 1) top = push(frame, threshold, index + 1, visited, stack, top)
            if (y > 0) top = push(frame, threshold, index - width, visited, stack, top)
            if (y < height - 1) top = push(frame, threshold, index + width, visited, stack, top)
        }
        return component
    }

    private fun push(
        frame: LumaFrame,
        threshold: Int,
        index: Int,
        visited: BooleanArray,
        stack: IntArray,
        top: Int,
    ): Int {
        if (visited[index] || frame.luma[index].toInt() and 0xFF <= threshold) return top
        visited[index] = true
        stack[top] = index
        return top + 1
    }

    private class Component {
        var pixelCount = 0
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

        fun add(x: Int, y: Int) {
            pixelCount++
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

    private companion object {
        const val LEVELS = 256
    }
}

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
