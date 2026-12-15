package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.os.Handler
import android.view.Surface
import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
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
) {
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
            session.setRepeatingRequest(captureRequest.build(), null, backgroundHandler)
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
            session.setRepeatingRequest(captureRequest.build(), null, backgroundHandler)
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

    suspend fun runAutofocus(region: FocusRegion): CameraResult<FocusOutcome> = autofocus.run(region)

    private fun reissueRepeating(update: () -> Unit): CameraResult<Unit> {
        val session = resources.session ?: return CameraResult.Failure(CameraError.PreviewUnavailable)
        return try {
            update()
            val builder = requests.repeating() ?: return CameraResult.Failure(CameraError.PreviewUnavailable)
            session.setRepeatingRequest(builder.build(), null, backgroundHandler)
            CameraResult.Success(Unit)
        } catch (t: Throwable) {
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
        }
    }

    private suspend fun createSession(device: CameraDevice, previewSurface: Surface) =
        resources.analysisSource?.surface.let { analysisSurface ->
            try {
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
        }

    private fun postPreviewTransform(characteristics: CameraCharacteristics?) {
        textureViewController.postTransform(
            previewSize = resources.previewSize,
            previewScaleMode = streamConfigProvider().previewScaleMode,
            sensorOrientationDegrees = characteristics?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0,
        )
    }
}
