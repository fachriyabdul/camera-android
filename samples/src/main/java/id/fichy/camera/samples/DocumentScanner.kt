package id.fichy.camera.samples

import android.os.SystemClock
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.document.DocumentLock
import id.fichy.camera.document.QuadStabilityTracker
import id.fichy.camera.document.ml.OnnxDocumentQuadDetector
import id.fichy.camera.document.quality.DocumentQualityGate
import id.fichy.camera.document.quality.QualityGateState

internal data class ScanSnapshot(
    val lock: DocumentLock,
    val gate: QualityGateState?,
    val sharpness: Float?,
    val rejection: String,
    val frameWidth: Int,
    val frameHeight: Int,
    val previewAspect: Float,
    val millis: Long,
    val timestamp: Long,
)

internal class DocumentScanner(private val detector: OnnxDocumentQuadDetector?) {
    private val tracker = QuadStabilityTracker()
    private val gate = DocumentQualityGate()

    fun scan(frame: LumaFrame): ScanSnapshot {
        val started = SystemClock.elapsedRealtime()
        val quad = detector?.detect(frame)
        val lock = tracker.update(quad, frame.timestampMillis)
        val gateState = if (lock is DocumentLock.Locked) {
            gate.update(frame, lock.quad)
        } else {
            gate.reset()
            null
        }
        return ScanSnapshot(
            lock = lock,
            gate = gateState,
            sharpness = gate.lastSharpness,
            rejection = detector?.lastRejection?.toString() ?: MODEL_MISSING,
            frameWidth = frame.width,
            frameHeight = frame.height,
            previewAspect = frame.previewAspect,
            millis = SystemClock.elapsedRealtime() - started,
            timestamp = frame.timestampMillis,
        )
    }

    fun reset() {
        tracker.reset()
        gate.reset()
    }

    private companion object {
        const val MODEL_MISSING = "model tidak ada"
    }
}

internal fun ScanSnapshot.describe(): String {
    val state = when (val current = lock) {
        is DocumentLock.Locked -> listOfNotNull("Terkunci", gate.hint()).joinToString(" - ")
        is DocumentLock.Tracking -> "Melacak ${(current.progress * 100).toInt()}%"
        DocumentLock.Searching -> "Mencari ($rejection)"
    }
    return "$state | tajam ${sharpness.sharpnessText()} | ${frameWidth}x$frameHeight $millis ms"
}
