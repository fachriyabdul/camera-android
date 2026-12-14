package id.fichy.core.camera.capture

import android.content.Context
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.media.ImageReader
import android.os.Handler
import id.fichy.core.camera.api.media.CapturedMedia
import id.fichy.core.camera.api.media.PhotoCaptureRequest
import id.fichy.core.camera.api.result.CameraError
import id.fichy.core.camera.api.result.CameraResult
import id.fichy.core.camera.camera2.session.Camera2CaptureRequestFactory
import id.fichy.core.camera.camera2.session.Camera2SessionFactory
import id.fichy.core.camera.camera2.session.Camera2SessionResources
import id.fichy.core.camera.camera2.session.Camera2SurfaceTargets
import id.fichy.core.camera.camera2.session.PreviewSessionController
import id.fichy.core.camera.error.toCameraError
import id.fichy.core.camera.preview.TexturePreviewRenderer
import id.fichy.core.camera.state.CameraStateStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import android.hardware.camera2.CaptureFailure
import android.hardware.camera2.CaptureRequest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

internal class PhotoCaptureSession(
    private val context: Context,
    private val textureViewController: TexturePreviewRenderer,
    private val resources: Camera2SessionResources,
    private val sessionFactory: Camera2SessionFactory,
    private val backgroundHandler: Handler,
    private val scope: CoroutineScope,
    private val imagePipeline: JpegPhotoProcessor,
    private val stateMachine: CameraStateStore,
    private val previewSession: PreviewSessionController,
    private val characteristicsProvider: () -> CameraCharacteristics?,
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun capture(
        request: PhotoCaptureRequest,
        device: CameraDevice,
    ): CameraResult<CapturedMedia> {
        stateMachine.photoCaptureStarted()

        val result = try {
            val reader = newStillReader()
            val photoSession = createPhotoSession(device, reader)
            withTimeout(CAPTURE_TIMEOUT_MS) { suspendCancellableCoroutine<CameraResult<CapturedMedia>> { cont ->
                imagePipeline.setPending(
                    JpegPhotoProcessor.Params(
                        displayName = request.displayName,
                        maxKb = request.maxFileSizeKb,
                        cropQuad = request.cropQuad,
                        onResult = { uriResult ->
                            val cameraResult = uriResult.fold(
                                onSuccess = { media ->
                                    CameraResult.Success(
                                        media.copy(mimeType = request.metadata.mimeType ?: media.mimeType),
                                    )
                                },
                                onFailure = { error ->
                                    CameraResult.Failure(error.toCameraError(CameraError.FileWriteFailed))
                                },
                            )
                            if (cont.isActive) {
                                cont.resume(cameraResult) { _, _, _ -> }
                            }
                        },
                    ),
                )

                try {
                    val captureRequest = Camera2CaptureRequestFactory.still(
                        device = device,
                        imageSurface = reader.surface,
                        characteristics = characteristicsProvider(),
                        zoomRatio = resources.zoomRatio,
                    )
                    photoSession.stopRepeating()
                    photoSession.capture(
                        captureRequest.build(),
                        object : CameraCaptureSession.CaptureCallback() {
                            override fun onCaptureFailed(
                                session: CameraCaptureSession,
                                request: CaptureRequest,
                                failure: CaptureFailure,
                            ) {
                                if (cont.isActive) {
                                    cont.resume(CameraResult.Failure(CameraError.CaptureFailed)) { _, _, _ -> }
                                }
                            }
                        },
                        backgroundHandler,
                    )
                } catch (t: Throwable) {
                    if (cont.isActive) {
                        cont.resume(CameraResult.Failure(t.toCameraError(CameraError.CaptureFailed))) { _, _, _ -> }
                    }
                }
            } }
        } catch (t: TimeoutCancellationException) {
            CameraResult.Failure(CameraError.CaptureFailed)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            CameraResult.Failure(t.toCameraError(CameraError.CaptureFailed))
        } finally {
            withContext(NonCancellable) {
                previewSession.createPreview()
                closeStillReader()
            }
        }
        when (result) {
            is CameraResult.Success -> stateMachine.photoCaptured(result.data)
            is CameraResult.Failure -> stateMachine.failure(result.error)
        }
        return result
    }

    private suspend fun createPhotoSession(
        device: CameraDevice,
        reader: ImageReader,
    ): CameraCaptureSession {
        val previewSurface = textureViewController.surface(resources.previewSize)
            ?: error("No SurfaceTexture")
        val previewRequest = Camera2CaptureRequestFactory.preview(
            device = device,
            previewSurface = previewSurface,
            characteristics = characteristicsProvider(),
            zoomRatio = resources.zoomRatio,
        )
        resources.closeSession()
        return sessionFactory.createSession(
            device = device,
            targets = Camera2SurfaceTargets.photoSessionOutputs(
                preview = previewSurface,
                still = reader.surface,
            ),
        ).also { session ->
            resources.session = session
            session.setRepeatingRequest(previewRequest.build(), null, backgroundHandler)
        }
    }

    private fun newStillReader(): ImageReader {
        closeStillReader()
        val size = resources.photoSize
        require(size.width > 0 && size.height > 0) { "Invalid photo size" }
        return imagePipeline.newImageReader(
            w = size.width,
            h = size.height,
        ) { image ->
            scope.launch { imagePipeline.handleStill(image) }
        }.also { reader ->
            resources.imageReader = reader
        }
    }

    private companion object {
        const val CAPTURE_TIMEOUT_MS = 15_000L
    }

    private fun closeStillReader() {
        runCatching { resources.imageReader?.close() }
        resources.imageReader = null
    }
}
