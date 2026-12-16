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
import id.fichy.camera.core.api.analysis.SharpnessMap
import id.fichy.camera.core.api.analysis.uprightSharpness
import id.fichy.camera.core.api.config.AnalysisFormat
import id.fichy.camera.core.api.config.FrameAnalysisConfig
import id.fichy.camera.core.detection.LumaDownscaler
import java.nio.ByteBuffer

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
    private var scaledLuma = ByteArray(0)
    private var spareFrame: ByteArray? = null

    @Volatile
    var paused = false

    val grabBuffer: FrameGrabBuffer? = config.frameGrab?.let { FrameGrabBuffer(it.bufferFrames) }

    val surface: Surface
        get() = reader.surface

    init {
        reader.setOnImageAvailableListener(::onImageAvailable, handler)
    }

    fun close() {
        runCatching { reader.setOnImageAvailableListener(null, null) }
        val posted = handler.post { release() }
        if (!posted) release()
    }

    private fun release() {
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

            val rotation = rotationProvider()
            val planes = planesOf(image, now, rotation)
            val withColor = config.format == AnalysisFormat.Rgb
            val sharpness = if (config.sharpness) sharpnessOf(planes, image.width, image.height, rotation) else null
            val frame = LumaDownscaler.upright(
                plane = planes.luma,
                rowStride = planes.lumaRowStride,
                pixelStride = planes.lumaPixelStride,
                chromaU = if (withColor) planes.chromaU else null,
                chromaV = if (withColor) planes.chromaV else null,
                chromaRowStride = planes.chromaRowStride,
                chromaPixelStride = planes.chromaPixelStride,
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

    private fun planesOf(image: Image, timestampMillis: Long, rotationDegrees: Int): Planes {
        val buffer = grabBuffer
        val heap = buffer?.let { runCatching { grab(it, image, timestampMillis, rotationDegrees) }.getOrNull() }
        if (heap != null) {
            val lumaSize = image.width * image.height
            return Planes(
                luma = ByteBuffer.wrap(heap),
                lumaRowStride = image.width,
                lumaPixelStride = 1,
                chromaU = ByteBuffer.wrap(heap).apply { position(lumaSize + 1) }.slice(),
                chromaV = ByteBuffer.wrap(heap).apply { position(lumaSize) }.slice(),
                chromaRowStride = image.width,
                chromaPixelStride = 2,
            )
        }
        val luma = image.planes[0]
        val chromaU = image.planes[1]
        return Planes(
            luma = luma.buffer,
            lumaRowStride = luma.rowStride,
            lumaPixelStride = luma.pixelStride,
            chromaU = chromaU.buffer,
            chromaV = image.planes[2].buffer,
            chromaRowStride = chromaU.rowStride,
            chromaPixelStride = chromaU.pixelStride,
        )
    }

    private fun sharpnessOf(planes: Planes, width: Int, height: Int, rotation: Int): SharpnessMap {
        val factor = sharpnessScaleFactor(maxOf(width, height))
        val heapLuma = planes.luma
            .takeIf { it.hasArray() && planes.lumaPixelStride == 1 && planes.lumaRowStride == width }
            ?.array()
        if (heapLuma != null && factor > 1) return scaledSharpness(heapLuma, width, height, factor, rotation)
        if (lumaCopy.size != width * height) lumaCopy = ByteArray(width * height)
        LumaDownscaler.copyLumaPlane(planes.luma, planes.lumaRowStride, planes.lumaPixelStride, width, height, lumaCopy)
        if (factor == 1) return uprightSharpness(lumaCopy, width, height, rotation)
        return scaledSharpness(lumaCopy, width, height, factor, rotation)
    }

    private fun scaledSharpness(luma: ByteArray, width: Int, height: Int, factor: Int, rotation: Int): SharpnessMap {
        val scaledWidth = width / factor
        val scaledHeight = height / factor
        if (scaledLuma.size != scaledWidth * scaledHeight) scaledLuma = ByteArray(scaledWidth * scaledHeight)
        LumaDownscaler.boxDownscale(luma, width, height, factor, scaledLuma)
        return uprightSharpness(scaledLuma, scaledWidth, scaledHeight, rotation)
    }

    private fun grab(buffer: FrameGrabBuffer, image: Image, timestampMillis: Long, rotationDegrees: Int): ByteArray {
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
        return data
    }

    private class Planes(
        val luma: ByteBuffer,
        val lumaRowStride: Int,
        val lumaPixelStride: Int,
        val chromaU: ByteBuffer,
        val chromaV: ByteBuffer,
        val chromaRowStride: Int,
        val chromaPixelStride: Int,
    )

    private companion object {
        const val MAX_IMAGES = 3
    }
}
