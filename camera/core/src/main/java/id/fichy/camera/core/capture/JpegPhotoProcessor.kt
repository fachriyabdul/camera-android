package id.fichy.camera.core.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.Image
import android.media.ImageReader
import id.fichy.camera.core.api.analysis.NormalizedQuad
import id.fichy.camera.core.api.overlay.CameraOverlayFrame
import id.fichy.camera.core.api.overlay.CameraOverlayFrameProvider
import id.fichy.camera.core.detection.PerspectiveCropper
import id.fichy.camera.core.preview.PreviewTransformSnapshot
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.storage.CameraOutputStore
import id.fichy.camera.core.api.storage.PendingCameraOutput
import id.fichy.camera.core.image.ImageCompressor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.ByteBuffer

internal class JpegPhotoProcessor(
    private val context: Context,
    private val outputStore: CameraOutputStore,
    private val overlayFrameProvider: CameraOverlayFrameProvider?,
    private val previewTransformProvider: () -> PreviewTransformSnapshot?,
    private val rotationProvider: () -> Int,
    private val isFrontProvider: () -> Boolean,
    // True when the photo has no aspect ratio of its own: crop it to what the preview shows.
    private val cropToPreviewProvider: () -> Boolean = { false },
) {
    private fun fullViewFrame(): CameraOverlayFrame? {
        if (!cropToPreviewProvider()) return null
        val t = previewTransformProvider() ?: return null
        return CameraOverlayFrame(0f, 0f, t.viewWidth.toFloat(), t.viewHeight.toFloat())
    }

    data class Params(
        val displayName: String,
        val maxKb: Long?,
        val cropQuad: NormalizedQuad?,
        val onResult: (Result<CapturedMedia>) -> Unit,
    )

    @Volatile
    private var pending: Params? = null

    fun setPending(params: Params) {
        pending = params
    }

    fun newImageReader(w: Int, h: Int, listener: (Image) -> Unit): ImageReader =
        ImageReader.newInstance(w, h, android.graphics.ImageFormat.JPEG, 2).apply {
            setOnImageAvailableListener(
                { r -> r.acquireNextImage()?.let(listener) },
                android.os.Handler(android.os.Looper.myLooper() ?: android.os.Looper.getMainLooper()),
            )
        }

    suspend fun handleStill(image: Image) {
        val params = pending ?: run {
            image.close()
            return
        }
        pending = null
        var pending: PendingCameraOutput? = null
        try {
            val bmp = withContext(Dispatchers.IO) { decodeJpeg(image.readBytesAndClose()) } ?: error("Decode failed")
            val m = Matrix().apply {
                postRotate(rotationProvider().toFloat())
                if (isFrontProvider()) postScale(-1f, 1f, bmp.width / 2f, bmp.height / 2f)
            }
            val transformed = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also {
                // createBitmap returns the source itself when the matrix is identity.
                if (it !== bmp) bmp.recycle()
            }

            val finalBitmap = params.cropQuad
                ?.let { quad -> PerspectiveCropper.crop(transformed, quad) ?: transformed }
                ?: (overlayFrameProvider?.currentFrame() ?: fullViewFrame())
                    ?.let { frame ->
                        mapOverlayFrameToImageCrop(
                            overlayFrame = frame,
                            previewTransform = previewTransformProvider(),
                            imageWidth = transformed.width,
                            imageHeight = transformed.height,
                        )
                    }
                    ?.let { rect -> safeCrop(transformed, rect) ?: transformed }
                ?: transformed

            val writePending = outputStore.create(params.displayName, "image/jpeg")
            pending = writePending
            ImageCompressor.compressToUri(
                context = context,
                bitmap = finalBitmap,
                outputUri = writePending.uri,
                quality = 95,
                maxSizeKb = params.maxKb,
            ).fold(
                onSuccess = { params.onResult(runCatching { writePending.commit() }.onFailure { writePending.abort() }) },
                onFailure = { error ->
                    writePending.abort()
                    params.onResult(Result.failure(IOException("Compression error: ${error.message}", error)))
                },
            )
        } catch (t: Throwable) {
            pending?.abort()
            if (t is CancellationException) throw t
            params.onResult(Result.failure(t))
        }
    }
}
private fun Image.readBytesAndClose(): ByteArray {
    val buf: ByteBuffer = planes[0].buffer
    val bytes = ByteArray(buf.remaining())
    buf.get(bytes)
    close()
    return bytes
}

// Full-resolution decode can run out of memory on low-end devices: retry at half, then quarter size.
private fun decodeJpeg(bytes: ByteArray): Bitmap? {
    var sample = 1
    while (sample <= MAX_SAMPLE_SIZE) {
        try {
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } catch (_: OutOfMemoryError) {
            sample *= 2
        }
    }
    return null
}

private const val MAX_SAMPLE_SIZE = 4

private fun safeCrop(src: Bitmap, r: ImageCropRect): Bitmap? {
    val l = r.left.coerceIn(0, src.width - 1)
    val t = r.top.coerceIn(0, src.height - 1)
    val w = r.width.coerceAtMost(src.width - l)
    val h = r.height.coerceAtMost(src.height - t)
    if (w <= 0 || h <= 0) return null
    return Bitmap.createBitmap(src, l, t, w, h)
}
