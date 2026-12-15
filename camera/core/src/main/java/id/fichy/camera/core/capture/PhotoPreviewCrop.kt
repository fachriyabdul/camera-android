package id.fichy.camera.core.capture

import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.config.CropMode
import id.fichy.camera.core.sizing.toPreviewDisplayRatio

internal fun photoPreviewCrop(stream: CameraStreamConfig): PreviewCrop? {
    val ratio = stream.photoAspectRatio
    return when {
        ratio == null -> PreviewCrop(null)
        stream.cropMode == CropMode.ToPreview -> PreviewCrop(ratio.toPreviewDisplayRatio())
        else -> null
    }
}
