package id.fichy.camera.samples

import android.os.SystemClock
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.document.DocumentLock
import id.fichy.camera.document.DocumentQuadDetector
import id.fichy.camera.document.DocumentRejection
import id.fichy.camera.document.QuadStabilityTracker

internal data class ScanSnapshot(
    val lock: DocumentLock,
    val rejection: DocumentRejection,
    val touchedSides: String,
    val frameWidth: Int,
    val frameHeight: Int,
    val previewAspect: Float,
    val millis: Long,
    val timestamp: Long,
)

internal class DocumentScanner {
    private val detector = DocumentQuadDetector()
    private val tracker = QuadStabilityTracker()

    fun scan(frame: LumaFrame): ScanSnapshot {
        val started = SystemClock.elapsedRealtime()
        val quad = detector.detect(frame)
        val lock = tracker.update(quad, frame.timestampMillis)
        return ScanSnapshot(
            lock = lock,
            rejection = detector.lastRejection,
            touchedSides = detector.lastTouchedSides,
            frameWidth = frame.width,
            frameHeight = frame.height,
            previewAspect = frame.previewAspect,
            millis = SystemClock.elapsedRealtime() - started,
            timestamp = frame.timestampMillis,
        )
    }

    fun reset() = tracker.reset()
}

internal fun ScanSnapshot.describe(): String {
    val state = when (val current = lock) {
        is DocumentLock.Locked -> "Terkunci"
        is DocumentLock.Tracking -> "Melacak ${(current.progress * 100).toInt()}%"
        DocumentLock.Searching -> "Mencari ($rejection)"
    }
    val sides = if (touchedSides.isEmpty()) "" else " sisi $touchedSides"
    return "$state$sides | ${frameWidth}x$frameHeight $millis ms"
}
