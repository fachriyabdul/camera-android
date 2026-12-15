package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.NormalizedPoint
import id.fichy.camera.core.api.analysis.NormalizedQuad

class DocumentQuadDetector(
    private val minAreaFraction: Float = DocumentDetectionConfig.MIN_AREA_FRACTION,
    private val minContrast: Int = DocumentDetectionConfig.MIN_CONTRAST,
    private val minFillRatio: Float = DocumentDetectionConfig.MIN_FILL_RATIO,
    private val minAspect: Float = DocumentDetectionConfig.MIN_ASPECT,
    private val maxAspect: Float = DocumentDetectionConfig.MAX_ASPECT,
    private val borderMargin: Float = DocumentDetectionConfig.BORDER_MARGIN,
    private val maxTouchedSides: Int = DocumentDetectionConfig.MAX_TOUCHED_SIDES,
) {

    var lastRejection: DocumentRejection = DocumentRejection.None
        private set

    var lastTouchedSides = ""
        private set

    fun detect(frame: LumaFrame): NormalizedQuad? {
        lastRejection = DocumentRejection.None
        lastTouchedSides = ""
        val threshold = otsuThreshold(frame, minContrast) ?: return reject(DocumentRejection.LowContrast)
        val component = largestBrightComponent(frame, threshold) ?: return reject(DocumentRejection.NoRegion)

        val quad = component.toQuad(frame)
        lastTouchedSides = component.touchedSides(frame, borderMargin)
        if (lastTouchedSides.length > maxTouchedSides) return reject(DocumentRejection.TouchesBorder)
        if (!quad.isConvex) return reject(DocumentRejection.NotConvex)
        if (quad.area < minAreaFraction) return reject(DocumentRejection.TooSmall)

        val frameArea = frame.width.toFloat() * frame.height
        val fillRatio = component.pixelCount / (quad.area * frameArea)
        if (fillRatio < minFillRatio) return reject(DocumentRejection.LowFill)

        val aspect = quad.aspectIn(frame.width, frame.height)
        if (aspect < minAspect || aspect > maxAspect) return reject(DocumentRejection.BadAspect)

        return quad
    }

    private fun reject(reason: DocumentRejection): NormalizedQuad? {
        lastRejection = reason
        return null
    }
}
