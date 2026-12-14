package id.fichy.core.camera.camera2.session

import android.graphics.ImageFormat
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Size
import android.view.Surface
import id.fichy.core.camera.api.analysis.LumaFrame
import id.fichy.core.camera.detection.LumaDownscaler
import id.fichy.core.camera.detection.ReceiptDetectionConfig

internal class AnalysisFrameSource(
    size: Size,
    private val rotationProvider: () -> Int,
    private val previewAspectProvider: () -> Float?,
    private val onFrame: (LumaFrame) -> Unit,
    private val minIntervalMillis: Long = MIN_INTERVAL_MILLIS,
) {
    private val thread = HandlerThread("CamAnalysis").apply { start() }
    private val handler = Handler(thread.looper)
    private val reader: ImageReader = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, MAX_IMAGES)
    private var lastFrameMillis = 0L

    val surface: Surface
        get() = reader.surface

    init {
        reader.setOnImageAvailableListener(::onImageAvailable, handler)
    }

    fun close() {
        runCatching { reader.setOnImageAvailableListener(null, null) }
        runCatching { reader.close() }
        thread.quitSafely()
    }

    private fun onImageAvailable(imageReader: ImageReader) {
        val image = runCatching { imageReader.acquireLatestImage() }.getOrNull() ?: return
        try {
            val now = SystemClock.elapsedRealtime()
            if (now - lastFrameMillis < minIntervalMillis) return
            lastFrameMillis = now

            val plane = image.planes[0]
            val frame = LumaDownscaler.uprightLuma(
                plane = plane.buffer,
                rowStride = plane.rowStride,
                pixelStride = plane.pixelStride,
                width = image.width,
                height = image.height,
                rotationDegrees = rotationProvider(),
                targetLongEdge = ReceiptDetectionConfig.ANALYSIS_LONG_EDGE,
                timestampMillis = now,
                previewAspect = previewAspectProvider(),
            )
            onFrame(frame)
        } catch (_: Exception) {
        } finally {
            image.close()
        }
    }

    private companion object {
        const val MAX_IMAGES = 3
        const val MIN_INTERVAL_MILLIS = 80L
    }
}
