package id.fichy.camera.core.camera2.session

import android.graphics.ImageFormat
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Size
import android.view.Surface
import id.fichy.camera.core.api.analysis.LumaFrame
import id.fichy.camera.core.api.analysis.uprightSharpness
import id.fichy.camera.core.api.config.AnalysisFormat
import id.fichy.camera.core.api.config.FrameAnalysisConfig
import id.fichy.camera.core.detection.LumaDownscaler

internal class AnalysisFrameSource(
    size: Size,
    private val config: FrameAnalysisConfig,
    private val rotationProvider: () -> Int,
    private val previewAspectProvider: () -> Float?,
    private val onFrame: (LumaFrame) -> Unit,
) {
    private val thread = HandlerThread("CamAnalysis").apply { start() }
    private val handler = Handler(thread.looper)
    private val reader: ImageReader = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, MAX_IMAGES)
    private val minIntervalMillis = 1000L / config.maxFps
    private var lastFrameMillis = 0L
    private var lumaCopy = ByteArray(0)

    @Volatile
    var paused = false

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
            if (paused) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastFrameMillis < minIntervalMillis) return
            lastFrameMillis = now

            val luma = image.planes[0]
            val withColor = config.format == AnalysisFormat.Rgb
            val chromaU = if (withColor) image.planes[1] else null
            val chromaV = if (withColor) image.planes[2] else null
            val rotation = rotationProvider()
            val sharpness = if (config.sharpness) {
                if (lumaCopy.size != image.width * image.height) lumaCopy = ByteArray(image.width * image.height)
                LumaDownscaler.copyLumaPlane(luma.buffer, luma.rowStride, luma.pixelStride, image.width, image.height, lumaCopy)
                uprightSharpness(lumaCopy, image.width, image.height, rotation)
            } else {
                null
            }
            val frame = LumaDownscaler.upright(
                plane = luma.buffer,
                rowStride = luma.rowStride,
                pixelStride = luma.pixelStride,
                chromaU = chromaU?.buffer,
                chromaV = chromaV?.buffer,
                chromaRowStride = chromaU?.rowStride ?: 0,
                chromaPixelStride = chromaU?.pixelStride ?: 0,
                width = image.width,
                height = image.height,
                rotationDegrees = rotation,
                targetLongEdge = config.targetLongEdge,
                timestampMillis = now,
                previewAspect = previewAspectProvider(),
                sharpness = sharpness,
            )
            onFrame(frame)
        } catch (_: Exception) {
        } finally {
            image.close()
        }
    }

    private companion object {
        const val MAX_IMAGES = 3
    }
}
