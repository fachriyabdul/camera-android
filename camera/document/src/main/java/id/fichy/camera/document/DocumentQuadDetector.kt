package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.NormalizedQuad
import kotlin.math.max

class DocumentQuadDetector(
    private val minAreaFraction: Float = DocumentDetectionConfig.MIN_AREA_FRACTION,
    private val minContrast: Int = DocumentDetectionConfig.MIN_CONTRAST,
    private val minFillRatio: Float = DocumentDetectionConfig.MIN_FILL_RATIO,
    private val minAspect: Float = DocumentDetectionConfig.MIN_ASPECT,
    private val maxAspect: Float = DocumentDetectionConfig.MAX_ASPECT,
    private val borderMargin: Float = DocumentDetectionConfig.BORDER_MARGIN,
    private val maxTouchedSides: Int = DocumentDetectionConfig.MAX_TOUCHED_SIDES,
    private val minSideRatio: Float = DocumentDetectionConfig.MIN_SIDE_RATIO,
    private val openRadius: Int = DocumentDetectionConfig.OPEN_RADIUS,
    private val thresholdStep: Int = DocumentDetectionConfig.THRESHOLD_STEP,
    private val thresholdLevels: Int = DocumentDetectionConfig.THRESHOLD_LEVELS,
) {

    var lastRejection: DocumentRejection = DocumentRejection.None
        private set

    var lastTouchedSides = ""
        private set

    private class Accepted(val quad: NormalizedQuad, val contrast: Float, val touchedSides: String)

    private class Verdict(val accepted: Accepted?, val rejection: DocumentRejection, val touchedSides: String)

    fun detect(frame: LumaFrame): NormalizedQuad? {
        lastRejection = DocumentRejection.None
        lastTouchedSides = ""
        val base = otsuThreshold(frame, minContrast) ?: return reject(DocumentRejection.LowContrast)

        var best: Accepted? = null
        var primary: Verdict? = null
        for (level in 0..thresholdLevels) {
            val threshold = base + level * thresholdStep
            if (threshold >= MAX_THRESHOLD) break
            val components = brightComponents(frame, brightMask(frame, threshold, openRadius))
            if (level == 0) primary = components.firstOrNull()?.let { evaluate(frame, it) }
            for (component in components) {
                val accepted = evaluate(frame, component).accepted ?: continue
                if (best == null || accepted.contrast > best.contrast) best = accepted
            }
        }

        if (best != null) {
            lastTouchedSides = best.touchedSides
            return best.quad
        }
        lastTouchedSides = primary?.touchedSides.orEmpty()
        return reject(primary?.rejection ?: DocumentRejection.NoRegion)
    }

    private fun evaluate(frame: LumaFrame, component: BrightComponent): Verdict {
        val touchedSides = component.touchedSides(frame, borderMargin)
        fun rejected(reason: DocumentRejection) = Verdict(null, reason, touchedSides)

        val quad = component.toQuad(frame)
        if (touchedSides.length > maxTouchedSides) return rejected(DocumentRejection.TouchesBorder)
        if (!quad.isConvex) return rejected(DocumentRejection.NotConvex)
        if (quad.oppositeSideRatio(frame.width, frame.height) < minSideRatio) return rejected(DocumentRejection.Skewed)
        if (quad.area < minAreaFraction) return rejected(DocumentRejection.TooSmall)

        val frameArea = frame.width.toFloat() * frame.height
        val fillRatio = component.pixelCount / (quad.area * frameArea)
        if (fillRatio < minFillRatio) return rejected(DocumentRejection.LowFill)

        val aspect = quad.aspectIn(frame.width, frame.height)
        if (aspect < minAspect || aspect > maxAspect) return rejected(DocumentRejection.BadAspect)

        val contrast = component.surroundContrast(frame, ringMargin(frame))
        return Verdict(Accepted(quad, contrast, touchedSides), DocumentRejection.None, touchedSides)
    }

    private fun ringMargin(frame: LumaFrame): Int =
        max(MIN_RING_MARGIN, (max(frame.width, frame.height) * DocumentDetectionConfig.RING_MARGIN_FRACTION).toInt())

    private fun reject(reason: DocumentRejection): NormalizedQuad? {
        lastRejection = reason
        return null
    }

    private companion object {
        const val MAX_THRESHOLD = 255
        const val MIN_RING_MARGIN = 2
    }
}
