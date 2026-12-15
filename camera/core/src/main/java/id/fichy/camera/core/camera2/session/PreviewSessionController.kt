package id.fichy.camera.core.camera2.session
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.preview.TexturePreviewRenderer

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.Handler
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.zoom.CameraZoomCalculator
import id.fichy.camera.core.focus.FocusRegion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

internal class PreviewSessionController(
    private val resources: Camera2SessionResources,
    private val textureViewController: TexturePreviewRenderer,
    private val sessionFactory: Camera2SessionFactory,
    private val backgroundHandler: Handler,
    private val characteristicsProvider: () -> CameraCharacteristics?,
    private val streamConfigProvider: () -> CameraStreamConfig,
) {
    fun pauseRepeatingPreview(): CameraResult<Unit> {
        val session = resources.session ?: return CameraResult.Failure(CameraError.PreviewUnavailable)

        return try {
            session.stopRepeating()
            CameraResult.Success(Unit)
        } catch (t: Throwable) {
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    fun resumeRepeatingPreview(): CameraResult<Unit> {
        PreviewSessionValidator.requirePreviewSize(resources.previewSize).let { result ->
            if (result is CameraResult.Failure) return result
        }

        val device = resources.cameraDevice
        PreviewSessionValidator.requireDevice(device).let { result ->
            if (result is CameraResult.Failure) return result
        }

        val session = resources.session ?: return CameraResult.Failure(CameraError.PreviewUnavailable)
        val previewSurface = textureViewController.surface(resources.previewSize)
        PreviewSessionValidator.requireSurface(previewSurface).let { result ->
            if (result is CameraResult.Failure) return result
        }

        return try {
            requireNotNull(device)
            requireNotNull(previewSurface)

            val characteristics = characteristicsProvider()
            val captureRequest = Camera2CaptureRequestFactory.preview(
                device = device,
                previewSurface = previewSurface,
                characteristics = characteristics,
                analysisSurface = resources.analysisSource?.surface,
                zoomRatio = resources.zoomRatio,
                focus = resources.focus,
            )
            session.setRepeatingRequest(captureRequest.build(), null, backgroundHandler)
            textureViewController.postTransform(
                previewSize = resources.previewSize,
                previewScaleMode = streamConfigProvider().previewScaleMode,
                sensorOrientationDegrees = characteristics?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0,
            )
            CameraResult.Success(Unit)
        } catch (t: Throwable) {
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    fun applyZoom(ratio: Float): CameraResult<Unit> =
        reissueRepeating { resources.zoomRatio = CameraZoomCalculator.clamp(ratio, resources.maxZoomRatio) }

    fun applyFocus(setting: FocusSetting): CameraResult<Unit> =
        reissueRepeating { resources.focus = setting }

    suspend fun runAutofocus(region: FocusRegion): CameraResult<FocusOutcome> {
        val session = resources.session
        if (session == null || resources.cameraDevice == null) {
            return CameraResult.Failure(CameraError.PreviewUnavailable)
        }
        val watcher = AutofocusWatcher()
        val outcome = CompletableDeferred<FocusOutcome>()
        val resultListener = object : CameraCaptureSession.CaptureCallback() {
            override fun onCaptureCompleted(
                session: CameraCaptureSession,
                request: CaptureRequest,
                result: TotalCaptureResult,
            ) {
                watcher.onResult(result.frameNumber, result.get(CaptureResult.CONTROL_AF_STATE))
                    ?.let(outcome::complete)
            }
        }
        val triggerListener = object : CameraCaptureSession.CaptureCallback() {
            override fun onCaptureStarted(
                session: CameraCaptureSession,
                request: CaptureRequest,
                timestamp: Long,
                frameNumber: Long,
            ) {
                watcher.onTriggerStarted(frameNumber)
            }
        }
        val previous = resources.focus
        return try {
            resources.focus = FocusSetting(region = region, locked = true)
            val builder = repeatingBuilder() ?: run {
                resources.focus = previous
                return CameraResult.Failure(CameraError.PreviewUnavailable)
            }
            session.setRepeatingRequest(builder.build(), resultListener, backgroundHandler)
            session.capture(
                Camera2CaptureRequestFactory.withAfTrigger(builder).build(),
                triggerListener,
                backgroundHandler,
            )
            CameraResult.Success(withTimeoutOrNull(AUTOFOCUS_TIMEOUT_MS) { outcome.await() } ?: FocusOutcome.NotFocused)
        } catch (t: Throwable) {
            resources.focus = previous
            if (t is CancellationException) throw t
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    private fun reissueRepeating(update: () -> Unit): CameraResult<Unit> {
        val session = resources.session ?: return CameraResult.Failure(CameraError.PreviewUnavailable)
        return try {
            update()
            val builder = repeatingBuilder() ?: return CameraResult.Failure(CameraError.PreviewUnavailable)
            session.setRepeatingRequest(builder.build(), null, backgroundHandler)
            CameraResult.Success(Unit)
        } catch (t: Throwable) {
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    private fun repeatingBuilder(): CaptureRequest.Builder? {
        val device = resources.cameraDevice ?: return null
        val previewSurface = textureViewController.surface(resources.previewSize) ?: return null
        val recorderSurface = resources.recorderSurface
        return if (recorderSurface != null) {
            Camera2CaptureRequestFactory.recording(
                device = device,
                previewSurface = previewSurface,
                recorderSurface = recorderSurface,
                characteristics = characteristicsProvider(),
                zoomRatio = resources.zoomRatio,
                focus = resources.focus,
            )
        } else {
            Camera2CaptureRequestFactory.preview(
                device = device,
                previewSurface = previewSurface,
                characteristics = characteristicsProvider(),
                analysisSurface = resources.analysisSource?.surface,
                zoomRatio = resources.zoomRatio,
                focus = resources.focus,
            )
        }
    }

    suspend fun createPreview(): CameraResult<Unit> {
        PreviewSessionValidator.requirePreviewSize(resources.previewSize).let { result ->
            if (result is CameraResult.Failure) return result
        }

        val device = resources.cameraDevice
        PreviewSessionValidator.requireDevice(device).let { result ->
            if (result is CameraResult.Failure) return result
        }

        val previewSurface = textureViewController.surface(resources.previewSize)
        PreviewSessionValidator.requireSurface(previewSurface).let { result ->
            if (result is CameraResult.Failure) return result
        }

        return try {
            requireNotNull(device)
            requireNotNull(previewSurface)

            val characteristics = characteristicsProvider()

            resources.closeSession()
            val analysisSurface = resources.analysisSource?.surface
            val session = try {
                sessionFactory.createSession(
                    device = device,
                    targets = Camera2SurfaceTargets.previewSessionOutputs(previewSurface, analysisSurface),
                )
            } catch (t: Throwable) {
                if (t is CancellationException || analysisSurface == null) throw t
                resources.closeAnalysis()
                sessionFactory.createSession(
                    device = device,
                    targets = Camera2SurfaceTargets.previewSessionOutputs(previewSurface),
                )
            }
            resources.session = session
            val captureRequest = Camera2CaptureRequestFactory.preview(
                device = device,
                previewSurface = previewSurface,
                characteristics = characteristics,
                analysisSurface = resources.analysisSource?.surface,
                zoomRatio = resources.zoomRatio,
                focus = resources.focus,
            )
            session.setRepeatingRequest(captureRequest.build(), null, backgroundHandler)
            textureViewController.postTransform(
                previewSize = resources.previewSize,
                previewScaleMode = streamConfigProvider().previewScaleMode,
                sensorOrientationDegrees = characteristics?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0,
            )
            CameraResult.Success(Unit)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    private companion object {
        const val AUTOFOCUS_TIMEOUT_MS = 3_000L
    }
}
