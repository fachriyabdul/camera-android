package id.fichy.camera.core.capture

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.media.ImageReader
import android.os.Handler
import id.fichy.camera.core.camera2.session.Camera2CaptureRequestFactory
import id.fichy.camera.core.camera2.session.Camera2SessionFactory
import id.fichy.camera.core.camera2.session.Camera2SessionResources
import id.fichy.camera.core.camera2.session.Camera2SurfaceTargets
import id.fichy.camera.core.camera2.session.StillReadinessWatcher
import id.fichy.camera.core.camera2.session.limitShutter
import id.fichy.camera.core.preview.TexturePreviewRenderer

internal class PhotoSessionOpener(
    private val resources: Camera2SessionResources,
    private val textureViewController: TexturePreviewRenderer,
    private val sessionFactory: Camera2SessionFactory,
    private val backgroundHandler: Handler,
    private val characteristicsProvider: () -> CameraCharacteristics?,
) {
    suspend fun open(
        device: CameraDevice,
        reader: ImageReader,
        readiness: StillReadinessWatcher,
        limitMotionBlur: Boolean,
    ): CameraCaptureSession {
        val previewSurface = textureViewController.surface(resources.previewSize)
            ?: error("No SurfaceTexture")
        val characteristics = characteristicsProvider()
        val previewRequest = Camera2CaptureRequestFactory.preview(
            device = device,
            previewSurface = previewSurface,
            characteristics = characteristics,
            zoomRatio = resources.zoomRatio,
            focus = resources.focus,
        )
        if (limitMotionBlur) previewRequest.limitShutter(characteristics)
        resources.closeSession()
        return sessionFactory.createSession(
            device = device,
            targets = Camera2SurfaceTargets.photoSessionOutputs(
                preview = previewSurface,
                still = reader.surface,
            ),
        ).also { session ->
            resources.session = session
            session.setRepeatingRequest(previewRequest.build(), readinessCallback(readiness), backgroundHandler)
        }
    }

    private fun readinessCallback(readiness: StillReadinessWatcher) = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult,
        ) {
            readiness.onState(
                result.get(CaptureResult.CONTROL_AF_STATE),
                result.get(CaptureResult.CONTROL_AE_STATE),
            )
        }
    }
}
