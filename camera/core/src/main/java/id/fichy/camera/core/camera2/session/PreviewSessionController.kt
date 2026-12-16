package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.Handler
import android.view.Surface
import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.capture.StillReaderProvider
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.focus.FocusRegion
import id.fichy.camera.core.preview.TexturePreviewRenderer
import id.fichy.camera.core.zoom.CameraZoomCalculator
import kotlinx.coroutines.CancellationException

internal class PreviewSessionController(
    private val resources: Camera2SessionResources,
    private val textureViewController: TexturePreviewRenderer,
    private val sessionFactory: Camera2SessionFactory,
    private val backgroundHandler: Handler,
    private val characteristicsProvider: () -> CameraCharacteristics?,
    private val streamConfigProvider: () -> CameraStreamConfig,
    private val stillReaders: StillReaderProvider? = null,
) {
    private val readiness = StillReadinessTracker()
    private val readinessCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult,
        ) {
            val generation = request.tag as? Int ?: return
            readiness.onState(
                generation,
                result.get(CaptureResult.CONTROL_AF_STATE),
                result.get(CaptureResult.CONTROL_AE_STATE),
            )
        }
    }
    private val targetsResolver = PreviewTargetsResolver(resources, textureViewController)
    private val requests = PreviewRequestBuilder(resources, textureViewController, characteristicsProvider)
    private val autofocus = AutofocusRunner(resources, backgroundHandler, requests)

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
        val targets = when (val result = targetsResolver.resolve()) {
            is CameraResult.Success -> result.data
            is CameraResult.Failure -> return result
        }
        val session = resources.session ?: return CameraResult.Failure(CameraError.PreviewUnavailable)

        return try {
            val characteristics = characteristicsProvider()
            val captureRequest = requests.preview(targets.device, targets.surface, characteristics)
            issueRepeating(session, captureRequest)
            postPreviewTransform(characteristics)
            CameraResult.Success(Unit)
        } catch (t: Throwable) {
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    suspend fun createPreview(): CameraResult<Unit> {
        val targets = when (val result = targetsResolver.resolve()) {
            is CameraResult.Success -> result.data
            is CameraResult.Failure -> return result
        }

        return try {
            val characteristics = characteristicsProvider()

            resources.closeSession()
            val session = createSession(targets.device, targets.surface)
            resources.session = session
            val captureRequest = requests.preview(targets.device, targets.surface, characteristics)
            issueRepeating(session, captureRequest)
            postPreviewTransform(characteristics)
            CameraResult.Success(Unit)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    fun applyZoom(ratio: Float): CameraResult<Unit> =
        reissueRepeating { resources.zoomRatio = CameraZoomCalculator.clamp(ratio, resources.maxZoomRatio) }

    fun applyFocus(setting: FocusSetting): CameraResult<Unit> =
        reissueRepeating { resources.focus = setting }

    fun setShutterLimited(enabled: Boolean): CameraResult<Unit> =
        reissueRepeating { resources.limitShutter = enabled }

    suspend fun awaitReadyForStill(timeoutMillis: Long): Boolean = readiness.await(timeoutMillis)

    suspend fun runAutofocus(region: FocusRegion): CameraResult<FocusOutcome> = autofocus.run(region)

    private fun reissueRepeating(update: () -> Unit): CameraResult<Unit> {
        val session = resources.session ?: return CameraResult.Failure(CameraError.PreviewUnavailable)
        return try {
            update()
            val builder = requests.repeating() ?: return CameraResult.Failure(CameraError.PreviewUnavailable)
            issueRepeating(session, builder)
            CameraResult.Success(Unit)
        } catch (t: Throwable) {
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    private fun issueRepeating(session: CameraCaptureSession, builder: CaptureRequest.Builder) {
        builder.setTag(readiness.begin())
        session.setRepeatingRequest(builder.build(), readinessCallback, backgroundHandler)
    }

    private suspend fun createSession(device: CameraDevice, previewSurface: Surface): CameraCaptureSession {
        val analysisSurface = resources.analysisSource?.surface
        var failure: Throwable? = null
        for (shape in previewSessionShapes(
            hasAnalysis = analysisSurface != null,
            hasStill = stillReaders != null && !resources.inSessionStillDisabled,
        )) {
            try {
                val stillSurface = if (shape.still) stillReaders?.create()?.surface else null
                val session = sessionFactory.createSession(
                    device = device,
                    targets = Camera2SurfaceTargets.previewSessionOutputs(
                        previewSurface,
                        analysisSurface.takeIf { shape.analysis },
                        stillSurface,
                    ),
                )
                if (analysisSurface != null && !shape.analysis) resources.closeAnalysis()
                if (!shape.still) stillReaders?.close()
                resources.stillInSession = shape.still
                return session
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                stillReaders?.close()
                failure = t
            }
        }
        throw requireNotNull(failure)
    }

    private fun postPreviewTransform(characteristics: CameraCharacteristics?) {
        textureViewController.postTransform(
            previewSize = resources.previewSize,
            previewScaleMode = streamConfigProvider().previewScaleMode,
            sensorOrientationDegrees = characteristics?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0,
        )
    }
}
