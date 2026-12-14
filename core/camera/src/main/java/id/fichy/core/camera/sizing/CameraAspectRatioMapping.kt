package id.fichy.core.camera.sizing

import id.fichy.core.camera.api.config.CameraAspectRatio

internal fun CameraAspectRatio.toPreviewDisplayRatio(): Float = when (this) {
    CameraAspectRatio.Ratio3x4 -> 3f / 4f

    CameraAspectRatio.Ratio9x16 -> 9f / 16f

    is CameraAspectRatio.Custom -> width.toFloat() / height.toFloat()
}

internal fun CameraAspectRatio.toOutputAspectRatio(): Float = when (this) {
    CameraAspectRatio.Ratio3x4 -> 4f / 3f

    CameraAspectRatio.Ratio9x16 -> 16f / 9f

    is CameraAspectRatio.Custom ->
        (width.toFloat() / height.toFloat()).let { if (it >= 1f) it else 1f / it }
}
