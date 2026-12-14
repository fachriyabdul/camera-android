package id.fichy.camera.core.camera2.session

import android.util.Size
import id.fichy.camera.core.api.result.CameraError
import id.fichy.camera.core.api.result.CameraResult

internal object PreviewSessionValidator {

    fun requireDevice(device: Any?): CameraResult<Unit> =
        if (device == null) {
            CameraResult.Failure(CameraError.CameraUnavailable)
        } else {
            CameraResult.Success(Unit)
        }

    fun requireSurface(surface: Any?): CameraResult<Unit> =
        if (surface == null) {
            CameraResult.Failure(CameraError.PreviewUnavailable)
        } else {
            CameraResult.Success(Unit)
        }

    fun requirePreviewSize(size: Size): CameraResult<Unit> =
        requirePreviewSize(
            width = size.width,
            height = size.height,
        )

    fun requirePreviewSize(
        width: Int,
        height: Int,
    ): CameraResult<Unit> =
        if (width <= 0 || height <= 0) {
            CameraResult.Failure(CameraError.InvalidConfig)
        } else {
            CameraResult.Success(Unit)
        }
}
