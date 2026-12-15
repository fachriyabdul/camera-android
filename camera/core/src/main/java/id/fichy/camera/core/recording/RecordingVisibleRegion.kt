package id.fichy.camera.core.recording

import id.fichy.camera.core.api.config.CameraStreamConfig
import id.fichy.camera.core.api.config.CropMode
import id.fichy.camera.core.api.config.PreviewScaleMode
import id.fichy.camera.core.api.media.NormalizedRect
import id.fichy.camera.core.sizing.toPreviewDisplayRatio

internal fun recordingVisibleRegion(
    stream: CameraStreamConfig,
    videoWidth: Int,
    videoHeight: Int,
    rotationDegrees: Int,
    viewAspect: Float?,
    turned: Boolean,
): NormalizedRect? {
    if (stream.videoAspectRatio != null && stream.cropMode != CropMode.ToPreview) return null
    return VideoVisibleRegion.compute(
        videoWidth = videoWidth,
        videoHeight = videoHeight,
        rotationDegrees = rotationDegrees,
        viewAspect = viewAspect.takeIf { stream.previewScaleMode == PreviewScaleMode.Cover },
        targetAspect = stream.videoAspectRatio?.toPreviewDisplayRatio(),
        turned = turned,
    )
}
