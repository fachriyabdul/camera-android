package id.fichy.camera.core.camera2.session

import android.hardware.camera2.CameraDevice
import android.view.Surface
import id.fichy.camera.core.api.result.CameraResult
import id.fichy.camera.core.preview.TexturePreviewRenderer

internal class PreviewTargets(
    val device: CameraDevice,
    val surface: Surface,
)

internal class PreviewTargetsResolver(
    private val resources: Camera2SessionResources,
    private val textureViewController: TexturePreviewRenderer,
) {
    fun resolve(): CameraResult<PreviewTargets> {
        PreviewSessionValidator.requirePreviewSize(resources.previewSize).let { result ->
            if (result is CameraResult.Failure) return result
        }

        val device = resources.cameraDevice
        PreviewSessionValidator.requireDevice(device).let { result ->
            if (result is CameraResult.Failure) return result
        }

        val surface = textureViewController.surface(resources.previewSize)
        PreviewSessionValidator.requireSurface(surface).let { result ->
            if (result is CameraResult.Failure) return result
        }

        return CameraResult.Success(PreviewTargets(requireNotNull(device), requireNotNull(surface)))
    }
}
