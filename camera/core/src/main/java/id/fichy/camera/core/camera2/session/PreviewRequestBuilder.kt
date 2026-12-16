package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CaptureRequest
import android.view.Surface
import id.fichy.camera.core.preview.TexturePreviewRenderer

internal class PreviewRequestBuilder(
    private val resources: Camera2SessionResources,
    private val textureViewController: TexturePreviewRenderer,
    private val characteristicsProvider: () -> CameraCharacteristics?,
) {
    fun preview(
        device: CameraDevice,
        previewSurface: Surface,
        characteristics: CameraCharacteristics?,
    ): CaptureRequest.Builder =
        Camera2CaptureRequestFactory.preview(
            device = device,
            previewSurface = previewSurface,
            characteristics = characteristics,
            analysisSurface = resources.analysisSource?.surface,
            zoomRatio = resources.zoomRatio,
            focus = resources.focus,
        ).apply {
            if (resources.limitShutter || resources.keepShutterLimited) limitShutter(characteristics)
        }

    fun repeating(): CaptureRequest.Builder? {
        val device = resources.cameraDevice ?: return null
        val previewSurface = textureViewController.surface(resources.previewSize) ?: return null
        val recorderSurface = resources.recorderSurface ?: return preview(device, previewSurface, characteristicsProvider())
        return Camera2CaptureRequestFactory.recording(
            device = device,
            previewSurface = previewSurface,
            recorderSurface = recorderSurface,
            characteristics = characteristicsProvider(),
            zoomRatio = resources.zoomRatio,
            focus = resources.focus,
        )
    }
}
