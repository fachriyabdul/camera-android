package id.fichy.camera.core.capture

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.media.ImageReader
import android.os.Handler
import id.fichy.camera.core.camera2.session.Camera2CaptureRequestFactory
import id.fichy.camera.core.camera2.session.Camera2SessionFactory
import id.fichy.camera.core.camera2.session.Camera2SessionResources
import id.fichy.camera.core.camera2.session.Camera2SurfaceTargets
import id.fichy.camera.core.preview.TexturePreviewRenderer

internal class PhotoSessionOpener(
    private val resources: Camera2SessionResources,
    private val textureViewController: TexturePreviewRenderer,
    private val sessionFactory: Camera2SessionFactory,
    private val backgroundHandler: Handler,
    private val characteristicsProvider: () -> CameraCharacteristics?,
) {
    suspend fun open(device: CameraDevice, reader: ImageReader): CameraCaptureSession {
        val previewSurface = textureViewController.surface(resources.previewSize)
            ?: error("No SurfaceTexture")
        val previewRequest = Camera2CaptureRequestFactory.preview(
            device = device,
            previewSurface = previewSurface,
            characteristics = characteristicsProvider(),
            zoomRatio = resources.zoomRatio,
            focus = resources.focus,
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
}
