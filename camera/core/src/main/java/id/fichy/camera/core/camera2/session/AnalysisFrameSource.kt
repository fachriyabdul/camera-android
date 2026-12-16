package id.fichy.camera.core.camera2.session

import android.graphics.ImageFormat
import android.media.Image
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
    private var spareFrame: ByteArray? = null

    val grabBuffer: FrameGrabBuffer? = config.frameGrab?.let { FrameGrabBuffer(it.bufferFrames) }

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
        grabBuffer?.clear()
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
            grabBuffer?.let { runCatching { grab(it, image, now, rotation) } }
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

    private fun grab(buffer: FrameGrabBuffer, image: Image, timestampMillis: Long, rotationDegrees: Int) {
        val size = image.width * image.height * 3 / 2
        val data = spareFrame?.takeIf { it.size == size } ?: ByteArray(size)
        spareFrame = null
        val luma = image.planes[0]
        val chromaU = image.planes[1]
        val chromaV = image.planes[2]
        yuv420ToNv21(
            y = luma.buffer,
            yRowStride = luma.rowStride,
            yPixelStride = luma.pixelStride,
            u = chromaU.buffer,
            v = chromaV.buffer,
            chromaRowStride = chromaU.rowStride,
            chromaPixelStride = chromaU.pixelStride,
            width = image.width,
            height = image.height,
            into = data,
        )
        spareFrame = buffer.add(GrabbedFrame(timestampMillis, image.width, image.height, data, rotationDegrees))?.nv21
    }

    private companion object {
        const val MAX_IMAGES = 3
    }
}
