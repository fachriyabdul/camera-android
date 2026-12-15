package id.fichy.camera.core.recording

import android.hardware.camera2.CameraCharacteristics
import android.os.Handler
import android.view.Surface
import id.fichy.camera.core.camera2.session.Camera2CaptureRequestFactory
import id.fichy.camera.core.camera2.session.Camera2SessionFactory
import id.fichy.camera.core.camera2.session.Camera2SessionResources
import id.fichy.camera.core.camera2.session.Camera2SurfaceTargets
import id.fichy.camera.core.preview.TexturePreviewRenderer

internal class RecordingSessionOpener(
    private val resources: Camera2SessionResources,
    private val textureViewController: TexturePreviewRenderer,
    private val sessionFactory: Camera2SessionFactory,
    private val backgroundHandler: Handler,
    private val characteristicsProvider: () -> CameraCharacteristics?,
) {
    suspend fun open(recorderSurface: Surface) {
        val device = resources.cameraDevice ?: error("No camera")
        val previewSurface = textureViewController.surface(resources.previewSize) ?: error("No SurfaceTexture")

        resources.closeSession()
        val captureRequest = Camera2CaptureRequestFactory.recording(
            device = device,
            previewSurface = previewSurface,
            recorderSurface = recorderSurface,
            characteristics = characteristicsProvider(),
            zoomRatio = resources.zoomRatio,
            focus = resources.focus,
        )
        resources.session = sessionFactory.createSession(
            device = device,
            targets = Camera2SurfaceTargets.recordingSessionOutputs(
                preview = previewSurface,
                recorder = recorderSurface,
            ),
        )
        resources.recorderSurface = recorderSurface
        resources.session?.setRepeatingRequest(captureRequest.build(), null, backgroundHandler)
    }
}
