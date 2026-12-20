package id.fichy.camera.core.capture

import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import android.media.ImageReader
import id.fichy.camera.core.api.analysis.NormalizedQuad
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.overlay.CameraOverlayFrame
import id.fichy.camera.core.api.overlay.CameraOverlayFrameProvider
import id.fichy.camera.core.api.storage.CameraOutputStore
import id.fichy.camera.core.api.storage.PendingCameraOutput
import id.fichy.camera.core.api.analysis.PerspectiveCropper
import id.fichy.camera.core.image.ImageCompressor
import id.fichy.camera.core.preview.PreviewTransformSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

internal data class PreviewCrop(val aspect: Float?)

internal class JpegPhotoProcessor(
    private val context: Context,
    private val outputStore: CameraOutputStore,
    private val overlayFrameProvider: CameraOverlayFrameProvider?,
    private val previewTransformProvider: () -> PreviewTransformSnapshot?,
    private val rotationProvider: () -> Int,
    private val isFrontProvider: () -> Boolean,
    private val previewCropProvider: () -> PreviewCrop? = { null },
    private val outputTurnProvider: () -> Int = { 0 },
) {
    data class Params(
        val displayName: String,
        val maxKb: Long?,
        val cropQuad: NormalizedQuad?,
        val onResult: (Result<CapturedMedia>) -> Unit,
    )

    private val pending = PendingSlot<Params>()

    @Volatile
    private var pendingTurn = 0

    fun setPending(params: Params) {
        pendingTurn = outputTurnProvider()
        pending.set(params)
    }

    fun clearPending(params: Params) {
        pending.clearIf(params)
    }

    fun newImageReader(w: Int, h: Int, listener: (Image) -> Unit): ImageReader =
        newStillImageReader(w, h, listener)

    suspend fun handleStill(image: Image) {
        val params = pending.take() ?: run {
            image.close()
            return
        }
        process(params, rotationDegrees = null) { image.readBytesAndClose() }
    }

    suspend fun handleJpeg(bytes: ByteArray, rotationDegrees: Int) {
        val params = pending.take() ?: return
        process(params, rotationDegrees) { bytes }
    }

    private suspend fun process(params: Params, rotationDegrees: Int?, jpeg: () -> ByteArray) {
        var reservation: PendingCameraOutput? = null
        try {
            val decoded = withContext(Dispatchers.IO) { decodeJpeg(jpeg()) }
                ?: error("Decode failed")
            val oriented = orientedBitmap(decoded, rotationDegrees ?: rotationProvider(), isFrontProvider())
            val outputBitmap = turned(cropped(oriented, params.cropQuad), pendingTurn)

            val writePending = outputStore.create(params.displayName, "image/jpeg")
            reservation = writePending
            write(writePending, outputBitmap, params)
        } catch (t: Throwable) {
            reservation?.abort()
            if (t is CancellationException) throw t
            params.onResult(Result.failure(t))
        }
    }

    private fun cropped(bitmap: Bitmap, cropQuad: NormalizedQuad?): Bitmap =
        cropQuad
            ?.let { quad -> PerspectiveCropper.crop(bitmap, quad) ?: bitmap }
            ?: (overlayFrameProvider?.currentFrame() ?: previewFrame())
                ?.let { frame ->
                    mapOverlayFrameToImageCrop(
                        overlayFrame = frame,
                        previewTransform = previewTransformProvider(),
                        imageWidth = bitmap.width,
                        imageHeight = bitmap.height,
                    )
                }
                ?.let { rect -> safeCrop(bitmap, rect) ?: bitmap }
            ?: bitmap

    private fun previewFrame(): CameraOverlayFrame? {
        val crop = previewCropProvider() ?: return null
        val transform = previewTransformProvider() ?: return null
        return previewCropFrame(transform, crop.aspect)
    }

    private fun write(output: PendingCameraOutput, bitmap: Bitmap, params: Params) {
        ImageCompressor.compressToUri(
            context = context,
            bitmap = bitmap,
            outputUri = output.uri,
            quality = 95,
            maxSizeKb = params.maxKb,
        ).fold(
            onSuccess = { params.onResult(runCatching { output.commit() }.onFailure { output.abort() }) },
            onFailure = { error ->
                output.abort()
                params.onResult(Result.failure(IOException("Compression error: ${error.message}", error)))
            },
        )
    }
}
