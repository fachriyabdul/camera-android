package id.fichy.camera.samples

import android.os.SystemClock
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.NormalizedQuad
import id.fichy.camera.document.DocumentLock
import id.fichy.camera.document.DocumentQuadDetector
import id.fichy.camera.document.QuadStabilityTracker
import id.fichy.camera.document.ml.OnnxDocumentQuadDetector

internal interface QuadSource {
    fun detect(frame: LumaFrame): NormalizedQuad?
    val reason: String
    val touchedSides: String
}

internal class ClassicQuadSource : QuadSource {
    private val detector = DocumentQuadDetector()

    override fun detect(frame: LumaFrame): NormalizedQuad? = detector.detect(frame)
    override val reason: String get() = detector.lastRejection.toString()
    override val touchedSides: String get() = detector.lastTouchedSides
}

internal class MlQuadSource(private val detector: OnnxDocumentQuadDetector) : QuadSource {
    override fun detect(frame: LumaFrame): NormalizedQuad? = detector.detect(frame)
    override val reason: String get() = detector.lastRejection.toString()
    override val touchedSides: String get() = ""
}

internal data class ScanSnapshot(
    val lock: DocumentLock,
    val rejection: String,
    val touchedSides: String,
    val frameWidth: Int,
    val frameHeight: Int,
    val previewAspect: Float,
    val millis: Long,
    val timestamp: Long,
)

internal class DocumentScanner(private val source: QuadSource) {
    private val tracker = QuadStabilityTracker()

    fun scan(frame: LumaFrame): ScanSnapshot {
        val started = SystemClock.elapsedRealtime()
        val quad = source.detect(frame)
        val lock = tracker.update(quad, frame.timestampMillis)
        return ScanSnapshot(
            lock = lock,
            rejection = source.reason,
            touchedSides = source.touchedSides,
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
