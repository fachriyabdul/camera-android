package id.fichy.camera.document.quality

import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.NormalizedQuad
import id.fichy.camera.document.DocumentLock

sealed interface QualityGateState {
    data class Waiting(val issue: DocumentQualityIssue?) : QualityGateState

    data object Ready : QualityGateState

    data object TimedOut : QualityGateState
}

class DocumentQualityGate(
    private val minSharpness: Float = DocumentQualityConfig.MIN_PREVIEW_SHARPNESS,
    private val minShareOfBest: Float = DocumentQualityConfig.MIN_SHARE_OF_BEST,
    private val maxCornerSpeed: Float = DocumentQualityConfig.MAX_CORNER_SPEED,
    private val minMeanLuma: Float = DocumentQualityConfig.MIN_MEAN_LUMA,
    private val maxClippedShare: Float = DocumentQualityConfig.MAX_CLIPPED_SHARE,
    private val readyFrames: Int = DocumentQualityConfig.READY_FRAMES,
    private val timeoutMillis: Long = DocumentQualityConfig.GATE_TIMEOUT_MILLIS,
) {
    private var startMillis: Long? = null
    private var previousQuad: NormalizedQuad? = null
    private var previousMillis = 0L
    private var bestSharpness: Float? = null
    private var goodFrames = 0

    var lastSharpness: Float? = null
        private set

    fun update(frame: LumaFrame, quad: NormalizedQuad): QualityGateState {
        val now = frame.timestampMillis
        val started = startMillis ?: now.also { startMillis = it }
        val issue = issueOf(frame, quad, now)
        previousQuad = quad
        previousMillis = now
        goodFrames = if (issue == null) goodFrames + 1 else 0
        return when {
            goodFrames >= readyFrames -> QualityGateState.Ready
            now - started >= timeoutMillis -> QualityGateState.TimedOut
            else -> QualityGateState.Waiting(issue)
        }
    }

    fun update(frame: LumaFrame, lock: DocumentLock): QualityGateState? = when (lock) {
        is DocumentLock.Locked -> update(frame, lock.quad)
        is DocumentLock.Tracking -> {
            if (lock.progress < 1f) reset()
            null
        }
        DocumentLock.Searching -> {
            reset()
            null
        }
    }

    fun reset() {
        startMillis = null
        previousQuad = null
        previousMillis = 0L
        bestSharpness = null
        goodFrames = 0
        lastSharpness = null
    }

    private fun issueOf(frame: LumaFrame, quad: NormalizedQuad, now: Long): DocumentQualityIssue? {
        val sharpness = frame.sharpness?.medianInside(quad)
        lastSharpness = sharpness
        val brightness = brightnessInside(frame, quad)
        return when {
            brightness != null && brightness.mean < minMeanLuma -> DocumentQualityIssue.TooDark
            brightness != null && brightness.clippedShare > maxClippedShare -> DocumentQualityIssue.TooBright
            isMoving(quad, now) -> DocumentQualityIssue.Moving
            isBlurry(sharpness) -> DocumentQualityIssue.Blurry
            else -> null
        }
    }

    private fun isMoving(quad: NormalizedQuad, now: Long): Boolean {
        val before = previousQuad ?: return false
        val seconds = (now - previousMillis) / MILLIS_PER_SECOND
        if (seconds <= 0f) return false
        return quad.maxCornerDistanceTo(before) / seconds > maxCornerSpeed
    }

    private fun isBlurry(sharpness: Float?): Boolean {
        if (sharpness == null) return false
        val best = maxOf(bestSharpness ?: sharpness, sharpness)
        bestSharpness = best
        return sharpness < minSharpness || sharpness < minShareOfBest * best
    }

    private fun brightnessInside(frame: LumaFrame, quad: NormalizedQuad): Brightness? {
        var count = 0
        var sum = 0L
        var clipped = 0
        for (y in 0 until frame.height step SAMPLE_STEP) {
            val normalizedY = (y + 0.5f) / frame.height
            for (x in 0 until frame.width step SAMPLE_STEP) {
                if (!quad.contains((x + 0.5f) / frame.width, normalizedY)) continue
                val luma = frame.lumaAt(x, y)
                sum += luma
                count++
                if (luma >= DocumentQualityConfig.CLIPPED_LUMA) clipped++
            }
        }
        if (count == 0) return null
        return Brightness(sum.toFloat() / count, clipped.toFloat() / count)
    }

    private class Brightness(val mean: Float, val clippedShare: Float)

    private companion object {
        const val MILLIS_PER_SECOND = 1000f
        const val SAMPLE_STEP = 2
    }
}
