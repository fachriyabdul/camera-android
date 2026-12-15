package id.fichy.camera.core.camera2.session
import id.fichy.camera.core.error.toCameraError
import id.fichy.camera.core.preview.TexturePreviewRenderer

import android.hardware.camera2.CameraCharacteristics
import android.os.Handler
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.api.config.CameraStreamConfig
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

    fun applyZoom(ratio: Float): CameraResult<Unit> {
        val device = resources.cameraDevice
        val session = resources.session
        val previewSurface = textureViewController.surface(resources.previewSize)
        if (device == null || session == null || previewSurface == null) {
            return CameraResult.Failure(CameraError.PreviewUnavailable)
        }

        return try {
            resources.zoomRatio = CameraZoomCalculator.clamp(ratio, resources.maxZoomRatio)
            val recorderSurface = resources.recorderSurface
            val captureRequest = if (recorderSurface != null) {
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
            session.setRepeatingRequest(captureRequest.build(), null, backgroundHandler)
            CameraResult.Success(Unit)
        } catch (t: Throwable) {
            CameraResult.Failure(t.toCameraError(CameraError.PreviewUnavailable))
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
}
