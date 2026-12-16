package id.fichy.camera.core.capture

import android.content.Context
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CaptureFailure
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import id.fichy.camera.core.api.media.CapturedMedia
import id.fichy.camera.core.api.media.PhotoCaptureRequest
import id.fichy.camera.core.api.media.PhotoSource
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.camera2.session.Camera2CaptureRequestFactory
import id.fichy.camera.core.camera2.session.Camera2SessionFactory
import id.fichy.camera.core.camera2.session.Camera2SessionResources
import id.fichy.camera.core.camera2.session.PreviewSessionController
import id.fichy.camera.core.camera2.session.StillReadinessWatcher
import id.fichy.camera.core.camera2.session.failureDisablesInSessionStill
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.preview.TexturePreviewRenderer
import id.fichy.camera.core.state.CameraStateStore
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

internal class PhotoCaptureSession(
    private val context: Context,
    textureViewController: TexturePreviewRenderer,
    private val resources: Camera2SessionResources,
    sessionFactory: Camera2SessionFactory,
    private val backgroundHandler: Handler,
    private val imagePipeline: JpegPhotoProcessor,
    private val stillReaders: StillReaderProvider,
    private val stateMachine: CameraStateStore,
    private val previewSession: PreviewSessionController,
    private val characteristicsProvider: () -> CameraCharacteristics?,
) {
    private val sessionOpener = PhotoSessionOpener(
        resources = resources,
        textureViewController = textureViewController,
        sessionFactory = sessionFactory,
        backgroundHandler = backgroundHandler,
        characteristicsProvider = characteristicsProvider,
    )

    suspend fun capture(
        request: PhotoCaptureRequest,
        device: CameraDevice,
    ): CameraResult<CapturedMedia> {
        stateMachine.photoCaptureStarted()

        val streamSource = request.source as? PhotoSource.StreamFrame
        val usedRunningSession = streamSource == null && resources.stillInSession
        val result = try {
            when {
                streamSource != null -> captureStreamFrame(request, streamSource)
                usedRunningSession -> captureInRunningSession(request, device) ?: captureWithOwnSession(request, device)
                else -> captureWithOwnSession(request, device)
            }
        } catch (t: TimeoutCancellationException) {
            CameraResult.Failure(CameraError.CaptureFailed)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            CameraResult.Failure(t.toCameraError(CameraError.CaptureFailed))
        }
        if (usedRunningSession && result is CameraResult.Failure && failureDisablesInSessionStill(result.error)) {
            resources.stillInSession = false
            resources.inSessionStillDisabled = true
        }
        when (result) {
            is CameraResult.Success -> stateMachine.photoCaptured(result.data)
            is CameraResult.Failure -> stateMachine.failure(result.error)
        }
        return result
    }

    private suspend fun captureStreamFrame(
        request: PhotoCaptureRequest,
        source: PhotoSource.StreamFrame,
    ): CameraResult<CapturedMedia> {
        val buffer = resources.analysisSource?.grabBuffer ?: return CameraResult.Failure(CameraError.InvalidConfig)
        val frame = buffer.find(source.timestampMillis) ?: return CameraResult.Failure(CameraError.CaptureFailed)
        val jpeg = withContext(Dispatchers.Default) { frame.toJpeg() }
        val done = CompletableDeferred<CameraResult<CapturedMedia>>()
        val params = processorParams(request) { done.complete(it) }
        imagePipeline.setPending(params)
        try {
            imagePipeline.handleJpeg(jpeg, frame.rotationDegrees)
            return done.await()
        } finally {
            imagePipeline.clearPending(params)
        }
    }

    private suspend fun captureInRunningSession(
        request: PhotoCaptureRequest,
        device: CameraDevice,
    ): CameraResult<CapturedMedia>? {
        val reader = resources.imageReader ?: return null
        val session = resources.session ?: return null
        val limited = request.limitMotionBlur
        resources.analysisSource?.paused = true
        try {
            if (limited) previewSession.setShutterLimited(true)
            previewSession.awaitReadyForStill(READINESS_TIMEOUT_MS)
            return awaitPhoto(request) { onFailed ->
                triggerStill(device, reader, session, limited, stopRepeating = false, onCaptureFailed = onFailed)
            }
        } finally {
            resources.analysisSource?.paused = false
            if (limited) withContext(NonCancellable) { previewSession.setShutterLimited(false) }
        }
    }

    private suspend fun captureWithOwnSession(
        request: PhotoCaptureRequest,
        device: CameraDevice,
    ): CameraResult<CapturedMedia> =
        try {
            val reader = stillReaders.create()
            val readiness = StillReadinessWatcher()
            val photoSession = sessionOpener.open(device, reader, readiness, request.limitMotionBlur)
            readiness.await(READINESS_TIMEOUT_MS)
            awaitPhoto(request) { onFailed ->
                triggerStill(device, reader, photoSession, request.limitMotionBlur, stopRepeating = true, onCaptureFailed = onFailed)
            }
        } finally {
            withContext(NonCancellable) {
                if (previewSession.createPreview() is CameraResult.Failure) stillReaders.close()
            }
        }

    private suspend fun awaitPhoto(
        request: PhotoCaptureRequest,
        trigger: (onFailed: () -> Unit) -> Unit,
    ): CameraResult<CapturedMedia> {
        var pendingParams: JpegPhotoProcessor.Params? = null
        try {
            return withTimeout(CAPTURE_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    val params = processorParams(request) { cont.finish(it) }
                    pendingParams = params
                    imagePipeline.setPending(params)
                    try {
                        trigger { cont.finish(CameraResult.Failure(CameraError.CaptureFailed)) }
                    } catch (t: Throwable) {
                        cont.finish(CameraResult.Failure(t.toCameraError(CameraError.CaptureFailed)))
                    }
                }
            }
        } finally {
            pendingParams?.let(imagePipeline::clearPending)
        }
    }

    private fun processorParams(
        request: PhotoCaptureRequest,
        onResult: (CameraResult<CapturedMedia>) -> Unit,
    ) = JpegPhotoProcessor.Params(
        displayName = request.displayName,
        maxKb = request.maxFileSizeKb,
        cropQuad = request.cropQuad,
        onResult = { uriResult ->
            onResult(
                uriResult.fold(
                    onSuccess = { media -> CameraResult.Success(media) },
                    onFailure = { error -> CameraResult.Failure(error.toCameraError(CameraError.FileWriteFailed)) },
                ),
            )
        },
    )

    private fun triggerStill(
        device: CameraDevice,
        reader: ImageReader,
        photoSession: CameraCaptureSession,
        limitMotionBlur: Boolean,
        stopRepeating: Boolean,
        onCaptureFailed: () -> Unit,
    ) {
        val captureRequest = Camera2CaptureRequestFactory.still(
            device = device,
            imageSurface = reader.surface,
            characteristics = characteristicsProvider(),
            zoomRatio = resources.zoomRatio,
            focus = resources.focus,
            limitMotionBlur = limitMotionBlur,
        )
        if (stopRepeating) photoSession.stopRepeating()
        photoSession.capture(
            captureRequest.build(),
            object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureFailed(
                    session: CameraCaptureSession,
                    request: CaptureRequest,
                    failure: CaptureFailure,
                ) {
                    onCaptureFailed()
                }
            },
            backgroundHandler,
        )
    }

    private fun CancellableContinuation<CameraResult<CapturedMedia>>.finish(result: CameraResult<CapturedMedia>) {
        if (isActive) resume(result) { _, _, _ -> }
    }

    private companion object {
        const val CAPTURE_TIMEOUT_MS = 15_000L
        const val READINESS_TIMEOUT_MS = 1_000L
    }
}
