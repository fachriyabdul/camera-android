package id.fichy.camera.receipt

import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad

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
        val threshold = otsuThreshold(frame, minContrast) ?: return reject(ReceiptRejection.LowContrast)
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
}
