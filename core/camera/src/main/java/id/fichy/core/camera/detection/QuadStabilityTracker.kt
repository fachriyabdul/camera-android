package id.fichy.core.camera.detection

import id.fichy.core.camera.api.analysis.NormalizedQuad

sealed interface ReceiptLock {
    data object Searching : ReceiptLock

    data class Tracking(
        val quad: NormalizedQuad,
        val progress: Float,
    ) : ReceiptLock

    data class Locked(
        val quad: NormalizedQuad,
    ) : ReceiptLock
}

class QuadStabilityTracker(
    private val stableMillis: Long = ReceiptDetectionConfig.STABLE_MILLIS,
    private val lostGraceMillis: Long = ReceiptDetectionConfig.LOST_GRACE_MILLIS,
    private val stableCornerDistance: Float = ReceiptDetectionConfig.STABLE_CORNER_DISTANCE,
    private val smoothingWeight: Float = ReceiptDetectionConfig.SMOOTHING_WEIGHT,
) {
    private var smoothed: NormalizedQuad? = null
    private var stableSinceMillis = 0L
    private var lastSeenMillis = 0L

    fun update(quad: NormalizedQuad?, nowMillis: Long): ReceiptLock {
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
            ReceiptLock.Locked(current)
        } else {
            ReceiptLock.Tracking(current, progressOf(heldMillis))
        }
    }

    fun reset() {
        smoothed = null
        stableSinceMillis = 0L
        lastSeenMillis = 0L
    }

    private fun handleMissing(nowMillis: Long): ReceiptLock {
        val remembered = smoothed
        if (remembered != null && nowMillis - lastSeenMillis <= lostGraceMillis) {
            return ReceiptLock.Tracking(remembered, progressOf(lastSeenMillis - stableSinceMillis))
        }
        reset()
        return ReceiptLock.Searching
    }

    private fun progressOf(heldMillis: Long): Float =
        (heldMillis.toFloat() / stableMillis).coerceIn(0f, 1f)
}
