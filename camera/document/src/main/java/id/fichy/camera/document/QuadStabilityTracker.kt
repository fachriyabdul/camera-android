package id.fichy.camera.document

import id.fichy.camera.core.api.analysis.NormalizedQuad

sealed interface DocumentLock {
    data object Searching : DocumentLock

    data class Tracking(
        val quad: NormalizedQuad,
        val progress: Float,
    ) : DocumentLock

    data class Locked(
        val quad: NormalizedQuad,
    ) : DocumentLock
}

class QuadStabilityTracker(
    private val stableMillis: Long = DocumentDetectionConfig.STABLE_MILLIS,
    private val lostGraceMillis: Long = DocumentDetectionConfig.LOST_GRACE_MILLIS,
    private val stableCornerDistance: Float = DocumentDetectionConfig.STABLE_CORNER_DISTANCE,
    private val smoothingWeight: Float = DocumentDetectionConfig.SMOOTHING_WEIGHT,
) {
    private var smoothed: NormalizedQuad? = null
    private var stableSinceMillis = 0L
    private var lastSeenMillis = 0L

    fun update(quad: NormalizedQuad?, nowMillis: Long): DocumentLock {
        if (quad == null) return handleMissing(nowMillis)

        val previous = smoothed
        val current = previous?.blendToward(quad, smoothingWeight) ?: quad
        smoothed = current
        lastSeenMillis = nowMillis
        if (previous == null || current.maxCornerDistanceTo(previous) > stableCornerDistance) {
            stableSinceMillis = nowMillis
        }

        val heldMillis = nowMillis - stableSinceMillis
        return if (heldMillis >= stableMillis) {
            DocumentLock.Locked(current)
        } else {
            DocumentLock.Tracking(current, progressOf(heldMillis))
        }
    }

    fun reset() {
        smoothed = null
        stableSinceMillis = 0L
        lastSeenMillis = 0L
    }

    private fun handleMissing(nowMillis: Long): DocumentLock {
        val remembered = smoothed
        if (remembered != null && nowMillis - lastSeenMillis <= lostGraceMillis) {
            return DocumentLock.Tracking(remembered, progressOf(lastSeenMillis - stableSinceMillis))
        }
        reset()
        return DocumentLock.Searching
    }

    private fun progressOf(heldMillis: Long): Float =
        (heldMillis.toFloat() / stableMillis).coerceIn(0f, 1f)
}
