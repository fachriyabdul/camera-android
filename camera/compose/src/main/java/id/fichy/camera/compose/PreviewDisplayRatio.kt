package id.fichy.camera.compose

import id.fichy.camera.core.api.config.CameraAspectRatio

internal fun CameraAspectRatio.toPreviewDisplayRatio(): Float = when (this) {
    CameraAspectRatio.Ratio3x4 -> 3f / 4f

    CameraAspectRatio.Ratio9x16 -> 9f / 16f

    is CameraAspectRatio.Custom -> width.toFloat() / height.toFloat()
}
